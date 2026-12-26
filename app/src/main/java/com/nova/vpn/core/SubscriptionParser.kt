package com.nova.vpn.core

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class ServerProfile(
    val name: String,
    val protocol: String,
    val outboundJson: String
)

data class SubscriptionParseResult(
    val profiles: List<ServerProfile>,
    val invalidCount: Int,
    val unsupportedCount: Int
)

object SubscriptionParser {

    fun parse(source: String): SubscriptionParseResult {
        val text = decodeSubscriptionBody(source.trim())
        val jsonPayload = extractJsonPayload(text)
        return if (jsonPayload != null) parseXrayJson(jsonPayload) else parseLinks(text)
    }

    private fun parseLinks(text: String): SubscriptionParseResult {
        val profiles = mutableListOf<ServerProfile>()
        var invalid = 0
        var unsupported = 0

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || !line.contains("://")) continue
            try {
                val profile = parseLine(line)
                if (profile == null) {
                    unsupported++
                } else if (profiles.size < 700) {
                    profiles += profile
                }
            } catch (_: UnsupportedOperationException) {
                unsupported++
            } catch (_: Exception) {
                invalid++
            }
        }
        return SubscriptionParseResult(deduplicate(profiles), invalid, unsupported)
    }

    private fun parseXrayJson(payload: String): SubscriptionParseResult {
        val configs = try {
            if (payload.trimStart().startsWith("[")) {
                val array = JSONArray(payload)
                (0 until array.length()).mapNotNull { array.optJSONObject(it) }
            } else {
                val root = JSONObject(payload)
                if (root.has("outbounds")) listOf(root)
                else {
                    val array = root.optJSONArray("configs")
                    if (array == null) emptyList() else {
                        (0 until array.length()).mapNotNull { array.optJSONObject(it) }
                    }
                }
            }
        } catch (_: Exception) {
            return SubscriptionParseResult(emptyList(), 1, 0)
        }

        val profiles = mutableListOf<ServerProfile>()
        var invalid = 0
        var unsupported = 0
        for (config in configs) {
            val outbounds = config.optJSONArray("outbounds") ?: continue
            for (index in 0 until outbounds.length()) {
                val outbound = outbounds.optJSONObject(index) ?: continue
                val protocol = outbound.optString("protocol").lowercase()
                if (protocol in setOf("", "freedom", "blackhole", "dns", "loopback")) continue
                try {
                    val profile = parseXrayOutbound(outbound)
                    if (profile != null && profiles.size < 700) profiles += profile
                    else if (profile == null) unsupported++
                } catch (_: UnsupportedOperationException) {
                    unsupported++
                } catch (_: Exception) {
                    invalid++
                }
            }
        }
        return SubscriptionParseResult(deduplicate(profiles), invalid, unsupported)
    }

    private fun parseXrayOutbound(source: JSONObject): ServerProfile? {
        val protocol = source.optString("protocol").lowercase()
        val settings = source.optJSONObject("settings") ?: throw IllegalArgumentException("Xray settings missing")
        val stream = source.optJSONObject("streamSettings") ?: JSONObject()
        val tag = source.optString("tag").replace('_', ' ').trim()
        return when (protocol) {
            "vless" -> parseXrayVless(settings, stream, tag)
            "vmess" -> parseXrayVmess(settings, stream, tag)
            "trojan" -> parseXrayTrojan(settings, stream, tag)
            "shadowsocks" -> parseXrayShadowsocks(settings, tag)
            else -> null
        }
    }

    private fun parseXrayVless(settings: JSONObject, stream: JSONObject, tag: String): ServerProfile {
        val server = settings.optJSONArray("vnext")?.optJSONObject(0)
            ?: throw IllegalArgumentException("Xray VLESS server missing")
        val user = server.optJSONArray("users")?.optJSONObject(0)
            ?: throw IllegalArgumentException("Xray VLESS user missing")
        val host = server.optString("address").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Xray VLESS host missing")
        val port = server.optInt("port", -1).takeIf { it in 1..65535 }
            ?: throw IllegalArgumentException("Xray VLESS port missing")
        val uuid = user.optString("id").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Xray VLESS UUID missing")
        val outbound = JSONObject()
            .put("type", "vless").put("tag", "proxy")
            .put("server", host).put("server_port", port).put("uuid", uuid)
        user.optString("flow").takeIf { it.isNotBlank() }?.let { outbound.put("flow", it) }
        buildXrayTls(host, stream)?.let { outbound.put("tls", it) }
        buildXrayTransport(stream)?.let { outbound.put("transport", it) }
        return ServerProfile(tag.ifBlank { "VLESS · $host" }, "VLESS", outbound.toString())
    }

    private fun parseXrayVmess(settings: JSONObject, stream: JSONObject, tag: String): ServerProfile {
        val server = settings.optJSONArray("vnext")?.optJSONObject(0)
            ?: throw IllegalArgumentException("Xray VMess server missing")
        val user = server.optJSONArray("users")?.optJSONObject(0)
            ?: throw IllegalArgumentException("Xray VMess user missing")
        val host = server.optString("address").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Xray VMess host missing")
        val port = server.optInt("port", -1).takeIf { it in 1..65535 }
            ?: throw IllegalArgumentException("Xray VMess port missing")
        val uuid = user.optString("id").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Xray VMess UUID missing")
        val outbound = JSONObject()
            .put("type", "vmess").put("tag", "proxy")
            .put("server", host).put("server_port", port).put("uuid", uuid)
            .put("security", user.optString("security").ifBlank { "auto" })
            .put("alter_id", user.optInt("alterId", 0))
        buildXrayTls(host, stream)?.let { outbound.put("tls", it) }
        buildXrayTransport(stream)?.let { outbound.put("transport", it) }
        return ServerProfile(tag.ifBlank { "VMess · $host" }, "VMess", outbound.toString())
    }

    private fun parseXrayTrojan(settings: JSONObject, stream: JSONObject, tag: String): ServerProfile {
        val server = settings.optJSONArray("servers")?.optJSONObject(0)
            ?: throw IllegalArgumentException("Xray Trojan server missing")
        val host = server.optString("address").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Xray Trojan host missing")
        val port = server.optInt("port", -1).takeIf { it in 1..65535 }
            ?: throw IllegalArgumentException("Xray Trojan port missing")
        val password = server.optString("password").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Xray Trojan password missing")
        val outbound = JSONObject()
            .put("type", "trojan").put("tag", "proxy")
            .put("server", host).put("server_port", port).put("password", password)
        val tls = buildXrayTls(host, stream) ?: JSONObject().put("enabled", true).put("server_name", host)
        outbound.put("tls", tls)
        buildXrayTransport(stream)?.let { outbound.put("transport", it) }
        return ServerProfile(tag.ifBlank { "Trojan · $host" }, "Trojan", outbound.toString())
    }

    private fun parseXrayShadowsocks(settings: JSONObject, tag: String): ServerProfile {
        val server = settings.optJSONArray("servers")?.optJSONObject(0)
            ?: throw IllegalArgumentException("Xray Shadowsocks server missing")
        val host = server.optString("address").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Xray Shadowsocks host missing")
        val port = server.optInt("port", -1).takeIf { it in 1..65535 }
            ?: throw IllegalArgumentException("Xray Shadowsocks port missing")
        val method = server.optString("method").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Xray Shadowsocks method missing")
        val password = server.optString("password").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Xray Shadowsocks password missing")
        val outbound = JSONObject()
            .put("type", "shadowsocks").put("tag", "proxy")
            .put("server", host).put("server_port", port)
            .put("method", method).put("password", password)
        return ServerProfile(tag.ifBlank { "Shadowsocks · $host" }, "Shadowsocks", outbound.toString())
    }

    private fun buildXrayTls(host: String, stream: JSONObject): JSONObject? {
        val security = stream.optString("security").lowercase()
        if (security.isBlank() || security == "none") return null
        if (security != "tls" && security != "reality") {
            throw UnsupportedOperationException("Unsupported Xray security: $security")
        }
        val source = if (security == "reality") stream.optJSONObject("realitySettings")
            else stream.optJSONObject("tlsSettings")
        if (source == null) throw IllegalArgumentException("Xray TLS settings missing")

        val tls = JSONObject().put("enabled", true)
            .put("server_name", source.optString("serverName").ifBlank { host })
        source.optString("fingerprint").takeIf { it.isNotBlank() && it != "none" }?.let {
            tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", it))
        }
        when (val alpn = source.opt("alpn")) {
            is JSONArray -> if (alpn.length() > 0) tls.put("alpn", alpn)
            is String -> if (alpn.isNotBlank()) {
                tls.put("alpn", JSONArray(alpn.split(',').map { it.trim() }.filter { it.isNotBlank() }))
            }
        }
        if (source.optBoolean("allowInsecure", false)) tls.put("insecure", true)
        if (security == "reality") {
            val publicKey = source.optString("publicKey").takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("Xray Reality public key missing")
            val reality = JSONObject().put("enabled", true).put("public_key", publicKey)
            source.optString("shortId").takeIf { it.isNotBlank() }?.let { reality.put("short_id", it) }
            tls.put("reality", reality)
        }
        return tls
    }

    private fun buildXrayTransport(stream: JSONObject): JSONObject? {
        val network = stream.optString("network").ifBlank { "tcp" }.lowercase()
        val settingsKey = when (network) {
            "ws" -> "wsSettings"
            "grpc" -> "grpcSettings"
            "http" -> "httpSettings"
            "httpupgrade" -> "httpupgradeSettings"
            "tcp", "raw" -> "tcpSettings"
            else -> ""
        }
        val settings = settingsKey.takeIf { it.isNotBlank() }?.let { stream.optJSONObject(it) }
        return when (network) {
            "", "tcp", "raw" -> {
                val headerType = settings?.optJSONObject("header")?.optString("type").orEmpty()
                if (headerType.isNotBlank() && headerType != "none") {
                    throw UnsupportedOperationException("Unsupported Xray TCP header: $headerType")
                }
                null
            }
            "ws" -> {
                val headers = settings?.optJSONObject("headers")
                val host = headers?.optString("Host").orEmpty()
                JSONObject().put("type", "ws")
                    .put("path", settings?.optString("path")?.ifBlank { "/" } ?: "/")
                    .put("headers", JSONObject().apply { if (host.isNotBlank()) put("Host", host) })
            }
            "grpc" -> {
                val serviceName = settings?.optString("serviceName").orEmpty()
                if (serviceName.isBlank()) throw IllegalArgumentException("Xray gRPC serviceName missing")
                JSONObject().put("type", "grpc").put("service_name", serviceName)
            }
            "http" -> {
                val hostValue = settings?.opt("host")
                val hosts = when (hostValue) {
                    is JSONArray -> hostValue
                    is String -> JSONArray().apply {
                        hostValue.split(',').map { it.trim() }.filter { it.isNotBlank() }.forEach { put(it) }
                    }
                    else -> JSONArray()
                }
                JSONObject().put("type", "http").put("host", hosts)
                    .put("path", settings?.optString("path")?.ifBlank { "/" } ?: "/")
            }
            "httpupgrade" -> {
                val headers = settings?.optJSONObject("headers")
                JSONObject().put("type", "httpupgrade")
                    .put("host", headers?.optString("Host").orEmpty())
                    .put("path", settings?.optString("path")?.ifBlank { "/" } ?: "/")
                    .put("headers", headers ?: JSONObject())
            }
            "xhttp", "splithttp", "kcp", "quic", "hysteria" ->
                throw UnsupportedOperationException("Unsupported Xray transport: $network")
            else -> throw UnsupportedOperationException("Unknown Xray transport: $network")
        }
    }

    private fun decodeSubscriptionBody(value: String): String {
        if (value.contains("://") || value.trimStart().startsWith("[") || value.trimStart().startsWith("{")) return value
        val decoded = decodeBase64(value)
        return decoded?.takeIf { it.contains("://") || it.contains("outbounds") } ?: value
    }

    private fun extractJsonPayload(value: String): String? {
        val arrayStart = value.indexOf('[').takeIf { it >= 0 } ?: Int.MAX_VALUE
        val objectStart = value.indexOf('{').takeIf { it >= 0 } ?: Int.MAX_VALUE
        val start = minOf(arrayStart, objectStart)
        if (start == Int.MAX_VALUE) return null
        val payload = value.substring(start).trim()
        return payload.takeIf { it.startsWith("[") || it.startsWith("{") }
    }

    private fun parseLine(line: String): ServerProfile? {
        val scheme = line.substringBefore("://").lowercase()
        return when (scheme) {
            "vless" -> parseVless(URI(line))
            "vmess" -> parseVmess(line)
            "trojan" -> parseTrojan(URI(line))
            "hysteria2", "hy2" -> parseHysteria2(URI(line))
            "ss" -> parseShadowsocks(line)
            else -> null
        }
    }

    private fun parseVless(uri: URI): ServerProfile {
        val query = queryMap(uri.rawQuery)
        val network = query["type"].orEmpty().ifBlank { "tcp" }.lowercase()
        if (network in setOf("xhttp", "splithttp", "kcp", "quic")) {
            throw UnsupportedOperationException("Unsupported VLESS transport: $network")
        }
        val host = requireHost(uri)
        val port = requirePort(uri)
        val uuid = decode(uri.rawUserInfo.orEmpty()).substringBefore(":")
        require(uuid.isNotBlank()) { "VLESS UUID missing" }
        val outbound = JSONObject().put("type", "vless").put("tag", "proxy")
            .put("server", host).put("server_port", port).put("uuid", uuid)
        query["flow"]?.takeIf { it.isNotBlank() }?.let { outbound.put("flow", it) }
        val security = query["security"].orEmpty().lowercase()
        if (security == "tls" || security == "reality") {
            outbound.put("tls", buildTls(host, query, security == "reality"))
        }
        buildTransport(network, query, uri.rawPath)?.let { outbound.put("transport", it) }
        return ServerProfile(displayName(uri, "VLESS"), "VLESS", outbound.toString())
    }

    private fun parseVmess(line: String): ServerProfile {
        val encoded = line.substringAfter("://").substringBefore("#")
        val jsonText = decodeBase64(encoded) ?: throw IllegalArgumentException("Invalid VMess base64")
        val source = JSONObject(jsonText)
        val host = source.optString("add").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("VMess host missing")
        val port = source.optString("port").toIntOrNull()
            ?: throw IllegalArgumentException("VMess port missing")
        val uuid = source.optString("id").takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("VMess UUID missing")
        val network = source.optString("net", "tcp").lowercase()
        if (network in setOf("xhttp", "splithttp", "kcp", "quic")) {
            throw UnsupportedOperationException("Unsupported VMess transport: $network")
        }
        val outbound = JSONObject().put("type", "vmess").put("tag", "proxy")
            .put("server", host).put("server_port", port).put("uuid", uuid)
            .put("security", source.optString("scy").ifBlank { "auto" })
            .put("alter_id", source.optString("aid", "0").toIntOrNull() ?: 0)
        val tlsMode = source.optString("tls").lowercase()
        if (tlsMode == "tls" || tlsMode == "true") {
            val q = mutableMapOf(
                "sni" to source.optString("sni").ifBlank { source.optString("host") },
                "fp" to source.optString("fp"),
                "alpn" to source.optString("alpn")
            )
            outbound.put("tls", buildTls(host, q, false))
        }
        val q = mutableMapOf(
            "path" to source.optString("path"),
            "host" to source.optString("host"),
            "serviceName" to source.optString("path").trimStart('/')
        )
        buildTransport(network, q, source.optString("path"))?.let { outbound.put("transport", it) }
        val tag = decode(line.substringAfter("#", "")).ifBlank { source.optString("ps") }
        return ServerProfile(tag.ifBlank { "VMess · $host" }, "VMess", outbound.toString())
    }

    private fun parseTrojan(uri: URI): ServerProfile {
        val query = queryMap(uri.rawQuery)
        val network = query["type"].orEmpty().ifBlank { "tcp" }.lowercase()
        if (network in setOf("xhttp", "splithttp", "kcp", "quic")) {
            throw UnsupportedOperationException("Unsupported Trojan transport: $network")
        }
        val host = requireHost(uri)
        val port = requirePort(uri)
        val password = decode(uri.rawUserInfo.orEmpty())
        require(password.isNotBlank()) { "Trojan password missing" }
        val outbound = JSONObject().put("type", "trojan").put("tag", "proxy")
            .put("server", host).put("server_port", port).put("password", password)
            .put("tls", buildTls(host, query, false))
        buildTransport(network, query, uri.rawPath)?.let { outbound.put("transport", it) }
        return ServerProfile(displayName(uri, "Trojan"), "Trojan", outbound.toString())
    }

    private fun parseHysteria2(uri: URI): ServerProfile {
        val query = queryMap(uri.rawQuery)
        val host = requireHost(uri)
        val port = requirePort(uri)
        val password = decode(uri.rawUserInfo.orEmpty())
        require(password.isNotBlank()) { "Hysteria2 password missing" }
        val outbound = JSONObject().put("type", "hysteria2").put("tag", "proxy")
            .put("server", host).put("server_port", port).put("password", password)
            .put("tls", buildTls(host, query, false))
        query["obfs"]?.takeIf { it.isNotBlank() }?.let { obfsType ->
            val obfsPassword = query["obfs-password"].orEmpty()
            if (obfsPassword.isNotBlank()) {
                outbound.put("obfs", JSONObject().put("type", obfsType).put("password", obfsPassword))
            }
        }
        query["upmbps"]?.toIntOrNull()?.let { outbound.put("up_mbps", it) }
        query["downmbps"]?.toIntOrNull()?.let { outbound.put("down_mbps", it) }
        return ServerProfile(displayName(uri, "Hysteria2"), "Hysteria2", outbound.toString())
    }

    private fun parseShadowsocks(line: String): ServerProfile {
        val noScheme = line.substringAfter("://")
        val mainPart = noScheme.substringBefore("#").substringBefore("?")
        var credentials: String
        val hostPort: String
        if (mainPart.contains("@")) {
            val userPart = mainPart.substringBeforeLast("@")
            hostPort = mainPart.substringAfterLast("@")
            credentials = decode(userPart)
            if (!credentials.contains(":")) credentials = decodeBase64(userPart) ?: credentials
        } else {
            val decoded = decodeBase64(mainPart) ?: throw IllegalArgumentException("Invalid Shadowsocks link")
            require(decoded.contains("@")) { "Shadowsocks server missing" }
            credentials = decoded.substringBeforeLast("@")
            hostPort = decoded.substringAfterLast("@")
        }
        val method = credentials.substringBefore(":")
        val password = credentials.substringAfter(":", "")
        require(method.isNotBlank() && password.isNotBlank()) { "Invalid Shadowsocks credentials" }
        val hostUri = URI("ss://$hostPort")
        val host = requireHost(hostUri)
        val port = requirePort(hostUri)
        val outbound = JSONObject().put("type", "shadowsocks").put("tag", "proxy")
            .put("server", host).put("server_port", port)
            .put("method", method).put("password", password)
        val tag = decode(noScheme.substringAfter("#", "")).ifBlank { "Shadowsocks · $host" }
        return ServerProfile(tag, "Shadowsocks", outbound.toString())
    }

    private fun buildTls(host: String, query: Map<String, String>, reality: Boolean): JSONObject {
        val serverName = query["sni"].orEmpty().ifBlank { host }
        val tls = JSONObject().put("enabled", true).put("server_name", serverName)
        val fingerprint = query["fp"].orEmpty()
        if (fingerprint.isNotBlank() && fingerprint != "none") {
            tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", fingerprint))
        }
        val alpn = query["alpn"].orEmpty()
        if (alpn.isNotBlank()) {
            tls.put("alpn", JSONArray(alpn.split(',').map { it.trim() }.filter { it.isNotBlank() }))
        }
        if (reality) {
            val publicKey = query["pbk"].orEmpty()
            require(publicKey.isNotBlank()) { "Reality public key missing" }
            val realityOptions = JSONObject().put("enabled", true).put("public_key", publicKey)
            query["sid"]?.takeIf { it.isNotBlank() }?.let { realityOptions.put("short_id", it) }
            tls.put("reality", realityOptions)
        }
        return tls
    }

    private fun buildTransport(network: String, query: Map<String, String>, rawPath: String?): JSONObject? {
        val path = query["path"].orEmpty().ifBlank {
            decode(rawPath.orEmpty()).takeIf { it != "/" }.orEmpty()
        }
        val host = query["host"].orEmpty()
        return when (network.lowercase()) {
            "", "tcp", "raw", "none" -> null
            "ws" -> JSONObject().put("type", "ws").put("path", path.ifBlank { "/" })
                .put("headers", JSONObject().apply { if (host.isNotBlank()) put("Host", host) })
            "grpc" -> JSONObject().put("type", "grpc")
                .put("service_name", query["serviceName"].orEmpty().ifBlank { path.trimStart('/') })
            "http", "h2" -> JSONObject().put("type", "http")
                .put("host", JSONArray().apply { if (host.isNotBlank()) put(host) })
                .put("path", path.ifBlank { "/" })
            "httpupgrade" -> JSONObject().put("type", "httpupgrade")
                .put("host", host).put("path", path.ifBlank { "/" })
            "xhttp", "splithttp", "kcp", "quic" ->
                throw UnsupportedOperationException("Unsupported transport: $network")
            else -> throw UnsupportedOperationException("Unknown transport: $network")
        }
    }

    private fun queryMap(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return rawQuery.split("&").mapNotNull { item ->
            if (item.isBlank()) return@mapNotNull null
            decode(item.substringBefore("=")) to decode(item.substringAfter("=", ""))
        }.toMap()
    }

    private fun requireHost(uri: URI): String =
        uri.host?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Server host missing")

    private fun requirePort(uri: URI): Int =
        uri.port.takeIf { it in 1..65535 } ?: throw IllegalArgumentException("Server port missing")

    private fun displayName(uri: URI, protocol: String): String {
        val fragment = decode(uri.rawFragment.orEmpty()).trim()
        return fragment.ifBlank { protocol + " · " + uri.host.orEmpty() }
    }

    private fun deduplicate(profiles: List<ServerProfile>): List<ServerProfile> =
        profiles.distinctBy { profile ->
            runCatching { JSONObject(profile.outboundJson).apply { remove("tag") }.toString() }
                .getOrDefault(profile.outboundJson)
        }

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)

    private fun decodeBase64(value: String): String? {
        val cleaned = value.trim().replace('-', '+').replace('_', '/').replace("\n", "")
        if (cleaned.isBlank()) return null
        val padded = cleaned + "=".repeat((4 - cleaned.length % 4) % 4)
        return runCatching {
            String(Base64.decode(padded, Base64.DEFAULT), StandardCharsets.UTF_8)
        }.getOrNull()
    }
}

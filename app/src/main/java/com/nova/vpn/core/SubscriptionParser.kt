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

        val unique = profiles.distinctBy { it.outboundJson }
        return SubscriptionParseResult(unique, invalid, unsupported)
    }

    private fun decodeSubscriptionBody(value: String): String {
        if (value.contains("://")) return value
        val decoded = decodeBase64(value)
        return decoded?.takeIf { it.contains("://") } ?: value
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
        if (network == "xhttp" || network == "splithttp" || network == "kcp" || network == "quic") {
            throw UnsupportedOperationException("Unsupported VLESS transport: $network")
        }

        val host = requireHost(uri)
        val port = requirePort(uri)
        val uuid = decode(uri.rawUserInfo.orEmpty()).substringBefore(":")
        require(uuid.isNotBlank()) { "VLESS UUID missing" }

        val outbound = JSONObject()
            .put("type", "vless")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("uuid", uuid)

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
        if (network == "kcp" || network == "quic") {
            throw UnsupportedOperationException("Unsupported VMess transport: $network")
        }

        val outbound = JSONObject()
            .put("type", "vmess")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("uuid", uuid)
            .put("security", source.optString("scy").ifBlank { "auto" })
            .put("alter_id", source.optString("aid", "0").toIntOrNull() ?: 0)

        val tlsMode = source.optString("tls").lowercase()
        if (tlsMode == "tls" || tlsMode == "true") {
            val q = mutableMapOf<String, String>()
            q["sni"] = source.optString("sni").ifBlank { source.optString("host") }
            q["fp"] = source.optString("fp")
            q["alpn"] = source.optString("alpn")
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
        if (network == "xhttp" || network == "splithttp" || network == "kcp" || network == "quic") {
            throw UnsupportedOperationException("Unsupported Trojan transport: $network")
        }

        val host = requireHost(uri)
        val port = requirePort(uri)
        val password = decode(uri.rawUserInfo.orEmpty())
        require(password.isNotBlank()) { "Trojan password missing" }

        val outbound = JSONObject()
            .put("type", "trojan")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("password", password)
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

        val outbound = JSONObject()
            .put("type", "hysteria2")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("password", password)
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
            if (!credentials.contains(":")) {
                credentials = decodeBase64(userPart) ?: credentials
            }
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

        val outbound = JSONObject()
            .put("type", "shadowsocks")
            .put("tag", "proxy")
            .put("server", host)
            .put("server_port", port)
            .put("method", method)
            .put("password", password)

        val tag = decode(noScheme.substringAfter("#", "")).ifBlank { "Shadowsocks · $host" }
        return ServerProfile(tag, "Shadowsocks", outbound.toString())
    }

    private fun buildTls(
        host: String,
        query: Map<String, String>,
        reality: Boolean
    ): JSONObject {
        val serverName = query["sni"].orEmpty().ifBlank { host }
        val tls = JSONObject()
            .put("enabled", true)
            .put("server_name", serverName)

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
            val realityOptions = JSONObject()
                .put("enabled", true)
                .put("public_key", publicKey)
            query["sid"]?.takeIf { it.isNotBlank() }?.let { realityOptions.put("short_id", it) }
            tls.put("reality", realityOptions)
        }

        return tls
    }

    private fun buildTransport(
        network: String,
        query: Map<String, String>,
        rawPath: String?
    ): JSONObject? {
        val path = query["path"].orEmpty().ifBlank { decode(rawPath.orEmpty()).takeIf { it != "/" }.orEmpty() }
        val host = query["host"].orEmpty()

        return when (network.lowercase()) {
            "", "tcp", "none" -> null
            "ws" -> JSONObject()
                .put("type", "ws")
                .put("path", path.ifBlank { "/" })
                .put("headers", JSONObject().apply { if (host.isNotBlank()) put("Host", host) })
            "grpc" -> JSONObject()
                .put("type", "grpc")
                .put("service_name", query["serviceName"].orEmpty().ifBlank { path.trimStart('/') })
            "http", "h2" -> JSONObject()
                .put("type", "http")
                .put("host", JSONArray().apply { if (host.isNotBlank()) put(host) })
                .put("path", path.ifBlank { "/" })
            "httpupgrade" -> JSONObject()
                .put("type", "httpupgrade")
                .put("host", host)
                .put("path", path.ifBlank { "/" })
            "xhttp", "splithttp", "kcp", "quic" -> throw UnsupportedOperationException("Unsupported transport: $network")
            else -> throw UnsupportedOperationException("Unknown transport: $network")
        }
    }

    private fun queryMap(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return rawQuery.split("&").mapNotNull { item ->
            if (item.isBlank()) return@mapNotNull null
            val key = decode(item.substringBefore("="))
            val value = decode(item.substringAfter("=", ""))
            key to value
        }.toMap()
    }

    private fun requireHost(uri: URI): String =
        uri.host?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Server host missing")

    private fun requirePort(uri: URI): Int =
        uri.port.takeIf { it in 1..65535 }
            ?: throw IllegalArgumentException("Server port missing")

    private fun displayName(uri: URI, protocol: String): String {
        val fragment = decode(uri.rawFragment.orEmpty()).trim()
        return fragment.ifBlank { protocol + " · " + uri.host.orEmpty() }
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

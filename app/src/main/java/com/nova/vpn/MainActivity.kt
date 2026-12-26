private fun buildSingBoxConfig(profile: ServerProfile): String {
    val proxy = JSONObject(profile.outboundJson)
        .put("tag", "proxy")
        .put("domain_resolver", "dns-direct")

    // Bootstrap-DNS: резолвит домен самого VPN-сервера напрямую (сокет защищён protect()).
    val dnsDirect = JSONObject()
        .put("type", "udp")
        .put("tag", "dns-direct")
        .put("server", "8.8.8.8")
    // Основной DNS идёт внутри туннеля.
    val dnsRemote = JSONObject()
        .put("type", "https")
        .put("tag", "dns-remote")
        .put("server", "1.1.1.1")
        .put("server_port", 443)
        .put("path", "/dns-query")
        .put("detour", "proxy")

    return JSONObject()
        .put("log", JSONObject().put("level", "warn"))
        .put(
            "dns",
            JSONObject()
                .put("servers", JSONArray().put(dnsDirect).put(dnsRemote))
                .put("final", "dns-remote")
                .put("strategy", "prefer_ipv4")
        )
        .put(
            "inbounds",
            JSONArray().put(
                JSONObject()
                    .put("type", "tun")
                    .put("tag", "tun-in")
                    .put("address", JSONArray().put("172.19.0.1/30").put("fdfe:dcba:9876::1/126"))
                    .put("mtu", 1400)
                    .put("auto_route", true)
                    .put("strict_route", true)
                    .put("stack", "mixed")
            )
        )
        .put(
            "outbounds",
            JSONArray()
                .put(proxy)
                .put(JSONObject().put("type", "direct").put("tag", "direct"))
        )
        .put(
            "route",
            JSONObject()
                .put("auto_detect_interface", true)
                .put("default_domain_resolver", "dns-direct")
                .put("final", "proxy")
                .put(
                    "rules",
                    JSONArray()
                        .put(JSONObject().put("action", "sniff"))
                        .put(JSONObject().put("protocol", "dns").put("action", "hijack-dns"))
                        .put(
                            JSONObject()
                                .put("ip_is_private", true)
                                .put("action", "route")
                                .put("outbound", "direct")
                        )
                )
        )
        .toString()
}

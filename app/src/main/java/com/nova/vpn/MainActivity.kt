package com.nova.vpn

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import com.nova.vpn.core.NovaVpnService
import com.nova.vpn.core.ServerProfile
import com.nova.vpn.core.SubscriptionParser
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.HttpsURLConnection

class MainActivity : Activity() {

    companion object {
        private const val VPN_PERMISSION_REQUEST = 7401
        private const val PREFS = "nova_vpn"
        private const val STATE_PREFS = "nova_vpn_state"
        private const val KEY_SUBSCRIPTION_URL = "subscription_url"
        private const val KEY_PROFILES = "profiles"
        private const val DEFAULT_SUBSCRIPTION =
            "https://raw.githubusercontent.com/novavpnfree/Nova-vpn/main/happ.txt"
        private const val TCP_TIMEOUT_MS = 900
        private const val SCAN_LIMIT_MS = 6500L
        private const val MAX_CONNECTION_ATTEMPTS = 8
    }

    private val background = Color.rgb(9, 7, 22)
    private val cardColor = Color.rgb(27, 22, 47)
    private val accent = Color.rgb(164, 112, 255)
    private val accentLight = Color.rgb(111, 82, 242)
    private val muted = Color.rgb(173, 165, 198)
    private val good = Color.rgb(91, 226, 164)
    private val warning = Color.rgb(255, 190, 89)
    private val danger = Color.rgb(255, 105, 125)

    private val worker = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "NovaUiWorker").apply { isDaemon = true }
    }
    private val workflowActive = AtomicBoolean(false)

    private lateinit var subscriptionInput: EditText
    private lateinit var serverSpinner: Spinner
    private lateinit var statusText: TextView
    private lateinit var stateTextSmall: TextView
    private lateinit var detailText: TextView
    private lateinit var countText: TextView
    private lateinit var latencyText: TextView
    private lateinit var refreshButton: Button
    private lateinit var connectButton: Button

    @Volatile private var profiles: List<ServerProfile> = emptyList()
    @Volatile private var connectionState: String = "DISCONNECTED"
    @Volatile private var receiverRegistered = false

    private var pendingAutoSelection = true
    private var pendingManualIndex = -1

    private data class ServerProbe(val profileIndex: Int, val latencyMs: Long, val tcpReachable: Boolean)

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != NovaVpnService.ACTION_STATE) return
            showVpnState(
                intent.getStringExtra(NovaVpnService.EXTRA_STATE).orEmpty(),
                intent.getStringExtra(NovaVpnService.EXTRA_MESSAGE).orEmpty()
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = background
        window.navigationBarColor = background
        setContentView(createScreen())
        restoreProfiles()
        registerStateReceiver()

        subscriptionInput.setText(
            getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_SUBSCRIPTION_URL, DEFAULT_SUBSCRIPTION)
        )
        showSavedVpnState()
        if (profiles.isEmpty()) refreshSubscription()
    }

    private fun createScreen(): ScrollView {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setBackgroundColor(this@MainActivity.background)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(22), dp(20), dp(30))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(24, 14, 49), this@MainActivity.background, Color.rgb(7, 6, 17))
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = TextView(this).apply {
            text = "N"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(accent, accentLight)
            ).apply { cornerRadius = dp(15).toFloat() }
        }
        header.addView(logo, LinearLayout.LayoutParams(dp(48), dp(48)))

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        brand.addView(label("NOVA VPN", 22f, Color.WHITE, true))
        brand.addView(label("SMART CONNECTION", 9f, accent, true).apply {
            letterSpacing = 0.16f
        })
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(label("BETA", 10f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(65, 43, 105), 18)
            setPadding(dp(12), dp(7), dp(12), dp(7))
        })
        content.addView(header, fullWidth())

        content.addView(
            label("FAST  •  PRIVATE  •  AUTOMATIC", 10f, muted, true).apply {
                gravity = Gravity.START
                letterSpacing = 0.12f
            },
            margins(top = 22, bottom = 12)
        )

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(24), dp(20), dp(24))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(65, 40, 112), Color.rgb(35, 26, 75), Color.rgb(25, 20, 49))
            ).apply { cornerRadius = dp(26).toFloat() }
            elevation = dp(5).toFloat()
        }
        val statusPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(Color.argb(48, 255, 255, 255), 20)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        statusPill.addView(label("●", 10f, warning, true))
        stateTextSmall = label("  ГОТОВ К ПОДКЛЮЧЕНИЮ", 10f, Color.WHITE, true)
        statusPill.addView(stateTextSmall)
        hero.addView(statusPill)

        statusText = label("НЕ ПОДКЛЮЧЁН", 21f, Color.WHITE, true)
        hero.addView(statusText, margins(top = 18))
        detailText = label(
            "Нажми большую кнопку — NOVA найдёт лучший доступный сервер.",
            12f,
            Color.rgb(218, 210, 239)
        ).apply {
            gravity = Gravity.CENTER
            maxLines = 3
        }
        hero.addView(detailText, margins(top = 8))
        content.addView(hero, fullWidth())

        connectButton = button("ПОДКЛЮЧИТЬ АВТО", 17f).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(174, 119, 255), Color.rgb(116, 87, 246), Color.rgb(91, 78, 218))
            ).apply { cornerRadius = dp(23).toFloat() }
            elevation = dp(8).toFloat()
            minHeight = dp(78)
            letterSpacing = 0.035f
            setOnClickListener { onMainButtonPressed() }
        }
        content.addView(connectButton, LinearLayout.LayoutParams(-1, dp(82)).apply {
            topMargin = dp(18)
        })

        content.addView(
            label("Автовыбор сравнивает задержку и проверяет интернет через туннель.", 11f, muted).apply {
                gravity = Gravity.CENTER
            },
            margins(top = 10, bottom = 18)
        )

        val metrics = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val serversCard = metricCard("СЕРВЕРОВ", "—")
        val pingCard = metricCard("ЛУЧШИЙ PING", "—")
        metrics.addView(serversCard.first, LinearLayout.LayoutParams(0, dp(76), 1f))
        metrics.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
        metrics.addView(pingCard.first, LinearLayout.LayoutParams(0, dp(76), 1f))
        countText = serversCard.second
        latencyText = pingCard.second
        content.addView(metrics, fullWidth())

        content.addView(sectionTitle("РУЧНОЙ ВЫБОР"), margins(top = 24, bottom = 8))
        val serverCard = verticalCard()
        serverCard.addView(label(
            "По умолчанию NOVA выбирает самый быстрый отвечающий узел.",
            11f,
            muted
        ).apply { gravity = Gravity.START })
        serverSpinner = Spinner(this).apply {
            background = rounded(Color.rgb(46, 36, 75), 14)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        serverCard.addView(serverSpinner, margins(top = 12))
        content.addView(serverCard, fullWidth())

        content.addView(sectionTitle("ПОДПИСКА"), margins(top = 22, bottom = 8))
        val subscriptionCard = verticalCard()
        subscriptionInput = EditText(this).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            textSize = 12f
            isSingleLine = true
            hint = "URL подписки NOVA VPN"
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = rounded(Color.rgb(46, 36, 75), 13)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI
        }
        subscriptionCard.addView(subscriptionInput, fullWidth())

        refreshButton = button("ОБНОВИТЬ СПИСОК СЕРВЕРОВ", 12f).apply {
            background = rounded(Color.rgb(68, 53, 103), 14)
            setOnClickListener { refreshSubscription() }
        }
        subscriptionCard.addView(refreshButton, margins(top = 10))
        content.addView(subscriptionCard, fullWidth())

        content.addView(
            label(
                "sing-box 1.14.11  •  VLESS  •  VMess  •  Trojan  •  Shadowsocks  •  Hysteria2",
                10f,
                muted
            ).apply {
                gravity = Gravity.CENTER
                setLineSpacing(dp(3).toFloat(), 1f)
            },
            margins(top = 22)
        )
        content.addView(
            label("NOVA VPN  /  ANDROID", 9f, Color.rgb(112, 103, 139), true).apply {
                letterSpacing = 0.12f
            },
            margins(top = 15)
        )

        scroll.addView(content)
        return scroll
    }

    private fun metricCard(title: String, value: String): Pair<LinearLayout, TextView> {
        val card = verticalCard().apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
        }
        card.addView(label(title, 9f, muted, true).apply {
            gravity = Gravity.START
            letterSpacing = 0.08f
        })
        val valueView = label(value, 18f, Color.WHITE, true).apply {
            gravity = Gravity.START
        }
        card.addView(valueView, margins(top = 5))
        return card to valueView
    }

    private fun refreshSubscription() {
        if (workflowActive.get()) {
            showVpnState("ERROR", "Сначала отмени подключение.")
            return
        }

        val source = subscriptionInput.text.toString().trim()
        if (source.isBlank()) {
            showVpnState("ERROR", "Укажи ссылку на подписку.")
            return
        }

        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(KEY_SUBSCRIPTION_URL, source).apply()

        setRefreshLoading(true)
        showVpnState("UPDATING", "Загружаем подписку NOVA VPN…")

        worker.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(source).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "NOVA-VPN-Android/0.3")
                }

                val code = connection.responseCode
                if (code !in 200..299) throw IllegalStateException("Сервер подписки ответил HTTP " + code)

                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val parsed = SubscriptionParser.parse(body)
                if (parsed.profiles.isEmpty()) {
                    throw IllegalStateException(
                        "Не найдено поддерживаемых узлов. Ошибок: " + parsed.invalidCount +
                            ", неподдерживаемых форматов: " + parsed.unsupportedCount
                    )
                }

                runOnUiThread {
                    profiles = parsed.profiles
                    saveProfiles()
                    updateServerSpinner()
                    countText.text = profiles.size.toString()
                    latencyText.text = "—"
                    showVpnState("DISCONNECTED", "Подписка обновлена. Нажми «Подключить авто».")
                    setRefreshLoading(false)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    showVpnState("ERROR", error.message ?: "Не удалось обновить подписку.")
                    setRefreshLoading(false)
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun onMainButtonPressed() {
        when {
            workflowActive.get() -> cancelConnectionWorkflow()
            connectionState == "CONNECTED" ||
                connectionState == "VERIFYING" ||
                connectionState == "CONNECTING" -> disconnectVpn()
            else -> requestVpnPermissionAndConnect()
        }
    }

    private fun requestVpnPermissionAndConnect() {
        if (profiles.isEmpty()) {
            showVpnState("ERROR", "Сначала обнови подписку.")
            return
        }

        pendingAutoSelection = serverSpinner.selectedItemPosition <= 0
        pendingManualIndex = if (pendingAutoSelection) -1 else serverSpinner.selectedItemPosition - 1

        val permissionIntent = VpnService.prepare(this)
        if (permissionIntent != null) {
            startActivityForResult(permissionIntent, VPN_PERMISSION_REQUEST)
        } else {
            beginConnectionWorkflow(pendingAutoSelection, pendingManualIndex)
        }
    }

    @Deprecated("Uses classic VPN permission result for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != VPN_PERMISSION_REQUEST) return

        if (resultCode == RESULT_OK) {
            beginConnectionWorkflow(pendingAutoSelection, pendingManualIndex)
        } else {
            showVpnState("ERROR", "Android не выдал разрешение на VPN.")
        }
    }

    private fun beginConnectionWorkflow(autoSelect: Boolean, manualIndex: Int) {
        if (!workflowActive.compareAndSet(false, true)) return

        setRefreshLoading(true)
        showVpnState(
            if (autoSelect) "SEARCHING" else "CHECKING",
            if (autoSelect) "Проверяем узлы и ищем минимальный ping…"
            else "Проверяем выбранный сервер…"
        )

        worker.execute {
            try {
                val ranked = if (autoSelect) {
                    rankReachableServers()
                } else {
                    val profile = profiles.getOrNull(manualIndex)
                        ?: throw IllegalStateException("Выбранный сервер больше недоступен.")
                    val probe = probeServer(manualIndex, profile)
                        ?: throw IllegalStateException("Сервер не отвечает на проверку порта.")
                    listOf(probe)
                }

                if (ranked.isEmpty()) {
                    throw IllegalStateException("Не найдено отвечающих серверов. Обнови подписку или проверь сеть.")
                }

                val attempts = if (autoSelect) {
                    val tcpCandidates = ranked.filter { it.tcpReachable }.take(5)
                    val udpCandidates = ranked.filterNot { it.tcpReachable }.take(3)
                    (tcpCandidates + udpCandidates).take(MAX_CONNECTION_ATTEMPTS)
                } else {
                    ranked.take(1)
                }
                var lastFailure = "Сервер не пропускает интернет-трафик."

                for ((attemptIndex, probe) in attempts.withIndex()) {
                    if (!workflowActive.get()) return@execute

                    val profile = profiles.getOrNull(probe.profileIndex) ?: continue
                    updateUiState(
                        "CONNECTING",
                        "Попытка " + (attemptIndex + 1) + "/" + attempts.size +
                            ": " + profile.name + " · " +
                            if (probe.tcpReachable) probe.latencyMs.toString() + " мс" else "UDP — проверка туннелем"
                    )

                    if (!startVpnOnMainThread(profile)) {
                        lastFailure = "Не удалось запустить VPN-службу."
                        continue
                    }

                    val engineReady = waitForEngineReady(12000L)
                    if (workflowActive.get() && engineReady && verifyInternetThroughTunnel()) {
                        val measuredLatency = if (probe.tcpReachable) {
                            probe.latencyMs.toString() + " мс"
                        } else {
                            "UDP · проверен через туннель"
                        }
                        updateUiState(
                            "CONNECTED",
                            "Лучший сервер: " + profile.name + " · " + measuredLatency +
                                ". Интернет через VPN работает."
                        )
                        runOnUiThread {
                            latencyText.text = if (probe.tcpReachable) {
                                probe.latencyMs.toString() + " мс"
                            } else {
                                "UDP"
                            }
                            serverSpinner.setSelection(probe.profileIndex + 1, false)
                        }
                        workflowActive.set(false)
                        return@execute
                    }

                    lastFailure = if (!engineReady) {
                        "Ядро не смогло запустить сервер " + profile.name + "."
                    } else {
                        "Порт отвечает, но интернет через " + profile.name + " не проходит."
                    }

                    stopVpnAndWait()
                    if (!autoSelect || !workflowActive.get()) break
                }

                if (workflowActive.get()) {
                    updateUiState("ERROR", "Не удалось подтвердить рабочий туннель. " + lastFailure)
                }
            } catch (error: Exception) {
                if (workflowActive.get()) {
                    updateUiState("ERROR", error.message ?: "Ошибка автоматического подключения.")
                }
            } finally {
                workflowActive.set(false)
                runOnUiThread {
                    setRefreshLoading(false)
                    updateMainButton()
                }
            }
        }
    }

    private fun rankReachableServers(): List<ServerProbe> {
        val snapshot = profiles
        if (snapshot.isEmpty()) return emptyList()

        val pool = Executors.newFixedThreadPool(minOf(48, snapshot.size).coerceAtLeast(1)) { runnable ->
            Thread(runnable, "NovaServerProbe").apply { isDaemon = true }
        }
        val completion = ExecutorCompletionService<ServerProbe?>(pool)
        val futures = ArrayList<Future<ServerProbe?>>(snapshot.size)
        val reachable = ArrayList<ServerProbe>()
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(SCAN_LIMIT_MS)

        try {
            snapshot.forEachIndexed { index, profile ->
                futures += completion.submit(java.util.concurrent.Callable { probeServer(index, profile) })
            }

            var completed = 0
            while (completed < futures.size) {
                val remaining = deadline - System.nanoTime()
                if (remaining <= 0L) break
                val finished = completion.poll(remaining, TimeUnit.NANOSECONDS) ?: break
                completed++
                runCatching { finished.get() }.getOrNull()?.let(reachable::add)
            }
        } finally {
            futures.forEach { it.cancel(true) }
            pool.shutdownNow()
        }

        return reachable.sortedWith(
            compareBy<ServerProbe> { if (it.tcpReachable) 0 else 1 }
                .thenBy { it.latencyMs }
        )
    }

    private fun probeServer(index: Int, profile: ServerProfile): ServerProbe? {
        return try {
            val outbound = JSONObject(profile.outboundJson)
            val host = outbound.optString("server").trim()
            val port = outbound.optInt("server_port", -1)
            if (host.isBlank() || port !in 1..65535) return null

            // Hysteria2 uses QUIC/UDP, so a TCP connect test cannot classify it.
            // Keep it as an unranked candidate and verify it with a real tunnel request.
            if (outbound.optString("type") == "hysteria2") {
                return ServerProbe(index, 0L, false)
            }

            val start = System.nanoTime()
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(host, port), TCP_TIMEOUT_MS)
            }
            val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
            ServerProbe(index, elapsed.coerceAtLeast(1L), true)
        } catch (_: Exception) {
            null
        }
    }

    private fun startVpnOnMainThread(profile: ServerProfile): Boolean {
        val result = CountDownLatch(1)
        var started = false
        runOnUiThread {
            started = startVpn(profile)
            result.countDown()
        }
        return result.await(4, TimeUnit.SECONDS) && started
    }

    private fun startVpn(profile: ServerProfile): Boolean {
        val intent = Intent(this, NovaVpnService::class.java).apply {
            action = NovaVpnService.ACTION_START
            putExtra(NovaVpnService.EXTRA_CONFIG, buildSingBoxConfig(profile))
        }

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
            else startService(intent)
            showVpnState("CONNECTING", "Запускаем " + profile.name + "…")
            true
        } catch (error: Exception) {
            showVpnState("ERROR", error.message ?: "Не удалось запустить VPN-службу.")
            false
        }
    }

    private fun waitForEngineReady(timeoutMs: Long): Boolean {
        val prefs = getSharedPreferences(STATE_PREFS, MODE_PRIVATE)
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)

        while (workflowActive.get() && System.nanoTime() < deadline) {
            when (prefs.getString(NovaVpnService.EXTRA_STATE, "").orEmpty()) {
                "VERIFYING" -> return true
                "ERROR", "DISCONNECTED", "DISCONNECTING" -> return false
            }
            Thread.sleep(100)
        }
        return false
    }

    private fun verifyInternetThroughTunnel(): Boolean {
        val endpoints = listOf(
            "https://cp.cloudflare.com/generate_204",
            "https://www.google.com/generate_204"
        )

        for (endpoint in endpoints) {
            var connection: HttpsURLConnection? = null
            try {
                connection = URL(endpoint).openConnection() as HttpsURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 2500
                connection.readTimeout = 2500
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.setRequestProperty("Cache-Control", "no-cache")

                val code = connection.responseCode
                if (code == 204 || code in 200..299) return true
            } catch (_: Exception) {
                // Test an independent endpoint before rejecting this candidate.
            } finally {
                connection?.disconnect()
            }
        }
        return false
    }

    private fun cancelConnectionWorkflow() {
        workflowActive.set(false)
        sendStopCommand()
        showVpnState("DISCONNECTING", "Отменяем подключение…")
        setRefreshLoading(false)
    }

    private fun disconnectVpn() {
        workflowActive.set(false)
        sendStopCommand()
        showVpnState("DISCONNECTING", "Отключаем VPN…")
        updateMainButton()
    }

    private fun sendStopCommand() {
        try {
            val intent = Intent(this, NovaVpnService::class.java).apply {
                action = NovaVpnService.ACTION_STOP
            }
            startService(intent)
        } catch (error: Exception) {
            showVpnState("ERROR", error.message ?: "Не удалось отправить команду отключения.")
        }
    }

    private fun stopVpnAndWait() {
        val latch = CountDownLatch(1)
        runOnUiThread {
            sendStopCommand()
            latch.countDown()
        }
        latch.await(3, TimeUnit.SECONDS)

        val prefs = getSharedPreferences(STATE_PREFS, MODE_PRIVATE)
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(7)
        while (System.nanoTime() < deadline) {
            val state = prefs.getString(NovaVpnService.EXTRA_STATE, "").orEmpty()
            if (state == "DISCONNECTED" || state == "ERROR") return
            Thread.sleep(100)
        }
    }

    private fun buildSingBoxConfig(profile: ServerProfile): String {
        val proxy = JSONObject(profile.outboundJson)
            .put("tag", "proxy")
            .put("domain_resolver", "dns-local")
        val dnsLocal = JSONObject().put("type", "local").put("tag", "dns-local")
        val dnsRemote = JSONObject()
            .put("type", "udp")
            .put("tag", "dns-remote")
            .put("server", "1.1.1.1")
            .put("server_port", 53)
            .put("detour", "proxy")

        return JSONObject()
            .put("log", JSONObject().put("level", "warn"))
            .put(
                "dns",
                JSONObject()
                    .put("servers", JSONArray().put(dnsLocal).put(dnsRemote))
                    .put("final", "dns-remote")
                    .put("strategy", "prefer_ipv4")
            )
            .put(
                "inbounds",
                JSONArray().put(
                    JSONObject()
                        .put("type", "tun")
                        .put("tag", "tun-in")
                        .put(
                            "address",
                            JSONArray().put("172.19.0.1/30").put("fdfe:dcba:9876::1/126")
                        )
                        .put("mtu", 1400)
                        .put("auto_route", true)
                        .put("strict_route", true)
                )
            )
            .put(
                "outbounds",
                JSONArray()
                    .put(proxy)
                    .put(JSONObject().put("type", "direct").put("tag", "direct"))
                    .put(JSONObject().put("type", "block").put("tag", "block"))
            )
            .put(
                "route",
                JSONObject()
                    .put("auto_detect_interface", false)
                    .put("final", "proxy")
                    .put("rules", JSONArray().put(JSONObject().put("action", "sniff")))
            )
            .toString()
    }

    private fun updateServerSpinner() {
        val labels = ArrayList<String>(profiles.size + 1)
        labels.add("⚡ Автовыбор — лучший живой сервер")
        profiles.forEachIndexed { index, profile ->
            labels.add((index + 1).toString() + ". " + profile.name + " · " + profile.protocol)
        }

        val adapter = object : ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_item,
            labels
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
                spinnerText(labels[position], false)

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View =
                spinnerText(labels[position], true)
        }
        serverSpinner.adapter = adapter
        serverSpinner.setSelection(0, false)
    }

    private fun spinnerText(value: String, dropdown: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = 12f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(if (dropdown) 12 else 10), dp(12), dp(if (dropdown) 12 else 10))
            minHeight = dp(44)
            if (dropdown) setBackgroundColor(Color.rgb(38, 29, 65))
        }

    private fun saveProfiles() {
        val array = JSONArray()
        for (profile in profiles) {
            array.put(
                JSONObject()
                    .put("name", profile.name)
                    .put("protocol", profile.protocol)
                    .put("outbound", profile.outboundJson)
            )
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(KEY_PROFILES, array.toString()).apply()
    }

    private fun restoreProfiles() {
        val raw = getSharedPreferences(PREFS, MODE_PRIVATE)
            .getString(KEY_PROFILES, null) ?: return

        try {
            val array = JSONArray(raw)
            val restored = ArrayList<ServerProfile>(array.length())
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                restored.add(
                    ServerProfile(
                        item.getString("name"),
                        item.getString("protocol"),
                        item.getString("outbound")
                    )
                )
            }
            profiles = restored
            updateServerSpinner()
            countText.text = profiles.size.toString()
        } catch (_: Exception) {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .remove(KEY_PROFILES).apply()
        }
    }

    private fun registerStateReceiver() {
        val filter = IntentFilter(NovaVpnService.ACTION_STATE)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(stateReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun showSavedVpnState() {
        val prefs = getSharedPreferences(STATE_PREFS, MODE_PRIVATE)
        val savedState = prefs.getString(NovaVpnService.EXTRA_STATE, "DISCONNECTED").orEmpty()
        val savedMessage = prefs.getString(NovaVpnService.EXTRA_MESSAGE, "Готов к подключению").orEmpty()

        if (savedState == "CONNECTED" && !hasActiveVpnNetwork()) {
            showVpnState("DISCONNECTED", "VPN сейчас не активен.")
        } else if (savedState == "VERIFYING" || savedState == "CONNECTING" || savedState == "SEARCHING") {
            showVpnState("DISCONNECTED", "Предыдущее подключение не завершилось.")
        } else {
            showVpnState(savedState, savedMessage)
        }
    }

    private fun hasActiveVpnNetwork(): Boolean =
        runCatching {
            val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            manager.allNetworks.any { network ->
                manager.getNetworkCapabilities(network)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        }.getOrDefault(false)

    private fun updateUiState(state: String, message: String) {
        getSharedPreferences(STATE_PREFS, MODE_PRIVATE).edit()
            .putString(NovaVpnService.EXTRA_STATE, state)
            .putString(NovaVpnService.EXTRA_MESSAGE, message)
            .apply()
        runOnUiThread { showVpnState(state, message) }
    }

    private fun showVpnState(state: String, message: String) {
        if (!::statusText.isInitialized) return
        connectionState = state

        val info = when (state) {
            "CONNECTED" -> Triple("ПОДКЛЮЧЕНО", good, "●  ЗАЩИЩЁННОЕ СОЕДИНЕНИЕ")
            "VERIFYING" -> Triple("ПРОВЕРКА СЕТИ", warning, "●  ПРОВЕРЯЕМ ИНТЕРНЕТ")
            "SEARCHING" -> Triple("ПОИСК СЕРВЕРА", warning, "●  АВТОВЫБОР")
            "CHECKING" -> Triple("ПРОВЕРКА УЗЛА", warning, "●  ТЕСТ СЕРВЕРА")
            "CONNECTING" -> Triple("ПОДКЛЮЧЕНИЕ…", warning, "●  ЗАПУСК ТУННЕЛЯ")
            "UPDATING" -> Triple("ОБНОВЛЕНИЕ", warning, "●  ЗАГРУЗКА ПОДПИСКИ")
            "DISCONNECTING" -> Triple("ОТКЛЮЧЕНИЕ…", warning, "●  ЗАКРЫВАЕМ ТУННЕЛЬ")
            "ERROR" -> Triple("ОШИБКА", danger, "●  НУЖНО ВНИМАНИЕ")
            else -> Triple("НЕ ПОДКЛЮЧЁН", muted, "●  ГОТОВ К ПОДКЛЮЧЕНИЮ")
        }

        statusText.text = info.first
        statusText.setTextColor(info.second)
        stateTextSmall.text = "  " + info.third
        detailText.text = message
        updateMainButton()
    }

    private fun updateMainButton() {
        if (!::connectButton.isInitialized) return
        connectButton.text = when {
            workflowActive.get() -> "ОТМЕНИТЬ ПОДКЛЮЧЕНИЕ"
            connectionState == "CONNECTED" ||
                connectionState == "VERIFYING" ||
                connectionState == "CONNECTING" -> "ОТКЛЮЧИТЬ VPN"
            connectionState == "DISCONNECTING" -> "ОТКЛЮЧЕНИЕ…"
            else -> "ПОДКЛЮЧИТЬ АВТО"
        }
        connectButton.isEnabled = connectionState != "DISCONNECTING"
        connectButton.alpha = if (connectButton.isEnabled) 1f else 0.7f
    }

    private fun setRefreshLoading(loading: Boolean) {
        if (::refreshButton.isInitialized) {
            refreshButton.isEnabled = !loading
            refreshButton.alpha = if (loading) 0.55f else 1f
        }
        if (::serverSpinner.isInitialized) {
            serverSpinner.isEnabled = !loading
            serverSpinner.alpha = if (loading) 0.65f else 1f
        }
        updateMainButton()
    }

    private fun sectionTitle(value: String) =
        label(value, 10f, accent, true).apply {
            gravity = Gravity.START
            letterSpacing = 0.13f
        }

    private fun verticalCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(15), dp(15), dp(15))
        background = rounded(cardColor, 19)
        elevation = dp(2).toFloat()
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

    private fun button(value: String, size: Float) = Button(this).apply {
        text = value
        textSize = size
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        isAllCaps = false
        minHeight = dp(48)
        background = rounded(accent, 16)
        setPadding(dp(12), dp(8), dp(12), dp(8))
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun fullWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun margins(top: Int = 0, bottom: Int = 0) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply {
        topMargin = dp(top)
        bottomMargin = dp(bottom)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        workflowActive.set(false)
        if (receiverRegistered) {
            runCatching { unregisterReceiver(stateReceiver) }
            receiverRegistered = false
        }
        worker.shutdownNow()
        super.onDestroy()
    }
}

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
import android.text.Editable
import android.text.TextWatcher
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

    private val background = Color.rgb(8, 7, 19)
    private val cardColor = Color.argb(155, 38, 32, 61)
    private val accent = Color.rgb(190, 148, 255)
    private val accentLight = Color.rgb(112, 93, 245)
    private val muted = Color.rgb(177, 171, 198)
    private val good = Color.rgb(104, 232, 180)
    private val warning = Color.rgb(255, 198, 112)
    private val danger = Color.rgb(255, 116, 143)

    private val worker = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "NovaUiWorker").apply { isDaemon = true }
    }
    private val workflowActive = AtomicBoolean(false)

    private lateinit var subscriptionInput: EditText
    private lateinit var serverSearchInput: EditText
    private lateinit var serverSpinner: Spinner
    private lateinit var statusText: TextView
    private lateinit var stateTextSmall: TextView
    private lateinit var detailText: TextView
    private lateinit var countText: TextView
    private lateinit var latencyText: TextView
    private lateinit var diagnosticsText: TextView
    private lateinit var refreshButton: Button
    private lateinit var autoButton: Button
    private lateinit var connectButton: Button
    private lateinit var favoriteButton: Button
    private lateinit var diagnosticsButton: Button

    @Volatile private var profiles: List<ServerProfile> = emptyList()
    @Volatile private var displayedProfileIndices: List<Int> = emptyList()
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
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(18), dp(18), dp(34))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(43, 26, 76),
                    Color.rgb(17, 14, 35),
                    this@MainActivity.background,
                    Color.rgb(10, 8, 22)
                )
            )
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val logo = TextView(this).apply {
            text = "N"
            textSize = 25f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(207, 174, 255), Color.rgb(104, 79, 222))
            ).apply {
                cornerRadius = dp(17).toFloat()
                setStroke(dp(1), Color.argb(145, 255, 255, 255))
            }
            elevation = dp(7).toFloat()
        }
        header.addView(logo, LinearLayout.LayoutParams(dp(52), dp(52)))

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        brand.addView(label("NOVA VPN", 22f, Color.WHITE, true))
        brand.addView(label("NEXT-GEN CONNECTION", 9f, accent, true).apply {
            gravity = Gravity.START
            letterSpacing = 0.13f
        }, margins(top = 2))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(label("LIQUID GLASS", 8f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = glassPill()
            setPadding(dp(11), dp(8), dp(11), dp(8))
            letterSpacing = 0.06f
        })
        content.addView(header, fullWidth())

        content.addView(
            label("ПОДКЛЮЧЕНИЕ БЕЗ ЛИШНИХ НАСТРОЕК", 10f, muted, true).apply {
                gravity = Gravity.START
                letterSpacing = 0.1f
            },
            margins(top = 26, bottom = 11)
        )

        val hero = verticalCard().apply {
            setPadding(dp(20), dp(22), dp(20), dp(22))
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.argb(220, 94, 65, 145),
                    Color.argb(190, 53, 43, 91),
                    Color.argb(175, 31, 28, 54)
                )
            ).apply {
                cornerRadius = dp(29).toFloat()
                setStroke(dp(1), Color.argb(155, 255, 255, 255))
            }
            elevation = dp(8).toFloat()
        }

        val statusPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = glassPill()
            setPadding(dp(13), dp(9), dp(13), dp(9))
        }
        statusPill.addView(label("●", 9f, warning, true))
        stateTextSmall = label("  ГОТОВ К ПОДКЛЮЧЕНИЮ", 9f, Color.WHITE, true)
        statusPill.addView(stateTextSmall)
        hero.addView(statusPill)

        hero.addView(label("NOVA", 34f, Color.WHITE, true).apply {
            letterSpacing = 0.12f
        }, margins(top = 20))
        statusText = label("НЕ ПОДКЛЮЧЁН", 18f, Color.WHITE, true)
        hero.addView(statusText, margins(top = 3))
        detailText = label(
            "Автовыбор найдёт сервер с быстрым откликом и проверит, проходит ли через него интернет.",
            12f,
            Color.rgb(224, 216, 242)
        ).apply {
            gravity = Gravity.CENTER
            maxLines = 4
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        hero.addView(detailText, margins(top = 9))
        content.addView(hero, fullWidth())

        autoButton = button("⚡  АВТОВЫБОР И ПОДКЛЮЧЕНИЕ", 15f).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(204, 166, 255), Color.rgb(139, 111, 255), Color.rgb(99, 91, 226))
            ).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.argb(180, 255, 255, 255))
            }
            elevation = dp(9).toFloat()
            minHeight = dp(72)
            letterSpacing = 0.01f
            setOnClickListener { onAutoButtonPressed() }
        }
        content.addView(autoButton, LinearLayout.LayoutParams(-1, dp(74)).apply {
            topMargin = dp(17)
        })
        content.addView(
            label("ПРОВЕРИТЬ УЗЛЫ  ·  НАЙТИ ЛУЧШИЙ  ·  ПРОТЕСТИРОВАТЬ ТУННЕЛЬ", 8f, muted, true).apply {
                gravity = Gravity.CENTER
                letterSpacing = 0.025f
            },
            margins(top = 9, bottom = 13)
        )

        connectButton = button("ПОДКЛЮЧИТЬ ВЫБРАННЫЙ СЕРВЕР", 12f).apply {
            background = glassButtonBackground()
            minHeight = dp(54)
            setOnClickListener { onManualButtonPressed() }
        }
        content.addView(connectButton, fullWidth())

        val metrics = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val serversCard = metricCard("СЕРВЕРОВ", "—")
        val pingCard = metricCard("PING", "—")
        metrics.addView(serversCard.first, LinearLayout.LayoutParams(0, dp(82), 1f))
        metrics.addView(View(this), LinearLayout.LayoutParams(dp(9), 1))
        metrics.addView(pingCard.first, LinearLayout.LayoutParams(0, dp(82), 1f))
        countText = serversCard.second
        latencyText = pingCard.second
        content.addView(metrics, margins(top = 15))

        content.addView(sectionTitle("УПРАВЛЕНИЕ СЕРВЕРАМИ"), margins(top = 26, bottom = 9))
        val serverCard = verticalCard()
        serverCard.addView(label(
            "Найди нужный узел или выбери его вручную. Автовыбор доступен отдельной кнопкой выше.",
            11f,
            muted
        ).apply {
            gravity = Gravity.START
            setLineSpacing(dp(2).toFloat(), 1f)
        })

        serverSearchInput = EditText(this).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(154, 145, 179))
            textSize = 12f
            isSingleLine = true
            hint = "⌕  Поиск по названию или протоколу"
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = glassInputBackground()
            inputType = android.text.InputType.TYPE_CLASS_TEXT
        }
        serverCard.addView(serverSearchInput, margins(top = 13))

        serverSpinner = Spinner(this).apply {
            background = glassInputBackground()
            setPadding(dp(9), dp(7), dp(9), dp(7))
            dropDownVerticalOffset = dp(5)
        }
        serverCard.addView(serverSpinner, margins(top = 10))

        favoriteButton = button("☆  ДОБАВИТЬ В ИЗБРАННОЕ", 10f).apply {
            background = glassButtonBackground()
            minHeight = dp(47)
            setOnClickListener { toggleFavoriteServer() }
        }
        serverCard.addView(favoriteButton, margins(top = 10))
        content.addView(serverCard, fullWidth())

        serverSearchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateServerSpinner()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        content.addView(sectionTitle("ПОДПИСКА NOVA"), margins(top = 23, bottom = 9))
        val subscriptionCard = verticalCard()
        subscriptionInput = EditText(this).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(154, 145, 179))
            textSize = 11f
            isSingleLine = true
            hint = "HTTPS URL подписки"
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = glassInputBackground()
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI
        }
        subscriptionCard.addView(subscriptionInput, fullWidth())

        refreshButton = button("↻  ОБНОВИТЬ СПИСОК СЕРВЕРОВ", 11f).apply {
            background = glassButtonBackground()
            minHeight = dp(50)
            setOnClickListener { refreshSubscription() }
        }
        subscriptionCard.addView(refreshButton, margins(top = 10))
        content.addView(subscriptionCard, fullWidth())

        content.addView(sectionTitle("ДИАГНОСТИКА СОЕДИНЕНИЯ"), margins(top = 23, bottom = 9))
        val diagnosticsCard = verticalCard()
        diagnosticsText = label(
            "Проверь доступность интернета и примерную скорость загрузки. При активном VPN проверка идёт через туннель.",
            11f,
            muted
        ).apply {
            gravity = Gravity.START
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        diagnosticsCard.addView(diagnosticsText, fullWidth())
        diagnosticsButton = button("◉  ПРОВЕРИТЬ СЕТЬ И СКОРОСТЬ", 11f).apply {
            background = glassButtonBackground()
            minHeight = dp(50)
            setOnClickListener { runNetworkDiagnostics() }
        }
        diagnosticsCard.addView(diagnosticsButton, margins(top = 12))
        content.addView(diagnosticsCard, fullWidth())

        content.addView(
            label(
                "SING-BOX 1.14.11  ·  VLESS  ·  VMESS  ·  TROJAN  ·  SHADOWSOCKS  ·  HYSTERIA2",
                8f,
                muted
            ).apply {
                gravity = Gravity.CENTER
                setLineSpacing(dp(3).toFloat(), 1f)
                letterSpacing = 0.025f
            },
            margins(top = 23)
        )
        content.addView(
            label("NOVA VPN  /  ANDROID  /  ALPHA", 8f, Color.rgb(125, 115, 151), true).apply {
                letterSpacing = 0.12f
            },
            margins(top = 13)
        )

        scroll.addView(content)
        return scroll
    }

    private fun glassPill(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.argb(115, 255, 255, 255), Color.argb(48, 255, 255, 255))
    ).apply {
        cornerRadius = dp(30).toFloat()
        setStroke(dp(1), Color.argb(115, 255, 255, 255))
    }

    private fun glassButtonBackground(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.argb(150, 108, 90, 151), Color.argb(105, 53, 45, 82))
    ).apply {
        cornerRadius = dp(17).toFloat()
        setStroke(dp(1), Color.argb(140, 255, 255, 255))
    }

    private fun glassInputBackground(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(Color.argb(155, 48, 40, 71), Color.argb(125, 30, 26, 49))
    ).apply {
        cornerRadius = dp(15).toFloat()
        setStroke(dp(1), Color.argb(95, 255, 255, 255))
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
                    setRequestProperty("User-Agent", "NOVA-VPN-Android/0.4")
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
                    showVpnState("DISCONNECTED", "Список серверов обновлён. Автовыбор или ручное подключение доступны выше.")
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

    private fun onAutoButtonPressed() {
        when {
            workflowActive.get() -> cancelConnectionWorkflow()
            connectionState == "CONNECTED" ||
                connectionState == "VERIFYING" ||
                connectionState == "CONNECTING" -> disconnectVpn()
            else -> requestVpnPermissionAndConnect(forceAuto = true)
        }
    }

    private fun onManualButtonPressed() {
        when {
            workflowActive.get() -> cancelConnectionWorkflow()
            connectionState == "CONNECTED" ||
                connectionState == "VERIFYING" ||
                connectionState == "CONNECTING" -> disconnectVpn()
            else -> requestVpnPermissionAndConnect(forceAuto = false)
        }
    }

    private fun selectedProfileIndex(): Int? {
        val position = if (::serverSpinner.isInitialized) serverSpinner.selectedItemPosition else 0
        if (position <= 0) return null
        return displayedProfileIndices.getOrNull(position - 1)
    }

    private fun requestVpnPermissionAndConnect(forceAuto: Boolean) {
        if (profiles.isEmpty()) {
            showVpnState("ERROR", "Сначала обнови подписку.")
            return
        }

        pendingAutoSelection = forceAuto
        pendingManualIndex = if (forceAuto) -1 else selectedProfileIndex() ?: -1
        if (!forceAuto && pendingManualIndex < 0) {
            showVpnState("ERROR", "Сначала выбери сервер в списке или нажми «Автовыбор».")
            return
        }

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
                            if (serverSearchInput.text.isNotEmpty()) serverSearchInput.setText("")
                            val visiblePosition = displayedProfileIndices.indexOf(probe.profileIndex)
                            if (visiblePosition >= 0) serverSpinner.setSelection(visiblePosition + 1, false)
                            updateFavoriteButton()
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
                if (completed % 8 == 0 || completed == futures.size) {
                    val bestTcp = reachable.filter { it.tcpReachable }.minOfOrNull { it.latencyMs }
                    runOnUiThread {
                        if (bestTcp != null) latencyText.text = bestTcp.toString() + " мс"
                        detailText.text = "Проверено узлов: " + completed + " из " + futures.size +
                            ". Ищем быстрые и отвечающие серверы…"
                    }
                }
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

    private fun favoriteKey(profile: ServerProfile): String =
        profile.name + "|" + profile.protocol + "|" + profile.outboundJson.hashCode()

    private fun favoriteKeys(): MutableSet<String> {
        val stored = getSharedPreferences(PREFS, MODE_PRIVATE)
            .getStringSet("favorite_servers", emptySet()) ?: emptySet()
        return stored.toMutableSet()
    }

    private fun toggleFavoriteServer() {
        val index = selectedProfileIndex()
        if (index == null) {
            showVpnState("ERROR", "Выбери сервер, который нужно добавить в избранное.")
            return
        }
        val profile = profiles.getOrNull(index) ?: return
        val keys = favoriteKeys()
        val key = favoriteKey(profile)
        val added = if (keys.contains(key)) {
            keys.remove(key)
            false
        } else {
            keys.add(key)
            true
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putStringSet("favorite_servers", keys)
            .apply()
        updateServerSpinner()
        val currentPosition = displayedProfileIndices.indexOf(index)
        if (currentPosition >= 0) serverSpinner.setSelection(currentPosition + 1, false)
        updateFavoriteButton()
        diagnosticsText.text = if (added) {
            "Сервер «" + profile.name + "» добавлен в избранное."
        } else {
            "Сервер «" + profile.name + "» удалён из избранного."
        }
    }

    private fun updateFavoriteButton() {
        if (!::favoriteButton.isInitialized) return
        val index = selectedProfileIndex()
        val profile = index?.let { profiles.getOrNull(it) }
        val isFavorite = profile != null && favoriteKeys().contains(favoriteKey(profile))
        favoriteButton.text = if (isFavorite) {
            "★  УБРАТЬ ИЗ ИЗБРАННОГО"
        } else {
            "☆  ДОБАВИТЬ В ИЗБРАННОЕ"
        }
        favoriteButton.isEnabled = profile != null && !workflowActive.get()
        favoriteButton.alpha = if (favoriteButton.isEnabled) 1f else 0.55f
    }

    private fun updateServerSpinner() {
        if (!::serverSpinner.isInitialized) return
        val previousIndex = selectedProfileIndex()
        val query = if (::serverSearchInput.isInitialized) {
            serverSearchInput.text.toString().trim().lowercase()
        } else ""
        displayedProfileIndices = profiles.indices.filter { index ->
            val profile = profiles[index]
            query.isBlank() ||
                profile.name.lowercase().contains(query) ||
                profile.protocol.lowercase().contains(query)
        }

        val favorites = favoriteKeys()
        val labels = ArrayList<String>(displayedProfileIndices.size + 1)
        labels.add("⚡  Автовыбор — лучший рабочий сервер")
        displayedProfileIndices.forEachIndexed { visibleIndex, profileIndex ->
            val profile = profiles[profileIndex]
            val star = if (favorites.contains(favoriteKey(profile))) "★ " else ""
            labels.add(
                star + (visibleIndex + 1) + ". " + profile.name + " · " + profile.protocol
            )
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
        val restorePosition = previousIndex?.let { displayedProfileIndices.indexOf(it) + 1 } ?: 0
        serverSpinner.setSelection(restorePosition.coerceAtLeast(0), false)
        updateFavoriteButton()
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
        if (!::connectButton.isInitialized || !::autoButton.isInitialized) return
        val busy = workflowActive.get()
        val connected = connectionState == "CONNECTED" ||
            connectionState == "VERIFYING" ||
            connectionState == "CONNECTING"
        val disconnecting = connectionState == "DISCONNECTING"

        autoButton.text = when {
            busy -> "ОТМЕНИТЬ ПОИСК / ПОДКЛЮЧЕНИЕ"
            connected -> "ОТКЛЮЧИТЬ VPN"
            disconnecting -> "ОТКЛЮЧЕНИЕ…"
            else -> "⚡  АВТОВЫБОР И ПОДКЛЮЧЕНИЕ"
        }
        connectButton.text = when {
            busy -> "ОТМЕНИТЬ ТЕКУЩУЮ ОПЕРАЦИЮ"
            connected -> "ОТКЛЮЧИТЬ VPN"
            disconnecting -> "ОТКЛЮЧЕНИЕ…"
            else -> "ПОДКЛЮЧИТЬ ВЫБРАННЫЙ СЕРВЕР"
        }

        autoButton.isEnabled = !disconnecting
        connectButton.isEnabled = !disconnecting
        autoButton.alpha = if (autoButton.isEnabled) 1f else 0.65f
        connectButton.alpha = if (connectButton.isEnabled) 1f else 0.65f
        updateFavoriteButton()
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

    private fun runNetworkDiagnostics() {
        if (workflowActive.get()) {
            diagnosticsText.text = "Сначала заверши или отмени подключение."
            return
        }
        diagnosticsButton.isEnabled = false
        diagnosticsButton.alpha = 0.55f
        diagnosticsText.text = "Проверяем HTTPS-доступ и загружаем тестовый файл…"

        worker.execute {
            val vpnActive = hasActiveVpnNetwork()
            var latencyMs: Long? = null
            var speedMbps: Double? = null
            var failure = ""

            try {
                val started = System.nanoTime()
                val pingConnection = URL("https://cp.cloudflare.com/generate_204")
                    .openConnection() as HttpsURLConnection
                pingConnection.connectTimeout = 5000
                pingConnection.readTimeout = 5000
                pingConnection.requestMethod = "GET"
                pingConnection.useCaches = false
                val response = pingConnection.responseCode
                latencyMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
                pingConnection.disconnect()
                if (response !in 200..299) throw IllegalStateException("HTTPS вернул код " + response)

                val speedConnection = URL("https://speed.cloudflare.com/__down?bytes=500000")
                    .openConnection() as HttpsURLConnection
                speedConnection.connectTimeout = 7000
                speedConnection.readTimeout = 7000
                speedConnection.useCaches = false
                val speedStart = System.nanoTime()
                val speedCode = speedConnection.responseCode
                if (speedCode !in 200..299) {
                    speedConnection.disconnect()
                    throw IllegalStateException("Тест загрузки вернул код " + speedCode)
                }
                var totalBytes = 0L
                speedConnection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                    }
                }
                val elapsedSeconds = ((System.nanoTime() - speedStart) / 1_000_000_000.0).coerceAtLeast(0.001)
                speedConnection.disconnect()
                if (totalBytes > 0L) {
                    speedMbps = (totalBytes * 8.0 / elapsedSeconds) / 1_000_000.0
                }
            } catch (error: Exception) {
                failure = error.message ?: "Сетевая проверка не завершилась."
            }

            val result = buildString {
                append(if (vpnActive) "Проверка через активный VPN" else "Проверка обычной сети")
                if (latencyMs != null) {
                    append("\nHTTPS-отклик: ")
                    append(latencyMs)
                    append(" мс")
                }
                if (speedMbps != null) {
                    append("\nСкорость загрузки: ")
                    append(String.format(java.util.Locale.US, "%.2f Мбит/с", speedMbps))
                }
                if (failure.isNotBlank()) {
                    append("\nПроблема: ")
                    append(failure)
                } else {
                    append("\nИнтернет доступен.")
                }
                append("\nТест использует небольшой файл и даёт ориентировочную, а не гарантированную скорость тарифа.")
            }

            runOnUiThread {
                diagnosticsText.text = result
                diagnosticsButton.isEnabled = true
                diagnosticsButton.alpha = 1f
            }
        }
    }

    private fun sectionTitle(value: String) =
        label(value, 10f, accent, true).apply {
            gravity = Gravity.START
            letterSpacing = 0.13f
        }

    private fun verticalCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.argb(178, 54, 45, 79), Color.argb(140, 30, 26, 49))
        ).apply {
            cornerRadius = dp(22).toFloat()
            setStroke(dp(1), Color.argb(105, 255, 255, 255))
        }
        elevation = dp(4).toFloat()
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

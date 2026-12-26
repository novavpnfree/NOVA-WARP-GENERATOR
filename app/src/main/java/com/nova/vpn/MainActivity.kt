package com.nova.vpn

import android.app.Activity
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.graphics.Canvas
import android.graphics.Paint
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
import android.os.SystemClock
import android.view.Gravity
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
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
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager

class MainActivity : Activity() {

    private data class SubscriptionSource(val title: String, val url: String)
    private data class SubscriptionLoad(
        val source: SubscriptionSource,
        val profiles: List<ServerProfile>,
        val invalidCount: Int,
        val unsupportedCount: Int,
        val error: String? = null
    )

    companion object {
        private const val VPN_PERMISSION_REQUEST = 7401
        private const val PREFS = "nova_vpn"
        private const val STATE_PREFS = "nova_vpn_state"
        private const val KEY_SUBSCRIPTION_URL = "subscription_url"
        private const val KEY_PROFILES = "profiles"
        private const val MAX_SUBSCRIPTION_BYTES = 2_500_000
        private const val MAX_TOTAL_PROFILES = 1200
        private const val DEFAULT_SUBSCRIPTION =
            "https://raw.githubusercontent.com/novavpnfree/Nova-vpn/main/happ.txt"
        private val BUILT_IN_SUBSCRIPTIONS = listOf(
            SubscriptionSource("NOVA", DEFAULT_SUBSCRIPTION),
            SubscriptionSource("Pizduk SUB", "https://raw.githubusercontent.com/PizdukMod/PizdukVPN/refs/heads/main/sub"),
            SubscriptionSource("Pizduk WL", "https://raw.githubusercontent.com/PizdukMod/PizdukVPN/refs/heads/main/wl"),
            SubscriptionSource("Pizduk WL AUTO", "https://raw.githubusercontent.com/PizdukMod/PizdukVPN/refs/heads/main/wl.auto"),
            SubscriptionSource("Pizduk SUB AUTO", "https://raw.githubusercontent.com/PizdukMod/PizdukVPN/refs/heads/main/sub.auto"),
            SubscriptionSource("VlessForu", "https://sub.vlessfo.ru/vlessforu/working_configs.txt")
        )
        private const val TCP_TIMEOUT_MS = 520
        private const val SCAN_LIMIT_MS = 2600L
        private const val MAX_CONNECTION_ATTEMPTS = 8
        private const val MAX_TCP_SCAN_PROFILES = 48
        private const val MAX_UDP_SCAN_PROFILES = 6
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
    private lateinit var subscriptionSourcesText: TextView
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
    private lateinit var winterModeButton: Button
    private lateinit var snowfallView: SnowfallView
    private lateinit var heroPanel: LinearLayout
    private lateinit var screenContent: LinearLayout

    @Volatile private var profiles: List<ServerProfile> = emptyList()
    @Volatile private var displayedProfileIndices: List<Int> = emptyList()
    @Volatile private var connectionState: String = "DISCONNECTED"
    @Volatile private var receiverRegistered = false
    @Volatile private var festiveMode = false
    private var autoPulseAnimator: ObjectAnimator? = null

    @Volatile
    private var lastDisplayedAutoRefresh: Long = 0L

    private val profilesPreferenceListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
            if (key == KEY_PROFILES) {
                val refreshedAt = preferences.getLong("last_auto_refresh", 0L)
                if (refreshedAt > lastDisplayedAutoRefresh) {
                    runOnUiThread {
                        if (refreshedAt > lastDisplayedAutoRefresh && !isFinishing) {
                            lastDisplayedAutoRefresh = refreshedAt
                            restoreProfiles()
                            subscriptionSourcesText.text =
                                preferences.getString("last_auto_refresh_summary", "Подписки автоматически обновлены.")
                            diagnosticsText.text =
                                "Автообновление подписок завершено. Серверов в сохранённом списке: " + profiles.size
                        }
                    }
                }
            }
        }

    private var pendingAutoSelection = true
    private var pendingManualIndex = -1

    private data class ServerProbe(
        val profileIndex: Int,
        val latencyMs: Long,
        val tcpReachable: Boolean,
        val portTested: Boolean = true
    )

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != NovaVpnService.ACTION_STATE) return
            val incomingState = intent.getStringExtra(NovaVpnService.EXTRA_STATE).orEmpty()
            val incomingMessage = intent.getStringExtra(NovaVpnService.EXTRA_MESSAGE).orEmpty()
            // Ignore a delayed service "VERIFYING" broadcast after the activity has
            // already promoted the successfully started tunnel to CONNECTED.
            if (incomingState == "VERIFYING" && connectionState == "CONNECTED") return
            showVpnState(incomingState, incomingMessage)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = background
        window.navigationBarColor = background
        festiveMode = getSharedPreferences(PREFS, MODE_PRIVATE)
            .getBoolean("festive_mode", true)
        setContentView(createScreen())
        applyFestiveMode(festiveMode, persist = false)
        restoreProfiles()
        val preferences = getSharedPreferences(PREFS, MODE_PRIVATE)
        lastDisplayedAutoRefresh = preferences.getLong("last_auto_refresh", 0L)
        preferences.registerOnSharedPreferenceChangeListener(profilesPreferenceListener)
        scheduleAutomaticSubscriptionRefresh()
        registerStateReceiver()

        subscriptionInput.setText(
            getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_SUBSCRIPTION_URL, DEFAULT_SUBSCRIPTION)
        )
        showSavedVpnState()
        if (profiles.isEmpty()) refreshSubscription()
    }

    private fun createScreen(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(this@MainActivity.background)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setBackgroundColor(this@MainActivity.background)
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        root.addView(scroll, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))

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
        screenContent = content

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
        brand.addView(label("NOVA WINTER EDITION  ·  2026", 9f, accent, true).apply {
            gravity = Gravity.START
            letterSpacing = 0.10f
        }, margins(top = 2))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(label("LIQUID GLASS", 8f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = glassPill()
            setPadding(dp(11), dp(8), dp(11), dp(8))
            letterSpacing = 0.06f
        })
        content.addView(header, fullWidth())

        winterModeButton = button("🎄  ВКЛЮЧИТЬ НОВОГОДНИЙ РЕЖИМ", 10f).apply {
            background = glassButtonBackground()
            minHeight = dp(48)
            setOnClickListener {
                animateTap(this)
                applyFestiveMode(!festiveMode)
            }
        }
        content.addView(winterModeButton, margins(top = 13))

        content.addView(
            label("ПОДКЛЮЧЕНИЕ БЕЗ ЛИШНИХ НАСТРОЕК", 10f, muted, true).apply {
                gravity = Gravity.START
                letterSpacing = 0.1f
            },
            margins(top = 26, bottom = 11)
        )

        heroPanel = verticalCard().apply {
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
        heroPanel.addView(statusPill)

        heroPanel.addView(label("NOVA", 34f, Color.WHITE, true).apply {
            letterSpacing = 0.12f
        }, margins(top = 20))
        statusText = label("НЕ ПОДКЛЮЧЁН", 18f, Color.WHITE, true)
        heroPanel.addView(statusText, margins(top = 3))
        detailText = label(
            "NOVA WINTER EDITION · Автовыбор и автоматическая смена сервера при сбое.",
            12f,
            Color.rgb(224, 216, 242)
        ).apply {
            gravity = Gravity.CENTER
            maxLines = 4
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        heroPanel.addView(detailText, margins(top = 9))
        val heroFrame = FrameLayout(this)
        heroFrame.addView(
            heroPanel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        content.addView(heroFrame, fullWidth())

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
            label("БЫСТРЫЙ ОТБОР  ·  ЗАПУСК ТУННЕЛЯ  ·  НЕБЛОКИРУЮЩАЯ ПРОВЕРКА", 8f, muted, true).apply {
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
        val pingCard = metricCard("TCP ОТКЛИК", "—")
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
        subscriptionSourcesText = label(
            "6 источников: NOVA · Pizduk SUB · Pizduk WL · Pizduk WL AUTO · Pizduk SUB AUTO · VlessForu. Автообновление каждый час при наличии сети.",
            9f,
            muted
        ).apply {
            gravity = Gravity.START
            maxLines = 4
            setLineSpacing(dp(2).toFloat(), 1f)
        }
        subscriptionCard.addView(subscriptionSourcesText, margins(top = 9))

        refreshButton = button("↻  ОБНОВИТЬ ВСЕ ПОДПИСКИ", 11f).apply {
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
        val copyDiagnosticsButton = button("КОПИРОВАТЬ ОТЧЁТ", 10f).apply {
            background = glassButtonBackground()
            minHeight = dp(44)
            setOnClickListener { copyDiagnosticReport() }
        }
        diagnosticsCard.addView(copyDiagnosticsButton, margins(top = 8))
        content.addView(diagnosticsCard, fullWidth())

        content.addView(sectionTitle("ПРИВАТНОСТЬ И ДАННЫЕ"), margins(top = 23, bottom = 9))
        val privacyCard = verticalCard()
        privacyCard.addView(
            label(
                "Список серверов, избранное и пользовательская ссылка подписки хранятся локально на устройстве. В этой alpha-версии нет входа в аккаунт, платёжного профиля или собственной аналитики пользователей.",
                11f,
                muted
            ).apply {
                gravity = Gravity.START
                setLineSpacing(dp(3).toFloat(), 1f)
            },
            fullWidth()
        )
        val clearLocalDataButton = button("УДАЛИТЬ ЛОКАЛЬНЫЕ ДАННЫЕ", 10f).apply {
            background = glassButtonBackground()
            minHeight = dp(48)
            setOnClickListener { clearLocalData() }
        }
        privacyCard.addView(clearLocalDataButton, margins(top = 12))
        content.addView(privacyCard, fullWidth())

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

        // Full-screen overlay: the old snow view was inside a wrap-content
        // FrameLayout, where MATCH_PARENT could be measured with zero height.
        snowfallView = SnowfallView(this).apply {
            visibility = if (festiveMode) View.VISIBLE else View.GONE
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        root.addView(
            snowfallView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        return root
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

    private fun scheduleAutomaticSubscriptionRefresh() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequest.Builder(
            com.nova.vpn.core.SubscriptionRefreshWorker::class.java,
            1,
            TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            com.nova.vpn.core.SubscriptionRefreshWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun refreshSubscription() {
        if (workflowActive.get()) {
            showVpnState("ERROR", "Сначала отмени подключение.")
            return
        }

        val customUrl = subscriptionInput.text.toString().trim()
        if (customUrl.isNotBlank() &&
            !customUrl.startsWith("https://", ignoreCase = true) &&
            !customUrl.startsWith("http://", ignoreCase = true)
        ) {
            showVpnState("ERROR", "Ссылка дополнительной подписки должна начинаться с http:// или https://.")
            return
        }

        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(KEY_SUBSCRIPTION_URL, customUrl.ifBlank { DEFAULT_SUBSCRIPTION })
            .apply()

        val sources = (BUILT_IN_SUBSCRIPTIONS + listOfNotNull(
            customUrl.takeIf { it.isNotBlank() }?.let { SubscriptionSource("Доп. источник", it) }
        )).distinctBy { it.url.trim() }

        setRefreshLoading(true)
        subscriptionSourcesText.text = "Загружаем ${sources.size} источников параллельно…"
        showVpnState("UPDATING", "Обновляем NOVA, Pizduk и VlessForu. Серверы будут объединены без дубликатов.")

        worker.execute {
            val executor = Executors.newFixedThreadPool(minOf(6, sources.size).coerceAtLeast(1)) { runnable ->
                Thread(runnable, "NovaSubscriptionFetch").apply { isDaemon = true }
            }
            val completion = ExecutorCompletionService<SubscriptionLoad>(executor)
            val futures = sources.map { source ->
                completion.submit(java.util.concurrent.Callable { loadSubscriptionSource(source) })
            }
            val loaded = mutableListOf<SubscriptionLoad>()
            var completedCount = 0

            try {
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(32)
                while (completedCount < futures.size) {
                    val remaining = deadline - System.nanoTime()
                    if (remaining <= 0L) break
                    val future = completion.poll(remaining, TimeUnit.NANOSECONDS) ?: break
                    completedCount++
                    runCatching { future.get() }.getOrNull()?.let(loaded::add)
                }
            } finally {
                futures.forEach { it.cancel(true) }
                executor.shutdownNow()
            }

            val successful = loaded.filter { it.error == null && it.profiles.isNotEmpty() }
            val combined = successful
                .flatMap { sourceLoad ->
                    sourceLoad.profiles.map { profile ->
                        profile.copy(name = sourceLoad.source.title + " · " + profile.name)
                    }
                }
                .distinctBy { profileIdentity(it) }
                .take(MAX_TOTAL_PROFILES)

            if (combined.isEmpty()) {
                val summary = loaded.joinToString("\n") { result ->
                    result.source.title + ": " + (result.error ?: "не найдено поддерживаемых узлов")
                }
                runOnUiThread {
                    subscriptionSourcesText.text = "Не удалось загрузить поддерживаемые серверы из источников."
                    showVpnState("ERROR", "Подписки не обновлены. Предыдущий список серверов сохранён.\n" + summary)
                    setRefreshLoading(false)
                }
                return@execute
            }

            val failedSources = sources.filter { source ->
                loaded.none { it.source.url == source.url && it.error == null && it.profiles.isNotEmpty() }
            }
            val importedInvalid = successful.sumOf { it.invalidCount }
            val importedUnsupported = successful.sumOf { it.unsupportedCount }
            val sourceSummary = successful.joinToString("  ·  ") { result ->
                result.source.title + ": " + result.profiles.size
            }

            val message = buildString {
                append("Импортировано серверов: ")
                append(combined.size)
                append(" из ")
                append(successful.size)
                append("/")
                append(sources.size)
                append(" источников.\n")
                append(sourceSummary)
                if (failedSources.isNotEmpty()) {
                    append("\nНе загрузились: ")
                    append(failedSources.joinToString(", ") { it.title })
                }
                append("\nНевалидных записей: ")
                append(importedInvalid)
                append(" · неподдерживаемых протоколов/транспортов: ")
                append(importedUnsupported)
                if (combined.size >= MAX_TOTAL_PROFILES) {
                    append("\nДостигнут лимит списка ")
                    append(MAX_TOTAL_PROFILES)
                    append(" серверов для стабильной работы приложения.")
                }
                append("\nИсточники обновляются при каждом нажатии «Обновить все подписки».")
            }

            runOnUiThread {
                profiles = combined
                saveProfiles()
                updateServerSpinner()
                countText.text = profiles.size.toString()
                latencyText.text = "—"
                subscriptionSourcesText.text =
                    "Успешно: " + successful.size + "/" + sources.size +
                    " · Серверов: " + combined.size +
                    if (failedSources.isEmpty()) " · Все источники доступны" else " · Ошибок: " + failedSources.size
                diagnosticsText.text = message
                showVpnState(
                    "DISCONNECTED",
                    if (failedSources.isEmpty()) {
                        "Все подписки обновлены. Объединено " + combined.size + " серверов; дубликаты удалены."
                    } else {
                        "Часть подписок обновлена. Загружено " + combined.size +
                            " серверов; недоступные источники перечислены в диагностике."
                    }
                )
                setRefreshLoading(false)
            }
        }
    }

    private fun loadSubscriptionSource(source: SubscriptionSource): SubscriptionLoad {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(source.url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12000
                readTimeout = 18000
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", "NOVA-VPN-Android/0.7")
            }
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP " + code)

            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var totalBytes = 0
            connection.inputStream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    totalBytes += read
                    if (totalBytes > MAX_SUBSCRIPTION_BYTES) {
                        throw IllegalStateException("Подписка превышает лимит 2,5 МБ")
                    }
                    output.write(buffer, 0, read)
                }
            }

            val parsed = SubscriptionParser.parse(String(output.toByteArray(), Charsets.UTF_8))
            SubscriptionLoad(
                source = source,
                profiles = parsed.profiles,
                invalidCount = parsed.invalidCount,
                unsupportedCount = parsed.unsupportedCount,
                error = if (parsed.profiles.isEmpty()) "Поддерживаемые узлы не найдены" else null
            )
        } catch (error: Exception) {
            SubscriptionLoad(source, emptyList(), 0, 0, error.message ?: "Ошибка загрузки")
        } finally {
            connection?.disconnect()
        }
    }

    private fun profileIdentity(profile: ServerProfile): String =
        runCatching {
            JSONObject(profile.outboundJson).apply { remove("tag") }.toString()
        }.getOrDefault(profile.outboundJson)

    private fun onAutoButtonPressed() {
        animateTap(autoButton)
        when {
            workflowActive.get() -> cancelConnectionWorkflow()
            connectionState == "CONNECTED" ||
                connectionState == "VERIFYING" ||
                connectionState == "CONNECTING" ||
                connectionState == "SWITCHING" -> disconnectVpn()
            else -> requestVpnPermissionAndConnect(forceAuto = true)
        }
    }

    private fun onManualButtonPressed() {
        animateTap(connectButton)
        when {
            workflowActive.get() -> cancelConnectionWorkflow()
            connectionState == "CONNECTED" ||
                connectionState == "VERIFYING" ||
                connectionState == "CONNECTING" ||
                connectionState == "SWITCHING" -> disconnectVpn()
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
            if (autoSelect) "Быстрый отбор серверов…"
            else "Запускаем выбранный сервер без предварительного TCP-фильтра…"
        )

        worker.execute {
            try {
                val ranked = if (autoSelect) {
                    rankReachableServers()
                } else {
                    val profile = profiles.getOrNull(manualIndex)
                        ?: throw IllegalStateException("Выбранный сервер больше недоступен.")
                    // A raw TCP connect is not a valid prerequisite for all proxy transports.
                    // Let sing-box perform the real protocol handshake instead.
                    listOf(ServerProbe(manualIndex, 0L, false, portTested = false))
                }

                val preferred = if (autoSelect) {
                    val tcpCandidates = ranked.filter { it.tcpReachable }.take(2)
                    val udpCandidates = ranked.filterNot { it.tcpReachable }.take(1)
                    (tcpCandidates + udpCandidates).distinctBy { it.profileIndex }
                } else {
                    ranked.take(1)
                }

                val selectedIndices = preferred.map { it.profileIndex }.toMutableSet()
                val fallback = if (autoSelect) {
                    val fallbackIndices = profiles.indices
                        .filterNot { selectedIndices.contains(it) }
                        .take(MAX_CONNECTION_ATTEMPTS - preferred.size)
                    fallbackIndices.map { ServerProbe(it, 0L, false, portTested = false) }
                } else {
                    emptyList()
                }
                val attempts = (preferred + fallback).take(MAX_CONNECTION_ATTEMPTS)

                if (attempts.isEmpty()) {
                    throw IllegalStateException("В подписке нет серверов для подключения. Обнови список.")
                }

                var lastFailure = "Ядро не смогло запустить ни один из выбранных узлов."

                for ((attemptIndex, probe) in attempts.withIndex()) {
                    if (!workflowActive.get()) return@execute

                    val profile = profiles.getOrNull(probe.profileIndex) ?: continue
                    val candidateDescription = when {
                        !probe.portTested -> "без предварительного TCP-теста"
                        probe.tcpReachable -> "TCP " + probe.latencyMs + " мс"
                        else -> "UDP-кандидат"
                    }
                    updateUiState(
                        "CONNECTING",
                        "Сервер " + (attemptIndex + 1) + "/" + attempts.size +
                            ": " + profile.name + " · " + candidateDescription
                    )

                    // Auto mode keeps its ranked candidate order. Manual mode still starts
                    // with the user's chosen node, but passes other subscription nodes as
                    // background failover candidates if Telegram or general HTTPS stops working.
                    val serviceFallbackAttempts = if (autoSelect) {
                        attempts.drop(attemptIndex)
                    } else {
                        val backups = profiles.indices
                            .filter { it != probe.profileIndex }
                            .take(MAX_CONNECTION_ATTEMPTS - 1)
                            .map { ServerProbe(it, 0L, false, portTested = false) }
                        listOf(probe) + backups
                    }
                    val fallbackConfigs = serviceFallbackAttempts.mapNotNull { candidate ->
                        profiles.getOrNull(candidate.profileIndex)?.let { buildSingBoxConfig(it) }
                    }
                    val fallbackNames = serviceFallbackAttempts.mapNotNull { candidate ->
                        profiles.getOrNull(candidate.profileIndex)?.name
                    }
                    if (!startVpnOnMainThread(profile, fallbackConfigs, fallbackNames)) {
                        lastFailure = "Не удалось запустить VPN-службу для " + profile.name + "."
                        continue
                    }

                    val engineReady = waitForEngineReady(20000L)
                    if (workflowActive.get() && engineReady) {
                        // The native core has established the tunnel. Do NOT tear it down merely
                        // because an optional HTTPS probe endpoint is slow, filtered or unavailable.
                        workflowActive.set(false)
                        updateUiState(
                            "CONNECTED",
                            "VPN запущен: " + profile.name +
                                ". Проверка интернета выполняется отдельно и не отключит туннель."
                        )
                        runOnUiThread {
                            latencyText.text = when {
                                !probe.portTested -> "—"
                                probe.tcpReachable -> probe.latencyMs.toString() + " мс"
                                else -> "UDP"
                            }
                            if (serverSearchInput.text.isNotEmpty()) serverSearchInput.setText("")
                            val visiblePosition = displayedProfileIndices.indexOf(probe.profileIndex)
                            if (visiblePosition >= 0) serverSpinner.setSelection(visiblePosition + 1, false)
                            updateFavoriteButton()
                        }

                        val internetWorks = verifyInternetThroughTunnel()
                        if (connectionState == "CONNECTED") {
                            updateUiState(
                                "CONNECTED",
                                if (internetWorks) {
                                    "VPN подключён: " + profile.name + ". Интернет подтверждён через HTTPS."
                                } else {
                                    "VPN оставлен включённым: " + profile.name +
                                        ". Тестовый HTTPS-узел не ответил вовремя; это не причина отключать туннель. Проверь сайты или запусти диагностику."
                                }
                            )
                        }
                        return@execute
                    }

                    val statePrefs = getSharedPreferences(STATE_PREFS, MODE_PRIVATE)
                    val serviceState = statePrefs.getString(NovaVpnService.EXTRA_STATE, "").orEmpty()
                    val serviceMessage = statePrefs.getString(
                        NovaVpnService.EXTRA_MESSAGE,
                        "Служба не сообщила причину отказа."
                    ).orEmpty()
                    lastFailure = when (serviceState) {
                        "ERROR" -> profile.name + ": " + serviceMessage
                        "DISCONNECTED" -> profile.name + ": VPN-служба остановилась до подтверждения запуска."
                        else -> profile.name + ": истекло время ожидания ядра (20 секунд); последнее состояние: " +
                            (serviceState.ifBlank { "нет ответа" }) + ". " + serviceMessage
                    }
                    stopVpnAndWait()
                    if (!autoSelect || !workflowActive.get()) break
                }

                if (workflowActive.get()) {
                    updateUiState("ERROR", "Не удалось запустить VPN. Последняя ошибка: " + lastFailure)
                }
            } catch (error: Exception) {
                if (workflowActive.get()) {
                    updateUiState("ERROR", error.message ?: "Ошибка подключения.")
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

        val tcpIndices = snapshot.indices.filter { index ->
            !snapshot[index].protocol.equals("Hysteria2", ignoreCase = true)
        }
        val udpIndices = snapshot.indices.filter { index ->
            snapshot[index].protocol.equals("Hysteria2", ignoreCase = true)
        }.take(MAX_UDP_SCAN_PROFILES)

        // Do not scan 700 entries sequentially. Sample across the subscription so that
        // nodes from later regions are not ignored, and cap concurrent sockets on mobile.
        val sampledTcp = if (tcpIndices.size <= MAX_TCP_SCAN_PROFILES) {
            tcpIndices
        } else {
            (0 until MAX_TCP_SCAN_PROFILES).map { sample ->
                val position = sample * (tcpIndices.size - 1) / (MAX_TCP_SCAN_PROFILES - 1)
                tcpIndices[position]
            }.distinct()
        }
        val candidateIndices = (sampledTcp + udpIndices).distinct()
        if (candidateIndices.isEmpty()) return emptyList()

        val pool = Executors.newFixedThreadPool(minOf(24, candidateIndices.size).coerceAtLeast(1)) { runnable ->
            Thread(runnable, "NovaQuickProbe").apply { isDaemon = true }
        }
        val completion = ExecutorCompletionService<ServerProbe?>(pool)
        val futures = ArrayList<Future<ServerProbe?>>(candidateIndices.size)
        val reachable = ArrayList<ServerProbe>()
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(SCAN_LIMIT_MS)

        try {
            candidateIndices.forEach { index ->
                futures += completion.submit(java.util.concurrent.Callable {
                    probeServer(index, snapshot[index])
                })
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
                        detailText.text = "Быстрая проверка: " + completed + "/" +
                            candidateIndices.size + ". Подбираем кандидатов…"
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
            // It is kept as a candidate for sing-box to verify with its real handshake.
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

    private fun startVpnOnMainThread(
        profile: ServerProfile,
        fallbackConfigs: List<String>,
        fallbackNames: List<String>
    ): Boolean {
        val result = CountDownLatch(1)
        var started = false
        runOnUiThread {
            started = startVpn(profile, fallbackConfigs, fallbackNames)
            result.countDown()
        }
        return result.await(4, TimeUnit.SECONDS) && started
    }

    private fun startVpn(
        profile: ServerProfile,
        fallbackConfigs: List<String>,
        fallbackNames: List<String>
    ): Boolean {
        val intent = Intent(this, NovaVpnService::class.java).apply {
            action = NovaVpnService.ACTION_START
            putExtra(NovaVpnService.EXTRA_CONFIG, buildSingBoxConfig(profile))
            putStringArrayListExtra(
                NovaVpnService.EXTRA_FALLBACK_CONFIGS,
                ArrayList(fallbackConfigs)
            )
            putStringArrayListExtra(
                NovaVpnService.EXTRA_FALLBACK_NAMES,
                ArrayList(fallbackNames)
            )
        }

        getSharedPreferences(STATE_PREFS, MODE_PRIVATE).edit()
            .putString(NovaVpnService.EXTRA_STATE, "CONNECTING")
            .putString(NovaVpnService.EXTRA_MESSAGE, "Передаём конфигурацию Android VPN-службе…")
            .putLong("state_updated_at", System.currentTimeMillis())
            .apply()

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
            else startService(intent)
            showVpnState("CONNECTING", "Запускаем " + profile.name + "…")
            true
        } catch (error: Exception) {
            val message = error.message ?: "Не удалось запустить VPN-службу."
            getSharedPreferences(STATE_PREFS, MODE_PRIVATE).edit()
                .putString(NovaVpnService.EXTRA_STATE, "ERROR")
                .putString(NovaVpnService.EXTRA_MESSAGE, message)
                .apply()
            showVpnState("ERROR", message)
            false
        }
    }

    private fun waitForEngineReady(timeoutMs: Long): Boolean {
        val prefs = getSharedPreferences(STATE_PREFS, MODE_PRIVATE)
        val requestStartedAt = prefs.getLong("state_updated_at", 0L)
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)

        while (workflowActive.get() && System.nanoTime() < deadline) {
            val state = prefs.getString(NovaVpnService.EXTRA_STATE, "").orEmpty()
            val stateUpdatedAt = prefs.getLong("state_updated_at", 0L)
            when (state) {
                // NovaVpnService publishes CONNECTED after libbox has started and openTun()
                // has successfully established Android's TUN. VERIFYING is kept for
                // compatibility with older service builds; the current service does not
                // need an HTTPS probe to declare the core ready.
                "CONNECTED", "VERIFYING" -> {
                    if (stateUpdatedAt >= requestStartedAt) return true
                }
                "ERROR", "DISCONNECTED", "DISCONNECTING" -> return false
            }
            Thread.sleep(100)
        }
        return false
    }

    private fun verifyInternetThroughTunnel(): Boolean {
        val endpoints = listOf(
            "https://cp.cloudflare.com/generate_204",
            "https://www.google.com/generate_204",
            "https://telegram.org/"
        )
        val pool = Executors.newFixedThreadPool(endpoints.size) { runnable ->
            Thread(runnable, "NovaTunnelProbe").apply { isDaemon = true }
        }
        val completion = ExecutorCompletionService<Boolean>(pool)
        return try {
            endpoints.forEach { endpoint ->
                completion.submit(java.util.concurrent.Callable {
                    var connection: HttpsURLConnection? = null
                    try {
                        connection = URL(endpoint).openConnection() as HttpsURLConnection
                        connection.requestMethod = "GET"
                        connection.connectTimeout = 1300
                        connection.readTimeout = 1300
                        connection.instanceFollowRedirects = false
                        connection.useCaches = false
                        connection.setRequestProperty("Cache-Control", "no-cache")
                        val code = connection.responseCode
                        code == 204 || code in 200..299
                    } catch (_: Exception) {
                        false
                    } finally {
                        connection?.disconnect()
                    }
                })
            }

            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(1650)
            var completed = 0
            var success = false
            while (completed < endpoints.size && System.nanoTime() < deadline && !success) {
                val remaining = deadline - System.nanoTime()
                val result = completion.poll(remaining, TimeUnit.NANOSECONDS) ?: break
                completed++
                success = runCatching { result.get() }.getOrDefault(false)
            }
            success
        } finally {
            pool.shutdownNow()
        }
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
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
        while (System.nanoTime() < deadline) {
            val state = prefs.getString(NovaVpnService.EXTRA_STATE, "").orEmpty()
            if (state == "DISCONNECTED" || state == "ERROR") return
            Thread.sleep(100)
        }
    }

    private fun buildSingBoxConfig(profile: ServerProfile): String {
        val proxy = JSONObject(profile.outboundJson)
            .put("tag", "proxy")
            .put("domain_resolver", "dns-bootstrap")

        // Fixed-IP bootstrap DNS resolves proxy hostnames outside the TUN.
        // route.auto_detect_interface enables the VpnService protect(fd) hook for this socket.
        val dnsBootstrap = JSONObject()
            .put("type", "https")
            .put("tag", "dns-bootstrap")
            .put("server", "1.1.1.1")
            .put("server_port", 443)
            .put("path", "/dns-query")
            .put("tls", JSONObject()
                .put("enabled", true)
                .put("server_name", "cloudflare-dns.com"))
            .put("detour", "direct")

        // Normal DNS queries are encrypted and sent through the selected proxy.
        val dnsRemote = JSONObject()
            .put("type", "https")
            .put("tag", "dns-remote")
            .put("server", "1.1.1.1")
            .put("server_port", 443)
            .put("path", "/dns-query")
            .put("tls", JSONObject()
                .put("enabled", true)
                .put("server_name", "cloudflare-dns.com"))
            .put("detour", "proxy")

        return JSONObject()
            .put("log", JSONObject().put("level", "warn"))
            .put(
                "dns",
                JSONObject()
                    .put("servers", JSONArray().put(dnsBootstrap).put(dnsRemote))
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
                        .put("mtu", 1280)
                        .put("stack", "mixed")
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
                    .put("auto_detect_interface", true)
                    .put("default_domain_resolver", "dns-bootstrap")
                    .put("final", "proxy")
                    .put(
                        "rules",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("protocol", "dns")
                                    .put("action", "hijack-dns")
                            )
                            .put(JSONObject().put("action", "sniff"))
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
        connectionState = state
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
            "SWITCHING" -> Triple("СМЕНА СЕРВЕРА…", warning, "●  АВТОМАТИЧЕСКИЙ РЕЗЕРВ")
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
            connectionState == "CONNECTING" ||
            connectionState == "SWITCHING"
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

    private fun applyFestiveMode(enabled: Boolean, persist: Boolean = true) {
        festiveMode = enabled
        if (persist) {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean("festive_mode", enabled)
                .apply()
        }
        if (::winterModeButton.isInitialized) {
            winterModeButton.text = if (enabled) {
                "🎄  НОВОГОДНИЙ РЕЖИМ ВКЛЮЧЁН  ✨"
            } else {
                "🎄  ВКЛЮЧИТЬ НОВОГОДНИЙ РЕЖИМ"
            }
        }
        if (::snowfallView.isInitialized) {
            snowfallView.visibility = if (enabled) View.VISIBLE else View.GONE
            snowfallView.setAnimating(enabled && !isFinishing)
            snowfallView.invalidate()
        }
        if (::heroPanel.isInitialized) {
            heroPanel.background = if (enabled) {
                GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(
                        Color.rgb(18, 91, 76),
                        Color.rgb(74, 30, 67),
                        Color.rgb(38, 24, 59)
                    )
                ).apply {
                    cornerRadius = dp(29).toFloat()
                    setStroke(dp(1), Color.argb(190, 255, 232, 182))
                }
            } else {
                GradientDrawable(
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
            }
        }
        if (::screenContent.isInitialized) {
            screenContent.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (enabled) {
                    intArrayOf(
                        Color.rgb(18, 62, 59),
                        Color.rgb(40, 24, 55),
                        Color.rgb(14, 11, 29),
                        Color.rgb(9, 8, 22)
                    )
                } else {
                    intArrayOf(
                        Color.rgb(43, 26, 76),
                        Color.rgb(17, 14, 35),
                        background,
                        Color.rgb(10, 8, 22)
                    )
                }
            )
        }
        if (::autoButton.isInitialized) {
            autoButton.background = if (enabled) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.rgb(208, 55, 78), Color.rgb(30, 143, 112), Color.rgb(190, 148, 67))
                ).apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), Color.argb(210, 255, 244, 213))
                }
            } else {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.rgb(204, 166, 255), Color.rgb(139, 111, 255), Color.rgb(99, 91, 226))
                ).apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), Color.argb(180, 255, 255, 255))
                }
            }
        }
        if (enabled) startAutoPulse() else stopAutoPulse()
    }

    private fun startAutoPulse() {
        if (!::autoButton.isInitialized || isFinishing) return
        if (autoPulseAnimator?.isRunning == true) return
        val pulse = ObjectAnimator.ofPropertyValuesHolder(
            autoButton,
            PropertyValuesHolder.ofFloat("scaleX", 1f, 1.022f, 1f),
            PropertyValuesHolder.ofFloat("scaleY", 1f, 1.022f, 1f)
        ).apply {
            duration = 1900L
            repeatCount = ObjectAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
        }
        autoPulseAnimator = pulse
        pulse.start()
    }

    private fun stopAutoPulse() {
        autoPulseAnimator?.cancel()
        autoPulseAnimator = null
        if (::autoButton.isInitialized) {
            autoButton.scaleX = 1f
            autoButton.scaleY = 1f
        }
    }

    private fun animateTap(view: View) {
        view.animate().cancel()
        view.animate()
            .scaleX(0.975f)
            .scaleY(0.975f)
            .setDuration(80L)
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
            }
            .start()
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
            var telegramReachable: Boolean? = null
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

                telegramReachable = listOf(
                    "https://telegram.org/",
                    "https://api.telegram.org/"
                ).any { endpoint ->
                    var telegramConnection: HttpsURLConnection? = null
                    try {
                        telegramConnection = URL(endpoint).openConnection() as HttpsURLConnection
                        telegramConnection.connectTimeout = 2500
                        telegramConnection.readTimeout = 2500
                        telegramConnection.instanceFollowRedirects = true
                        telegramConnection.useCaches = false
                        telegramConnection.responseCode in 200..499
                    } catch (_: Exception) {
                        false
                    } finally {
                        telegramConnection?.disconnect()
                    }
                }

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
                if (telegramReachable != null) {
                    append("\nTelegram-домены: ")
                    append(if (telegramReachable == true) "доступны" else "не отвечают")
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

    private fun copyDiagnosticReport() {
        val networkSummary = runCatching {
            val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            manager.allNetworks.mapNotNull { network ->
                val caps = manager.getNetworkCapabilities(network) ?: return@mapNotNull null
                val transport = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Мобильная сеть"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    else -> "Другая"
                }
                transport + " / internet=" +
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) +
                    " / validated=" +
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }.distinct().joinToString("; ").ifBlank { "Нет активных сетевых интерфейсов" }
        }.getOrDefault("Не удалось прочитать сетевые интерфейсы")

        val statePrefs = getSharedPreferences(STATE_PREFS, MODE_PRIVATE)
        val serviceState = statePrefs.getString(NovaVpnService.EXTRA_STATE, "UNKNOWN").orEmpty()
        val serviceMessage = statePrefs.getString(NovaVpnService.EXTRA_MESSAGE, "").orEmpty()
        val stateUpdatedAt = statePrefs.getLong("state_updated_at", 0L)
        val baseReport = diagnosticsText.text?.toString().orEmpty().trim()

        val report = buildString {
            if (baseReport.isNotBlank()) {
                append(baseReport)
                append("\n\n")
            }
            append("=== NOVA VPN CORE REPORT ===")
            append("\nApp: ")
            append(BuildConfig.VERSION_NAME)
            append(" (")
            append(BuildConfig.VERSION_CODE)
            append(")")
            append("\nAndroid: ")
            append(Build.VERSION.RELEASE)
            append(" / SDK ")
            append(Build.VERSION.SDK_INT)
            append("\nDevice: ")
            append(Build.MANUFACTURER)
            append(" ")
            append(Build.MODEL)
            append("\nProfiles cached: ")
            append(profiles.size)
            append("\nVPN interface active: ")
            append(hasActiveVpnNetwork())
            append("\nService state: ")
            append(serviceState)
            append("\nService state updated: ")
            append(if (stateUpdatedAt > 0L) java.text.SimpleDateFormat(
                "yyyy-MM-dd HH:mm:ss",
                java.util.Locale.US
            ).format(java.util.Date(stateUpdatedAt)) else "unknown")
            append("\nService message: ")
            append(serviceMessage.ifBlank { "none" })
            append("\nNetworks: ")
            append(networkSummary)
            append("\nCore: sing-box 1.14.11")
            append("\nNote: HTTPS checks are reachability hints, not a full Telegram MTProto session test.")
        }

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(
            android.content.ClipData.newPlainText("NOVA VPN — диагностика", report)
        )
        android.widget.Toast.makeText(this, "Расширенный отчёт скопирован. Перед отправкой проверь его содержимое.", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun clearLocalData() {
        val active = hasActiveVpnNetwork() ||
            connectionState in setOf("CONNECTED", "VERIFYING", "CONNECTING", "SWITCHING", "DISCONNECTING")
        if (active) {
            android.widget.Toast.makeText(
                this,
                "Сначала отключи VPN: список резервных серверов может использоваться активным соединением.",
                android.widget.Toast.LENGTH_LONG
            ).show()
            return
        }

        android.app.AlertDialog.Builder(this)
            .setTitle("Удалить локальные данные NOVA?")
            .setMessage("Будут удалены сохранённые серверы, избранное и пользовательская ссылка подписки. Подписка по умолчанию и выбранная тема останутся.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ ->
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .clear()
                    .putBoolean("festive_mode", festiveMode)
                    .putString(KEY_SUBSCRIPTION_URL, DEFAULT_SUBSCRIPTION)
                    .apply()

                profiles = emptyList()
                displayedProfileIndices = emptyList()
                subscriptionInput.setText(DEFAULT_SUBSCRIPTION)
                updateServerSpinner()
                countText.text = "0"
                latencyText.text = "—"
                diagnosticsText.text = "Локальные данные удалены. Список серверов можно загрузить заново."
                showVpnState("DISCONNECTED", "Локальные данные NOVA очищены.")
            }
            .show()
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

    private class SnowfallView(context: Context) : View(context) {
        private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        @Volatile private var animating = false
        private val density = resources.displayMetrics.density

        fun setAnimating(enabled: Boolean) {
            animating = enabled
            if (enabled) invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!animating || width <= 0 || height <= 0) return

            val now = SystemClock.uptimeMillis()
            val widthF = width.toFloat()
            val heightF = height.toFloat()
            val radiusBase = 1.4f * density

            for (i in 0 until 58) {
                val speed = 0.018f + (i % 6) * 0.006f
                val y = ((now * speed + i * 43L) % (height + 36L)).toFloat() - 18f
                val drift = kotlin.math.sin(now / 900.0 + i * 1.71).toFloat() * (9f + (i % 5) * 2f) * density
                val x = ((i * 67f * density + drift + widthF) % widthF)
                val radius = radiusBase + (i % 4) * 0.55f * density
                val alpha = 95 + (i % 5) * 29
                snowPaint.color = Color.argb(alpha.coerceAtMost(230), 255, 255, 255)
                snowPaint.strokeWidth = 0.8f * density
                canvas.drawCircle(x, y, radius, snowPaint)

                if (i % 5 == 0) {
                    val arm = radius * 2.2f
                    canvas.drawLine(x - arm, y, x + arm, y, snowPaint)
                    canvas.drawLine(x, y - arm, x, y + arm, snowPaint)
                    canvas.drawLine(x - arm * 0.7f, y - arm * 0.7f, x + arm * 0.7f, y + arm * 0.7f, snowPaint)
                    canvas.drawLine(x - arm * 0.7f, y + arm * 0.7f, x + arm * 0.7f, y - arm * 0.7f, snowPaint)
                }
            }
            postInvalidateDelayed(33L)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onPause() {
        stopAutoPulse()
        if (::snowfallView.isInitialized) snowfallView.setAnimating(false)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (festiveMode) {
            if (::snowfallView.isInitialized) snowfallView.setAnimating(true)
            startAutoPulse()
        }
    }

    override fun onDestroy() {
        stopAutoPulse()
        workflowActive.set(false)
        if (receiverRegistered) {
            runCatching { unregisterReceiver(stateReceiver) }
            receiverRegistered = false
        }
        getSharedPreferences(PREFS, MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(profilesPreferenceListener)
        worker.shutdownNow()
        super.onDestroy()
    }
}

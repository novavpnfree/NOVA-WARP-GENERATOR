package com.nova.vpn

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.view.Gravity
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
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {

    companion object {
        private const val VPN_PERMISSION_REQUEST = 7401
        private const val PREFS = "nova_vpn"
        private const val KEY_SUBSCRIPTION_URL = "subscription_url"
        private const val KEY_PROFILES = "profiles"
        private const val DEFAULT_SUBSCRIPTION =
            "https://raw.githubusercontent.com/novavpnfree/Nova-vpn/main/happ.txt"
    }

    private val background = Color.rgb(13, 10, 28)
    private val cardColor = Color.rgb(35, 25, 59)
    private val accent = Color.rgb(157, 104, 255)
    private val muted = Color.rgb(184, 174, 204)
    private val worker = Executors.newSingleThreadExecutor()

    private lateinit var subscriptionInput: EditText
    private lateinit var serverSpinner: Spinner
    private lateinit var statusText: TextView
    private lateinit var detailText: TextView
    private lateinit var countText: TextView
    private lateinit var refreshButton: Button
    private lateinit var connectButton: Button

    private var profiles: List<ServerProfile> = emptyList()
    private var pendingProfile: ServerProfile? = null
    private var receiverRegistered = false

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
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(28), dp(22), dp(28))
            setBackgroundColor(this@MainActivity.background)
        }

        content.addView(label("NOVA VPN", 30f, Color.WHITE, true).apply {
            letterSpacing = 0.12f
        }, fullWidth())
        content.addView(label("SECURE CONNECTION", 11f, accent, true).apply {
            letterSpacing = 0.18f
        }, margins(top = 7, bottom = 25))

        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(21), dp(18), dp(21))
            background = rounded(cardColor, 22)
        }
        statusText = label("НЕ ПОДКЛЮЧЁН", 16f, Color.WHITE, true)
        detailText = label("Выбери сервер и нажми «Подключить»", 12f, muted)
        statusCard.addView(label("●", 26f, Color.rgb(255, 190, 90), true))
        statusCard.addView(statusText, margins(top = 8))
        statusCard.addView(detailText, margins(top = 7))
        content.addView(statusCard, fullWidth())

        content.addView(sectionTitle("ПОДПИСКА"), margins(top = 24, bottom = 8))
        subscriptionInput = EditText(this).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            textSize = 12f
            isSingleLine = true
            hint = "URL подписки NOVA VPN"
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = rounded(cardColor, 14)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI
        }
        content.addView(subscriptionInput, fullWidth())

        refreshButton = button("ОБНОВИТЬ СПИСОК", accent)
        refreshButton.setOnClickListener { refreshSubscription() }
        content.addView(refreshButton, margins(top = 10))

        countText = label("Серверы ещё не загружены", 11f, muted).apply {
            gravity = Gravity.START
        }
        content.addView(countText, margins(top = 9))

        content.addView(sectionTitle("ВЫБОР СЕРВЕРА"), margins(top = 22, bottom = 8))
        serverSpinner = Spinner(this).apply {
            background = rounded(cardColor, 14)
            setPadding(dp(8), dp(5), dp(8), dp(5))
        }
        content.addView(serverSpinner, fullWidth())

        connectButton = button("ПОДКЛЮЧИТЬ", accent)
        connectButton.setOnClickListener { connectSelectedServer() }
        content.addView(connectButton, margins(top = 20))

        val disconnectButton = button("ОТКЛЮЧИТЬ", Color.rgb(80, 62, 105))
        disconnectButton.setOnClickListener { disconnectVpn() }
        content.addView(disconnectButton, margins(top = 10))

        content.addView(
            label(
                "Ядро sing-box · VLESS / VMess / Trojan / Shadowsocks / Hysteria2\n" +
                    "Работа каждого сервера зависит от его доступности и формата.",
                11f,
                muted
            ).apply {
                gravity = Gravity.CENTER
                setLineSpacing(dp(4).toFloat(), 1f)
            },
            margins(top = 23)
        )
        content.addView(label("NOVA VPN  •  ANDROID", 10f, muted, true), margins(top = 25))

        scroll.addView(content)
        return scroll
    }

    private fun refreshSubscription() {
        val source = subscriptionInput.text.toString().trim()
        if (source.isBlank()) {
            showVpnState("ERROR", "Укажи ссылку на подписку")
            return
        }

        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(KEY_SUBSCRIPTION_URL, source).apply()
        setLoading(true)
        showVpnState("CONNECTING", "Загружаем подписку NOVA VPN…")

        worker.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(source).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "NOVA-VPN-Android/0.2")
                }
                val code = connection.responseCode
                if (code !in 200..299) throw IllegalStateException("HTTP " + code)

                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val parsed = SubscriptionParser.parse(body)
                if (parsed.profiles.isEmpty()) {
                    throw IllegalStateException(
                        "Нет поддерживаемых серверов. Ошибок: " + parsed.invalidCount +
                            ", неподдерживаемых: " + parsed.unsupportedCount
                    )
                }

                runOnUiThread {
                    profiles = parsed.profiles
                    saveProfiles()
                    updateServerSpinner()
                    countText.text = "Загружено: " + profiles.size +
                        " · Ошибок: " + parsed.invalidCount +
                        " · Не поддержано: " + parsed.unsupportedCount
                    showVpnState("DISCONNECTED", "Подписка обновлена. Можно подключаться.")
                    setLoading(false)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    showVpnState("ERROR", error.message ?: "Не удалось обновить подписку")
                    setLoading(false)
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun connectSelectedServer() {
        val profile = profiles.getOrNull(serverSpinner.selectedItemPosition)
        if (profile == null) {
            showVpnState("ERROR", "Сначала обнови список серверов")
            return
        }
        pendingProfile = profile
        val permissionIntent = VpnService.prepare(this)
        if (permissionIntent != null) {
            startActivityForResult(permissionIntent, VPN_PERMISSION_REQUEST)
        } else {
            startVpn(profile)
        }
    }

    @Deprecated("Uses classic VPN permission result for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != VPN_PERMISSION_REQUEST) return
        val profile = pendingProfile
        pendingProfile = null
        if (resultCode == RESULT_OK && profile != null) {
            startVpn(profile)
        } else {
            showVpnState("ERROR", "Android не выдал разрешение на VPN")
        }
    }

    private fun startVpn(profile: ServerProfile) {
        val intent = Intent(this, NovaVpnService::class.java).apply {
            action = NovaVpnService.ACTION_START
            putExtra(NovaVpnService.EXTRA_CONFIG, buildSingBoxConfig(profile))
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
            else startService(intent)
            showVpnState("CONNECTING", "Подключаемся: " + profile.name)
        } catch (error: Exception) {
            showVpnState("ERROR", error.message ?: "Не удалось запустить VPN")
        }
    }

    private fun buildSingBoxConfig(profile: ServerProfile): String {
        val proxy = JSONObject(profile.outboundJson)
            .put("tag", "proxy")
            .put("domain_resolver", "dns-local")
        val dnsLocal = JSONObject()
            .put("type", "local")
            .put("tag", "dns-local")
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
                        .put("address", JSONArray()
                            .put("172.19.0.1/30")
                            .put("fdfe:dcba:9876::1/126"))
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

    private fun disconnectVpn() {
        val intent = Intent(this, NovaVpnService::class.java).apply {
            action = NovaVpnService.ACTION_STOP
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            showVpnState("DISCONNECTED", "VPN отключается")
        } catch (error: Exception) {
            showVpnState("ERROR", error.message ?: "Не удалось остановить VPN")
        }
    }

    private fun updateServerSpinner() {
        val labels = profiles.mapIndexed { index, profile ->
            (index + 1).toString() + ". " + profile.name + " · " + profile.protocol
        }
        serverSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            labels
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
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
        val raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_PROFILES, null) ?: return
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
            countText.text = "Сохранено серверов: " + profiles.size
        } catch (_: Exception) {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().remove(KEY_PROFILES).apply()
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
        val prefs = getSharedPreferences("nova_vpn_state", MODE_PRIVATE)
        showVpnState(
            prefs.getString(NovaVpnService.EXTRA_STATE, "DISCONNECTED").orEmpty(),
            prefs.getString(NovaVpnService.EXTRA_MESSAGE, "Готов к подключению").orEmpty()
        )
    }

    private fun showVpnState(state: String, message: String) {
        if (!::statusText.isInitialized) return
        val stateInfo = when (state) {
            "CONNECTED" -> Pair("ПОДКЛЮЧЕНО", Color.rgb(89, 220, 151))
            "CONNECTING" -> Pair("ПОДКЛЮЧЕНИЕ…", Color.rgb(255, 190, 90))
            "ERROR" -> Pair("ОШИБКА", Color.rgb(255, 105, 120))
            else -> Pair("НЕ ПОДКЛЮЧЁН", muted)
        }
        statusText.text = stateInfo.first
        statusText.setTextColor(stateInfo.second)
        detailText.text = message
    }

    private fun setLoading(loading: Boolean) {
        refreshButton.isEnabled = !loading
        refreshButton.alpha = if (loading) 0.55f else 1f
        connectButton.isEnabled = !loading
        connectButton.alpha = if (loading) 0.55f else 1f
    }

    private fun sectionTitle(value: String) =
        label(value, 11f, accent, true).apply {
            gravity = Gravity.START
            letterSpacing = 0.1f
        }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

    private fun button(value: String, color: Int) = Button(this).apply {
        text = value
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        isAllCaps = false
        background = rounded(color, 16)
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

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        if (receiverRegistered) {
            runCatching { unregisterReceiver(stateReceiver) }
            receiverRegistered = false
        }
        worker.shutdownNow()
        super.onDestroy()
    }
}

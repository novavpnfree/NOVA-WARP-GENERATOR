package com.nova.vpn.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.IpPrefix
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Log
import com.nova.vpn.BuildConfig
import com.nova.vpn.MainActivity
import io.nekohasekai.libbox.BridgeOptions
import io.nekohasekai.libbox.BridgeSession
import io.nekohasekai.libbox.CommandServer
import io.nekohasekai.libbox.CommandServerHandler
import io.nekohasekai.libbox.ConnectionOwner
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.libbox.NeighborUpdateListener
import io.nekohasekai.libbox.NetworkInterface
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.Notification as LibboxNotification
import io.nekohasekai.libbox.OverrideOptions
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.PlatformUser
import io.nekohasekai.libbox.RoutePrefix
import io.nekohasekai.libbox.RoutePrefixIterator
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.ShellSession
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.SystemProxyStatus
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import org.json.JSONObject
import java.net.InetAddress
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class NovaVpnService : VpnService(), PlatformInterface, CommandServerHandler {

    companion object {
        const val ACTION_START = "com.nova.vpn.action.START"
        const val ACTION_STOP = "com.nova.vpn.action.STOP"
        const val ACTION_STATE = "com.nova.vpn.action.STATE"
        const val EXTRA_CONFIG = "config"
        const val EXTRA_STATE = "state"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_FALLBACK_CONFIGS = "fallback_configs"
        const val EXTRA_FALLBACK_NAMES = "fallback_names"

        private const val NOTIFICATION_CHANNEL = "nova_vpn_connection"
        private const val NOTIFICATION_ID = 4107
        private const val TAG = "NOVA-VPN"
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    // Android's physical uplink must be tracked separately from the VPN's own TUN.
    private val networkMonitorLock = Any()

    @Volatile
    private var defaultInterfaceListener: InterfaceUpdateListener? = null

    @Volatile
    private var defaultNetworkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    private var selectedUnderlyingNetwork: android.net.Network? = null

    @Volatile
    private var ownTunInterfaceName: String? = null

    @Volatile
    private var lastCoreFailure: String = ""
    private val stopping = AtomicBoolean(false)
    private val setupCompleted = AtomicBoolean(false)

    private val coreExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "NovaVpnCore").apply { isDaemon = true }
    }

    private val healthExecutor = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "NovaVpnHealth").apply { isDaemon = true }
    }

    private val healthProbeExecutor = Executors.newFixedThreadPool(6) { runnable ->
        Thread(runnable, "NovaVpnHealthProbe").apply { isDaemon = true }
    }

    private data class HealthProbeResult(val group: String, val reachable: Boolean)
    private data class TunnelHealth(
        val internetReachable: Boolean,
        val telegramReachable: Boolean,
        val youtubeReachable: Boolean,
        val geminiReachable: Boolean
    )

    private val cooldownStore by lazy { ServerCooldownStore(this) }
    private val failoverInProgress = AtomicBoolean(false)

    @Volatile
    private var lastServiceHealthSummary: String = ""

    @Volatile
    private var fallbackConfigs: List<String> = emptyList()

    @Volatile
    private var fallbackNames: List<String> = emptyList()

    @Volatile
    private var activeFallbackIndex: Int = 0

    @Volatile
    private var healthFailureStreak: Int = 0

    @Volatile
    private var healthTask: ScheduledFuture<*>? = null

    @Volatile
    private var commandServer: CommandServer? = null

    @Volatile
    private var activeConfig: String? = null

    @Volatile
    private var lastStartId: Int = 0

    @Volatile
    private var tunnelDescriptor: ParcelFileDescriptor? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        when (intent?.action) {
            ACTION_STOP -> {
                requestStop(startId)
                return START_NOT_STICKY
            }

            ACTION_START -> Unit

            else -> {
                publishState("ERROR", "Неизвестная команда VPN-службы")
                stopSelf(startId)
                return START_NOT_STICKY
            }
        }

        val config = intent.getStringExtra(EXTRA_CONFIG)
        if (config.isNullOrBlank()) {
            publishState("ERROR", "Не получена конфигурация сервера")
            stopSelf(startId)
            return START_NOT_STICKY
        }

        stopping.set(false)
        healthTask?.cancel(true)
        healthTask = null
        fallbackConfigs = intent.getStringArrayListExtra(EXTRA_FALLBACK_CONFIGS)?.filter { it.isNotBlank() }
            ?: emptyList()
        fallbackNames = intent.getStringArrayListExtra(EXTRA_FALLBACK_NAMES)?.filter { it.isNotBlank() }
            ?: emptyList()
        activeFallbackIndex = 0
        healthFailureStreak = 0
        failoverInProgress.set(false)
        activeConfig = config
        startForeground(NOTIFICATION_ID, buildNotification("Подключаемся к серверу…"))
        publishState("CONNECTING", "Запускаем защищённый туннель")

        coreExecutor.execute {
            startCore(config, startId)
        }
        return START_NOT_STICKY
    }

    private fun startCore(
        config: String,
        startId: Int,
        keepServiceOnFailure: Boolean = false
    ): Boolean {
        var server: CommandServer? = null
        try {
            closeCoreInternal()
            if (stopping.get()) return false

            Log.i(TAG, "Preparing sing-box core")
            setupLibbox()
            Libbox.checkConfig(config)
            Log.i(TAG, "Configuration validation passed")

            server = checkNotNull(Libbox.newCommandServer(this, this)) {
                "sing-box: не удалось создать CommandServer"
            }
            commandServer = server
            server.start()

            val overrides = OverrideOptions().apply {
                autoRedirect = false
                includePackage = EmptyStringIterator
                excludePackage = EmptyStringIterator
            }

            // Match the upstream sing-box Android lifecycle: starting the service/TUN
            // is separate from optional reachability probes. Do not reject a valid TUN
            // just because a CDN or Telegram HTTPS endpoint is slow or filtered.
            server.startOrReloadService(config, overrides)

            if (stopping.get() || commandServer !== server) {
                Log.w(TAG, "Core startup superseded before readiness")
                return false
            }

            lastCoreFailure = ""
            activeConfig = config
            if (!keepServiceOnFailure) {
                cooldownStore.markSuccess(config)
                Log.i(TAG, "sing-box service and Android TUN started")
                publishState(
                    "CONNECTED",
                    "Ядро sing-box запущено, TUN создан. Проверяем сервисы в фоне."
                )
            } else {
                Log.i(TAG, "Fallback core and TUN started; traffic validation is pending")
                publishState(
                    "SWITCHING",
                    "Резерв поднял ядро и TUN. Проверяем реальный интернет перед подтверждением."
                )
            }

            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(
                NOTIFICATION_ID,
                buildNotification(if (keepServiceOnFailure) "Проверяем резервный сервер…" else "VPN работает · проверяем трафик")
            )
            startHealthMonitor()
            return true
        } catch (error: Throwable) {
            val detail = error.message ?: error.javaClass.simpleName
            lastCoreFailure = detail
            runCatching { cooldownStore.markFailure(config) }
            Log.e(TAG, "VPN core startup failed: " + detail, error)

            if (server != null && commandServer === server) {
                closeCoreInternal()
            } else {
                runCatching { tunnelDescriptor?.close() }
                tunnelDescriptor = null
            }

            if (keepServiceOnFailure) {
                Log.w(TAG, "Failover candidate rejected: " + detail)
                return false
            }

            if (!stopping.get()) {
                stopping.set(true)
                mainHandler.post {
                    publishState("ERROR", "Ошибка запуска sing-box: " + detail)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }
            }
            return false
        }
    }

    private fun startHealthMonitor() {
        if (fallbackConfigs.size < 2 || stopping.get()) return
        healthTask?.cancel(false)
        healthTask = healthExecutor.scheduleWithFixedDelay(
            {
                if (stopping.get() || failoverInProgress.get()) return@scheduleWithFixedDelay

                // Physical-network arbitration: never rotate servers while the phone itself
                // has no validated uplink (airplane mode, elevator, Wi-Fi handover, etc.).
                if (!hasValidatedUnderlyingNetwork()) {
                    healthFailureStreak = 0
                    Log.d(TAG, "No validated underlying network; heartbeat paused")
                    return@scheduleWithFixedDelay
                }

                val health = checkTunnelAndTelegram()
                val serviceSummary = "Telegram HTTPS=" + health.telegramReachable +
                    ", YouTube HTTPS=" + health.youtubeReachable +
                    ", Gemini HTTPS=" + health.geminiReachable
                if (serviceSummary != lastServiceHealthSummary) {
                    lastServiceHealthSummary = serviceSummary
                    Log.i(TAG, "Service availability: " + serviceSummary)
                    if (health.internetReachable &&
                        (!health.telegramReachable || !health.youtubeReachable || !health.geminiReachable)
                    ) {
                        publishState(
                            "CONNECTED",
                            "Интернет через VPN доступен. Проверка отдельных сервисов: " +
                                listOfNotNull(
                                    if (health.telegramReachable) null else "Telegram HTTPS",
                                    if (health.youtubeReachable) null else "YouTube HTTPS",
                                    if (health.geminiReachable) null else "Gemini HTTPS"
                                ).joinToString(", ") +
                                " не прошла. Это не доказывает отказ всего туннеля, поэтому сервер не переключаем."
                        )
                    } else if (health.internetReachable) {
                        publishState(
                            "CONNECTED",
                            "Интернет через VPN подтверждён; проверки Telegram, YouTube и Gemini отвечают."
                        )
                    }
                }

                // The key distinction from the previous implementation:
                // a single blocked service must NOT be treated as a dead VPN node.
                // Fail over only after repeated failures of independent general Internet probes.
                if (health.internetReachable) {
                    healthFailureStreak = 0
                } else {
                    healthFailureStreak += 1
                    Log.w(
                        TAG,
                        "General tunnel Internet check failed, streak=" + healthFailureStreak +
                            "; services: " + serviceSummary
                    )
                    if (healthFailureStreak >= 3) {
                        requestAutomaticFailover(
                            "Три последовательные проверки не подтвердили общий доступ к интернету через текущий узел."
                        )
                    }
                }
            },
            10L,
            30L,
            TimeUnit.SECONDS
        )
    }

    private fun hasValidatedUnderlyingNetwork(): Boolean =
        runCatching {
            val manager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
            manager.allNetworks.any { network ->
                val capabilities = manager.getNetworkCapabilities(network)
                capabilities != null &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                    !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            }
        }.getOrDefault(true)

    private fun checkTunnelAndTelegram(): TunnelHealth {
        // Independent checks run concurrently. General Internet and individual apps are
        // tracked separately, so a Telegram-only restriction cannot cause server ping-pong.
        val endpoints = listOf(
            "internet" to "https://cp.cloudflare.com/generate_204",
            "internet" to "https://www.google.com/generate_204",
            "internet" to "https://www.microsoft.com/",
            "telegram" to "https://telegram.org/",
            "telegram" to "https://api.telegram.org/",
            "youtube" to "https://www.youtube.com/generate_204",
            "gemini" to "https://gemini.google.com/"
        )
        val completion = ExecutorCompletionService<HealthProbeResult>(healthProbeExecutor)
        endpoints.forEach { (group, endpoint) ->
            completion.submit(java.util.concurrent.Callable {
                HealthProbeResult(group, isHttpsEndpointReachable(endpoint))
            })
        }

        var internetReachable = false
        var telegramReachable = false
        var youtubeReachable = false
        var geminiReachable = false
        var completed = 0
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(5200)

        while (completed < endpoints.size && System.nanoTime() < deadline) {
            val remaining = deadline - System.nanoTime()
            val future = completion.poll(remaining, TimeUnit.NANOSECONDS) ?: break
            completed++
            val result = runCatching { future.get() }.getOrNull() ?: continue
            when (result.group) {
                "internet" -> internetReachable = internetReachable || result.reachable
                "telegram" -> telegramReachable = telegramReachable || result.reachable
                "youtube" -> youtubeReachable = youtubeReachable || result.reachable
                "gemini" -> geminiReachable = geminiReachable || result.reachable
            }
        }

        return TunnelHealth(
            internetReachable = internetReachable,
            telegramReachable = telegramReachable,
            youtubeReachable = youtubeReachable,
            geminiReachable = geminiReachable
        )
    }

    private fun isHttpsEndpointReachable(endpoint: String): Boolean {
        var connection: HttpsURLConnection? = null
        return try {
            connection = URL(endpoint).openConnection() as HttpsURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 2300
            connection.readTimeout = 2300
            connection.instanceFollowRedirects = true
            connection.useCaches = false
            connection.setRequestProperty("Cache-Control", "no-cache")
            connection.setRequestProperty("User-Agent", "NOVA-VPN-Health/0.8")
            val response = connection.responseCode
            response in 200..499
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }

    private fun requestAutomaticFailover(reason: String) {
        if (!failoverInProgress.compareAndSet(false, true)) return
        healthFailureStreak = 0
        publishState("SWITCHING", reason + " Ищем резерв без повторного запуска недавно отказавших узлов…")

        coreExecutor.execute {
            try {
                val orderedIndices = fallbackConfigs.indices
                    .filter { it != activeFallbackIndex }
                    .sortedBy { cooldownStore.remainingMs(fallbackConfigs[it]) }

                val eligibleIndices = orderedIndices.filter {
                    cooldownStore.remainingMs(fallbackConfigs[it]) <= 0L
                }

                if (eligibleIndices.isEmpty()) {
                    val earliestRetryMs = orderedIndices
                        .map { cooldownStore.remainingMs(fallbackConfigs[it]) }
                        .filter { it > 0L }
                        .minOrNull()
                    publishState(
                        "CONNECTED",
                        if (earliestRetryMs != null) {
                            "Резервные серверы временно на cooldown после ошибок. Текущий туннель сохранён; повторная проверка продолжится автоматически."
                        } else {
                            "Других резервных серверов нет. Текущий туннель сохранён."
                        }
                    )
                    Log.w(TAG, "Failover postponed: every alternative candidate is cooling down")
                    return@execute
                }

                var connected = false
                for (index in eligibleIndices) {
                    if (stopping.get()) break
                    val candidateName = fallbackNames.getOrNull(index)
                        ?: "резервный сервер " + (index + 1)
                    val candidateConfig = fallbackConfigs[index]

                    publishState(
                        "SWITCHING",
                        "Проверяем резерв " + (index + 1) + "/" + fallbackConfigs.size +
                            ": " + candidateName
                    )

                    val coreStarted = startCore(
                        candidateConfig,
                        lastStartId,
                        keepServiceOnFailure = true
                    )
                    if (!coreStarted) {
                        Log.w(TAG, "Fallback core rejected for " + candidateName + ": " + lastCoreFailure)
                        continue
                    }

                    // Do not accept a reserve just because its TUN was created.
                    // Confirm general Internet through the newly established tunnel first.
                    val candidateHealth = checkTunnelAndTelegram()
                    if (!candidateHealth.internetReachable) {
                        lastCoreFailure = "Ядро и TUN запущены, но общий доступ к интернету через резерв не подтвердился."
                        cooldownStore.markFailure(candidateConfig)
                        closeCoreInternal()
                        Log.w(TAG, "Fallback traffic validation failed for " + candidateName)
                        continue
                    }

                    cooldownStore.markSuccess(candidateConfig)
                    activeFallbackIndex = index
                    activeConfig = candidateConfig
                    lastServiceHealthSummary = ""
                    publishState(
                        "CONNECTED",
                        "NOVA переключилась на " + candidateName +
                            ". Интернет через туннель подтверждён. Telegram HTTPS=" +
                            candidateHealth.telegramReachable +
                            ", YouTube HTTPS=" + candidateHealth.youtubeReachable +
                            ", Gemini HTTPS=" + candidateHealth.geminiReachable +
                            "."
                    )
                    connected = true
                    break
                }

                if (!connected && !stopping.get()) {
                    publishState(
                        "ERROR",
                        "Резервные узлы не прошли запуск или проверку трафика. Последняя причина: " +
                            lastCoreFailure
                    )
                    mainHandler.post {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf(lastStartId)
                    }
                }
            } catch (error: Throwable) {
                lastCoreFailure = error.message ?: error.javaClass.simpleName
                Log.e(TAG, "Automatic failover failed", error)
                if (!stopping.get()) {
                    publishState("ERROR", "Ошибка автоматического переключения: " + lastCoreFailure)
                    mainHandler.post {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf(lastStartId)
                    }
                }
            } finally {
                failoverInProgress.set(false)
            }
        }
    }

    @Synchronized
    private fun setupLibbox() {
        if (setupCompleted.get()) return

        val workingDirectory = getExternalFilesDir(null) ?: filesDir
        workingDirectory.mkdirs()
        cacheDir.mkdirs()

        val options = SetupOptions().apply {
            basePath = filesDir.absolutePath
            workingPath = workingDirectory.absolutePath
            tempPath = cacheDir.absolutePath
            fixAndroidStack = true
            commandServerListenPort = 0
            commandServerSecret = ""
            logMaxLines = 2500L
            debug = BuildConfig.DEBUG
            crashReportSource = "NOVA-VPN"
            appVersion = BuildConfig.VERSION_CODE.toString()
            appMarketingVersion = BuildConfig.VERSION_NAME
            oomKillerEnabled = false
            oomKillerDisabled = true
            oomMemoryLimit = 0L
            powerReportEnabled = false
            platformMetadata = JSONObject()
                .put("os", "Android " + Build.VERSION.RELEASE)
                .put("sdk", Build.VERSION.SDK_INT)
                .put("manufacturer", Build.MANUFACTURER)
                .put("model", Build.MODEL)
                .toString()
        }

        Libbox.setup(options)
        setupCompleted.set(true)
    }

    private fun requestStop(startId: Int) {
        if (!stopping.compareAndSet(false, true)) return
        healthTask?.cancel(true)
        healthTask = null

        val effectiveStartId = if (startId > 0) startId else lastStartId
        publishState("DISCONNECTING", "Отключаем VPN…")
        coreExecutor.execute {
            closeCoreInternal()
            mainHandler.post {
                publishState("DISCONNECTED", "VPN полностью отключён")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(effectiveStartId)
            }
        }
    }

    @Synchronized
    private fun closeCoreInternal() {
        val server = commandServer
        commandServer = null

        if (server != null) {
            runCatching { server.closeService() }
                .onFailure { Log.w(TAG, "closeService: " + it.message) }
            runCatching { server.close() }
                .onFailure { Log.w(TAG, "close: " + it.message) }
        }

        runCatching { tunnelDescriptor?.close() }
            .onFailure { Log.w(TAG, "TUN close: " + it.message) }
        tunnelDescriptor = null
    }

    private fun publishState(state: String, message: String) {
        getSharedPreferences("nova_vpn_state", MODE_PRIVATE).edit()
            .putString(EXTRA_STATE, state)
            .putString(EXTRA_MESSAGE, message)
            .putLong("state_updated_at", System.currentTimeMillis())
            .apply()

        sendBroadcast(
            Intent(ACTION_STATE)
                .setPackage(packageName)
                .putExtra(EXTRA_STATE, state)
                .putExtra(EXTRA_MESSAGE, message)
        )

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        when (state) {
            "CONNECTED", "SWITCHING" ->
                notificationManager.notify(NOTIFICATION_ID, buildNotification(message))
            "DISCONNECTING", "DISCONNECTED", "ERROR" ->
                notificationManager.cancel(NOTIFICATION_ID)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL,
                "NOVA VPN",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Статус VPN-подключения"
                setShowBadge(false)
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            if (Build.VERSION.SDK_INT >= 23) {
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, NOTIFICATION_CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("NOVA VPN")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent): IBinder? = super.onBind(intent)

    override fun onRevoke() {
        requestStop(0)
        super.onRevoke()
    }

    override fun onDestroy() {
        stopping.set(true)
        healthTask?.cancel(true)
        healthTask = null
        healthExecutor.shutdownNow()
        healthProbeExecutor.shutdownNow()

        try {
            coreExecutor.submit {
                closeCoreInternal()
                synchronized(networkMonitorLock) {
                    val callback = defaultNetworkCallback
                    defaultNetworkCallback = null
                    if (callback != null) {
                        runCatching {
                            (getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager)
                                .unregisterNetworkCallback(callback)
                        }
                    }
                    defaultInterfaceListener = null
                    selectedUnderlyingNetwork = null
                }
            }.get(5, TimeUnit.SECONDS)
        } catch (error: Exception) {
            Log.w(TAG, "Timed out while closing sing-box core", error)
        } finally {
            coreExecutor.shutdownNow()
        }
        super.onDestroy()
    }

    // CommandServerHandler

    override fun serviceStop() {
        requestStop(0)
    }

    override fun serviceReload() {
        val config = activeConfig ?: return
        if (stopping.get()) return
        coreExecutor.execute {
            startCore(config, 0)
        }
    }

    override fun getSystemProxyStatus(): SystemProxyStatus =
        SystemProxyStatus().apply {
            available = false
            enabled = false
        }

    override fun setSystemProxyEnabled(enabled: Boolean) = Unit

    override fun triggerNativeCrash() {
        error("Native crash trigger is disabled in NOVA VPN")
    }

    override fun writeDebugMessage(message: String) {
        Log.d(TAG, message)
    }

    override fun connectSSHAgent(): Int = -1

    // PlatformInterface

    override fun localDNSTransport(): LocalDNSTransport? = null

    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

    override fun autoDetectInterfaceControl(fd: Int) {
        if (!protect(fd)) {
            val message = "Android не смог защитить исходящий сокет от VPN-петли (fd=" + fd + ")"
            Log.e(TAG, message)
            throw IllegalStateException(message)
        }
    }

    override fun openTun(options: TunOptions): Int {
        if (VpnService.prepare(this) != null) {
            error("Android не выдал разрешение VPN-службе")
        }
        refreshUnderlyingNetwork()
        val builder = Builder()
            .setSession("NOVA VPN")
            .setMtu(options.mtu.coerceIn(1280, 9000))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        val hasIPv4Address = addPrefixes(options.inet4Address, builder, true) > 0
        val hasIPv6Address = addPrefixes(options.inet6Address, builder, true) > 0

        if (options.autoRoute) {
            if (options.dnsMode.value != Libbox.DNSModeDisabled) {
                val dnsServers = options.dnsServerAddress
                while (dnsServers.hasNext()) {
                    val dnsServer = dnsServers.next()
                    if (dnsServer.isNotBlank()) builder.addDnsServer(dnsServer)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val ipv4Routes = options.inet4RouteAddress
                if (ipv4Routes.hasNext()) {
                    addPrefixes(ipv4Routes, builder, false)
                } else if (hasIPv4Address) {
                    builder.addRoute("0.0.0.0", 0)
                }

                val ipv6Routes = options.inet6RouteAddress
                if (ipv6Routes.hasNext()) {
                    addPrefixes(ipv6Routes, builder, false)
                } else if (hasIPv6Address) {
                    builder.addRoute("::", 0)
                }

                addExcludedRoutes(options.inet4RouteExcludeAddress, builder)
                addExcludedRoutes(options.inet6RouteExcludeAddress, builder)
            } else {
                addPrefixes(options.inet4RouteRange, builder, false)
                addPrefixes(options.inet6RouteRange, builder, false)
            }

            val includedPackages = options.includePackage
            while (includedPackages.hasNext()) {
                val packageName = includedPackages.next()
                try {
                    builder.addAllowedApplication(packageName)
                } catch (error: PackageManager.NameNotFoundException) {
                    Log.w(TAG, "Allowed package not found: " + packageName, error)
                }
            }

            val excludedPackages = options.excludePackage
            while (excludedPackages.hasNext()) {
                val packageName = excludedPackages.next()
                try {
                    builder.addDisallowedApplication(packageName)
                } catch (error: PackageManager.NameNotFoundException) {
                    Log.w(TAG, "Excluded package not found: " + packageName, error)
                }
            }
        }

        val descriptor = builder.establish()
            ?: error("Android не выдал TUN-интерфейс. Проверь разрешение VPN.")
        runCatching { tunnelDescriptor?.close() }
        tunnelDescriptor = descriptor
        return descriptor.fd
    }

    private fun addPrefixes(
        iterator: RoutePrefixIterator,
        builder: Builder,
        address: Boolean
    ): Int {
        var count = 0
        while (iterator.hasNext()) {
            val prefix = iterator.next()
            if (address) {
                builder.addAddress(prefix.address(), prefix.prefix())
            } else {
                builder.addRoute(prefix.address(), prefix.prefix())
            }
            count++
        }
        return count
    }

    private fun addExcludedRoutes(iterator: RoutePrefixIterator, builder: Builder) {
        while (iterator.hasNext()) {
            val prefix: RoutePrefix = iterator.next()
            val ipPrefix = IpPrefix(InetAddress.getByName(prefix.address()), prefix.prefix())
            builder.excludeRoute(ipPrefix)
        }
    }

    override fun findConnectionOwner(
        ipProtocol: Int,
        sourceAddress: String,
        sourcePort: Int,
        destinationAddress: String,
        destinationPort: Int
    ): ConnectionOwner {
        error("Process owner lookup is not configured")
    }

    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        synchronized(networkMonitorLock) {
            runCatching {
                defaultNetworkCallback?.let {
                    (getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager).unregisterNetworkCallback(it)
                }
            }
            defaultInterfaceListener = listener

            val manager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    refreshUnderlyingNetwork()
                }

                override fun onLost(network: android.net.Network) {
                    if (selectedUnderlyingNetwork == network) refreshUnderlyingNetwork()
                }

                override fun onCapabilitiesChanged(
                    network: android.net.Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    if (selectedUnderlyingNetwork == network ||
                        !networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                    ) {
                        refreshUnderlyingNetwork()
                    }
                }

                override fun onLinkPropertiesChanged(
                    network: android.net.Network,
                    linkProperties: android.net.LinkProperties
                ) {
                    if (selectedUnderlyingNetwork == network) {
                        updatePlatformDefaultInterface(network)
                    }
                }
            }
            defaultNetworkCallback = callback
            try {
                manager.registerDefaultNetworkCallback(callback)
            } catch (error: Exception) {
                defaultNetworkCallback = null
                Log.e(TAG, "Failed to register Android default-network callback", error)
            }
        }
        refreshUnderlyingNetwork()
    }

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        synchronized(networkMonitorLock) {
            if (defaultInterfaceListener === listener) {
                defaultInterfaceListener = null
                val callback = defaultNetworkCallback
                defaultNetworkCallback = null
                if (callback != null) {
                    runCatching {
                        (getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager)
                            .unregisterNetworkCallback(callback)
                    }.onFailure { Log.w(TAG, "Unregister network callback: " + it.message) }
                }
            }
        }
    }

    private fun findPhysicalUnderlyingNetwork(): android.net.Network? {
        val manager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        fun usable(network: android.net.Network): Boolean {
            val capabilities = manager.getNetworkCapabilities(network) ?: return false
            return !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        val active = manager.activeNetwork
        if (active != null && usable(active)) return active

        return manager.allNetworks
            .filter(::usable)
            .sortedWith(
                compareByDescending<android.net.Network> { network ->
                    manager.getNetworkCapabilities(network)
                        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
                }.thenByDescending { network ->
                    manager.getNetworkCapabilities(network)
                        ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                }
            )
            .firstOrNull()
    }

    private fun refreshUnderlyingNetwork() {
        val network = runCatching { findPhysicalUnderlyingNetwork() }
            .onFailure { Log.w(TAG, "Cannot resolve physical Android network", it) }
            .getOrNull()
        selectedUnderlyingNetwork = network

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            runCatching {
                setUnderlyingNetworks(network?.let { arrayOf(it) })
            }.onFailure { Log.w(TAG, "setUnderlyingNetworks failed", it) }
        }
        updatePlatformDefaultInterface(network)
    }

    private fun updatePlatformDefaultInterface(network: android.net.Network?) {
        val listener = defaultInterfaceListener ?: return
        if (network == null) {
            runCatching { listener.updateDefaultInterface("", -1, false, false) }
            return
        }

        val manager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val linkProperties = manager.getLinkProperties(network)
        val interfaceName = linkProperties?.interfaceName
        if (interfaceName.isNullOrBlank()) {
            runCatching { listener.updateDefaultInterface("", -1, false, false) }
            return
        }

        val interfaceIndex = runCatching {
            java.net.NetworkInterface.getByName(interfaceName)?.index ?: -1
        }.getOrDefault(-1)
        val capabilities = manager.getNetworkCapabilities(network)
        val metered = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false

        runCatching {
            listener.updateDefaultInterface(interfaceName, interfaceIndex, metered, false)
        }.onFailure { Log.w(TAG, "Failed to update sing-box default interface", it) }
    }

    override fun getInterfaces(): NetworkInterfaceIterator = object : NetworkInterfaceIterator {
        override fun hasNext(): Boolean = false
        override fun next(): NetworkInterface = throw NoSuchElementException("No exported interface objects in libbox 1.14.11")
    }

    override fun registerMyInterface(name: String) {
        ownTunInterfaceName = name
    }

    override fun underNetworkExtension(): Boolean = false

    override fun underAppStore(): Boolean = false

    override fun includeAllNetworks(): Boolean = false

    override fun readWIFIState(): WIFIState? = null

    override fun clearDNSCache() = Unit

    override fun sendNotification(notification: LibboxNotification) = Unit

    override fun cancelNotification(identifier: String, typeID: Int) = Unit

    override fun startNeighborMonitor(listener: NeighborUpdateListener) = Unit

    override fun closeNeighborMonitor(listener: NeighborUpdateListener) = Unit


    override fun usePlatformShell(): Boolean = false

    override fun checkPlatformShell() {
        error("Platform shell is disabled")
    }

    override fun openShellSession(
        user: PlatformUser,
        command: String,
        environ: StringIterator,
        term: String,
        rows: Int,
        cols: Int
    ): ShellSession {
        error("Platform shell is disabled")
    }

    override fun lookupUser(username: String): PlatformUser {
        error("Platform user lookup is disabled")
    }

    override fun lookupSFTPServer(): String {
        error("SFTP is disabled")
    }

    override fun readSystemSSHHostKey(): String {
        error("SSH host key access is disabled")
    }

    override fun tailscaleHostname(): String = "NOVA-Android"

    override fun usePlatformBridge(): Boolean = false

    override fun createBridge(options: BridgeOptions): BridgeSession {
        error("Platform bridge is disabled")
    }


    private object EmptyStringIterator : StringIterator {
        override fun hasNext(): Boolean = false
        override fun len(): Int = 0
        override fun next(): String = throw NoSuchElementException("Empty string iterator")
    }
}

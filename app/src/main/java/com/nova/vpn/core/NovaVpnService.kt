package com.nova.vpn.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.IpPrefix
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
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class NovaVpnService : VpnService(), PlatformInterface, CommandServerHandler {

    companion object {
        const val ACTION_START = "com.nova.vpn.action.START"
        const val ACTION_STOP = "com.nova.vpn.action.STOP"
        const val ACTION_STATE = "com.nova.vpn.action.STATE"
        const val EXTRA_CONFIG = "config"
        const val EXTRA_STATE = "state"
        const val EXTRA_MESSAGE = "message"

        private const val NOTIFICATION_CHANNEL = "nova_vpn_connection"
        private const val NOTIFICATION_ID = 4107
        private const val TAG = "NOVA-VPN"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val stopping = AtomicBoolean(false)
    private val setupCompleted = AtomicBoolean(false)

    private val coreExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "NovaVpnCore").apply { isDaemon = true }
    }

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
        activeConfig = config
        startForeground(NOTIFICATION_ID, buildNotification("Подключаемся к серверу…"))
        publishState("CONNECTING", "Запускаем защищённый туннель")

        coreExecutor.execute {
            startCore(config, startId)
        }
        return START_NOT_STICKY
    }

    private fun startCore(config: String, startId: Int) {
        try {
            closeCoreInternal()
            if (stopping.get()) return

            setupLibbox()
            Libbox.checkConfig(config)

            val server = checkNotNull(Libbox.newCommandServer(this, this)) {
                "Не удалось создать командный сервер sing-box"
            }
            commandServer = server
            server.start()

            val overrides = OverrideOptions().apply {
                autoRedirect = false
                includePackage = EmptyStringIterator
                excludePackage = EmptyStringIterator
            }
            server.startOrReloadService(config, overrides)

            if (!stopping.get() && commandServer === server) {
                publishState("VERIFYING", "Туннель запущен. Проверяем доступ в интернет…")
                val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(NOTIFICATION_ID, buildNotification("Проверяем соединение"))
            }
        } catch (error: Throwable) {
            Log.e(TAG, "VPN start failed", error)
            if (!stopping.get()) {
                stopping.set(true)
                closeCoreInternal()
                mainHandler.post {
                    publishState("ERROR", error.message ?: "Ошибка запуска sing-box")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }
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
            .apply()

        sendBroadcast(
            Intent(ACTION_STATE)
                .setPackage(packageName)
                .putExtra(EXTRA_STATE, state)
                .putExtra(EXTRA_MESSAGE, message)
        )

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        when (state) {
            "CONNECTED" -> notificationManager.notify(NOTIFICATION_ID, buildNotification(message))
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
        runCatching {
            coreExecutor.execute { closeCoreInternal() }
            coreExecutor.shutdown()
        }.onFailure { Log.w(TAG, "Shutdown core executor: " + it.message) }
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
            Log.w(TAG, "Failed to protect outbound socket fd=" + fd)
        }
    }

    override fun openTun(options: TunOptions): Int {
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

    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) = Unit

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) = Unit

    override fun getInterfaces(): NetworkInterfaceIterator = object : NetworkInterfaceIterator {
        override fun hasNext(): Boolean = false
        override fun next(): NetworkInterface = throw NoSuchElementException("No network interfaces")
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

    override fun registerMyInterface(name: String) = Unit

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

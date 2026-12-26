package com.nova.vpn.core

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SubscriptionRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : Worker(appContext, workerParams) {

    private data class Feed(val title: String, val url: String)
    private data class LoadedFeed(
        val feed: Feed,
        val profiles: List<ServerProfile>,
        val error: String? = null
    )

    companion object {
        const val WORK_NAME = "nova_subscription_refresh_hourly"
        private const val PREFS = "nova_vpn"
        private const val KEY_SUBSCRIPTION_URL = "subscription_url"
        private const val KEY_PROFILES = "profiles"
        private const val MAX_BYTES = 2_500_000
        private const val MAX_PROFILES = 1200
        private const val DEFAULT_SUBSCRIPTION =
            "https://raw.githubusercontent.com/novavpnfree/Nova-vpn/main/happ.txt"

        private val BUILT_IN_FEEDS = listOf(
            Feed("NOVA", DEFAULT_SUBSCRIPTION),
            Feed("Pizduk SUB", "https://raw.githubusercontent.com/PizdukMod/PizdukVPN/refs/heads/main/sub"),
            Feed("Pizduk WL", "https://raw.githubusercontent.com/PizdukMod/PizdukVPN/refs/heads/main/wl"),
            Feed("Pizduk WL AUTO", "https://raw.githubusercontent.com/PizdukMod/PizdukVPN/refs/heads/main/wl.auto"),
            Feed("Pizduk SUB AUTO", "https://raw.githubusercontent.com/PizdukMod/PizdukVPN/refs/heads/main/sub.auto"),
            Feed("VlessForu", "https://sub.vlessfo.ru/vlessforu/working_configs.txt")
        )
    }

    override fun doWork(): Result {
        val preferences = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val customUrl = preferences.getString(KEY_SUBSCRIPTION_URL, DEFAULT_SUBSCRIPTION)
            .orEmpty().trim()
        val feeds = (BUILT_IN_FEEDS + listOfNotNull(
            customUrl.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                ?.let { Feed("Доп. источник", it) }
        )).distinctBy { it.url.trim() }

        val executor = Executors.newFixedThreadPool(minOf(6, feeds.size).coerceAtLeast(1)) { runnable ->
            Thread(runnable, "NovaAutoSubscriptionRefresh").apply { isDaemon = true }
        }
        val completion = ExecutorCompletionService<LoadedFeed>(executor)
        val futures = feeds.map { feed ->
            completion.submit(Callable { loadFeed(feed) })
        }
        val loaded = mutableListOf<LoadedFeed>()

        try {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(50)
            var completed = 0
            while (completed < futures.size) {
                val remaining = deadline - System.nanoTime()
                if (remaining <= 0L) break
                val future = completion.poll(remaining, TimeUnit.NANOSECONDS) ?: break
                completed++
                runCatching { future.get() }.getOrNull()?.let(loaded::add)
            }
        } finally {
            futures.forEach { it.cancel(true) }
            executor.shutdownNow()
        }

        val successful = loaded.filter { it.error == null && it.profiles.isNotEmpty() }
        if (successful.isEmpty()) {
            // Do not replace the cached working list when all sources are temporarily down.
            return Result.retry()
        }

        val merged = mutableListOf<ServerProfile>()
        successful.forEach { result ->
            result.profiles.forEach { profile ->
                merged += profile.copy(name = result.feed.title + " · " + profile.name)
            }
        }

        // Retain cached nodes for a feed that temporarily failed while other feeds refreshed.
        val failedPrefixes = feeds
            .filter { feed -> successful.none { it.feed.url == feed.url } }
            .map { it.title + " ·" }
        if (failedPrefixes.isNotEmpty()) {
            runCatching {
                val old = JSONArray(preferences.getString(KEY_PROFILES, "[]") ?: "[]")
                for (index in 0 until old.length()) {
                    val item = old.optJSONObject(index) ?: continue
                    val name = item.optString("name")
                    if (failedPrefixes.any { name.startsWith(it) }) {
                        merged += ServerProfile(
                            name,
                            item.optString("protocol"),
                            item.optString("outbound")
                        )
                    }
                }
            }
        }

        val deduplicated = merged.distinctBy { identity(it.outboundJson) }.take(MAX_PROFILES)
        if (deduplicated.isEmpty()) return Result.retry()

        val saved = JSONArray()
        deduplicated.forEach { profile ->
            saved.put(
                JSONObject()
                    .put("name", profile.name)
                    .put("protocol", profile.protocol)
                    .put("outbound", profile.outboundJson)
            )
        }

        val failedCount = feeds.size - successful.size
        val summary = buildString {
            append("Автообновление: ")
            append(successful.size)
            append("/")
            append(feeds.size)
            append(" источников · ")
            append(deduplicated.size)
            append(" серверов")
            if (failedCount > 0) {
                append(" · ")
                append(failedCount)
                append(" источников временно недоступны; старые записи сохранены")
            }
        }

        preferences.edit()
            .putString(KEY_PROFILES, saved.toString())
            .putLong("last_auto_refresh", System.currentTimeMillis())
            .putInt("last_auto_refresh_count", deduplicated.size)
            .putString("last_auto_refresh_summary", summary)
            .apply()

        return Result.success()
    }

    private fun loadFeed(feed: Feed): LoadedFeed {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(feed.url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 18_000
                instanceFollowRedirects = true
                useCaches = false
                setRequestProperty("User-Agent", "NOVA-VPN-Android/0.8")
            }

            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP " + code)

            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var totalBytes = 0
            connection.inputStream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    totalBytes += read
                    if (totalBytes > MAX_BYTES) {
                        throw IllegalStateException("Подписка превышает лимит 2,5 МБ")
                    }
                    output.write(buffer, 0, read)
                }
            }

            val parsed = SubscriptionParser.parse(String(output.toByteArray(), Charsets.UTF_8))
            if (parsed.profiles.isEmpty()) {
                LoadedFeed(feed, emptyList(), "Поддерживаемые узлы не найдены")
            } else {
                LoadedFeed(feed, parsed.profiles)
            }
        } catch (error: Exception) {
            LoadedFeed(feed, emptyList(), error.message ?: "Ошибка загрузки")
        } finally {
            connection?.disconnect()
        }
    }

    private fun identity(outboundJson: String): String =
        runCatching {
            JSONObject(outboundJson).apply { remove("tag") }.toString()
        }.getOrDefault(outboundJson)
}

package com.nova.vpn.core

import android.content.Context
import java.security.MessageDigest

/**
 * Persistent per-node retry backoff.
 *
 * The profile itself is never stored here: only a one-way SHA-256 fingerprint is used
 * as the preference key. Repeatedly failing nodes are temporarily skipped to avoid
 * rapid A/B switching and repeated expensive core restarts.
 */
internal class ServerCooldownStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "nova_server_cooldowns",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun remainingMs(config: String, nowMs: Long = System.currentTimeMillis()): Long {
        val key = fingerprint(config)
        val until = preferences.getLong("until_$key", 0L)
        return (until - nowMs).coerceAtLeast(0L)
    }

    @Synchronized
    fun markFailure(config: String, nowMs: Long = System.currentTimeMillis()): Long {
        val key = fingerprint(config)
        val count = (preferences.getInt("failures_$key", 0) + 1).coerceAtMost(5)
        val cooldownMs = when (count) {
            1 -> 60_000L
            2 -> 3L * 60_000L
            3 -> 10L * 60_000L
            4 -> 30L * 60_000L
            else -> 60L * 60_000L
        }
        preferences.edit()
            .putInt("failures_$key", count)
            .putLong("until_$key", nowMs + cooldownMs)
            .apply()
        return cooldownMs
    }

    @Synchronized
    fun markSuccess(config: String) {
        val key = fingerprint(config)
        preferences.edit()
            .remove("failures_$key")
            .remove("until_$key")
            .apply()
    }

    private fun fingerprint(config: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(config.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }
}

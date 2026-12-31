package com.mizan.finance.data

import android.content.Context
import java.security.MessageDigest

/**
 * Persists the next permitted Fio request time without storing the API token.
 * The key is a one-way SHA-256 fingerprint, never the token itself.
 */
class FioRequestThrottleStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun reserveNextRequest(token: String, nowMillis: Long, intervalMillis: Long): Long =
        synchronized(RESERVATION_LOCK) {
            require(intervalMillis > 0)
            val fingerprint = MessageDigest.getInstance("SHA-256")
                .digest(token.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
            val key = "next_allowed_$fingerprint"
            val previousAllowedAt = preferences.getLong(key, 0L)
            val requestAt = maxOf(nowMillis, previousAllowedAt)
            val nextAllowedAt = requestAt + intervalMillis
            check(preferences.edit().putLong(key, nextAllowedAt).commit()) {
                "Could not persist the Fio request interval."
            }
            requestAt
        }

    companion object {
        private const val PREFERENCES = "mizan_fio_request_throttle"
        private val RESERVATION_LOCK = Any()
    }
}

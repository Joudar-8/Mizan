package com.mizan.finance.domain

import com.mizan.finance.data.FioTokenVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId
import java.security.MessageDigest
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FioApiException(message: String, val statusCode: Int? = null) : IOException(message)

/**
 * Read-only client for Fio's classic API Banking token interface.
 * This class only issues HTTPS GET requests; payment endpoints are intentionally absent.
 * Never log the URL: Fio's token is part of the URL path.
 */
class FioApiClient(
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val connectionFactory: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }
) {
    suspend fun fetchTransactions(
        token: String,
        fromDate: LocalDate,
        toDate: LocalDate
    ): FioApiStatement = withContext(Dispatchers.IO) {
        require(FioTokenVault.isValidToken(token)) { "Fio API token format is invalid." }
        require(!toDate.isBefore(fromDate)) { "The end date must not be before the start date." }

        waitForTokenInterval(token)
        val url = URL(
            "https://fioapi.fio.cz/v1/rest/periods/$token/$fromDate/$toDate/transactions.json"
        )
        val connection = connectionFactory(url)
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.useCaches = false
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Cache-Control", "no-store")

            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                val message = when (status) {
                    HttpURLConnection.HTTP_UNAUTHORIZED,
                    HttpURLConnection.HTTP_FORBIDDEN -> "Fio rejected access. Check that the token has account-monitoring permissions."
                    HttpURLConnection.HTTP_NOT_FOUND -> "Fio could not process this request. Check the token and selected date range."
                    HttpURLConnection.HTTP_CONFLICT -> "Fio allows only one request per token every 30 seconds. Wait briefly and try again."
                    HttpURLConnection.HTTP_INTERNAL_ERROR -> "The Fio token is invalid, expired or inactive. Check it in Fio Internetbanking."
                    413 -> "The selected date range contains too many transactions. Choose a shorter range."
                    422 -> "Fio requires additional authorisation for this history. Unlock older-than-90-day data in Fio Internetbanking, then try again."
                    in 500..599 -> "Fio is temporarily unavailable. Please try again later."
                    else -> "Fio request failed (HTTP $status). Check the token and date range."
                }
                throw FioApiException(message, status)
            }

            val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            try {
                FioApiResponseParser.parse(response, zone)
            } catch (error: Exception) {
                throw FioApiException("Fio returned data that Mizan could not safely read.")
            }
        } catch (error: FioApiException) {
            throw error
        } catch (error: Exception) {
            throw FioApiException("Could not reach Fio securely. Check your internet connection and try again.")
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun waitForTokenInterval(token: String) {
        val tokenFingerprint = MessageDigest.getInstance("SHA-256")
            .digest(token.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val waitMillis = requestMutex.withLock {
            val now = System.currentTimeMillis()
            val previous = lastRequestAt[tokenFingerprint]
            val scheduledAt = maxOf(now, (previous ?: (now - MIN_TOKEN_INTERVAL_MS)) + MIN_TOKEN_INTERVAL_MS)
            lastRequestAt[tokenFingerprint] = scheduledAt
            scheduledAt - now
        }
        if (waitMillis > 0) delay(waitMillis)
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val MIN_TOKEN_INTERVAL_MS = 30_000L
        private val requestMutex = Mutex()
        private val lastRequestAt = mutableMapOf<String, Long>()
    }
}

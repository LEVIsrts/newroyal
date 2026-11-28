package com.hazemdev.hazemtakl.core.network

import com.hazemdev.hazemtakl.core.constants.ApiConstants
import com.hazemdev.hazemtakl.core.errors.AppException
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.pow
import kotlin.random.Random

object NetworkClientFactory {
    fun createOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(ApiConstants.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(ApiConstants.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(ApiConstants.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }
}

object RetryExecutor {
    suspend fun <T> executeWithRetry(
        maxRetries: Int = ApiConstants.MAX_RETRIES,
        baseDelayMs: Long = 900L,
        block: suspend () -> T
    ): T {
        var lastError: AppException? = null
        for (attempt in 0..maxRetries) {
            try {
                return block()
            } catch (e: AppException) {
                lastError = e
                if (!e.isRetryable || attempt == maxRetries) throw e
                val backoffMs = if (e is AppException.RateLimitException && e.retryAfterSeconds != null) {
                    e.retryAfterSeconds * 1000L
                } else {
                    baseDelayMs * 2.0.pow(attempt.toDouble()).toLong()
                }
                val jitterMs = Random.nextLong(0, 400)
                delay(backoffMs + jitterMs)
            } catch (e: IOException) {
                val mapped = AppException.NetworkException()
                lastError = mapped
                if (attempt == maxRetries) throw mapped
                val backoffMs = baseDelayMs * 2.0.pow(attempt.toDouble()).toLong()
                val jitterMs = Random.nextLong(0, 400)
                delay(backoffMs + jitterMs)
            }
        }
        throw lastError ?: AppException.NetworkException()
    }

    fun mapStatusCode(statusCode: Int, retryAfterHeader: String? = null): AppException {
        return when (statusCode) {
            401 -> AppException.AuthException()
            403 -> AppException.ForbiddenException()
            429 -> {
                val secs = retryAfterHeader?.trim()?.toLongOrNull()
                AppException.RateLimitException(retryAfterSeconds = secs)
            }
            500, 502, 503, 504 -> AppException.ServerException(statusCode = statusCode)
            else -> AppException.NetworkException(statusCode = statusCode)
        }
    }
}

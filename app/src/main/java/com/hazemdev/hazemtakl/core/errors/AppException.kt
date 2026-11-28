package com.hazemdev.hazemtakl.core.errors

sealed class AppException(
    val messageAr: String,
    val messageEn: String,
    val statusCode: Int? = null,
    val isRetryable: Boolean = false
) : Exception(messageEn) {

    fun localizedMessage(langCode: String): String =
        if (langCode == "en") messageEn else messageAr

    class AuthException(
        messageAr: String = "رقم التسجيل أو كلمة المرور غير صحيحة، أو انتهت الجلسة.",
        messageEn: String = "Invalid credentials or expired session.",
        statusCode: Int? = 401
    ) : AppException(messageAr, messageEn, statusCode, isRetryable = false)

    class ForbiddenException(
        messageAr: String = "تم رفض الوصول من خادم الجامعة (403).",
        messageEn: String = "Access forbidden by official platform (403).",
        statusCode: Int? = 403
    ) : AppException(messageAr, messageEn, statusCode, isRetryable = false)

    class RateLimitException(
        val retryAfterSeconds: Long? = null,
        messageAr: String = "تم تجاوز حد الطلبات المسموح به، يرجى المحاولة لاحقاً.",
        messageEn: String = "Rate limit exceeded (429). Please retry later.",
        statusCode: Int? = 429
    ) : AppException(messageAr, messageEn, statusCode, isRetryable = true)

    class ServerException(
        messageAr: String = "خادم PROGRES أو ONOU غير متاح مؤقتاً.",
        messageEn: String = "Official server temporarily unavailable.",
        statusCode: Int? = 503
    ) : AppException(messageAr, messageEn, statusCode, isRetryable = true)

    class NetworkException(
        messageAr: String = "تعذر الاتصال بالإنترنت أو بخادم الجامعة.",
        messageEn: String = "Network connection or DNS failure.",
        statusCode: Int? = null
    ) : AppException(messageAr, messageEn, statusCode, isRetryable = true)

    class NoInternetException(
        messageAr: String = "لا يوجد اتصال بالإنترنت حالياً.",
        messageEn: String = "No internet connection available."
    ) : AppException(messageAr, messageEn, null, isRetryable = true)

    class ValidationException(
        messageAr: String,
        messageEn: String,
        statusCode: Int? = null
    ) : AppException(messageAr, messageEn, statusCode, isRetryable = false)
}

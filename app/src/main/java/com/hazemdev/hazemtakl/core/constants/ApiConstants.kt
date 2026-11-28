package com.hazemdev.hazemtakl.core.constants

object ApiConstants {
    const val APP_NAME = "hazemtakl"

    // Official hosts (direct device -> platform communication, zero intermediary server)
    const val PROGRES_BASE_URL = "https://progres.mesrs.dz/api"
    const val ONOU_BASE_URL = "https://gs-api.onou.dz/api"

    // Verified PROGRES endpoints
    const val AUTH_ENDPOINT = "/authentication/v1/"
    const val STUDENT_INDIVIDU_ENDPOINT = "/infos/bac/{uuid}/individu"
    const val STUDENT_DIAS_ENDPOINT = "/infos/bac/{uuid}/dias"

    // Verified ONOU Dining endpoints (unchanged contract)
    const val ONOU_LOGIN_ENDPOINT = "/loginpwebetu"
    const val ONOU_RESERVATIONS_ENDPOINT = "/meal-reservations/student"
    const val ONOU_RESERVE_MEAL_ENDPOINT = "/reservemeal"

    // Extended ONOU Dining endpoints (per HAZEM ROYAL OpenAPI specification)
    const val ONOU_LOCATIONS_ENDPOINT = "/locations"
    const val ONOU_ELIGIBLE_LOCATIONS_ENDPOINT = "/students/{uuid}/eligible-locations"
    const val ONOU_CANCEL_RESERVATION_ENDPOINT = "/meal-reservations/{reservationId}"

    // Required User-Agent headers
    const val PROGRES_USER_AGENT =
        "WebEtu/2.1.4 (Linux; Android 13; Build/TP1A.220624.014)"
    const val ONOU_USER_AGENT = "okhttp/4.12.0"

    // ONOU request signing key (observed in Webetu Android client)
    const val ONOU_SIGNING_KEY = "pUzHUW2WX54uCzhO8JC2eQ6g1Ol21upw"

    // Timezone
    const val ALGERIA_TIMEZONE = "Africa/Algiers"

    // Network timeouts & retry policy
    const val CONNECT_TIMEOUT_SECONDS = 20L
    const val READ_TIMEOUT_SECONDS = 25L
    const val WRITE_TIMEOUT_SECONDS = 20L
    const val MAX_RETRIES = 3

    // Background WorkManager & Notification constants
    const val PERIODIC_WORK_NAME = "hazemtakl_periodic_sync"
    const val NOTIFICATION_CHANNEL_ID = "hazemtakl_reservations"
    const val NOTIFICATION_CHANNEL_NAME = "حجوزات الإطعام الجامعي"
    const val NOTIFICATION_CHANNEL_DESC = "إشعارات تأكيد حجز الوجبات التلقائي واليدوي"

    const val NOTIFICATION_ID_SUCCESS = 1001
    const val NOTIFICATION_ID_PARTIAL = 1002
    const val NOTIFICATION_ID_FAILURE = 1003
}

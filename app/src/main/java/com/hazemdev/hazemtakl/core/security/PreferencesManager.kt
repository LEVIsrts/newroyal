package com.hazemdev.hazemtakl.core.security

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PreferencesManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _localeCode = MutableStateFlow(loadLocaleCode())
    val localeCode: StateFlow<String> = _localeCode.asStateFlow()

    private val _biometricLockEnabled = MutableStateFlow(loadBiometricLockEnabled())
    val biometricLockEnabled: StateFlow<Boolean> = _biometricLockEnabled.asStateFlow()

    private fun loadLocaleCode(): String {
        val code = prefs.getString(KEY_LOCALE_CODE, "ar")
        return if (code == "en" || code == "ar") code else "ar"
    }

    private fun loadBiometricLockEnabled(): Boolean =
        prefs.getBoolean(KEY_BIOMETRIC_LOCK, false)

    fun setLocaleCode(code: String) {
        val sanitized = if (code == "en") "en" else "ar"
        prefs.edit().putString(KEY_LOCALE_CODE, sanitized).apply()
        _localeCode.value = sanitized
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, enabled).apply()
        _biometricLockEnabled.value = enabled
    }

    fun getWorkerLockUntilMs(): Long = prefs.getLong(KEY_WORKER_LOCK_UNTIL, 0L)

    fun setWorkerLockUntilMs(untilMs: Long) {
        prefs.edit().putLong(KEY_WORKER_LOCK_UNTIL, untilMs).apply()
    }

    fun clearWorkerLock() {
        prefs.edit().remove(KEY_WORKER_LOCK_UNTIL).apply()
    }

    companion object {
        private const val PREFS_NAME = "hazem_royal_prefs"
        private const val KEY_LOCALE_CODE = "hz_locale_code"
        private const val KEY_BIOMETRIC_LOCK = "hz_biometric_lock"
        private const val KEY_WORKER_LOCK_UNTIL = "hazemtakl_worker_lock_until"
    }
}

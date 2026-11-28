package com.hazemdev.hazemtakl.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hazemdev.hazemtakl.background.SchedulerContract
import com.hazemdev.hazemtakl.core.errors.AppException
import com.hazemdev.hazemtakl.data.repository.ReservationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object Unauthenticated : AuthSessionState
    data object Authenticated : AuthSessionState
}

data class AuthUiState(
    val sessionState: AuthSessionState = AuthSessionState.Loading,
    val isSubmitting: Boolean = false,
    val errorException: AppException? = null,
    val genericError: String? = null
)

class AuthViewModel(
    private val repository: ReservationRepository,
    private val schedulerService: SchedulerContract
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val active = runCatching { repository.hasActiveSession() }.getOrDefault(false)
            _uiState.update {
                it.copy(
                    sessionState = if (active) {
                        AuthSessionState.Authenticated
                    } else {
                        AuthSessionState.Unauthenticated
                    }
                )
            }
        }
    }

    fun login(matricule: String, password: String) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorException = null, genericError = null) }
            try {
                repository.login(matricule, password)
                _uiState.update {
                    it.copy(
                        sessionState = AuthSessionState.Authenticated,
                        isSubmitting = false
                    )
                }
            } catch (e: AppException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorException = e,
                        genericError = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorException = null,
                        genericError = e.localizedMessage ?: "Authentication error"
                    )
                }
            }
        }
    }

    fun logout(clearAll: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            runCatching {
                schedulerService.cancelPeriodicSync()
                repository.logout(clearAll = clearAll)
            }
            _uiState.update {
                AuthUiState(
                    sessionState = AuthSessionState.Unauthenticated,
                    isSubmitting = false
                )
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorException = null, genericError = null) }
    }

    class Factory(
        private val repository: ReservationRepository,
        private val schedulerService: SchedulerContract
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(repository, schedulerService) as T
        }
    }
}

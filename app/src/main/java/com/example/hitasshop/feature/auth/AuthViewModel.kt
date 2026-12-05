package com.example.hitasshop.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

interface AuthGateway {
    suspend fun signIn(email: String, password: String): Result<Unit>
    fun isSignedIn(): Boolean
    fun signOut()
}

sealed interface AuthState {
    data object Idle : AuthState
    data object Loading : AuthState
    data object SignedIn : AuthState
    data class Error(val message: String) : AuthState
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val gateway: AuthGateway,
) : ViewModel() {
    private val _state = MutableStateFlow<AuthState>(
        if (gateway.isSignedIn()) AuthState.SignedIn else AuthState.Idle
    )
    val state: StateFlow<AuthState> = _state.asStateFlow()

    fun signIn(email: String, password: String) {
        val trimmed = email.trim()
        if (trimmed.isEmpty() || password.isEmpty()) {
            _state.value = AuthState.Error("Vui lòng nhập email và mật khẩu")
            return
        }
        _state.value = AuthState.Loading
        viewModelScope.launch {
            _state.value = gateway.signIn(trimmed, password).fold(
                onSuccess = { AuthState.SignedIn },
                onFailure = { AuthState.Error(it.message ?: "Đăng nhập thất bại") },
            )
        }
    }

    fun signOut() {
        gateway.signOut()
        _state.value = AuthState.Idle
    }
}

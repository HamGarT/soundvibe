package com.hamgar.soundvibe.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamgar.soundvibe.data.remote.auth.AuthError
import com.hamgar.soundvibe.data.remote.auth.AuthException
import com.hamgar.soundvibe.domain.usecase.auth.LoginUseCase
import com.hamgar.soundvibe.domain.usecase.auth.RegisterUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AuthViewModel(
    private val login: LoginUseCase,
    private val register: RegisterUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onReasonChange(reason: AuthReason) {
        _uiState.update { it.copy(reason = reason) }
    }

    fun onUsernameChange(value: String) {
        // The handle is shown as "@hamer" everywhere, so people type it back with the @. It is
        // dropped here rather than at submit time, so the field shows what will actually be
        // registered instead of silently disagreeing with it.
        _uiState.update { it.copy(username = value.removePrefix("@"), error = null) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, error = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, error = null) }
    }

    /** Switches between signing in and registering, keeping whatever was already typed. */
    fun onModeToggle() {
        _uiState.update {
            it.copy(
                mode = if (it.isRegistering) AuthMode.SignIn else AuthMode.Register,
                error = null,
                fieldErrors = emptyMap(),
            )
        }
    }

    fun onSubmit() {
        val current = _uiState.value
        if (!current.canSubmit) return

        _uiState.update { it.copy(isSubmitting = true, error = null, fieldErrors = emptyMap()) }

        viewModelScope.launch {
            try {
                if (current.isRegistering) {
                    register(current.username, current.email, current.password)
                } else {
                    login(current.email, current.password)
                }
                // The password is dropped as soon as it is no longer needed rather than left
                // sitting in state for the lifetime of the view model.
                _uiState.update { it.copy(isSubmitting = false, password = "", isDone = true) }
            } catch (e: AuthException) {
                _uiState.update { state ->
                    state.copy(
                        isSubmitting = false,
                        error = e.error.userMessage(state.isRegistering),
                        fieldErrors = (e.error as? AuthError.Invalid)?.fields.orEmpty(),
                    )
                }
            }
        }
    }
}

/**
 * Turns a failure into something worth reading.
 *
 * Server messages are written for whoever is reading the logs, so the cases a user can act on
 * get their own wording; the rest fall back to the server's text, which at least says
 * something specific about what it disliked.
 */
private fun AuthError.userMessage(isRegistering: Boolean): String = when (this) {
    is AuthError.Rejected ->
        if (isRegistering) "Couldn't create that account. Check your details and try again."
        else "That email and password don't match an account."

    is AuthError.Conflict -> message.ifBlank { "That handle or email is already taken." }

    is AuthError.Invalid -> message.ifBlank { "Some details need fixing." }

    // Worth separating from a rejection: nothing the user typed is wrong, and retrying later
    // is the right advice rather than re-checking their password.
    is AuthError.Unavailable -> "Couldn't reach SoundVibe. Check your connection and try again."
}

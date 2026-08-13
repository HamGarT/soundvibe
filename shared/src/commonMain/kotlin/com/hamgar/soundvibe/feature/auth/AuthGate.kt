package com.hamgar.soundvibe.feature.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamgar.soundvibe.domain.model.AuthState
import com.hamgar.soundvibe.domain.usecase.auth.ObserveAuthStateUseCase
import org.koin.compose.koinInject

/**
 * Shows [content] only to a signed-in user, and otherwise puts [AuthScreen] in its place.
 *
 * The gate exists so the three places that need an account — Friends, adding a friend,
 * broadcasting — cannot each grow their own slightly different check. Everything else in
 * SoundVibe works signed out and never goes near this.
 *
 * Wrapping rather than redirecting is deliberate: with a one-level back stack, sending the
 * user to a login *route* would mean remembering where they came from and where to put them
 * afterwards. Here the destination is already correct — signing in simply reveals it.
 */
@Composable
fun AuthGate(
    reason: AuthReason,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val observeAuthState: ObserveAuthStateUseCase = koinInject()
    val authState by observeAuthState().collectAsStateWithLifecycle()

    when (authState) {
        // Stored credentials have not been read yet. Rendering the sign-in screen here would
        // flash a login prompt at users who are signed in, every cold start — which is exactly
        // why AuthState has a third value instead of defaulting to SignedOut.
        is AuthState.Unknown -> Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        is AuthState.SignedOut -> AuthScreen(
            reason = reason,
            // Nothing to do: the state flow flips to SignedIn and this recomposes onto the
            // content the user was reaching for in the first place.
            onSignedIn = {},
            onDismiss = onDismiss,
            // Carries the caller's window insets. Without it the sign-in form would draw
            // under the status bar, since the gated screens are the ones that normally apply
            // that padding themselves.
            modifier = modifier,
        )

        is AuthState.SignedIn -> content()
    }
}

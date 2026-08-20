package com.hamgar.soundvibe.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.hamgar.soundvibe.core.designsystem.component.EyeGlyph
import com.hamgar.soundvibe.core.designsystem.theme.SoundvibeColors
import org.koin.compose.viewmodel.koinViewModel

private val PageMargin = 22.dp

/**
 * Signing in, reached only when something actually needs an account.
 *
 * SoundVibe plays your own files without one, so this is never the first thing anybody sees —
 * it interrupts adding a friend, or opening Friends, or starting a broadcast. That is why it
 * leads with [AuthReason.explanation] instead of a bare "Sign in": the user did not come here
 * to make an account, and deserves to be told what it buys them.
 *
 * Sign-in and registration share one screen because they differ by a single field. Two screens
 * with a navigation step between them would be more code and more taps for the same thing.
 */
@Composable
fun AuthScreen(
    reason: AuthReason,
    onSignedIn: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(reason) { viewModel.onReasonChange(reason) }
    LaunchedEffect(state.isDone) { if (state.isDone) onSignedIn() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageMargin, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = if (state.isRegistering) "Create your account" else "Welcome back",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = SoundvibeColors.TextPrimary,
        )

        Text(
            text = state.reason.explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = SoundvibeColors.TextSecondary,
        )

        if (state.isRegistering) {
            OutlinedTextField(
                value = state.username,
                onValueChange = viewModel::onUsernameChange,
                label = { Text("Handle") },
                // Shown as a prefix rather than typed, so the stored username never picks up a
                // stray @ and two people cannot register "hamer" and "@hamer" as different
                // accounts.
                prefix = { Text("@") },
                supportingText = {
                    Text(
                        text = state.fieldErrors["username"]
                            ?: "This is how friends add you. It can't be changed later.",
                    )
                },
                isError = state.fieldErrors.containsKey("username"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        OutlinedTextField(
            value = state.email,
            onValueChange = viewModel::onEmailChange,
            label = { Text("Email") },
            supportingText = state.fieldErrors["email"]?.let { { Text(it) } },
            isError = state.fieldErrors.containsKey("email"),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        // Kept here rather than in AuthUiState: revealing the password is about this screen
        // being on the phone right now, not about the sign-in the view model is conducting,
        // and it should not survive the field being emptied by a failed attempt.
        var passwordVisible by remember { mutableStateOf(false) }

        OutlinedTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = { Text("Password") },
            supportingText = state.fieldErrors["password"]?.let { { Text(it) } },
            isError = state.fieldErrors.containsKey("password"),
            singleLine = true,
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                Box(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { passwordVisible = !passwordVisible }
                        .semantics {
                            contentDescription =
                                if (passwordVisible) "Hide password" else "Show password"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    EyeGlyph(hidden = !passwordVisible, size = 20.dp)
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        state.error?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            onClick = viewModel::onSubmit,
            enabled = state.canSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            if (state.isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(if (state.isRegistering) "Create account" else "Sign in")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (state.isRegistering) "Already have an account?" else "New here?",
                style = MaterialTheme.typography.bodyMedium,
                color = SoundvibeColors.TextMuted,
            )
            TextButton(onClick = viewModel::onModeToggle, enabled = !state.isSubmitting) {
                Text(if (state.isRegistering) "Sign in" else "Create one")
            }
        }

        // Backing out has to stay available: everything except the social features works
        // perfectly well without an account, and trapping people here would be a lie about
        // that.
        TextButton(
            onClick = onDismiss,
            enabled = !state.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Not now", color = SoundvibeColors.TextMuted)
        }
    }
}

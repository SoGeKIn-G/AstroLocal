package com.astrolocal.app.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.astrolocal.app.ui.common.StarField
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.data.auth.AuthBackend

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalContext.current

    LaunchedEffect(state.authenticated) {
        if (state.authenticated) onAuthenticated()
    }

    // Restoring the session reads from disk. Showing the form first and then yanking it away
    // would flash the login screen at every returning user, so we hold on a splash instead.
    if (state.checkingSession || state.authenticated) {
        Splash()
        return
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(AstroColors.HeroGradient),
    ) {
        StarField(Modifier.fillMaxSize(), starCount = 80)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.height(56.dp))
            Logo()
            Spacer(Modifier.height(18.dp))

            Text(
                "Nakshatra",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = AstroColors.TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Your sky, read on your device",
                style = MaterialTheme.typography.bodyMedium,
                color = AstroColors.TextSecondary,
            )

            Spacer(Modifier.height(34.dp))
            ModeToggle(state.isSignUp, viewModel::setSignUp)
            Spacer(Modifier.height(18.dp))

            AnimatedVisibility(
                visible = state.isSignUp,
                enter = fadeIn() + slideInVertically(),
            ) {
                Column {
                    Field(state.name, viewModel::onNameChange, "Full name", KeyboardType.Text)
                    Spacer(Modifier.height(11.dp))
                }
            }

            Field(state.email, viewModel::onEmailChange, "Email", KeyboardType.Email)
            Spacer(Modifier.height(11.dp))
            Field(
                state.password,
                viewModel::onPasswordChange,
                "Password",
                KeyboardType.Password,
                isPassword = true,
            )

            if (!state.isSignUp && state.backend == AuthBackend.FIREBASE) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = viewModel::forgotPassword) {
                        Text(
                            "Forgot password?",
                            style = MaterialTheme.typography.labelMedium,
                            color = AstroColors.AccentSoft,
                        )
                    }
                }
            }

            state.error?.let {
                Spacer(Modifier.height(10.dp))
                Text(
                    it,
                    color = AstroColors.Rose,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
            state.notice?.let {
                Spacer(Modifier.height(10.dp))
                Text(
                    it,
                    color = AstroColors.Benefic,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(22.dp))

            Button(
                onClick = viewModel::submit,
                enabled = !state.loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AstroColors.Gold,
                    contentColor = Color(0xFF1A1200),
                ),
            ) {
                Text(
                    when {
                        state.loading -> "Please wait…"
                        state.isSignUp -> "Create account"
                        else -> "Sign in"
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                )
            }

            // Only offered when Firebase is configured with a web client id — showing a
            // Google button that cannot work is worse than not showing one.
            if (state.googleAvailable) {
                Spacer(Modifier.height(16.dp))
                DividerWithText("or")
                Spacer(Modifier.height(16.dp))
                GoogleButton(
                    enabled = !state.loading,
                    onClick = { viewModel.signInWithGoogle(activity) },
                )
            }

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = viewModel::continueWithoutAccount) {
                Text("Continue without an account", color = AstroColors.TextSecondary)
            }

            Spacer(Modifier.height(14.dp))

            // Users assume "sign up" means a cloud account. When it does not, say so.
            Text(
                when (state.backend) {
                    AuthBackend.LOCAL ->
                        "Your account stays on this phone. Charts never leave the device — " +
                            "but there is no sync and no password recovery."
                    AuthBackend.FIREBASE ->
                        "Your login is a cloud account. Birth details and charts still stay " +
                            "on this device."
                },
                style = MaterialTheme.typography.labelSmall,
                color = AstroColors.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun Splash() {
    Box(
        Modifier
            .fillMaxSize()
            .background(AstroColors.HeroGradient),
        contentAlignment = Alignment.Center,
    ) {
        StarField(Modifier.fillMaxSize(), starCount = 60)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Logo()
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator(
                Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = AstroColors.Gold,
            )
        }
    }
}

@Composable
private fun Logo() {
    val transition = rememberInfiniteTransition(label = "logo")
    val angle by transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(30000, easing = LinearEasing)),
        label = "spin",
    )
    val pulse by transition.animateFloat(
        0.95f, 1.05f,
        infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse",
    )

    Text(
        "✦",
        fontSize = 72.sp,
        color = AstroColors.Gold,
        modifier = Modifier
            .rotate(angle)
            .scale(pulse),
    )
}

@Composable
private fun ModeToggle(isSignUp: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(AstroColors.SurfaceGlass)
            .padding(4.dp),
    ) {
        listOf(false to "Sign in", true to "Sign up").forEach { (mode, label) ->
            val selected = mode == isSignUp
            val alpha by animateFloatAsState(if (selected) 1f else 0f, label = "toggle")

            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AstroColors.Gold.copy(alpha = alpha * 0.16f))
                    .clickable { onChange(mode) }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (selected) AstroColors.Gold else AstroColors.TextSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType,
    isPassword: Boolean = false,
) {
    var visible by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (isPassword && !visible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        trailingIcon = if (isPassword) {
            {
                TextButton(onClick = { visible = !visible }) {
                    Text(
                        if (visible) "Hide" else "Show",
                        style = MaterialTheme.typography.labelSmall,
                        color = AstroColors.Gold,
                    )
                }
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        shape = RoundedCornerShape(13.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = AstroColors.SurfaceElevated,
            unfocusedContainerColor = AstroColors.Surface.copy(alpha = 0.7f),
            focusedBorderColor = AstroColors.Gold,
            unfocusedBorderColor = AstroColors.Hairline,
            focusedLabelColor = AstroColors.Gold,
            unfocusedLabelColor = AstroColors.Muted,
            focusedTextColor = AstroColors.TextPrimary,
            unfocusedTextColor = AstroColors.TextPrimary,
            cursorColor = AstroColors.Gold,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun DividerWithText(text: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = AstroColors.Hairline)
        Text(
            text,
            Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.labelSmall,
            color = AstroColors.Muted,
        )
        HorizontalDivider(Modifier.weight(1f), color = AstroColors.Hairline)
    }
}

@Composable
private fun GoogleButton(enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AstroColors.Hairline),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
            containerColor = AstroColors.SurfaceElevated,
            contentColor = AstroColors.TextPrimary,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Google's mark drawn from its four brand colours rather than shipping an asset.
            Text("G", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4285F4))
            Text("o", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEA4335))
            Text("o", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFBBC05))
            Text("g", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4285F4))
            Text("l", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFF34A853))
            Text("e", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFFEA4335))
            Spacer(Modifier.width(10.dp))
            Text("Continue with Google", fontWeight = FontWeight.Medium)
        }
    }
}

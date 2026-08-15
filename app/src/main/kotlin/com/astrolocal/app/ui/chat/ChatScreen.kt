package com.astrolocal.app.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.astrolocal.app.ui.theme.AstroColors

/**
 * Chat with the chart.
 *
 * Every answer carries a "based on" disclosure listing the computed factors behind it. That
 * is the difference between this and a chatbot that sounds authoritative about nothing —
 * the user can always open the reasoning and see the houses and dashas it came from.
 */
@Composable
fun ChatScreen(viewModel: ChatViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.text) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        ChatHeader(state.usingOnDeviceModel)

        if (!state.ready) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(
                    "Add your birth details first, then we can talk.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Column
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.messages, key = { it.id }) { message ->
                MessageBubble(message)
            }
            if (state.thinking && state.messages.lastOrNull()?.text.isNullOrEmpty()) {
                item { TypingIndicator() }
            }
        }

        if (state.suggestions.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.suggestions.forEach { suggestion ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(AstroColors.SurfaceGlass)
                            .clickable { viewModel.send(suggestion) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            suggestion,
                            style = MaterialTheme.typography.labelLarge,
                            color = AstroColors.GoldSoft,
                        )
                    }
                }
            }
        }

        Composer(
            value = state.input,
            onValueChange = viewModel::onInputChange,
            onSend = { viewModel.send() },
            enabled = !state.thinking,
        )
    }
}

@Composable
private fun ChatHeader(onDevice: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(AstroColors.HeroGradient)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(AstroColors.GoldGradient),
                contentAlignment = Alignment.Center,
            ) {
                Text("✦", fontSize = 22.sp, color = Color(0xFF1A1200))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Ask Nakshatra",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    if (onDevice) "On-device model · private" else "Chart engine · private",
                    style = MaterialTheme.typography.labelSmall,
                    color = AstroColors.Teal,
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    var showSignals by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start,
    ) {
        AnimatedVisibility(visible = true, enter = fadeIn() + slideInVertically()) {
            Box(
                Modifier
                    .widthIn(max = 300.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (message.fromUser) 18.dp else 4.dp,
                            bottomEnd = if (message.fromUser) 4.dp else 18.dp,
                        ),
                    )
                    .background(
                        if (message.fromUser) {
                            AstroColors.AccentGradient
                        } else {
                            androidx.compose.ui.graphics.SolidColor(AstroColors.SurfaceElevated)
                        },
                    )
                    .padding(horizontal = 15.dp, vertical = 11.dp),
            ) {
                Text(
                    message.text.ifEmpty { "…" },
                    color = if (message.fromUser) Color.White else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        if (!message.fromUser && message.signals.isNotEmpty()) {
            Text(
                if (showSignals) "Hide reasoning" else "Based on ${message.signals.size} chart factors",
                style = MaterialTheme.typography.labelSmall,
                color = AstroColors.Muted,
                modifier = Modifier
                    .padding(top = 5.dp, start = 4.dp)
                    .clickable { showSignals = !showSignals },
            )

            AnimatedVisibility(visible = showSignals) {
                Column(
                    Modifier
                        .padding(top = 6.dp)
                        .widthIn(max = 320.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AstroColors.Surface)
                        .padding(12.dp),
                ) {
                    message.signals.forEachIndexed { index, signal ->
                        Text(
                            "• ${signal.description}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (index < message.signals.lastIndex) Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TypingIndicator() {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(AstroColors.SurfaceElevated)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(600, delayMillis = index * 160, easing = LinearEasing),
                    RepeatMode.Reverse,
                ),
                label = "dot$index",
            )
            Box(
                Modifier
                    .size(7.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(AstroColors.GoldSoft),
            )
        }
    }
}

@Composable
private fun Composer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    enabled: Boolean,
) {
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text("Ask about your chart…") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = AstroColors.SurfaceElevated,
                    unfocusedContainerColor = AstroColors.SurfaceElevated,
                    focusedBorderColor = AstroColors.Accent,
                    unfocusedBorderColor = Color.Transparent,
                ),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (enabled) AstroColors.GoldGradient else androidx.compose.ui.graphics.SolidColor(AstroColors.SurfaceGlass))
                    .clickable(enabled = enabled && value.isNotBlank()) { onSend() },
                contentAlignment = Alignment.Center,
            ) {
                Text("➤", fontSize = 18.sp, color = Color(0xFF1A1200))
            }
        }
    }
}

/*
 * Copyright (C) 2026 Shubham Panchal
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.shubham0204.smollmandroid.ui.screens.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import compose.icons.FeatherIcons
import compose.icons.feathericons.Mic
import io.shubham0204.smollmandroid.R
import io.shubham0204.smollmandroid.ui.theme.SmolLMAndroidTheme
import kotlin.math.PI
import kotlin.math.sin

/**
 * Animated microphone toggle button for on-device ASR.
 *
 * When idle, renders a muted circular mic button. When [isRecording] is true, transitions to a
 * vibrant recording indicator with dual concentric pulsing sonar rings and an animated equalizer
 * waveform inside the button.
 */
@Composable
fun ASRVoiceControls(
    isRecording: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = MaterialTheme.colorScheme.error
    val idleContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val activeContentColor = MaterialTheme.colorScheme.onError
    val idleContentColor = MaterialTheme.colorScheme.onSurfaceVariant

    val containerColor by
        animateColorAsState(
            targetValue = if (isRecording) activeColor else idleContainerColor,
            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
            label = "asr_btn_container_color",
        )
    val contentColor by
        animateColorAsState(
            targetValue = if (isRecording) activeContentColor else idleContentColor,
            animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
            label = "asr_btn_content_color",
        )
    val buttonScale by
        animateFloatAsState(
            targetValue = if (isRecording) 1.06f else 1f,
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            label = "asr_btn_scale",
        )

    val pulseProgressState =
        if (isRecording) {
            val infiniteTransition = rememberInfiniteTransition(label = "asr_sonar_pulse")
            infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 1500, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                label = "asr_sonar_progress",
            )
        } else {
            null
        }

    val description =
        if (isRecording) {
            "Stop Audio Transcription"
        } else {
            "Start Audio Transcription"
        }

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier.size(48.dp).drawBehind {
                val progress = pulseProgressState?.value ?: return@drawBehind
                val baseRadius = size.minDimension * 0.42f
                // Draw two staggered concentric sonar rings
                for (ringIndex in 0..1) {
                    val ringPhase = (progress + ringIndex * 0.5f) % 1f
                    val eased = 1f - (1f - ringPhase) * (1f - ringPhase)
                    val radius = baseRadius * (1f + 0.62f * eased)
                    val alpha = (1f - ringPhase) * 0.42f
                    drawCircle(
                        color = activeColor.copy(alpha = alpha),
                        radius = radius,
                    )
                }
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier.size(40.dp)
                    .graphicsLayer {
                        scaleX = buttonScale
                        scaleY = buttonScale
                    }
                    .clip(CircleShape)
                    .background(containerColor)
                    .semantics { contentDescription = description }
                    .clickable(role = Role.Button, onClick = onClick),
        ) {
            AnimatedContent(
                targetState = isRecording,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.75f, animationSpec = tween(220)))
                        .togetherWith(
                            fadeOut(tween(140)) +
                                scaleOut(targetScale = 0.75f, animationSpec = tween(160)),
                        )
                },
                label = "asr_btn_icon_transition",
            ) { recording ->
                if (recording) {
                    VoiceWaveformBars(
                        barColor = contentColor,
                        barCount = 4,
                        modifier = Modifier.size(width = 20.dp, height = 18.dp),
                    )
                } else {
                    Icon(
                        imageVector = FeatherIcons.Mic,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * Compact status pill displayed above the chat input while voice recognition is active. Gives
 * unmistakable feedback even when the text field already contains text, and can be tapped to stop
 * recording.
 */
@Composable
fun ASRListeningStatusPill(
    isRecording: Boolean,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = isRecording,
        enter =
            fadeIn(animationSpec = tween(220)) +
                expandVertically(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    expandFrom = Alignment.Bottom,
                ),
        exit =
            fadeOut(animationSpec = tween(160)) +
                shrinkVertically(
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    shrinkTowards = Alignment.Bottom,
                ),
        modifier = modifier,
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "asr_pill_dot_pulse")
        val dotAlphaState =
            infiniteTransition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "asr_pill_dot_alpha",
            )
        val errorColor = MaterialTheme.colorScheme.error

        Surface(
            onClick = onStopClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, errorColor.copy(alpha = 0.35f)),
            modifier = Modifier.padding(bottom = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Canvas(modifier = Modifier.size(8.dp)) {
                    drawCircle(color = errorColor.copy(alpha = dotAlphaState.value))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.chat_listening),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Spacer(modifier = Modifier.width(8.dp))
                VoiceWaveformBars(
                    barColor = errorColor,
                    barCount = 5,
                    barWidth = 2.5.dp,
                    modifier = Modifier.size(width = 24.dp, height = 14.dp),
                )
            }
        }
    }
}

/**
 * Animated equalizer waveform bars drawn directly on a [Canvas] so animation frames do not trigger
 * recomposition.
 */
@Composable
private fun VoiceWaveformBars(
    barColor: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 4,
    barWidth: Dp = 3.dp,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_waveform")
    val phaseState =
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 950, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "voice_waveform_phase",
        )

    Canvas(modifier = modifier) {
        val phase = phaseState.value
        val barWidthPx = barWidth.toPx()
        val totalBarWidth = barWidthPx * barCount
        val spacing =
            if (barCount > 1) {
                ((size.width - totalBarWidth) / (barCount - 1)).coerceAtLeast(1f)
            } else {
                0f
            }
        val cornerRadius = CornerRadius(barWidthPx / 2f, barWidthPx / 2f)
        val centerIndex = (barCount - 1) / 2f

        for (i in 0 until barCount) {
            // Center-weighted envelope so middle bars peak taller than outer bars
            val distFromCenter = kotlin.math.abs(i - centerIndex) / (centerIndex.coerceAtLeast(1f))
            val maxFraction = 1f - 0.28f * distFromCenter
            val minFraction = 0.24f

            // Combine two harmonics with per-bar phase offsets for organic speech-like motion
            val wave1 = sin(phase + i * 1.15f)
            val wave2 = sin(phase * 2f - i * 0.85f) * 0.35f
            val normalized = ((wave1 + wave2) / 1.35f + 1f) * 0.5f

            val heightFraction = minFraction + (maxFraction - minFraction) * normalized
            val barHeight = size.height * heightFraction
            val left = i * (barWidthPx + spacing)
            val top = (size.height - barHeight) / 2f

            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = Size(barWidthPx, barHeight),
                cornerRadius = cornerRadius,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewASRVoiceControlsLight() {
    SmolLMAndroidTheme(darkTheme = false) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp),
        ) {
            ASRListeningStatusPill(isRecording = true, onStopClick = {})
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                ASRVoiceControls(isRecording = false, onClick = {})
                ASRVoiceControls(isRecording = true, onClick = {})
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewASRVoiceControlsDark() {
    SmolLMAndroidTheme(darkTheme = true) {
        Surface {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(16.dp),
            ) {
                ASRListeningStatusPill(isRecording = true, onStopClick = {})
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    ASRVoiceControls(isRecording = false, onClick = {})
                    ASRVoiceControls(isRecording = true, onClick = {})
                }
            }
        }
    }
}

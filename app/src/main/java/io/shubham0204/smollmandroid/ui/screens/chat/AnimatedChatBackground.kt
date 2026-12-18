/*
 * Copyright (C) 2024 Shubham Panchal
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

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import io.shubham0204.smollmandroid.ui.theme.SmolLMAndroidTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val Blue = Color(0xFF4285F4)
private val Violet = Color(0xFF9B72CB)
private val Rose = Color(0xFFD96570)
private val Orange = Color(0xFFFF8A3D)

/**
 * Draws a subtle, Gemini-inspired animated aurora gradient behind the chat content.
 *
 * All animation states are read exclusively inside [drawBehind], avoiding recomposition on every
 * frame so token streaming remains smooth. When [isGenerating] is true, the ambient glow gently
 * intensifies.
 */
fun Modifier.animatedChatGradientBackground(isGenerating: Boolean): Modifier = composed {
    val isDark = isSystemInDarkTheme()
    val surfaceColor = MaterialTheme.colorScheme.surface

    val targetAlpha =
        when {
            isDark && isGenerating -> 0.30f
            isDark -> 0.18f
            isGenerating -> 0.22f
            else -> 0.13f
        }
    val glowAlphaState =
        animateFloatAsState(
            targetValue = targetAlpha,
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            label = "chat_bg_glow_alpha",
        )

    val infiniteTransition = rememberInfiniteTransition(label = "chat_bg_aurora")
    val phaseState =
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 16_000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "chat_bg_phase",
        )
    val pulseState =
        infiniteTransition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 7_000, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "chat_bg_pulse",
        )

    drawBehind {
        drawRect(color = surfaceColor)

        val w = size.width
        val h = size.height
        val baseRadius = max(w, h) * 0.72f
        val phase = phaseState.value
        val pulse = pulseState.value
        val alpha = glowAlphaState.value

        // Blob 1: Blue glow drifting across the upper-left / center-left
        val center1 =
            Offset(
                x = w * (0.28f + 0.22f * cos(phase)),
                y = h * (0.22f + 0.14f * sin(phase)),
            )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            Blue.copy(alpha = alpha),
                            Blue.copy(alpha = alpha * 0.35f),
                            Color.Transparent,
                        ),
                    center = center1,
                    radius = baseRadius * pulse,
                ),
        )

        // Blob 2: Violet glow drifting across the right / lower-center
        val center2 =
            Offset(
                x = w * (0.76f + 0.20f * cos(phase + 2.1f)),
                y = h * (0.58f + 0.18f * sin(phase + 1.4f)),
            )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            Violet.copy(alpha = alpha * 0.95f),
                            Violet.copy(alpha = alpha * 0.30f),
                            Color.Transparent,
                        ),
                    center = center2,
                    radius = baseRadius * 0.95f * (2f - pulse),
                ),
        )

        // Blob 3: Warm rose glow near the bottom-left / streaming area
        val center3 =
            Offset(
                x = w * (0.30f + 0.24f * sin(phase + 0.8f)),
                y = h * (0.86f + 0.10f * cos(phase + 0.8f)),
            )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            Rose.copy(alpha = alpha * 0.82f),
                            Rose.copy(alpha = alpha * 0.28f),
                            Color.Transparent,
                        ),
                    center = center3,
                    radius = baseRadius * 0.85f * pulse,
                ),
        )

        // Blob 4: Bright warm orange tint drifting across the upper-right / lower-right
        val center4 =
            Offset(
                x = w * (0.72f + 0.22f * sin(phase + 3.4f)),
                y = h * (0.28f + 0.24f * cos(phase + 2.6f)),
            )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            Orange.copy(alpha = alpha * 0.85f),
                            Orange.copy(alpha = alpha * 0.28f),
                            Color.Transparent,
                        ),
                    center = center4,
                    radius = baseRadius * 0.78f * (2f - pulse),
                ),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewAnimatedChatGradientLight() {
    SmolLMAndroidTheme(darkTheme = false) {
        Box(modifier = Modifier.fillMaxSize().animatedChatGradientBackground(isGenerating = true))
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewAnimatedChatGradientDark() {
    SmolLMAndroidTheme(darkTheme = true) {
        Box(modifier = Modifier.fillMaxSize().animatedChatGradientBackground(isGenerating = true))
    }
}

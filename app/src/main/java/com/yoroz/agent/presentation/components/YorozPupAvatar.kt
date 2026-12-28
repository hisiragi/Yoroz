package com.yoroz.agent.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yoroz.agent.domain.model.BotStatus
import kotlin.math.PI
import kotlin.math.sin

enum class YorozPupState {
    IDLE,
    THINKING,
    DONE
}

fun BotStatus.toPupState(): YorozPupState = when (this) {
    BotStatus.IDLE -> YorozPupState.IDLE
    BotStatus.RUNNING, BotStatus.WAITING_APPROVAL -> YorozPupState.THINKING
    BotStatus.DONE -> YorozPupState.DONE
}

private val PupNavy = Color(0xFF142447)
private val PupOrange = Color(0xFFFF963E)

/**
 * Native Jetpack Compose Canvas reproduction of the Yoroz Pup SVG mascot
 * (Yoroz-idle.svg, Yoroz-thinking.svg, Yoroz-done.svg) with exact geometry,
 * keyframe timings (nod 3.6s, ear flop 3.6s, eyes look+blink 3.6s, signal pulse 1.2s,
 * done jump 0.68s), dark-surface legibility support, and prefers-reduced-motion compliance.
 */
@Composable
fun YorozPupAvatar(
    state: YorozPupState,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    reducedMotion: Boolean = false,
    bodyColor: Color = PupNavy,
    accentColor: Color = PupOrange
) {
    val paths = remember {
        object {
            val farEar = PathParser().parsePathString("M94 38Q120 23 131 69C136 90 121 99 108 84Z").toPath()
            val head = PathParser().parsePathString("M30 78C30 52 46 30 76 30S119 50 119 78C119 106 101 119 74 119S30 106 30 78Z").toPath()
            val ear = PathParser().parsePathString("M51 32C36 27 22 39 11 63C-1 91 26 102 39 81L56 48Q63 35 51 32Z").toPath()
            val nose = PathParser().parsePathString("M75 90Q82 87 89 90C93 93 86 99 82 99S71 93 75 90Z").toPath()
            val doneEyes = PathParser().parsePathString("M58 76q7-14 14 0M92 76q7-14 14 0").toPath()
            val sparkle = PathParser().parsePathString("M120 4Q122 20 136 21Q122 23 120 38Q118 23 104 21Q118 20 120 4Z").toPath()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "yoroz_pup_thinking")
    val thinkingPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "thinking_cycle"
    )
    val dotPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dot_pulse"
    )

    val doneAnim = remember { Animatable(0f) }
    LaunchedEffect(state, reducedMotion) {
        if (state == YorozPupState.DONE && !reducedMotion) {
            doneAnim.snapTo(0f)
            doneAnim.animateTo(1f, animationSpec = tween(durationMillis = 680, easing = LinearEasing))
        } else {
            doneAnim.snapTo(1f)
        }
    }

    val description = when (state) {
        YorozPupState.IDLE -> "Yoroz 待機中"
        YorozPupState.THINKING -> "Yoroz 思考・生成中"
        YorozPupState.DONE -> "Yoroz タスク完了"
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = description }
    ) {
        // Map SVG viewBox="-6 -6 156 156" to canvas bounds
        val unitScale = minOf(this.size.width, this.size.height) / 156f
        val animActive = !reducedMotion

        val pupRot: Float
        val pupTy: Float
        val pupSx: Float
        val pupSy: Float
        val pupPivotY: Float
        var earRot = 0f
        var eyeTx = 0f
        var eyeTy = 0f
        var eyeSy = 1f

        when {
            state == YorozPupState.THINKING && animActive -> {
                val p = thinkingPhase
                pupPivotY = 85f
                pupSx = 1f
                pupSy = 1f
                pupRot = keyframeLerp(
                    p,
                    listOf(0f to -9f, 0.25f to 5f, 0.42f to 5f, 0.68f to -14f, 0.83f to -14f, 1f to -9f)
                )
                pupTy = keyframeLerp(
                    p,
                    listOf(0f to 0f, 0.25f to -4f, 0.42f to 1f, 0.68f to -3f, 0.83f to 0f, 1f to 0f)
                )
                earRot = keyframeLerp(
                    p,
                    listOf(0f to 0f, 0.21f to 14f, 0.33f to -5f, 0.45f to 0f, 0.65f to -12f, 0.74f to 6f, 1f to 0f)
                )
                eyeTx = keyframeLerp(
                    p,
                    listOf(0f to 0f, 0.12f to 5f, 0.40f to 5f, 0.55f to -6f, 0.80f to -6f, 0.89f to 0f, 1f to 0f)
                )
                eyeTy = keyframeLerp(
                    p,
                    listOf(0f to 0f, 0.12f to -5f, 0.40f to -5f, 0.55f to -3f, 0.80f to -3f, 0.89f to 0f, 1f to 0f)
                )
                eyeSy = keyframeLerp(
                    p,
                    listOf(
                        0f to 1f,
                        0.36f to 1f, 0.38f to 0.09f, 0.40f to 1f,
                        0.83f to 1f, 0.86f to 0.09f, 0.89f to 1f,
                        1f to 1f
                    )
                )
            }

            state == YorozPupState.DONE && animActive -> {
                val p = doneAnim.value
                pupPivotY = 90f
                pupRot = keyframeLerp(
                    p,
                    listOf(0f to -9f, 0.20f to -9f, 0.52f to 7f, 0.78f to -2f, 1f to -5f)
                )
                pupTy = keyframeLerp(
                    p,
                    listOf(0f to 0f, 0.20f to 5f, 0.52f to -15f, 0.78f to 2f, 1f to 0f)
                )
                pupSx = keyframeLerp(p, listOf(0f to 1f, 0.20f to 1.04f, 0.52f to 1f, 1f to 1f))
                pupSy = keyframeLerp(p, listOf(0f to 1f, 0.20f to 0.92f, 0.52f to 1f, 1f to 1f))
            }

            else -> {
                pupPivotY = 85f
                pupRot = if (state == YorozPupState.DONE) -5f else -9f
                pupTy = 0f
                pupSx = 1f
                pupSy = 1f
            }
        }

        withTransform({
            scale(scaleX = unitScale, scaleY = unitScale, pivot = Offset.Zero)
            translate(left = 6f, top = 6f)
        }) {
            // Pup group
            withTransform({
                translate(left = 0f, top = pupTy)
                rotate(degrees = pupRot, pivot = Offset(72f, pupPivotY))
                scale(scaleX = pupSx, scaleY = pupSy, pivot = Offset(72f, pupPivotY))
            }) {
                drawPath(paths.farEar, color = bodyColor)
                drawPath(paths.head, color = bodyColor)

                // Floppy orange ear
                withTransform({
                    rotate(degrees = earRot, pivot = Offset(47f, 39f))
                }) {
                    drawPath(paths.ear, color = accentColor)
                }

                // Eyes
                if (state == YorozPupState.DONE) {
                    drawPath(
                        path = paths.doneEyes,
                        color = Color.White,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                } else {
                    withTransform({
                        translate(left = eyeTx, top = eyeTy)
                        scale(scaleX = 1f, scaleY = eyeSy, pivot = Offset(82f, 74f))
                    }) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(60f, 65f),
                            size = Size(10f, 17f),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(94f, 65f),
                            size = Size(10f, 17f),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                    }
                }

                // Nose
                drawPath(paths.nose, color = Color.White)
            }

            // Signal overlay
            when (state) {
                YorozPupState.THINKING -> {
                    val xs = listOf(103f, 118f, 133f)
                    val offsets = listOf(0f, 0.133f, 0.266f)
                    xs.forEachIndexed { idx, cx ->
                        val local = (dotPhase + 1f - offsets[idx]) % 1f
                        val lift = if (animActive && local <= 0.6f) {
                            sin((local / 0.6f) * PI).toFloat()
                        } else {
                            0f
                        }
                        val cy = 22f - 8f * lift
                        val alpha = if (animActive) 0.32f + 0.68f * lift else 0.72f
                        drawCircle(
                            color = accentColor.copy(alpha = alpha),
                            radius = 4.7f,
                            center = Offset(cx, cy)
                        )
                    }
                }

                YorozPupState.DONE -> {
                    drawPath(paths.sparkle, color = accentColor)
                }

                YorozPupState.IDLE -> Unit
            }
        }
    }
}

/**
 * Full Yoroz Pup + Wordmark lockup matching Yoroz-Pup-46uwnb.svg.
 */
@Composable
fun YorozBrandLogo(
    modifier: Modifier = Modifier,
    height: Dp = 32.dp,
    tint: Color = PupNavy,
    accentColor: Color = PupOrange
) {
    val wordmarkPaths = remember {
        listOf(
            PathParser().parsePathString("M146 38H166L185 71L204 38H223L194 87V113H176V87Z").toPath(),
            PathParser().parsePathString("M241 55a30 30 0 1 0 0 60a30 30 0 1 0 0-60M241 69a14 16 0 1 0 0 32a14 16 0 1 0 0-32").toPath(),
            PathParser().parsePathString("M280 57H296V68Q301 54 318 56V72Q297 70 297 90V113H280Z").toPath(),
            PathParser().parsePathString("M352 55a30 30 0 1 0 0 60a30 30 0 1 0 0-60M352 69a14 16 0 1 0 0 32a14 16 0 1 0 0-32").toPath(),
            PathParser().parsePathString("M389 57H438V69L409 100H439V113H388V101L417 70H389Z").toPath()
        )
    }
    val farEar = remember { PathParser().parsePathString("M94 38Q120 23 131 69C136 90 121 99 108 84Z").toPath() }
    val head = remember { PathParser().parsePathString("M30 78C30 52 46 30 76 30S119 50 119 78C119 106 101 119 74 119S30 106 30 78Z").toPath() }
    val ear = remember { PathParser().parsePathString("M51 32C36 27 22 39 11 63C-1 91 26 102 39 81L56 48Q63 35 51 32Z").toPath() }
    val nose = remember { PathParser().parsePathString("M75 90Q82 87 89 90C93 93 86 99 82 99S71 93 75 90Z").toPath() }

    val width = height * (464f / 144f)
    Canvas(
        modifier = modifier
            .size(width = width, height = height)
            .semantics { contentDescription = "Yoroz" }
    ) {
        val s = this.size.height / 144f
        scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
            withTransform({ rotate(-9f, pivot = Offset(72f, 72f)) }) {
                drawPath(farEar, color = tint)
                drawPath(head, color = tint)
                drawPath(ear, color = accentColor)
                drawRoundRect(Color.White, Offset(60f, 65f), Size(10f, 17f), CornerRadius(5f, 5f))
                drawRoundRect(Color.White, Offset(94f, 65f), Size(10f, 17f), CornerRadius(5f, 5f))
                drawPath(nose, color = Color.White)
            }
            wordmarkPaths.forEach { p ->
                p.fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                drawPath(p, color = tint)
            }
        }
    }
}

private fun keyframeLerp(t: Float, keyframes: List<Pair<Float, Float>>): Float {
    if (keyframes.isEmpty()) return 0f
    if (t <= keyframes.first().first) return keyframes.first().second
    for (i in 0 until keyframes.lastIndex) {
        val (t0, v0) = keyframes[i]
        val (t1, v1) = keyframes[i + 1]
        if (t in t0..t1) {
            val raw = if (t1 > t0) (t - t0) / (t1 - t0) else 0f
            val smooth = raw * raw * (3f - 2f * raw)
            return v0 + (v1 - v0) * smooth
        }
    }
    return keyframes.last().second
}

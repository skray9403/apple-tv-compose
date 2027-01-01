package com.appletv.clone.ui.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import android.content.Context
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

object AppleTVMotion {
    fun isReducedMotionEnabled(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)

    // Verified DEX CubicBezierEasing curves (Lv22;)
    val AppleSnappyLift = CubicBezierEasing(0.10f, 0.10f, 0.00f, 1.00f)
    val EaseOutCubic = CubicBezierEasing(0.33f, 1.00f, 0.68f, 1.00f)
    val BalancedEaseInOut = CubicBezierEasing(0.40f, 0.00f, 0.60f, 1.00f)
    val EmphasizedDecel = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.00f)
    val StandardEase = CubicBezierEasing(0.20f, 0.00f, 0.00f, 1.00f)

    // Verified DEX SpringSpec physics (Ltl1;->n0, critically damped 1.0f)
    fun <T> mediumLowSpring(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 400f)
    fun <T> snappyTapSpring(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 1600f)
    fun <T> softSheetSpring(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 200f)
    fun <T> ambientDriftSpring(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 50f)

    // Verified DEX TweenSpec durations (Ltl1;->x0) & ZoomTransition specs (Lmeb;/Lyeb;)
    fun <T> standardTween(): TweenSpec<T> = tween(300, easing = FastOutSlowInEasing)
    fun <T> quickTween(): TweenSpec<T> = tween(250, easing = StandardEase)
    fun <T> heroCrossfadeTween(): TweenSpec<T> = tween(600, easing = EaseOutCubic)
    fun <T> linearTween(durationMs: Int = 300): TweenSpec<T> = tween(durationMs, easing = LinearEasing)
    fun <T> zoomSpring(): SpringSpec<T> = spring(dampingRatio = 1.0f, stiffness = 300f)
    fun <T> zoomEnterTween(): TweenSpec<T> = tween(300, easing = AppleSnappyLift)
    fun <T> zoomPageFadeIn(): TweenSpec<T> = tween(durationMillis = 160, delayMillis = 45, easing = EaseOutCubic)
    fun <T> zoomExitTween(): TweenSpec<T> = tween(260, easing = BalancedEaseInOut)
    fun <T> parallaxPushTween(): TweenSpec<T> = tween(300, easing = AppleSnappyLift)
    fun <T> tabCrossfadeTween(): TweenSpec<T> = tween(150, easing = LinearEasing)
    fun zoomDragProgress(rawDrag: Float): Float = rawDrag.coerceIn(0f, 1f)
    fun zoomHeaderAlpha(zoomP: Float, dragP: Float): Float =
        (StandardEase.transform(zoomP.coerceIn(0f, 1f)) * (1f - dragP.coerceIn(0f, 1f) * 1.15f)).coerceIn(0f, 1f)

    // Verified press-scale float (0.95f x5 in DEX)
    const val CARD_PRESS_SCALE = 0.95f
    const val PILL_PRESS_SCALE = 0.97f

    // Measured live vertical scrim ramp (0% -> 55% clear, 55% -> 82% ease, 82% -> 100% solid)
    fun heroScrimBrush(tintColor: Color): Brush = Brush.verticalGradient(
        0.00f to Color.Transparent,
        0.52f to Color.Transparent,
        0.62f to tintColor.copy(alpha = 0.40f),
        0.68f to tintColor.copy(alpha = 0.67f),
        0.74f to tintColor.copy(alpha = 0.87f),
        0.80f to tintColor.copy(alpha = 0.97f),
        0.84f to tintColor,
        1.00f to tintColor
    )

    fun topBarScrimBrush(): Brush = Brush.verticalGradient(
        0.00f to Color.Black.copy(alpha = 0.58f),
        0.65f to Color.Black.copy(alpha = 0.22f),
        1.00f to Color.Transparent
    )
}

fun Modifier.applePressScale(
    pressedScale: Float = AppleTVMotion.CARD_PRESS_SCALE,
    enableHaptics: Boolean = true
): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = AppleTVMotion.snappyTapSpring(),
        label = "apple_press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    if (enableHaptics) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
        }
}

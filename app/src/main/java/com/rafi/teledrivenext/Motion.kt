package com.rafi.teledrivenext

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * 1.0.6 motion/polish helpers. Transform/alpha only (graphicsLayer),
 * short springs/tweens, no layout animation except the upload banner's
 * expand/shrink. Everything respects the system animator duration scale:
 * when the user has animations off (scale == 0) every helper is a no-op
 * and content appears instantly at its final state.
 *
 * No new dependency: androidx.compose.animation already arrives
 * transitively with Material 3 (AppLockUi already used it in 1.0.5).
 */

/** Provided once by DriveScreen; null outside it (login) = read directly. */
internal val LocalMotionEnabled = staticCompositionLocalOf<Boolean?> { null }

/** Reads Settings.Global.ANIMATOR_DURATION_SCALE once per composition. */
@Composable
internal fun rememberMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) != 0f
        }.getOrDefault(true)
    }
}

@Composable
internal fun motionEnabled(): Boolean {
    val provided = LocalMotionEnabled.current
    // Provider presence is static per call site, so this branch is stable.
    return provided ?: rememberMotionEnabled()
}

/** 1.0.7: stagger removed (jank on large lists) — always zero. */
internal fun staggerDelayMs(index: Int): Long = 0L

internal const val MAX_STAGGER_ITEMS = 0

/**
 * Remembers which items already played their appear animation, so
 * scrolling an item off-screen and back does not replay it. Bounded:
 * oldest keys are dropped past [capacity] (a dropped key may animate
 * once more, which is harmless). Main-thread only (composition).
 */
internal class AppearGate(private val capacity: Int = 600) {
    private val seen = LinkedHashSet<Any>()

    /** True the first time [key] is claimed, false afterwards. */
    fun claim(key: Any): Boolean {
        if (!seen.add(key)) return false
        while (seen.size > capacity) seen.remove(seen.first())
        return true
    }
}

private val appearGate = AppearGate()

/**
 * Press feedback: scales to [pressedScale] while a finger is down and
 * springs back on release. Observes pointer events in the Initial pass
 * without consuming them, so click/long-click/ripple/scroll behaviour of
 * the element underneath is completely unchanged. Moving past touch
 * slop (scrolling) cancels the pressed look. Drop-in for buttons,
 * chips, cards, nav items and the FAB.
 */
@Composable
internal fun Modifier.pressScale(pressedScale: Float = 0.965f): Modifier {
    // 1.2.3: no-op. graphicsLayer scale on rows/cards left ghost text
    // during scroll/tab switches on owner's phone.
    if (true) return this
    val enabled = motionEnabled()
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 900f),
        label = "pressScale",
    )
    if (!enabled) return this
    return this
        .pointerInput(Unit) {
            val slop = viewConfiguration.touchSlop
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull()
                    if (change != null && change.pressed) {
                        val start = change.position
                        pressed = true
                        var scrolling = false
                        // Track until the finger lifts; moving past touch
                        // slop means scrolling, so drop the pressed look
                        // and do not re-arm until the next fresh press.
                        while (true) {
                            val next = awaitPointerEvent(PointerEventPass.Initial)
                            val c = next.changes.firstOrNull()
                            if (c == null || !c.pressed) break
                            if (!scrolling &&
                                (abs(c.position.x - start.x) > slop ||
                                    abs(c.position.y - start.y) > slop)
                            ) {
                                scrolling = true
                                pressed = false
                            }
                        }
                        pressed = false
                    }
                }
            }
        }
        .graphicsLayer {
            // Read inside the layer block: draw-phase only, no recomposition.
            scaleX = scale
            scaleY = scale
        }
}

/**
 * 1.0.7: list/grid appear animation removed. On Rafi's phone the
 * staggered fade+rise on every tab switch (388 files) stuttered and
 * taps felt stuck. Items now appear instantly; kept as a no-op so
 * call sites stay unchanged.
 */
@Composable
internal fun Modifier.appearOnce(key: Any, index: Int): Modifier = this

/**
 * Screen/tab/folder enter transition: crossfade + slight direction-aware
 * slide/scale of the incoming content only. The outgoing screen is not
 * kept composed (no duplicate lists, launchers or side effects), so this
 * is a pure graphicsLayer animation on the new content. Replays whenever
 * [key] changes; [direction] is +1 (forward/right tab) or -1 (back).
 */
@Composable
internal fun Modifier.screenEnter(key: Any, direction: Int): Modifier {
    // 1.0.8: no-op. The whole-screen alpha layer forced an offscreen
    // redraw of every card on the heaviest frame (tab switch) and read
    // as stutter/repeat on Rafi's phone. Instant switch, nav colour
    // animation remains.
    return this
}

/**
 * Swallows touches (used on exit animations so a fading/sliding element
 * cannot be tapped while it is leaving). Consumes in the Initial pass,
 * before child click detectors see the press.
 */
internal fun Modifier.blockTouches(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial)
                .changes.forEach { it.consume() }
        }
    }
}

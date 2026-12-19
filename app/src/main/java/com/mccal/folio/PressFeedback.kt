package com.mccal.folio

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.runtime.State
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.delay

/**
 * How an icon answers a finger, Duo-style: a held icon grows and greys while the long press is recognised,
 * and goes back to its own size and colour the moment its menu opens; a tap still dips briefly while the app
 * starts (Samsung gives a launcher no opening animation, so a slow app would otherwise look like nothing
 * happened). Mocked in the Lab (scene press-feedback) on 8 Oct 2026; the grow is the Duo's own, measured
 * frame by frame on 16 Dec 2026 (peaks near 1.16x after about 0.55 s).
 *
 * Done the way motion is done elsewhere in Folio: a spring that follows the finger and can be interrupted at any point, only scale, alpha and a
 * shadow (all graphics-layer values read when drawing, so nothing recomposes per frame), and no scale at all under Reduce Motion, only a dim.
 */
internal object PressFeedback {
    /** How far a held icon grows while the long press is recognised (Duo peaks near 1.16x). */
    const val GROW = 1.16f
    /** How grey a held icon goes while it grows (Duo washes it out). .85 was too shallow — almost white on device (.12.34); .70 reads clearly grey. */
    const val GROW_ALPHA = .70f
    /** Shadow while a held icon grows (it lifts off the screen). */
    const val GROW_SHADOW_DP = 12f
    /** The slow spring for the long-press grow (Duo takes about 0.55 s to peak). */
    val GROW_SPRING = 1f to 65f
    /** The tap dip, kept for the hold after a tap while the app starts. */
    const val DIP = .9f
    /** How grey a tapped icon and its badge go while the app starts: Duo dims both to about .72 of their brightness
     *  the moment the finger lands (measured frame by frame 19 Dec 2026); .9 read as nothing happening. */
    const val DIP_ALPHA = .75f
    /** The drag lift (DragLanding/DragOverlays): the scale a held icon flies at, and the shadow under it. The menu no longer lifts the icon. */
    const val LIFT = 1.06f
    const val LIFT_SHADOW_DP = 12f
    /** The longest an icon stays dipped after a tap; the app is normally up well before this. */
    const val HOLD_MS = 600L

    /** Which kind of icon is pressed: what it did before this pass differs, and the old feel must stay when the motion gate is shut. */
    enum class Kind { APP, DOCK, FOLDER }

    /**
     * How far the icon scales. With the motion pass off ([v2] false) every kind keeps what it did before: an app dips to .88,
     * a dock icon to .92, a folder not at all, and nothing grows or lifts. With the pass on, a held icon grows, a tap
     * dips while the app starts, and an open menu leaves the icon at its own size.
     */
    fun scale(pressed: Boolean, lifted: Boolean, reduceMotion: Boolean, kind: Kind = Kind.APP, v2: Boolean = true, launching: Boolean = false): Float = when {
        !v2 -> if (!pressed && !launching) 1f else when (kind) { Kind.APP -> .88f; Kind.DOCK -> .92f; Kind.FOLDER -> 1f }
        reduceMotion -> 1f
        lifted -> 1f
        launching -> DIP
        pressed -> GROW
        else -> 1f
    }

    fun alpha(pressed: Boolean, lifted: Boolean, kind: Kind = Kind.APP, v2: Boolean = true, launching: Boolean = false): Float = when {
        !v2 -> if ((pressed || launching) && kind == Kind.APP) .82f else 1f
        lifted -> 1f
        launching -> DIP_ALPHA
        pressed -> GROW_ALPHA
        else -> 1f
    }

    fun shadowDp(pressed: Boolean, lifted: Boolean, reduceMotion: Boolean, v2: Boolean = true, launching: Boolean = false): Float = when {
        !v2 -> 0f
        reduceMotion -> 0f
        lifted -> 0f
        launching -> 0f
        pressed -> GROW_SHADOW_DP
        else -> 0f
    }

    /** The spring token: the new pass follows the finger on Quick; the old feel kept an app's bounce (.55) and a dock icon's plain settle. */
    fun springFor(kind: Kind, v2: Boolean): Pair<Float, Float> = when {
        v2 -> FolioMotion.Quick
        kind == Kind.APP -> .55f to 1500f
        else -> FolioMotion.Snap
    }
}

/** The id of the app or folder whose menu is open, so its icon can return to its own size while the menu is up. */
internal val LocalOpenMenuId = compositionLocalOf<String?> { null }

/** Clickable can defer Press until release in a scrollable. Observe down before it does so.
 * Only a down already taken by the scroll container needs a replacement tap. */
internal class IconTouch {
    var down by mutableStateOf(false)
    var held by mutableStateOf(false)
}

@Composable
internal fun Modifier.iconTouch(touch: IconTouch, onScrollTap: (() -> Unit)? = null): Modifier {
    val recover by rememberUpdatedState(onScrollTap)
    if (touch.down) LaunchedEffect(touch) {
        delay(android.view.ViewConfiguration.getTapTimeout().toLong())
        touch.held = true
    }
    return pointerInput(touch) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val caught = down.isConsumed
            touch.held = false
            touch.down = true
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: break
                    if (change.id != down.id || change.isConsumed ||
                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    if (!change.pressed) {
                        if (caught && change.changedToUp() &&
                            change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) {
                            recover?.let { tap ->
                                change.consume()
                                tap()
                            }
                        }
                        break
                    }
                }
            } finally {
                touch.down = false
            }
        }
    }
}

private val tapPaint by lazy {
    val dim = PressFeedback.DIP_ALPHA
    Paint().apply {
        colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(dim, dim, dim, 1f) })
    }
}

/** Multiply RGB on the very first frame. Alpha alone reveals the wallpaper, which can
 * brighten the artwork. Leave room for the badge outside the icon's bounds. */
internal fun Modifier.iconDim(touch: IconTouch, launching: Boolean, lifted: Boolean, holdAlpha: State<Float>) =
    drawWithContent {
        val tapped = !lifted && (launching || (touch.down && (!touch.held || holdAlpha.value == 1f)))
        if (tapped) {
            val canvas = drawContext.canvas
            canvas.saveLayer(Rect(Offset.Zero, size).inflate(size.width * BadgePlacement.OVERHANG), tapPaint)
            drawContent()
            canvas.restore()
        } else drawContent()
    }

/** Grow, dip and shadow for one icon. [cornerShape] is the icon's own outline, so the shadow follows its shape. */
@Composable
internal fun Modifier.pressFeedback(pressed: Boolean, lifted: Boolean = false, launching: Boolean = false, cornerShape: androidx.compose.ui.graphics.Shape? = null, dimOnly: Boolean = false, touch: IconTouch? = null, kind: PressFeedback.Kind = PressFeedback.Kind.APP): Modifier {
    val reduce = LocalReduceMotion.current
    val v2 = FolioMotion.v2
    // The long-press grow is slow (Duo takes about 0.55 s to peak); every other move answers on Quick.
    val growing = v2 && !reduce && !dimOnly && pressed && !lifted && !launching
    val spec = FolioMotion.spring<Float>(if (growing) PressFeedback.GROW_SPRING else PressFeedback.springFor(kind, v2))
    val scale = animateFloatAsState(PressFeedback.scale(pressed, lifted, reduce || dimOnly, kind, v2, launching), spec, label = "icon press scale")
    // The tap filter takes over during launch. Only the hold uses animated alpha.
    val alpha = animateFloatAsState(PressFeedback.alpha(pressed, lifted, kind, v2, launching && touch == null),
        FolioMotion.spring(PressFeedback.springFor(kind, v2)), label = "icon press alpha")
    val shadow = animateFloatAsState(PressFeedback.shadowDp(pressed, lifted, reduce || dimOnly, v2, launching), spec, label = "icon press shadow")
    return graphicsLayer {
        scaleX = scale.value; scaleY = scale.value
        this.alpha = if (touch != null && (lifted || launching || (touch.down && !touch.held))) 1f else alpha.value
        shadowElevation = shadow.value * density
        if (shadowElevation > 0f) { shape = cornerShape ?: RoundedCornerShape(0.dp); clip = false }
    }.then(if (touch != null) Modifier.iconDim(touch, launching, lifted, alpha) else Modifier)
}

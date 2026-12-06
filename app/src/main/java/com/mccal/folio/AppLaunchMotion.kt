package com.mccal.folio

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The fake icon-to-window growth and the settle that answers it (27.b.8.7.70, backlog 18).
 *
 * The true morph — the icon itself becoming the app's window — is the system's own, struck
 * frame by frame between the system and its launcher, and One UI keeps that road for its own
 * Home: a third-party launcher's makeScaleUpAnimation is a request the system may replace
 * with its default opening, and on this phone it does. What Folio can draw is its own
 * surfaces, so the growth is faked on them, on the recipe the survey settled: while the
 * system's scale-up runs from the same seat alongside, Home steps back to [STEP_BACK] short
 * of full size, Folio's kept copy of the wallpaper grows to [COPY_GROWTH] past it, and the
 * launched icon's own copy grows out of its seat toward the window, giving its strength up
 * as it goes — the whole run [GROW_MS] long.
 *
 * The record is struck at the one gate every launch passes, MainActivity's launchApp, and
 * kept here the way FolderOpening keeps the folder's: plain state any surface may read. The
 * clock itself is run by the drag ghost overlay, which stands in Home's root at every launch
 * wherever the tap came from. The return is gated the same way the launch is: the record is
 * armed only when Folio goes under an app it launched itself, and spent by the first resume
 * after that, so a trip to the shade, to Settings or to a system screen never plays the
 * settle — it belongs to Folio's launches alone.
 */
internal object AppLaunchMotion {
    /** How long the growth runs: the recipe's own 800 ms. */
    const val GROW_MS = 800
    /** How long Home takes to settle back on a return from a launch. */
    const val SETTLE_MS = 280
    /** How far Home steps back as the app opens, as a share taken off full size: the recipe's .85. */
    const val STEP_BACK = .15f
    /** How far the kept wallpaper copy grows, as a share past full size: the recipe's 1.3. */
    const val COPY_GROWTH = .3f
    /** Where the return settle starts, as a share of full size: a shade under. */
    const val RETURN_SCALE = .96f
    /** Where the return settle starts, as a share of full strength: a shade under. */
    const val RETURN_ALPHA = .55f

    /** The app whose icon is growing, and where it stood — the launch's bounds in the main
     *  window's own coordinates, the frame MainActivity's launchApp reads. */
    var app by mutableStateOf<AppEntry?>(null)
    var bounds: android.graphics.Rect? = null
    /** Bumped by every launch; the overlay's driver restarts the growth on it. */
    var generation by mutableIntStateOf(0)
        private set
    /** Bumped by the first return from a launch; the driver resets and plays the settle on it. */
    var returnGeneration by mutableIntStateOf(0)
        private set
    /** 0 at the tap, 1 when the growth has run: drives Home's step back, the copy's growth
     *  and the icon copy's expansion. Read in drawing only. */
    val progress = Animatable(0f)
    /** 0 at the return, 1 when Home has settled back. Stands at 1 whenever no settle is
     *  playing or owed. Read in drawing only. */
    val settle = Animatable(1f)

    /** Leaves a launch's record. A copy of the bounds is kept: the caller's rect is its own. */
    fun noteLaunch(app: AppEntry, bounds: android.graphics.Rect?) {
        this.app = app
        this.bounds = bounds?.takeUnless { it.isEmpty }?.let { android.graphics.Rect(it) }
        generation++
    }

    /** Leaves word that Folio has come back from a launch of its own. */
    fun noteReturn() { returnGeneration++ }

    /** How far Home has stepped back at [progress], as a scale. */
    fun homeScale(progress: Float) = 1f - STEP_BACK * progress.coerceIn(0f, 1f)

    /** How far the kept wallpaper copy has grown at [progress], as a scale. */
    fun copyScale(progress: Float) = 1f + COPY_GROWTH * progress.coerceIn(0f, 1f)

    /** Home's scale at [settle] on the way back: from [RETURN_SCALE] up to full size. */
    fun returnScale(settle: Float) = RETURN_SCALE + (1f - RETURN_SCALE) * settle.coerceIn(0f, 1f)

    /** Home's strength at [settle] on the way back: from [RETURN_ALPHA] up to full. */
    fun returnAlpha(settle: Float) = RETURN_ALPHA + (1f - RETURN_ALPHA) * settle.coerceIn(0f, 1f)

    /** How far the icon's copy has grown at [progress], toward [factor] — the multiple that
     *  would carry its height to the window's own. */
    fun cloneScale(progress: Float, factor: Float) = 1f + (factor - 1f) * progress.coerceIn(0f, 1f)

    /** How much of the icon's copy is left at [progress]: whole past halfway, gone at the end,
     *  so the system's own opening takes the eye before the copy lets go. */
    fun cloneAlpha(progress: Float) = 1f - ((progress - .55f) / .45f).coerceIn(0f, 1f)
}

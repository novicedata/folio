package com.mccal.folio

import android.content.Context
import android.graphics.Typeface
import android.util.Base64
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import java.io.File

/**
 * The app's own faces: SF Pro, which the owner supplied for his build (27.b.8.11.22), so the Duo's numbers and
 * letters stand in the Duo's own type rather than the device's — and, since 27.b.8.11.23, Apple SD Gothic Neo
 * standing in the same files, so Korean stands in the Duo's own type too.
 *
 * The full faces run past six megabytes apiece, so what ships is a combined face per weight: SF Pro's subset
 * (Latin, the digits and the punctuation between them, the tabular-numbers feature kept) with SD Gothic Neo's
 * Hangul merged into it — the syllables, the jamo and the punctuation Korean text needs, its outlines scaled
 * from its own units per em to SF's — SF standing first in the merge, so a glyph both faces carry keeps SF's
 * shape and SD Gothic only adds what SF does not have. A combined face runs to some two and a half megabytes.
 * A script neither face carries (Chinese, say) still falls back to the device's fonts per glyph, exactly as
 * Korean did before these faces arrived.
 *
 * The faces travel as base64 text under `assets/fonts`, because the road this fork is built by moves text;
 * [install] decodes them once into the app's own files, where a [FontFamily] can stand on the files themselves.
 * This object is the one place that names a font file: the faces are replaced by replacing the assets and this
 * list, and every surface follows, because nothing else in the app knows a font's name.
 *
 * One more face stands apart since 27.b.8.11.25: SF Pro Rounded, in the same Latin subset and at the same
 * weights, for the status stack's own figures — the clock and the ring's percentage. The owner's Duo stills
 * read rounded there where the rest of the Duo's type is the plain face (the comparison is struck in
 * StatusRail's history), so the stack alone takes [Rounded] and every other surface keeps [Text]. The stack
 * draws digits and the colon alone, so the Rounded faces ship without the Hangul merge: a Korean glyph in
 * the stack would fall back to the device's fonts per glyph, as Chinese does everywhere.
 */
internal object FolioFonts {

    /** [size] is the decoded face's length in bytes: a file already standing at it is not decoded again. */
    private class Face(val asset: String, val file: String, val weight: FontWeight, val size: Long)

    private val textFaces = listOf(
        Face("fonts/sf_pro_text_regular.b64", "folio_text_regular.ttf", FontWeight.W400, 2519984),
        Face("fonts/sf_pro_text_medium.b64", "folio_text_medium.ttf", FontWeight.W500, 2468956),
        Face("fonts/sf_pro_text_semibold.b64", "folio_text_semibold.ttf", FontWeight.W600, 2384020),
        Face("fonts/sf_pro_text_bold.b64", "folio_text_bold.ttf", FontWeight.W700, 2479500),
    )

    private val displayFaces = listOf(
        Face("fonts/sf_pro_display_regular.b64", "folio_display_regular.ttf", FontWeight.W400, 2519464),
        Face("fonts/sf_pro_display_semibold.b64", "folio_display_semibold.ttf", FontWeight.W600, 2401456),
        Face("fonts/sf_pro_display_bold.b64", "folio_display_bold.ttf", FontWeight.W700, 2496952),
    )

    private val roundedFaces = listOf(
        Face("fonts/sf_pro_rounded_regular.b64", "folio_rounded_regular.otf", FontWeight.W400, 217284),
        Face("fonts/sf_pro_rounded_medium.b64", "folio_rounded_medium.otf", FontWeight.W500, 273200),
        Face("fonts/sf_pro_rounded_semibold.b64", "folio_rounded_semibold.otf", FontWeight.W600, 276952),
        Face("fonts/sf_pro_rounded_bold.b64", "folio_rounded_bold.otf", FontWeight.W700, 266736),
    )

    /** The decoded Text faces by weight value, for the rare surface that draws through a platform view. */
    private val textFiles = mutableMapOf<Int, File>()
    private val typefaceCache = mutableMapOf<Int, Typeface>()

    /** The decoded Rounded faces by weight value, for the seat's figures drawn through the platform's text path. */
    private val roundedFiles = mutableMapOf<Int, File>()
    private val roundedTypefaceCache = mutableMapOf<Int, Typeface>()

    @Volatile private var installed = false

    /** The face ordinary text stands in, at the weight each call asks for. The device's own until [install] has run. */
    var Text: FontFamily = FontFamily.Default
        private set

    /** The face for large figures: the big clock's own, and any number drawn at display size. */
    var Display: FontFamily = FontFamily.Default
        private set

    /** The rounded face of the status stack's figures alone: its clock and the ring's percentage. */
    var Rounded: FontFamily = FontFamily.Default
        private set

    /**
     * Decodes the bundled faces into the app's files and stands the two families on them. Runs once, from
     * [DuoApplication]; a failure at any step leaves the device's fonts in place rather than taking the app
     * down with its type.
     */
    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            runCatching {
                val dir = File(context.filesDir, "fonts").apply { mkdirs() }
                fun family(faces: List<Face>) = FontFamily(faces.map { face ->
                    val out = File(dir, face.file)
                    if (out.length() != face.size) {
                        val bytes = Base64.decode(
                            context.assets.open(face.asset).readBytes().toString(Charsets.US_ASCII), Base64.DEFAULT)
                        check(bytes.size.toLong() == face.size) { "The bundled face ${face.file} decoded short." }
                        out.writeBytes(bytes)
                    }
                    Font(file = out, weight = face.weight, style = FontStyle.Normal)
                })
                Text = family(textFaces)
                Display = family(displayFaces)
                Rounded = family(roundedFaces)
                textFaces.forEach { face -> textFiles[face.weight.weight] = File(dir, face.file) }
                roundedFaces.forEach { face -> roundedFiles[face.weight.weight] = File(dir, face.file) }
            }
            installed = true
        }
    }

    /**
     * The Text face at [weight] as a platform [Typeface], for a surface that draws through an Android view
     * rather than Compose (the widget picker's fallback label). Null until [install] has run, and null if
     * the face could not be read: the caller keeps the view's own typeface then, as it did before.
     */
    fun textTypeface(weight: FontWeight): Typeface? {
        if (!installed) return null
        return synchronized(this) {
            typefaceCache.getOrPut(weight.weight) {
                val file = textFiles[weight.weight] ?: return@synchronized null
                runCatching { Typeface.createFromFile(file) }.getOrNull() ?: return@synchronized null
            }
        }
    }

    /**
     * The Rounded face at [weight] as a platform [Typeface], for the seat's figures: the halo
     * is struck from the platform's own text path over the same face (27.b.8.11.26), so the
     * clearing follows the glyphs themselves rather than the layout's selection bounds.
     * Null until [install] has run, and null if the face could not be read: the caller then
     * draws its figures with no halo rather than a rectangle's.
     */
    fun roundedTypeface(weight: FontWeight): Typeface? {
        if (!installed) return null
        return synchronized(this) {
            roundedTypefaceCache.getOrPut(weight.weight) {
                val file = roundedFiles[weight.weight] ?: return@synchronized null
                runCatching { Typeface.createFromFile(file) }.getOrNull() ?: return@synchronized null
            }
        }
    }
}

/**
 * The Material typography with every style standing in [FolioFonts.Text]: the platform's own sizes, weights
 * and spacings, only the face changed, so a call that names a style and a call that names none agree.
 */
internal fun folioTypography(): Typography {
    val base = Typography()
    val face = FolioFonts.Text
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = face),
        displayMedium = base.displayMedium.copy(fontFamily = face),
        displaySmall = base.displaySmall.copy(fontFamily = face),
        headlineLarge = base.headlineLarge.copy(fontFamily = face),
        headlineMedium = base.headlineMedium.copy(fontFamily = face),
        headlineSmall = base.headlineSmall.copy(fontFamily = face),
        titleLarge = base.titleLarge.copy(fontFamily = face),
        titleMedium = base.titleMedium.copy(fontFamily = face),
        titleSmall = base.titleSmall.copy(fontFamily = face),
        bodyLarge = base.bodyLarge.copy(fontFamily = face),
        bodyMedium = base.bodyMedium.copy(fontFamily = face),
        bodySmall = base.bodySmall.copy(fontFamily = face),
        labelLarge = base.labelLarge.copy(fontFamily = face),
        labelMedium = base.labelMedium.copy(fontFamily = face),
        labelSmall = base.labelSmall.copy(fontFamily = face),
    )
}

/**
 * Stands [content]'s default text style in [FolioFonts.Text]: for the few surfaces that open without
 * [DuoTheme] over them, so their text wears the app's face too. [DuoTheme] provides the same style itself.
 */
@Composable
internal fun FolioFontScope(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        androidx.compose.material3.LocalTextStyle provides TextStyle(fontFamily = FolioFonts.Text),
        content = content)
}

package com.mccal.folio

import android.content.Context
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
 * letters stand in the Duo's own type rather than the device's.
 *
 * The full faces run past six megabytes apiece, and what Folio draws in them is Latin and digits, so what ships
 * is a subset of each face — Latin, the digits and the punctuation between them, the tabular-numbers feature
 * kept — at some two hundred kilobytes a face. Korean, Chinese and every other script the subset does not carry
 * fall back to the device's fonts per glyph, exactly as they did before these faces arrived.
 *
 * The subsets travel as base64 text under `assets/fonts`, because the road this fork is built by moves text;
 * [install] decodes them once into the app's own files, where a [FontFamily] can stand on the files themselves.
 * This object is the one place that names a font file: a face that carries Korean (Apple SD Gothic Neo, or a
 * combined file) replaces the assets and this list, and every surface follows, because nothing else in the app
 * knows a font's name.
 */
internal object FolioFonts {

    /** [size] is the decoded face's length in bytes: a file already standing at it is not decoded again. */
    private class Face(val asset: String, val file: String, val weight: FontWeight, val size: Long)

    private val textFaces = listOf(
        Face("fonts/sf_pro_text_regular.b64", "sf_pro_text_regular.otf", FontWeight.W400, 184332),
        Face("fonts/sf_pro_text_medium.b64", "sf_pro_text_medium.otf", FontWeight.W500, 209984),
        Face("fonts/sf_pro_text_semibold.b64", "sf_pro_text_semibold.otf", FontWeight.W600, 211984),
        Face("fonts/sf_pro_text_bold.b64", "sf_pro_text_bold.otf", FontWeight.W700, 201168),
    )

    private val displayFaces = listOf(
        Face("fonts/sf_pro_display_regular.b64", "sf_pro_display_regular.otf", FontWeight.W400, 186516),
        Face("fonts/sf_pro_display_semibold.b64", "sf_pro_display_semibold.otf", FontWeight.W600, 228496),
        Face("fonts/sf_pro_display_bold.b64", "sf_pro_display_bold.otf", FontWeight.W700, 218364),
    )

    @Volatile private var installed = false

    /** The face ordinary text stands in, at the weight each call asks for. The device's own until [install] has run. */
    var Text: FontFamily = FontFamily.Default
        private set

    /** The face for large figures: the big clock's own, and any number drawn at display size. */
    var Display: FontFamily = FontFamily.Default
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
            }
            installed = true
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

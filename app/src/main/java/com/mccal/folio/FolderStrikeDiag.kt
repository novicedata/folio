package com.mccal.folio

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Two diagnosis switches for the home folder's opening (Settings › Advanced, beside the
 * Performance log), struck at the owner's word so one build can price the two plates
 * 27.b.8.10.12 laid down, instead of a build per guess. His PerfLog read of 27.b.8.10.11
 * put the opening's median frame at 55.5 ms; with both strikes standing, 27.b.8.10.13 read
 * 93.5 ms — worse, and the read alone cannot say which strike charged it, or whether their
 * nesting did (the column's strike records the glass's plate inside its own). So each
 * strike stands behind its own switch here, and the owner's measure runs four ways on one
 * stand: both off (the folder exactly as 27.b.8.10.11 stood), either one on, both on.
 *
 * Both switches stand off until turned, so a fresh stand is the 27.b.8.10.11 baseline. The
 * word is kept beside the launcher state, so a switch set for a measure is still set after
 * a restart; the draw passes read the flows' plain value, so a word changed in Settings is
 * the word the next opening takes, with no restart owed.
 */
internal object FolderStrikeDiag {
    private val fieldCopyMutable = MutableStateFlow(false)
    /** The field copy struck into its plate (27.b.8.10.12) rather than drawn live (27.b.8.10.11). */
    val fieldCopy: StateFlow<Boolean> = fieldCopyMutable.asStateFlow()
    private val columnMutable = MutableStateFlow(false)
    /** The panel's column struck into its plate while a spring rolls (27.b.8.10.12) rather than drawn live. */
    val column: StateFlow<Boolean> = columnMutable.asStateFlow()

    @Volatile private var loaded = false

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(SettingKeys.PREFS, Context.MODE_PRIVATE)

    fun load(context: Context) {
        if (!loaded) synchronized(this) {
            if (!loaded) {
                val prefs = prefs(context)
                fieldCopyMutable.value = prefs.getBoolean(SettingKeys.FOLDER_FIELD_COPY_STRIKE, false)
                columnMutable.value = prefs.getBoolean(SettingKeys.FOLDER_COLUMN_PLATE, false)
                loaded = true
            }
        }
    }

    fun setFieldCopy(context: Context, value: Boolean) {
        load(context)
        fieldCopyMutable.value = value
        prefs(context).edit().putBoolean(SettingKeys.FOLDER_FIELD_COPY_STRIKE, value).apply()
    }

    fun setColumn(context: Context, value: Boolean) {
        load(context)
        columnMutable.value = value
        prefs(context).edit().putBoolean(SettingKeys.FOLDER_COLUMN_PLATE, value).apply()
    }

    /** The field copy's draw pass reads its word here, in the draw, so a changed word is taken by the next frame drawn. */
    fun fieldCopyOn(): Boolean = fieldCopyMutable.value

    /** The panel column's draw pass reads its word here, in the draw, on the same terms as the field's. */
    fun columnOn(): Boolean = columnMutable.value
}

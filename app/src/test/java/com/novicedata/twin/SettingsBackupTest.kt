package com.novicedata.twin

import android.content.Context
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** A full backup carries every setting and value beside the layout, and a layout-only backup still restores. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsBackupTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    @Before fun clearStores() {
        for (file in SETTINGS_BACKUP_PREFS + listOf("layout_backup_identity", "app_catalog")) {
            context.getSharedPreferences(file, Context.MODE_PRIVATE).edit().clear().commit()
        }
        File(context.filesDir, "app-icons").deleteRecursively()
        File(context.filesDir, "simple_restore.json").delete()
    }

    private fun prefs(file: String) = context.getSharedPreferences(file, Context.MODE_PRIVATE)

    @Test fun `every value type round-trips with its type kept`() {
        prefs("glass_lab").edit()
            .putFloat("blur", 12.5f).putInt("interval", 3).putLong("stamp", 1234567890123L)
            .putBoolean("enabled", true).putString("look", "frost")
            .putStringSet("unchecked", setOf("a", "b")).commit()
        val settings = encodeFullSettings(context)
        prefs("glass_lab").edit().clear().putFloat("blur", 1f).commit()

        restoreFullSettings(context, settings)

        val restored = prefs("glass_lab")
        assertEquals(12.5f, restored.getFloat("blur", 0f))
        assertEquals(3, restored.getInt("interval", 0))
        assertEquals(1234567890123L, restored.getLong("stamp", 0L))
        assertTrue(restored.getBoolean("enabled", false))
        assertEquals("frost", restored.getString("look", null))
        assertEquals(setOf("a", "b"), restored.getStringSet("unchecked", emptySet()))
    }

    @Test fun `install and account state stays out of the file`() {
        prefs("twin").edit()
            .putString("supporter_code", "SECRET").putString("launch_log", "com.example.mail|1")
            .putString("recent_apps", "com.example.mail").putFloat("fold_open_ms", 480f)
            .putBoolean("dev_unlocked", true).commit()
        prefs("layout_backup_identity").edit().putString("scope", "this-install").commit()
        prefs("focus_rules").edit().putString("sleep", "android-rule-id").putLong("dismissed_until", 99L).commit()
        prefs("launcher").edit().putString("state_v9_backup", "{}").putBoolean("initialized", true).commit()

        val text = encodeFullSettings(context).toString()

        assertFalse(text.contains("SECRET"))
        assertFalse(text.contains("launch_log"))
        assertFalse(text.contains("this-install"))
        assertFalse(text.contains("android-rule-id"))
        assertFalse(text.contains("state_v9_backup"))
        val twin = JSONObject(text).getJSONObject("prefs").getJSONObject("twin")
        assertEquals(480f, decodeSettingsValue(twin.getJSONObject("fold_open_ms")) as Float)
        assertEquals(true, decodeSettingsValue(twin.getJSONObject("dev_unlocked")))
        assertTrue(JSONObject(text).getJSONObject("prefs").getJSONObject("focus_rules").has("dismissed_until"))
    }

    @Test fun `the state overlay restores settings and leaves the restored layout alone`() {
        // The phone the backup came from: a setting, a numeric value, and its own layout keys.
        prefs("launcher").edit().putString("state", JSONObject()
            .put("schema", 10).put("glassTint", 0.42).put("iconStyle", "TINTED")
            .put("homeSlots", org.json.JSONArray(listOf("old.app/.Main")))
            .put("widgets", org.json.JSONArray().put(JSONObject().put("slot", 0).put("id", 77)))
            .put("badgesSeen", JSONObject().put("com.example.mail", 4)).toString()).commit()
        val settings = encodeFullSettings(context)
        // This phone after the layout half restored: its layout, widgets needing binding, default settings.
        prefs("launcher").edit().putString("state", JSONObject()
            .put("schema", 10).put("glassTint", 0.0)
            .put("homeSlots", org.json.JSONArray(listOf("new.app/.Main")))
            .put("widgets", org.json.JSONArray().put(JSONObject().put("slot", 0).put("id", NEEDS_BINDING_WIDGET)))
            .toString()).commit()

        restoreFullSettings(context, settings)

        val state = JSONObject(prefs("launcher").getString("state", "{}"))
        assertEquals(0.42, state.getDouble("glassTint"), 0.0001)
        assertEquals("TINTED", state.getString("iconStyle"))
        assertEquals("new.app/.Main", state.getJSONArray("homeSlots").getString(0))
        assertEquals(NEEDS_BINDING_WIDGET, state.getJSONArray("widgets").getJSONObject(0).getInt("id"))
        assertFalse(state.has("badgesSeen"))
    }

    @Test fun `a store emptied on the old phone is emptied here too`() {
        val settings = encodeFullSettings(context)
        prefs("appearance").edit().putString("mode", "DARK").commit()

        restoreFullSettings(context, settings)

        assertTrue(prefs("appearance").all.isEmpty())
    }

    @Test fun `custom icon pictures and the Simple snapshot travel`() {
        val name = "0123456789abcdef0123456789abcdef01234567.png"
        val dir = File(context.filesDir, "app-icons").apply { mkdirs() }
        File(dir, name).writeBytes(byteArrayOf(1, 2, 3, 4))
        File(context.filesDir, "simple_restore.json").writeText("""{"version":1}""")
        val settings = encodeFullSettings(context)
        File(dir, name).delete()
        File(context.filesDir, "simple_restore.json").delete()

        restoreFullSettings(context, settings)

        assertEquals(listOf<Byte>(1, 2, 3, 4), File(dir, name).readBytes().toList())
        assertEquals("""{"version":1}""", File(context.filesDir, "simple_restore.json").readText())
    }

    @Test fun `an unknown store or picture name is refused, not written`() {
        val settings = JSONObject().put("format", SETTINGS_BACKUP_FORMAT)
            .put("prefs", JSONObject().put("somewhere_else", JSONObject()))
        try {
            restoreFullSettings(context, settings)
            fail("an unknown store must be refused")
        } catch (expected: IllegalArgumentException) {
            // Refused before anything was written.
        }
        val pictures = JSONObject().put("format", SETTINGS_BACKUP_FORMAT)
            .put("iconPictures", JSONObject().put("../escape.png", "AA=="))
        try {
            restoreFullSettings(context, pictures)
            fail("an unknown picture name must be refused")
        } catch (expected: IllegalArgumentException) {
            // Refused before anything was written.
        }
    }

    @Test fun `a layout-only backup has no settings and a full one is recognised`() {
        assertNull(fullSettingsOf("""{"version":3}"""))
        val full = JSONObject().put("version", 3).put("settings", encodeFullSettings(context))
        assertEquals(SETTINGS_BACKUP_FORMAT, fullSettingsOf(full.toString())?.getInt("format"))
    }

    @Test fun `a backup written before the rename restores into the Twin stores`() {
        // The names a Folio backup carries: its two stores, the teal accent value, the state key and its
        // own app entry. Every one must land under Twin's name, with nothing left in a store of the old name.
        val settings = JSONObject().put("format", SETTINGS_BACKUP_FORMAT)
            .put("prefs", JSONObject()
                .put("folio", JSONObject().put("fold_open_ms", encodeSettingsValue(480f))
                    .put("supporter_code", encodeSettingsValue("SECRET")))
                .put("folio_motion", JSONObject().put("reduce", encodeSettingsValue(true)))
                .put("appearance", JSONObject().put("accent", encodeSettingsValue("FOLIO_TEAL"))))
            .put("launcherState", JSONObject()
                .put("folioPanels", false)
                .put("pinned", org.json.JSONArray(listOf("com.mccal.folio.dev/com.mccal.folio.FolioSettingsApp"))))
        prefs("launcher").edit().putString("state", "{}").commit()

        restoreFullSettings(context, settings)

        assertEquals(480f, prefs("twin").getFloat("fold_open_ms", 0f))
        assertNull(prefs("twin").getString("supporter_code", null))
        assertTrue(prefs("twin_motion").getBoolean("reduce", false))
        assertEquals("TWIN_TEAL", prefs("appearance").getString("accent", null))
        assertTrue(prefs("folio").all.isEmpty())
        assertTrue(prefs("folio_motion").all.isEmpty())
        val state = JSONObject(prefs("launcher").getString("state", "{}"))
        assertEquals(false, state.getBoolean("twinPanels"))
        assertFalse(state.has("folioPanels"))
        // `pinned` is a layout key: the layout half restores it, so the settings overlay leaves it alone.
        assertFalse(state.has("pinned"))
    }
}

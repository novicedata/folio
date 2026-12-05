package com.mccal.folio

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import org.json.JSONObject
import java.lang.ref.WeakReference

/**
 * Quick Settings tiles for Samsung's pull-down: Spotlight and the Control Center. Toggles go through the
 * running [LauncherModel] when there is one (so Home never writes an older value back), otherwise straight
 * into the saved launcher state that Folio reads on start. The island, notifications, dock-over-apps and
 * StandBy tiles went with the features they switched.
 */
internal object FolioSettingsBridge {
    @Volatile var liveModel: WeakReference<LauncherModel>? = null

    private fun model() = liveModel?.get()

    fun value(context: Context, key: String, default: Boolean, fromState: (LauncherState) -> Boolean): Boolean =
        model()?.let { fromState(it.state.value) } ?: runCatching {
            JSONObject(context.getSharedPreferences(SettingKeys.PREFS, 0).getString(SettingKeys.STATE, "{}") ?: "{}").optBoolean(key, default)
        }.getOrDefault(default)

    fun set(context: Context, key: String, value: Boolean, viaModel: (LauncherModel, Boolean) -> Unit) {
        val live = model()
        if (live != null) { viaModel(live, value); return }
        val prefs = context.getSharedPreferences(SettingKeys.PREFS, 0)
        val raw = prefs.getString(SettingKeys.STATE, null) ?: return // nothing saved yet: Folio hasn't run, keep defaults
        runCatching { prefs.edit().putString(SettingKeys.STATE, JSONObject(raw).put(key, value).toString()).apply() }
    }

    fun setTweakOption(context: Context, tweakId: String, optionId: String, value: String) {
        val live = model()
        if (live != null) {
            live.setTweakOption(tweakId, optionId, value)
            return
        }
        val prefs = context.getSharedPreferences(SettingKeys.PREFS, 0)
        val raw = prefs.getString(SettingKeys.STATE, null) ?: return
        runCatching {
            val root = JSONObject(raw)
            val opts = root.optJSONObject("tweakOptions") ?: JSONObject()
            val twk = opts.optJSONObject(tweakId) ?: JSONObject()
            twk.put(optionId, value)
            opts.put(tweakId, twk)
            root.put("tweakOptions", opts)
            prefs.edit().putString(SettingKeys.STATE, root.toString()).apply()
        }
    }
}

/** Opens an activity from a tile and closes the pull-down (Android 14+ requires a PendingIntent). */
@Suppress("DEPRECATION")
@android.annotation.SuppressLint("StartActivityAndCollapseDeprecated") // the Intent form only runs below Android 14 // english-only
private fun TileService.openAndCollapse(intent: Intent) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (Build.VERSION.SDK_INT >= 34) {
        startActivityAndCollapse(PendingIntent.getActivity(this, intent.hashCode(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    } else startActivityAndCollapse(intent)
}

class SpotlightTileService : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    override fun onClick() {
        val open = {
            SpotlightRequest.request()
            openAndCollapse(Intent(this, MainActivity::class.java))
        }
        if (isLocked) unlockAndRun(open) else open()
    }
}

/** Opens Folio's Control Center panel over the open app (or the phone's own, or the gestures setup page) from the pull-down. */
class ControlCenterTileService : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    override fun onClick() {
        val open = { openAndCollapse(Intent(this, ShadeShortcutQuickSettings::class.java)) }
        if (isLocked) unlockAndRun(open) else open()
    }
}

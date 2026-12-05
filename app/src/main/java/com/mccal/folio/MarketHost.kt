package com.mccal.folio

import com.mccal.folio.market.Capability
import com.mccal.folio.market.PackageChange
import com.mccal.folio.market.PackageHost
import com.mccal.folio.market.TweakBundle
import com.mccal.folio.market.TweakId
import com.mccal.folio.market.TweakSetting
import org.json.JSONArray
import org.json.JSONObject

/**
 * The part of the launcher a package may change. `:market` knows nothing about Folio's model, and everything a package
 * does goes through here, so what a package can reach is this file and nothing else.
 */
internal interface MarketLauncher {
    val state: LauncherState
    fun installTweak(feature: TweakFeature)
    fun removeTweak(feature: TweakFeature)
    fun setFeatureScope(id: String, screen: FolioScreen, value: ScopeValue)

    /** Puts a tweak's options back exactly (the ones a package restore saved). Read-only launchers ignore it. */
    fun setTweakOptions(id: String, options: Map<String, String>) = Unit
    fun applyTheme(theme: FolioTheme)

    /** Duet's look and the fold intensity, from a package. Read-only launchers ignore it. */
    fun setDuet(options: com.mccal.folio.duet.DuetOptions, intensity: Float) = Unit

    /** Adds a packaged page effect to the picker. Nothing is chosen for the user; returns nothing to restore. */
    fun addPageEffect(effect: PackagedPageEffect) = Unit

    /** Takes a packaged page effect out of the picker again (remove, Undo, Safe Mode). */
    fun removePageEffect(id: String) = Unit
}

/** The real launcher behind [MarketLauncher]. */
internal class ModelLauncher(private val model: LauncherModel) : MarketLauncher {
    override val state get() = model.state.value
    override fun installTweak(feature: TweakFeature) = model.installTweak(feature)
    override fun removeTweak(feature: TweakFeature) = model.removeTweak(feature)
    override fun setTweakOptions(id: String, options: Map<String, String>) = model.setTweakOptions(id, options)
    override fun setFeatureScope(id: String, screen: FolioScreen, value: ScopeValue) = model.setFeatureScope(id, screen, value)
    override fun addPageEffect(effect: PackagedPageEffect) = model.addPackagedEffect(effect)
    override fun removePageEffect(id: String) = model.removePackagedEffect(id)
    override fun applyTheme(theme: FolioTheme) = model.applyTheme(theme)
    override fun setDuet(options: com.mccal.folio.duet.DuetOptions, intensity: Float) = model.setDuet(options, intensity)
}

/**
 * Applies a package's changes to Folio, and puts back what they replaced.
 *
 * [capabilities] is only what this build really does: a package asking for anything else is told it needs a newer
 * Folio rather than being half applied. Layouts, wallpapers and icon-pack links come in later phases.
 */
internal class MarketHost(private val launcher: MarketLauncher) : PackageHost {
    override val capabilities = setOf(
        Capability.THEME,
        Capability.APP_PANELS,
        Capability.DOCK_MAGNIFY,
        Capability.NOTIFICATION_APP_ROW,
        Capability.TINT_NOTIFICATIONS,
        Capability.TINT_MEDIA,
        Capability.PAGE_EFFECTS,
        Capability.PAGE_EFFECT_CHANNELS,
        Capability.FOLD_TRANSITION,
        Capability.STANDBY_2,
    )

    // Added from the Market or from Settings' Tweak Library: either way it's in installedTweaks.
    override fun hasTweak(id: String): Boolean = id in launcher.state.installedTweaks

    // Read ahead of the change, so a kill between the change and the installer noting its snapshot can still put it back.
    override fun snapshotBefore(change: PackageChange): String? = when (change) {
        is PackageChange.Theme -> FolioTheme.of(launcher.state, PREVIOUS_THEME).toJson().toString()
        is PackageChange.Tweaks -> tweakSnapshot(launcher.state, change.bundle)
        is PackageChange.PageEffect -> ""
        else -> null
    }

    override fun apply(change: PackageChange): String = when (change) {
        is PackageChange.Theme -> {
            val theme = FolioTheme.fromJson(change.json) ?: error("that theme file isn't one Folio can read")
            val before = FolioTheme.of(launcher.state, PREVIOUS_THEME).toJson().toString()
            launcher.applyTheme(theme)
            before
        }
        is PackageChange.Tweaks -> {
            val before = tweakSnapshot(launcher.state, change.bundle)
            change.bundle.tweaks.forEach(::applyTweak)
            before
        }
        is PackageChange.PageEffect -> {
            launcher.addPageEffect(PackagedPageEffect.of(change.id, change.name, change.maxRotation, change.pivot,
                change.shrink, change.cameraWidths, change.channels?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }))
            ""
        }
        // Reading a package already refuses kinds this Folio can't apply; this is the belt to that's braces.
        else -> error("Folio can't apply that yet")
    }

    override fun restore(change: PackageChange, snapshot: String) {
        when (change) {
            is PackageChange.Theme -> FolioTheme.fromJson(snapshot)?.let(launcher::applyTheme)
            is PackageChange.Tweaks -> restoreTweaks(snapshot)
            is PackageChange.PageEffect -> launcher.removePageEffect(change.id)
            else -> Unit
        }
    }

    // Only tweaks for now: they are what a person changes after a package sets them (screens, options, Duet's look).
    override fun canUpdateInPlace(old: PackageChange, new: PackageChange): Boolean =
        old is PackageChange.Tweaks && new is PackageChange.Tweaks

    override fun updateInPlace(old: PackageChange, snapshot: String, new: PackageChange): String {
        check(old is PackageChange.Tweaks && new is PackageChange.Tweaks) { "only tweaks update in place" }
        return updateTweaks(old.bundle, snapshot, new.bundle)
    }

    /**
     * Why an update keeps the person's settings: it moves each tweak from what the old version set to what the new
     * one sets, one setting at a time, instead of putting everything back as it was before the package and setting it
     * again.
     *
     * - A setting both versions give the same value is left as it is now, whatever the person did with it since.
     * - A setting the new version changes takes the new value, unless the person had already moved it off the old
     *   version's value; then theirs stays ("Keep my changes", McCal 4 Oct).
     * - A tweak only the new version names goes on as at a first install; one only the old version named goes back to
     *   how it was before the package, as Remove would put it.
     * - A tweak's options in Settings, which no package sets, are never touched.
     *
     * Returns the snapshot the new version keeps: still what was there before the package, so Remove puts back the same
     * Home it would have before the update.
     */
    private fun updateTweaks(old: TweakBundle, snapshot: String, new: TweakBundle): String {
        val before = snapshotEntries(snapshot)
        val kept = JSONArray()
        for (setting in new.tweaks) {
            val feature = featureFor(setting.id) ?: continue
            val was = old.tweaks.firstOrNull { it.id == setting.id }
            // Written before anything changes, as at install, when the old version had nothing to say for this tweak.
            val entry = before[setting.id.id]?.takeIf { was != null } ?: tweakEntry(launcher.state, setting, feature)
            // The old version left Duet's look alone, so the look now is the one to put back if this one changes it.
            if (setting.id == TweakId.DUET && setting.options.isNotEmpty() && !entry.has("duet")) {
                entry.put("duet", launcher.state.duet.toJson()).put("foldIntensity", launcher.state.foldIntensity.toDouble())
            }
            kept.put(entry)
            if (was == null) applyTweak(setting) else moveTweak(was, setting, feature)
        }
        // Last, so a tweak both versions name is settled first.
        for (gone in old.tweaks) {
            if (new.tweaks.none { it.id == gone.id }) before[gone.id.id]?.let(::restoreTweak)
        }
        return kept.toString()
    }

    /** One tweak both versions name, moved from what [was] set to what [now] sets, keeping what the person chose. */
    private fun moveTweak(was: TweakSetting, now: TweakSetting, feature: TweakFeature) {
        val installed = feature.id in launcher.state.installedTweaks
        if (was.enabled != now.enabled) {
            // The new version turns the tweak on or off. If the person hadn't already done that themselves, it goes the
            // way a first install of the new version would; otherwise their choice is the one asked for anyway.
            if (installed == was.enabled) {
                applyTweak(now)
                return
            }
        }
        for ((screen, from, to) in listOf(
            Triple(FolioScreen.COVER, was.cover, now.cover),
            Triple(FolioScreen.INNER, was.inner, now.inner),
        )) {
            if (from == to) continue
            // The value the old version set, still there: the person left this screen alone.
            if (FeatureScopes.value(launcher.state.featureScopes, feature.id, screen) == scopeFor(from)) {
                launcher.setFeatureScope(feature.id, screen, scopeFor(to))
            }
        }
        if (now.id == TweakId.DUET && now.enabled) moveDuet(was.options, now.options)
    }

    /** Duet's look, one key at a time by the same rule. A key the new version leaves out stays as it is now. */
    private fun moveDuet(was: Map<String, Any>, now: Map<String, Any>) {
        val state = launcher.state
        val look = state.duet.toJson()
        var intensity = state.foldIntensity
        var changed = false
        for (key in DUET_KEYS + INTENSITY) {
            val to = now[key] ?: continue
            val from = was[key]
            if (from != null && same(from, to)) continue
            val mine: Any? = if (key == INTENSITY) state.foldIntensity.toDouble() else look.opt(key)
            if (from != null && !same(mine, from)) continue
            if (key == INTENSITY) intensity = (to as? Number)?.toFloat() ?: continue else look.put(key, to)
            changed = true
        }
        if (changed) launcher.setDuet(com.mccal.folio.duet.DuetOptions.fromJson(look), intensity)
    }

    private fun applyTweak(setting: TweakSetting) {
        val feature = featureFor(setting.id) ?: return
        if (setting.enabled) launcher.installTweak(feature) else launcher.removeTweak(feature)
        launcher.setFeatureScope(feature.id, FolioScreen.COVER, scopeFor(setting.cover))
        launcher.setFeatureScope(feature.id, FolioScreen.INNER, scopeFor(setting.inner))
        // A package that turns Duet off sets no options for it.
        if (setting.id == TweakId.DUET && setting.enabled && setting.options.isNotEmpty()) applyDuet(setting.options)
    }

    /** Only the keys the package set change; the rest keep what the person has. [DuetOptions.fromJson] clamps. */
    private fun applyDuet(options: Map<String, Any>) {
        val state = launcher.state
        val merged = state.duet.toJson()
        for (key in DUET_KEYS) options[key]?.let { merged.put(key, it) }
        val intensity = (options[INTENSITY] as? Double)?.toFloat() ?: state.foldIntensity
        launcher.setDuet(com.mccal.folio.duet.DuetOptions.fromJson(merged), intensity)
    }

    private fun restoreTweaks(snapshot: String) {
        val array = runCatching { JSONArray(snapshot) }.getOrNull() ?: return
        for (i in 0 until array.length()) array.optJSONObject(i)?.let(::restoreTweak)
    }

    /** Puts one tweak back the way a snapshot entry ([tweakEntry]) says it was. */
    private fun restoreTweak(json: JSONObject) {
        val feature = featureFor(TweakId.from(json.optString("id")) ?: return) ?: return
        if (json.optBoolean("installed")) launcher.installTweak(feature) else launcher.removeTweak(feature)
        for (screen in FolioScreen.entries) {
            val value = ScopeValue.entries.firstOrNull { it.name == json.optString(screen.name) } ?: ScopeValue.DEFAULT
            launcher.setFeatureScope(feature.id, screen, value)
        }
        // Turning a tweak off forgets its options, so removing the package has to put them back with it.
        launcher.setTweakOptions(feature.id, json.optJSONObject("options")?.let { o -> o.keys().asSequence().associateWith { o.optString(it) } }.orEmpty())
        // Removing the package puts back the look it replaced, not the default.
        json.optJSONObject("duet")?.let { launcher.setDuet(com.mccal.folio.duet.DuetOptions.fromJson(it), json.optDouble("foldIntensity", 1.0).toFloat()) }
    }

    private companion object {
        const val PREVIOUS_THEME = "Before this package"
        const val INTENSITY = "intensity"

        /** Duet's options a package may set, apart from [INTENSITY], which is the fold's own slider. */
        val DUET_KEYS = listOf("style", "frost", "darkening", "perspective", "direction")

        fun featureFor(id: TweakId): TweakFeature? = TweakFeatures.firstOrNull { it.id == id.id }

        /** A bundle that leaves out a screen means "not there": an override, not the tweak's own default. */
        fun scopeFor(on: Boolean) = if (on) ScopeValue.DEFAULT else ScopeValue.OFF

        /** Equal as options: numbers by value, since a look read back from JSON has floats where a package had doubles. */
        fun same(a: Any?, b: Any?): Boolean =
            if (a is Number && b is Number) kotlin.math.abs(a.toDouble() - b.toDouble()) < 1e-4 else a?.toString() == b?.toString()

        /** A snapshot's entries by tweak id. */
        fun snapshotEntries(snapshot: String): Map<String, JSONObject> {
            val array = runCatching { JSONArray(snapshot) }.getOrNull() ?: return emptyMap()
            return (0 until array.length()).mapNotNull { array.optJSONObject(it) }.associateBy { it.optString("id") }
        }

        /** What the tweaks in [bundle] looked like before, so removing the package puts them back exactly. */
        fun tweakSnapshot(state: LauncherState, bundle: TweakBundle): String {
            val array = JSONArray()
            for (setting in bundle.tweaks) {
                val feature = featureFor(setting.id) ?: continue
                array.put(tweakEntry(state, setting, feature))
            }
            return array.toString()
        }

        /** One tweak as it is now, for a snapshot: on the phone or not, each screen, its options, and Duet's look. */
        fun tweakEntry(state: LauncherState, setting: TweakSetting, feature: TweakFeature): JSONObject {
            val json = JSONObject()
                .put("id", setting.id.id)
                .put("installed", feature.id in state.installedTweaks)
            for (screen in FolioScreen.entries) {
                json.put(screen.name, FeatureScopes.value(state.featureScopes, feature.id, screen).name)
            }
            json.put("options", JSONObject(state.tweakOptions[feature.id].orEmpty()))
            if (setting.id == TweakId.DUET && setting.options.isNotEmpty()) {
                json.put("duet", state.duet.toJson()).put("foldIntensity", state.foldIntensity.toDouble())
            }
            return json
        }
    }
}

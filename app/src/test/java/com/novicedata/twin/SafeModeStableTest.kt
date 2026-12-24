package com.novicedata.twin

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SafeModeStableTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before fun clean() { context.getSharedPreferences("safe_mode", 0).edit().clear().commit() }

    private fun pastTheWindow() = shadowOf(Looper.getMainLooper()).idleFor(31, TimeUnit.SECONDS)

    private fun enterSafeMode() {
        SafeMode.onStart(context) { emptyList() }
        SafeMode.onCrash(context)
        SafeMode.onStart(context) { emptyList() }
        SafeMode.onCrash(context)
        SafeMode.onStart(context) { emptyList() }
        assertTrue(SafeMode.active)
    }

    @Test fun `Safe Mode pauses enabled tweaks without losing the choices on restart`() {
        val saved = LauncherState(installedTweaks = setOf("dockMagnify", "pageEffects"),
            dockMagnify = true, pageEffect = PageEffect.CAROUSEL)
        enterSafeMode()
        val paused = SafeMode.effective(saved)
        assertEquals(saved.installedTweaks, paused.installedTweaks)
        assertFalse(paused.dockMagnify)
        assertEquals(PageEffect.NONE, paused.pageEffect)

        SafeMode.exit(context)
        SafeMode.onStart(context) { emptyList() }
        val resumed = SafeMode.effective(saved)
        assertTrue(resumed.dockMagnify)
        assertEquals(PageEffect.CAROUSEL, resumed.pageEffect)
    }

    @Test fun `a stable run in Safe Mode keeps it on until Restart Normally`() {
        enterSafeMode()
        pastTheWindow()
        SafeMode.markStable(context)
        SafeMode.onStart(context) { emptyList() }
        assertTrue(SafeMode.active)

        SafeMode.exit(context)
        SafeMode.onStart(context) { emptyList() }
        assertFalse(SafeMode.active)
    }

    @Test fun `a crash after a long run in Safe Mode keeps Safe Mode on for the next launch`() {
        enterSafeMode()
        pastTheWindow()
        SafeMode.onCrash(context)
        SafeMode.onStart(context) { emptyList() }
        assertTrue(SafeMode.active)
    }

    @Test fun `outside Safe Mode a stable run still forgets an earlier quick crash`() {
        SafeMode.onStart(context) { emptyList() }
        SafeMode.onCrash(context)
        SafeMode.onStart(context) { emptyList() }
        assertFalse(SafeMode.active)

        pastTheWindow()
        SafeMode.markStable(context)
        SafeMode.onStart(context) { emptyList() }
        SafeMode.onCrash(context)
        SafeMode.onStart(context) { emptyList() }
        assertFalse("the earlier crash was forgotten, so one more is not two", SafeMode.active)
    }
}

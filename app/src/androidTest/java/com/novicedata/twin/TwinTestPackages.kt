package com.novicedata.twin

import androidx.test.platform.app.InstrumentationRegistry

/** Package names at run time: debug builds are "com.novicedata.twin.dev" (tests ".dev.test"), so tests never hard-code them. */
object TwinTestPackages {
    val app: String get() = InstrumentationRegistry.getInstrumentation().targetContext.packageName
    val test: String get() = InstrumentationRegistry.getInstrumentation().context.packageName
}

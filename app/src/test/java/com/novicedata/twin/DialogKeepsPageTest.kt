package com.novicedata.twin

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.window.Dialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Compose rebuilds a dialog's window when the display density changes.
 * [TwinDialog] keeps the selected Settings page across that rebuild.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class DialogKeepsPageTest {
    @get:Rule val compose = createComposeRule()

    private var density by mutableStateOf(1f)

    private fun setPage(host: @androidx.compose.runtime.Composable (@androidx.compose.runtime.Composable () -> Unit) -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density)) {
                host {
                    var page by rememberSaveable { mutableStateOf("Overview") }
                    Column {
                        Text(page, Modifier.testTag("page"))
                        Text("go", Modifier.testTag("go").clickable { page = "General" })
                    }
                }
            }
        }
    }

    @Test fun `a plain dialog loses its page when the density changes`() {
        setPage { content -> Dialog(onDismissRequest = {}) { content() } }
        compose.onNodeWithTag("go").performClick()
        compose.onNodeWithTag("page").assertTextEquals("General")
        density = 1.2f
        compose.waitForIdle()
        // This is the bug: kept here so that if Compose ever stops rebuilding the window, the wrapper can go.
        compose.onNodeWithTag("page").assertTextEquals("Overview")
    }

    @Test fun `the Twin dialog keeps its page when the density changes`() {
        setPage { content -> TwinDialog(onDismissRequest = {}) { content() } }
        compose.onNodeWithTag("go").performClick()
        compose.onNodeWithTag("page").assertTextEquals("General")
        density = 1.2f
        compose.waitForIdle()
        compose.onNodeWithTag("page").assertTextEquals("General")
        density = 1f
        compose.waitForIdle()
        compose.onNodeWithTag("page").assertTextEquals("General")
    }
}

package com.tkwebse.neontimer

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Isolated emulator only; launch the same MainActivity as the installed app. */
@RunWith(AndroidJUnit4::class)
class RingEffectUiTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun assertMode(tag: String, mode: RingFx) {
        ui.onNodeWithTag(tag).assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, mode.displayName))
    }

    private fun capture(name: String) {
        val dir = ui.activity.getExternalFilesDir(null) ?: error("No screenshot directory")
        val bitmap = ui.onRoot().captureToImage().asAndroidBitmap()
        File(dir, name).outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun chosenEffectIsVisibleBeforeAndAfterStartAndPersists() {
        ui.onNodeWithTag("ringModePreview", useUnmergedTree = true).assertIsDisplayed()
        assertMode("ringModeSelector", RingFx.BEAM)
        ui.onNodeWithText("（静止表示）", substring = true, useUnmergedTree = true).assertIsDisplayed()
        val beam = ui.onNodeWithTag("ringModePreview", useUnmergedTree = true).captureToImage().asAndroidBitmap()
        capture("neon-picker-beam.png")
        ui.onNodeWithTag("ringModeSelector").performClick()
        assertMode("ringModeSelector", RingFx.AURORA)
        val aurora = ui.onNodeWithTag("ringModePreview", useUnmergedTree = true).captureToImage().asAndroidBitmap()
        assertTrue(!beam.sameAs(aurora))
        capture("neon-picker-aurora.png")
        ui.onNodeWithTag("ringModeSelector").performClick()
        assertMode("ringModeSelector", RingFx.BOTH)
        val both = ui.onNodeWithTag("ringModePreview", useUnmergedTree = true).captureToImage().asAndroidBitmap()
        assertTrue(!aurora.sameAs(both) && !beam.sameAs(both))
        capture("neon-picker-both.png")
        ui.onNodeWithTag("timeRow5").performClick()
        ui.onNodeWithText("リング演出：両方").assertIsDisplayed()
        assertMode("timerDial", RingFx.BOTH)
        val running = TimerStore.load(ui.activity)
        assertTrue(running.endAt > System.currentTimeMillis())
        assertEquals(5, running.totalMin)
        assertEquals(RingFx.BOTH.ordinal, running.ringFx)
        capture("neon-timer-running.png")

        // Reset stops only the timer, not the chosen ring or theme; start again.
        ui.onNodeWithText("RESET").performClick()
        ui.onNodeWithText("リング演出：両方").assertIsDisplayed()
        assertMode("timerDial", RingFx.BOTH)
        assertEquals(0L, TimerStore.load(ui.activity).endAt)
        capture("neon-timer-idle.png")
        ui.onNodeWithText("▶ START").performClick()
        assertMode("timerDial", RingFx.BOTH)
        assertTrue(TimerStore.load(ui.activity).endAt > System.currentTimeMillis())
        ui.onNodeWithText("RESET").performClick()
        ui.onNodeWithText("‹ NEON").performClick()
        assertMode("ringModeSelector", RingFx.BOTH)
        ui.onNodeWithTag("ringModeSelector").performClick()
        assertMode("ringModeSelector", RingFx.BEAM)
        assertEquals(RingFx.BEAM.ordinal, TimerStore.load(ui.activity).ringFx)
        assertEquals(running.skin, TimerStore.load(ui.activity).skin)
    }
}

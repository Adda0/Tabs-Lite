package com.gbros.tabslite.ui.tuner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.gbros.tabslite.audio.TunerReading
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class TunerLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    @Config(qualifiers = "w360dp-h640dp-port")
    fun noteDoesNotCoverTheTrailInPortrait() = assertNoteBelowTrail()

    @Test
    @Config(qualifiers = "w640dp-h360dp-land")
    fun noteDoesNotCoverTheTrailInLandscape() = assertNoteBelowTrail()

    private fun assertNoteBelowTrail() {
        compose.setContent {
            AppTheme {
                TunerScreen(
                    state = TunerUiState(
                        reading = TunerReading(hz = 110.45, targetMidi = 45, cents = 7.0, stringIndex = 1, inTune = false),
                        trail = listOf(4f, 5f, 7f),
                    ),
                    permission = MicrophonePermission.Granted,
                    onNavigateBack = {},
                    onNavigateToAccount = {},
                    onNavigateToTuningPicker = {},
                    onRequestPermission = {},
                    onOpenAppSettings = {},
                    onRetryMicrophone = {},
                    onModeChange = {},
                    onStringClick = {},
                    onPlayTone = {},
                    onA4Change = {},
                    onHapticsChange = {},
                )
            }
        }
        val trail = compose.onNodeWithTag("tuner-pitch-trail").assertIsDisplayed().getUnclippedBoundsInRoot()
        val note = compose.onNodeWithTag("tuner-current-note").assertIsDisplayed().getUnclippedBoundsInRoot()
        compose.onNodeWithText("+7¢").assertIsDisplayed()
        assertTrue("The note starts below the pitch trail: $trail, $note", trail.bottom <= note.top)
    }
}

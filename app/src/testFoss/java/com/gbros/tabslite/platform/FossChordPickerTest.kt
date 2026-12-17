package com.gbros.tabslite.platform

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.gbros.tabslite.R
import com.gbros.tabslite.data.chord.Instrument
import com.gbros.tabslite.ui.common.nameRes
import com.gbros.tabslite.ui.tab.InstrumentSelector
import com.gbros.tabslite.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w384dp-h832dp-mdpi")
class FossChordPickerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun sevenStringGuitarCanBeSelectedWithoutAnUpgradeBadge() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var selected = Instrument.Guitar
        compose.setContent {
            AppTheme {
                InstrumentSelector(
                    instrument = Instrument.Guitar,
                    tuning = null,
                    isPlus = true,
                    onInstrumentSelected = { selected = it },
                    onTuningSelected = {},
                    onNavigateToAccount = { error("No account is needed to change instruments") },
                )
            }
        }
        compose.onNodeWithContentDescription(context.getString(R.string.chord_instrument_menu_description)).performClick()
        compose.onNodeWithContentDescription(context.getString(R.string.plus_badge_unlocked_description)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(Instrument.SevenStringGuitar.nameRes)).performClick()
        compose.runOnIdle { assertEquals(Instrument.SevenStringGuitar, selected) }
    }
}

package com.gbros.tabslite.data

import kotlin.test.Test
import kotlin.test.assertEquals

class ForkSettingsTest {
    @Test
    fun legacyColumnDefaultsAreReadAlongsideNumericCounts() {
        for ((value, count) in listOf("true" to 2, "false" to 1, "4" to 4, "0" to 1, "other" to 1)) {
            assertEquals(count, Settings.fromPreferences(mapOf("TWO_COLUMN_VIEW_DEFAULT" to value)).fork.columnCountDefault)
        }
        assertEquals(1, Settings.fromPreferences(emptyMap()).fork.columnCountDefault)
    }

    @Test
    fun fullScreenLayoutIsOnUnlessTurnedOff() {
        assertEquals(true, Settings.fromPreferences(emptyMap()).fork.fullScreenLayout)
        assertEquals(false, Settings.fromPreferences(mapOf("FULL_SCREEN_LAYOUT" to "false")).fork.fullScreenLayout)
        assertEquals(true, Settings.fromPreferences(mapOf("FULL_SCREEN_LAYOUT" to "other")).fork.fullScreenLayout)
    }

    @Test
    fun fitToScreenOnOpenIsOffUnlessTurnedOn() {
        assertEquals(false, Settings.fromPreferences(emptyMap()).fork.fitToScreenOnOpen)
        assertEquals(true, Settings.fromPreferences(mapOf("FIT_TO_SCREEN_ON_OPEN" to "true")).fork.fitToScreenOnOpen)
        assertEquals(false, Settings.fromPreferences(mapOf("FIT_TO_SCREEN_ON_OPEN" to "other")).fork.fitToScreenOnOpen)
    }

    @Test
    fun clickSoundsAreOnUnlessTurnedOff() {
        assertEquals(true, Settings.fromPreferences(emptyMap()).fork.clickSounds)
        assertEquals(false, Settings.fromPreferences(mapOf("CLICK_SOUNDS" to "false")).fork.clickSounds)
        assertEquals(true, Settings.fromPreferences(mapOf("CLICK_SOUNDS" to "other")).fork.clickSounds)
    }
}

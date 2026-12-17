package com.gbros.tabslite.ui.tab

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AutoscrollTempoTest {
    @Test
    fun tempoHeaderReadsBpmAndSupportsDecimalComma() {
        assertEquals(68f, parseBpm("4/4 (~68 BPM)"))
        assertEquals(120f, parseBpm("120 bpm"))
        assertEquals(72.5f, parseBpm("72,5bpm"))
        assertNull(parseBpm("0 BPM"))
        assertNull(autoscrollPositionForTempo("moderato", 80f))
    }

    @Test
    fun aLyricLineTakesEightBeatsInCommonTimeAndTwelveInTripleTime() {
        assertEquals(100f, autoscrollDelayForTempo("4/4 (120 BPM)", 40f))
        assertEquals(200f, autoscrollDelayForTempo("120 BPM", 20f))
        assertEquals(150f, autoscrollDelayForTempo("3/4 (120 BPM)", 40f))
        assertEquals(150f, autoscrollDelayForTempo("6/8 (120 BPM)", 40f))
    }

    @Test
    fun estimatedDelayIsReproducedOnTheCurrentSliderCurve() {
        val slider = assertNotNull(autoscrollPositionForTempo("4/4 (120 BPM)", 160f))
        assertEquals(25f, assertNotNull(autoscrollDelayMs(slider)), 0.001f)
    }

    @Test
    fun unreachableSlowTempoStillScrollsAndFastTempoClamps() {
        val slow = assertNotNull(autoscrollPositionForTempo("120 BPM", 20f))
        assertTrue(slow > 0f)
        assertEquals(74f, assertNotNull(autoscrollDelayMs(slow)), 0.01f)
        assertEquals(1f, autoscrollPositionForTempo("240 BPM", 3000f))
    }
}

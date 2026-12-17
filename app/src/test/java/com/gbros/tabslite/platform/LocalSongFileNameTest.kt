package com.gbros.tabslite.platform

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalSongFileNameTest {
    @Test
    fun createdFileNamesFoldEachPartToAsciiLowercaseWithUnderscores() {
        assertEquals("zvlastni_znameni_touha", fileNameSlug("Zvláštní znamení touha"))
        assertEquals("hoboes", fileNameSlug("Hoboes"))
        assertEquals("blowin_in_the_wind", fileNameSlug("  Blowin' in the Wind! "))
        assertEquals("ac_dc", fileNameSlug("AC/DC"))
    }
}

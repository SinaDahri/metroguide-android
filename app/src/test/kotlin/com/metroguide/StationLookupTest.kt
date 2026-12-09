package com.metroguide

import com.metroguide.data.StationRepository
import com.metroguide.data.StationLookup
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Persian/English station lookup on the real bundled dataset. */
class StationLookupTest {

    private val network by lazy {
        StationRepository.parseNetwork(
            File("src/main/assets/stations.json").readText(Charsets.UTF_8)
        )
    }

    @Test fun `normalization unifies Arabic and Persian letterforms`() {
        // Arabic kaf (ك) vs Persian kaf (ک), Arabic yeh (ي) vs Persian yeh (ی)
        assertEquals(
            StationLookup.normalize("\u06A9\u0627\u0634\u0627\u0646\u06CC"),
            StationLookup.normalize("\u0643\u0627\u0634\u0627\u0646\u064A")
        )
        // zero-width characters are dropped
        assertEquals(
            StationLookup.normalize("\u062A\u062C\u0631\u06CC\u0634"),
            StationLookup.normalize("\u062A\u062C\u0631\u06CC\u200C\u0634")
        )
    }

    @Test fun `persian name resolves to Tajrish`() {
        assertEquals("Tajrish", StationLookup.findStationByName(network, "تجریش"))
    }

    @Test fun `arabic-letterform persian name still resolves`() {
        // "تجريش" spelled with Arabic yeh must match the Persian "تجریش"
        assertEquals("Tajrish", StationLookup.findStationByName(network, "تجريش"))
    }

    @Test fun `english name is case-insensitive`() {
        assertEquals("Tajrish", StationLookup.findStationByName(network, "tajrish"))
        assertEquals("Tehran (Sadeghiyeh)", StationLookup.findStationByName(network, "TEHRAN (SADEGHIYEH)"))
    }

    @Test fun `unknown name yields null`() {
        assertNull(StationLookup.findStationByName(network, "ایستگاه خیالی شماره ۹۹"))
    }

    @Test fun `search filters by persian substring`() {
        val results = StationLookup.search(network, "تجریش")
        assertTrue(results.isNotEmpty())
        assertTrue(results.any { it.id == "Tajrish" })
    }

    @Test fun `empty query lists stations sorted by persian name`() {
        val results = StationLookup.search(network, "", limit = 500)
        assertTrue("all open stations expected", results.size == network.stations.size)
        val names = results.map { it.nameFa }
        assertEquals(names, names.sorted())
    }
}

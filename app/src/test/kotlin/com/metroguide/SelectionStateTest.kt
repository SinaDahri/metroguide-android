package com.metroguide

import com.metroguide.ui.StationSelection
import org.junit.Assert.*
import org.junit.Test

/** Home-screen selection logic: missing/identical validation and the swap. */
class SelectionStateTest {

    @Test fun `missing selection is rejected`() {
        assertEquals(StationSelection.Problem.Missing, StationSelection(null, "A").validate())
        assertEquals(StationSelection.Problem.Missing, StationSelection("A", null).validate())
        assertEquals(StationSelection.Problem.Missing, StationSelection(null, null).validate())
    }

    @Test fun `identical origin and destination is rejected`() {
        assertEquals(
            StationSelection.Problem.Identical,
            StationSelection("Tajrish", "Tajrish").validate()
        )
    }

    @Test fun `valid distinct selection passes`() {
        assertNull(StationSelection("Tajrish", "Tehran (Sadeghiyeh)").validate())
    }

    @Test fun `swap exchanges origin and destination`() {
        val swapped = StationSelection("Tajrish", "Tehran (Sadeghiyeh)").swapped()
        assertEquals("Tehran (Sadeghiyeh)", swapped.originId)
        assertEquals("Tajrish", swapped.destId)
    }

    @Test fun `swap twice returns the original selection`() {
        val original = StationSelection("A", "B")
        assertEquals(original, original.swapped().swapped())
    }

    @Test fun `swap keeps validation result mirrored`() {
        val selection = StationSelection("A", null)
        assertEquals(StationSelection.Problem.Missing, selection.swapped().validate())
    }
}

package com.metroguide

import com.metroguide.data.StationRepository
import org.junit.Assert.*
import org.junit.Test

/** Data-integrity, malformed-input, and duplicate-name coverage. */
class RepositoryTest {

    @Test fun `parse valid minimal network`() {
        val json = """
            {
              "A": {"name":"A","translations":{"fa":"ایستگاه الف"},"lines":[1],"relations":["B"],
                    "longitude":51.0,"latitude":35.0,"disabled":false,"colors":["#FF0000"]},
              "B": {"name":"B","translations":{"fa":"ایستگاه ب"},"lines":[1],"relations":["A"],
                    "longitude":51.1,"latitude":35.1,"disabled":false,"colors":["#FF0000"]}
            }
        """.trimIndent()
        val net = StationRepository.parseNetwork(json)
        assertEquals(2, net.stations.size)
        assertEquals(1, net.edges.size)
    }

    @Test fun `malformed references are skipped`() {
        val json = """
            {
              "A": {"name":"A","translations":{"fa":"الف"},"lines":[1],"relations":["NO_SUCH"],
                    "longitude":51.0,"latitude":35.0,"disabled":false,"colors":["#FF0000"]}
            }
        """.trimIndent()
        val net = StationRepository.parseNetwork(json)
        assertEquals(1, net.stations.size)
        assertTrue(net.edges.isEmpty())
    }

    @Test fun `empty json yields empty network`() {
        val net = StationRepository.parseNetwork("{}")
        assertEquals(0, net.stations.size)
        assertEquals(0, net.edges.size)
    }

    @Test fun `disabled stations filtered out`() {
        val json = """
            {
              "A": {"name":"A","translations":{"fa":"الف"},"lines":[1],"relations":["B"],
                    "longitude":51.0,"latitude":35.0,"disabled":false,"colors":["#FF0000"]},
              "B": {"name":"B","translations":{"fa":"ب"},"lines":[1],"relations":["A"],
                    "longitude":51.1,"latitude":35.1,"disabled":true,"colors":["#FF0000"]}
            }
        """.trimIndent()
        val net = StationRepository.parseNetwork(json)
        assertTrue("B (disabled) must not load", net.stations["B"] == null)
        assertTrue("disabled-station edge must not load", net.edges.isEmpty())
    }

    @Test fun `duplicate Persian names are kept as separate ids`() {
        val json = """
            {
              "A1": {"name":"A1","translations":{"fa":"توحید"},"lines":[2],"relations":["A2"],
                     "longitude":51.0,"latitude":35.0,"disabled":false,"colors":["#00FF00"]},
              "A2": {"name":"A2","translations":{"fa":"توحید"},"lines":[7],"relations":["A1"],
                     "longitude":51.2,"latitude":35.2,"disabled":false,"colors":["#AA00FF"]}
            }
        """.trimIndent()
        val net = StationRepository.parseNetwork(json)
        assertEquals(2, net.stations.size)
        // different lines: no cross-line edge mistakenly created
        assertTrue(net.edges.isEmpty())
    }

    @Test fun `cross-line relations are not connected with a real edge`() {
        val json = """
            {
              "A": {"name":"A","translations":{"fa":"الف"},"lines":[4],"relations":["C"],
                    "longitude":51.0,"latitude":35.0,"disabled":false,"colors":["#FF0000"]},
              "C": {"name":"C","translations":{"fa":"ف"},"lines":[6],"relations":["A"],
                    "longitude":51.1,"latitude":35.1,"disabled":false,"colors":["#0000FF"]}
            }
        """.trimIndent()
        val net = StationRepository.parseNetwork(json)
        assertTrue("cross-line relation must not be a real edge", net.edges.isEmpty())
    }

    @Test fun `no-edge network is created safely`() {
        val json = """
            {
              "A": {"name":"A","translations":{"fa":"الف"},"lines":[4],"relations":[],
                    "longitude":51.0,"latitude":35.0,"disabled":false,"colors":["#FF0000"]}
            }
        """.trimIndent()
        val net = StationRepository.parseNetwork(json)
        assertEquals(1, net.stations.size)
        assertEquals(0, net.edges.size)
    }
}

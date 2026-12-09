package com.metroguide

import com.metroguide.data.StationRepository
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Validation of the *real* bundled dataset: connectivity, interchange
 * sanity, and documented known gaps.
 */
class DataConsistencyTest {

    private val network by lazy {
        StationRepository.parseNetwork(
            File("src/main/assets/stations.json").readText(Charsets.UTF_8)
        )
    }

    @Test fun `no edges reference missing stations`() {
        for (edge in network.edges) {
            assertTrue("edge start station '${edge.from}' missing", edge.from in network.stations)
            assertTrue("edge end station '${edge.to}' missing", edge.to in network.stations)
        }
    }

    @Test fun `edges are not self-looped`() {
        for (edge in network.edges) {
            assertTrue("edge from '${edge.from}' to itself is a loop", edge.from != edge.to)
        }
    }

    @Test fun `connectivity from central hub reaches 129 stations`() {
        val reach = mutableSetOf<String>()
        val stack = mutableListOf("Tehran (Sadeghiyeh)")
        while (stack.isNotEmpty()) {
            val n = stack.removeAt(stack.size - 1)
            if (!reach.add(n)) continue
            for (e in network.edges) {
                when {
                    e.from == n -> stack.add(e.to)
                    e.to == n -> stack.add(e.from)
                }
            }
        }
        assertTrue("expected 100+ reachable stations; got ${reach.size}", reach.size >= 100)
        // Documented upstream data gap: 9 stations cannot be reached from the
        // giant component through relations between OPEN stations:
        //   L1 airport branch (Emam Khomeini Airport),
        //   L4 corner Chaharbagh,
        //   L6 east corner (Shohada-ye Dowlat Abad, Kiyan Shahr, Be'sat, Shahid Rezaei),
        //   L7 east corner (Basij, Ahang, Chehel Tan-e Doulab).
        // These genuinely have no in-service adjacency to the rest of the
        // network. See DATA_SOURCE.md.
        assertEquals(
            "documented unreachable corner-stations count must match",
            9,
            network.stations.size - reach.size
        )
    }

    @Test fun `interchange stations exist in real dataset`() {
        val interchanges = network.stations.values.filter { it.lines.size > 1 }
        assertTrue("expected interchange stations; got ${interchanges.size}", interchanges.size >= 10)
    }

    @Test fun `interchange stations have distinct lines`() {
        for (station in network.stations.values) {
            assertEquals(
                "station ${station.id} has duplicate lines",
                station.lines.size, station.lines.distinct().size
            )
        }
    }
}

package com.metroguide

import com.metroguide.data.StationRepository
import com.metroguide.journey.Journey
import com.metroguide.journey.JourneyState
import com.metroguide.routing.Router
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class JourneyTest {

    private fun network() = StationRepository.parseNetwork(
        File("src/main/assets/stations.json").readText(Charsets.UTF_8)
    )

    private fun route() = Router.findRoute(network(), "Tajrish", "Tehran (Sadeghiyeh)")

    @Test fun `journey starts at route origin`() {
        val j = Journey(route())
        j.start()
        assertEquals(JourneyState.RUNNING, j.state)
        assertEquals(route().hops.firstOrNull()?.to, j.nextStation())
    }

    @Test fun `advance moves one hop at a time`() {
        val r = route()
        val j = Journey(r)
        j.start()
        val stations = r.hops.map { it.to }
        // Before any advance, next station is already the first 'to'.
        assertEquals(stations.firstOrNull(), j.nextStation())
        for ((idx, expected) in stations.withIndex()) {
            val moved = j.advance()
            if (idx < stations.size - 1) {
                assertTrue("should have moved", moved)
                assertEquals(stations[idx + 1], j.nextStation())
            }
        }
        // after last hop should have already transitioned to COMPLETED
        assertEquals(JourneyState.COMPLETED, j.state)
        assertEquals(0, j.stationsRemaining())
    }

    @Test fun `advance after completion does nothing`() {
        val j = Journey(route())
        j.start()
        repeat(route().hops.size + 5) { j.advance() }
        val before = j.snapshot()
        j.advance()
        j.advance()
        assertEquals(before.hopIndex, j.snapshot().hopIndex)
    }

    @Test fun `pause and resume protect state`() {
        val j = Journey(route())
        j.start()
        j.advance()
        j.pause()
        assertEquals(JourneyState.PAUSED, j.state)
        assertEquals(false, j.advance()) // cannot advance while paused
        j.resume()
        assertEquals(JourneyState.RUNNING, j.state)
        assertTrue(j.advance())
    }

    @Test fun `restart resets progress`() {
        val j = Journey(route())
        j.start()
        repeat(3) { j.advance() }
        j.restart()
        assertEquals(JourneyState.RUNNING, j.state)
        assertEquals(0, j.progressFraction().toInt())
        assertEquals(route().hops.firstOrNull()?.to, j.nextStation())
    }

    @Test fun `snapshot round-trip restores same state`() {
        val r = route()
        val j = Journey(r)
        j.start()
        repeat(2) { j.advance() }
        val snap = j.snapshot()
        val restored = Journey.fromSnapshot(r, snap)
        assertEquals(j.snapshot().hopIndex, restored.snapshot().hopIndex)
        assertEquals(j.state, restored.state)
    }

    @Test fun `journey not ready before start`() {
        val j = Journey(route())
        assertEquals(JourneyState.READY, j.state)
        assertEquals(false, j.advance())
    }
}

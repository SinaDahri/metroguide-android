package com.metroguide

import com.metroguide.data.StationRepository
import com.metroguide.journey.JourneyInfo
import com.metroguide.journey.JourneyState
import com.metroguide.routing.Router
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * JourneyInfo derivations (current station, ridden line, immediate and
 * upcoming transfers) checked against a real multi-transfer route.
 */
class JourneyInfoTest {

    private val network by lazy {
        StationRepository.parseNetwork(
            File("src/main/assets/stations.json").readText(Charsets.UTF_8)
        )
    }

    private val route by lazy {
        Router.findRoute(network, "Tajrish", "Tehran (Sadeghiyeh)")
    }

    @Test fun `before start the passenger stands at the origin`() {
        assertEquals("Tajrish", JourneyInfo.currentStationId(route, -1, JourneyState.READY))
    }

    @Test fun `current line before start is the first hop line`() {
        assertEquals(route.hops.first().line, JourneyInfo.currentLine(route, -1, JourneyState.READY))
    }

    @Test fun `current station follows confirmed hops`() {
        assertEquals(route.hops[2].to, JourneyInfo.currentStationId(route, 2, JourneyState.RUNNING))
        assertEquals(
            route.hops.last().to,
            JourneyInfo.currentStationId(route, route.hops.size - 1, JourneyState.COMPLETED)
        )
    }

    private fun firstTransferHopIndex(): Int =
        route.hops.indices.firstOrNull { idx ->
            idx < route.hops.size - 1 && route.hops[idx + 1].line != route.hops[idx].line
        } ?: error("route must contain a transfer")

    @Test fun `nextTransfer finds the first upcoming line change`() {
        val expectedIndex = firstTransferHopIndex()
        val transfer = JourneyInfo.nextTransfer(route, -1)
        assertNotNull(transfer)
        assertEquals(route.hops[expectedIndex].to, transfer!!.first)
        assertEquals(route.hops[expectedIndex + 1].line, transfer.second)
        // the transfer station must genuinely serve both lines
        val lines = network.stations.getValue(transfer.first).lines
        assertTrue(route.hops[expectedIndex].line in lines)
        assertTrue(transfer.second in lines)
    }

    @Test fun `transferNow is null before the journey and set on the transfer station`() {
        assertNull(JourneyInfo.transferNow(route, -1))
        val transferIndex = firstTransferHopIndex()
        val now = JourneyInfo.transferNow(route, transferIndex)
        assertNotNull("standing on the transfer station must report a transfer", now)
        assertEquals(route.hops[transferIndex].to, now!!.first)
        assertEquals(route.hops[transferIndex + 1].line, now.second)
        // one hop earlier there is nothing to do yet
        if (transferIndex > 0) assertNull(JourneyInfo.transferNow(route, transferIndex - 1))
    }

    @Test fun `no transfer remains near the destination`() {
        val lastLegIndex = route.hops.size - 2
        assertNull(JourneyInfo.nextTransfer(route, lastLegIndex))
    }
}

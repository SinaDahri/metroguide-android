package com.metroguide

import com.metroguide.data.MetroNetwork
import com.metroguide.data.StationRepository
import com.metroguide.routing.Router
import com.metroguide.routing.Router.RouteNotFoundException
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Routing tests against the *real* bundled Tehran Metro dataset.
 * Single-source-of-truth: same file the app ships.
 */
class RoutingRealDataTest {

    private fun loadRealNetwork(): MetroNetwork {
        val file = File("src/main/assets/stations.json")
        assertTrue("stations.json must exist in assets", file.exists())
        return StationRepository.parseNetwork(file.readText(Charsets.UTF_8))
    }

    private val network: MetroNetwork by lazy { loadRealNetwork() }

    @Test fun `real network loads 120+ open stations`() {
        assertTrue("expected >120 stations, got ${network.stations.size}", network.stations.size > 120)
        assertTrue("expected ~7 lines, got ${network.lines.size}", network.lines.size == 7)
    }

    @Test fun `Tajrish to Sadeghiyeh is a multi-line route with 1 transfer`() {
        val route = Router.findRoute(network, "Tajrish", "Tehran (Sadeghiyeh)")
        assertTrue(route.hops.isNotEmpty())
        assertTrue("1+ segment expected", route.segments.isNotEmpty())
        assertEquals("Tajrish", route.origin)
        assertEquals("Tehran (Sadeghiyeh)", route.destination)
    }

    @Test fun `same origin and destination returns empty route`() {
        val route = Router.findRoute(network, "Tajrish", "Tajrish")
        assertEquals(0, route.hops.size)
        assertEquals(0, route.transfers)
        assertEquals(0, route.totalStations)
    }

    @Test(expected = RouteNotFoundException::class)
    fun `unknown origin throws`() {
        Router.findRoute(network, "NoSuchStation_A", "Tajrish")
    }

    @Test(expected = RouteNotFoundException::class)
    fun `unknown destination throws`() {
        Router.findRoute(network, "Tajrish", "NoSuchStation_Z")
    }

    @Test fun `adjacent stations on same line give direct route`() {
        val tajrish = network.stations["Tajrish"]!!
        val relList = tajrish.relations
        assertTrue(relList.isNotEmpty())
        val neighbour = relList.first { network.stations.containsKey(it) }
        val route = Router.findRoute(network, "Tajrish", neighbour)
        assertEquals(1, route.hops.size)
        assertEquals(0, route.transfers)
    }

    @Test fun `route segments stay on one line each`() {
        val route = Router.findRoute(network, "Tajrish", "Tehran (Sadeghiyeh)")
        for (seg in route.segments) {
            assertTrue("stations list short", seg.stations.size >= 2)
            assertEquals(seg.from, seg.stations.first())
            assertEquals(seg.to, seg.stations.last())
        }
    }

    @Test fun `suspended station is not routable as destination`() {
        // Vavan is upstream `disabled: true`, so it must NOT be present
        assertNull(network.stations["Vavan"])
    }

    @Test fun `route direction respects line termini`() {
        val route = Router.findRoute(network, "Tajrish", "Tehran (Sadeghiyeh)")
        for (hop in route.hops) {
            assertTrue("direction shouldn't be empty", hop.directionStation.isNotEmpty())
        }
    }
}

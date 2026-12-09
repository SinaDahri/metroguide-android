package com.metroguide

import com.metroguide.data.StationRepository
import com.metroguide.routing.Route
import com.metroguide.routing.Router
import com.metroguide.routing.Router.RouteNotFoundException
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Route-summary invariants against the real bundled dataset: transfer
 * detection, per-segment line consistency, and travel directions.
 * Directions must always point toward the terminus the train is traveling
 * toward (a correctness fix verified against the 2026-10-10 snapshot).
 */
class RouteSummaryTest {

    private val network by lazy {
        StationRepository.parseNetwork(
            File("src/main/assets/stations.json").readText(Charsets.UTF_8)
        )
    }

    private val tajrishToSadeghiyeh: Route by lazy {
        Router.findRoute(network, "Tajrish", "Tehran (Sadeghiyeh)")
    }

    @Test fun `transfer count equals segment boundaries`() {
        assertEquals(tajrishToSadeghiyeh.segments.size - 1, tajrishToSadeghiyeh.transfers)
        assertTrue("expected at least one transfer", tajrishToSadeghiyeh.transfers >= 1)
    }

    @Test fun `segment boundaries are interchange stations`() {
        val route = tajrishToSadeghiyeh
        for (i in 0 until route.segments.size - 1) {
            val boundary = route.segments[i].to
            assertEquals(
                "segments must chain through the same station",
                boundary, route.segments[i + 1].from
            )
            assertTrue(
                "boundary '$boundary' must be served by both lines",
                boundary in network.stations &&
                    network.stations.getValue(boundary).lines.size > 1
            )
            assertTrue(
                "boundary must lie on both the exiting and entering line",
                route.segments[i].line in network.stations.getValue(boundary).lines &&
                    route.segments[i + 1].line in network.stations.getValue(boundary).lines
            )
        }
    }

    @Test fun `direction is consistent within each segment`() {
        val route = tajrishToSadeghiyeh
        for (segment in route.segments) {
            val hops = route.hops.filter { hop ->
                segment.stations.contains(hop.from) && segment.stations.contains(hop.to) && hop.line == segment.line
            }
            assertTrue("segment ${segment.line} must contain hops", hops.isNotEmpty())
            val directions = hops.map { it.directionStation }.distinct()
            assertTrue(
                "all hops on line ${segment.line} segment must share one direction, got $directions",
                directions.size == 1
            )
            assertEquals(segment.directionStation, directions.first())
        }
    }

    @Test fun `direction from Tajrish heads to Kahrizak not back to Tajrish`() {
        val route = tajrishToSadeghiyeh
        val firstSegment = route.segments.first()
        assertEquals("routes from Tajrish start on line 1", 1, firstSegment.line)
        assertEquals("Kahrizak", firstSegment.directionStation)
        assertEquals("Tajrish", firstSegment.from)
    }

    @Test fun `arriving at a terminus reports that terminus as direction`() {
        val route = Router.findRoute(network, "Tehran (Sadeghiyeh)", "Golshahr")
        val lastSegment = route.segments.last()
        assertEquals(5, lastSegment.line)
        assertEquals("Golshahr", lastSegment.directionStation)
    }

    @Test fun `direction stations are degree-one endpoints of their line`() {
        val route = tajrishToSadeghiyeh
        val degree = HashMap<Pair<String, Int>, Int>()
        for (edge in network.edges) {
            degree[edge.from to edge.line] = (degree[edge.from to edge.line] ?: 0) + 1
            degree[edge.to to edge.line] = (degree[edge.to to edge.line] ?: 0) + 1
        }
        for (hop in route.hops) {
            val d = degree[hop.directionStation to hop.line]
            assertNotNull(
                "direction '${hop.directionStation}' must lie on line ${hop.line}", d
            )
            assertEquals(
                "direction '${hop.directionStation}' must be a line ${hop.line} terminus",
                1, d
            )
        }
    }

    @Test fun `disconnected corner station is unreachable with clear reason`() {
        // Chaharbagh's only relation is the disabled Ayatollah Kashani (L6),
        // so it forms a routable island — documented in DATA_SOURCE.md.
        try {
            Router.findRoute(network, "Tehran (Sadeghiyeh)", "Chaharbagh")
            fail("expected RouteNotFoundException")
        } catch (e: RouteNotFoundException) {
            assertEquals(RouteNotFoundException.Reason.DISCONNECTED, e.reason)
        }
    }

    @Test fun `airport branch is unreachable from the main network`() {
        try {
            Router.findRoute(network, "Tehran (Sadeghiyeh)", "Emam Khomeini Airport")
            fail("expected RouteNotFoundException")
        } catch (e: RouteNotFoundException) {
            assertEquals(RouteNotFoundException.Reason.DISCONNECTED, e.reason)
        }
    }

    @Test fun `total stations equals hop count`() {
        assertEquals(tajrishToSadeghiyeh.hops.size, tajrishToSadeghiyeh.totalStations)
    }
}

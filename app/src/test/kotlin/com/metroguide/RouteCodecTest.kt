package com.metroguide

import com.metroguide.data.StationRepository
import com.metroguide.journey.Journey
import com.metroguide.journey.JourneyState
import com.metroguide.persistence.RouteCodec
import com.metroguide.routing.Hop
import com.metroguide.routing.Route
import com.metroguide.routing.Router
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * Persistence format: routes must survive a JSON round-trip even when ids
 * contain separators (`,` `;` `|` quotes, Persian text) — the reason the old
 * CSV format was replaced.
 */
class RouteCodecTest {

    private fun realRoute(): Route = Router.findRoute(
        StationRepository.parseNetwork(
            File("src/main/assets/stations.json").readText(Charsets.UTF_8)
        ),
        "Tajrish", "Tehran (Sadeghiyeh)"
    )

    @Test fun `real route survives round trip`() {
        val route = realRoute()
        val decoded = RouteCodec.decode(RouteCodec.encode(route))
        assertNotNull(decoded)
        assertEquals(route.origin, decoded!!.origin)
        assertEquals(route.destination, decoded.destination)
        assertEquals(route.hops, decoded.hops)
        assertEquals(route.segments.map { it.line }, decoded.segments.map { it.line })
        assertEquals(route.transfers, decoded.transfers)
        assertEquals(route.totalStations, decoded.totalStations)
    }

    @Test fun `ids containing separators survive round trip`() {
        val hops = listOf(
            Hop("A,B", "C;D", 2, "E|F"),
            Hop("C;D", "X\"Y", 2, "E|F")
        )
        val route = Route(
            origin = "مبدأ، با ویرگول",
            destination = "مقصد;با|خط",
            hops = hops,
            segments = Router.foldSegments(hops),
            transfers = 0,
            totalStations = hops.size
        )
        val decoded = RouteCodec.decode(RouteCodec.encode(route))
        assertNotNull(decoded)
        assertEquals(route, decoded)
    }

    @Test fun `empty-hops route survives round trip`() {
        val route = Route("A", "A", emptyList(), emptyList(), 0, 0)
        val decoded = RouteCodec.decode(RouteCodec.encode(route))
        assertNotNull(decoded)
        assertEquals(0, decoded!!.hops.size)
        assertEquals("A", decoded.origin)
    }

    @Test fun `malformed payloads decode to null instead of crashing`() {
        assertNull(RouteCodec.decode("not json at all"))
        assertNull(RouteCodec.decode("{\"origin\":\"A\",\"destination\":\"B\",\"hops\":[{\"from\":\"A\"}]}"))
        assertNull(RouteCodec.decode("{}"))
    }

    @Test fun `journey restores onto a decoded route`() {
        val route = realRoute()
        val journey = Journey(route)
        journey.start()
        repeat(3) { journey.advance() }
        val snapshot = journey.snapshot()

        val decoded = RouteCodec.decode(RouteCodec.encode(route))!!
        val restored = Journey.fromSnapshot(decoded, snapshot)
        assertEquals(JourneyState.RUNNING, restored.state)
        assertEquals(journey.snapshot().hopIndex, restored.snapshot().hopIndex)
        assertEquals(journey.nextStation(), restored.nextStation())
        assertEquals(journey.stationsRemaining(), restored.stationsRemaining())
    }
}

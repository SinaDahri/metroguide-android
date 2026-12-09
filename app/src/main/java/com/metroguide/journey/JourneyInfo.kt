package com.metroguide.journey

import com.metroguide.routing.Route

/**
 * Pure, Android-free derivations from a [Route] plus the passenger's position
 * in it. Used by the journey screen and voice guidance; kept free of Android
 * types so it is unit-testable against the real dataset.
 */
object JourneyInfo {

    /**
     * Station id the passenger is standing at right now:
     * route origin before the first hop, otherwise the `to` of the last
     * confirmed hop; the destination once completed.
     */
    fun currentStationId(route: Route, hopIndex: Int, state: JourneyState): String? = when {
        route.hops.isEmpty() -> route.origin
        state == JourneyState.COMPLETED -> route.hops.last().to
        hopIndex < 0 -> route.origin
        else -> route.hops.getOrNull(hopIndex)?.to
    }

    /**
     * The line the passenger is (or will be) riding from the current
     * position: the line of the next untraveled hop, falling back to the
     * line of the hop just completed.
     */
    fun currentLine(route: Route, hopIndex: Int, state: JourneyState): Int? = when {
        route.hops.isEmpty() -> null
        state == JourneyState.COMPLETED -> route.hops.last().line
        hopIndex + 1 < route.hops.size -> route.hops[hopIndex + 1].line
        hopIndex >= 0 -> route.hops[hopIndex].line
        else -> null
    }

    /**
     * Transfer the passenger must perform *now*: non-null when the next hop
     * to travel is on a different line than the hop just completed
     * (i.e. this station is where the lines change).
     */
    fun transferNow(route: Route, hopIndex: Int): Pair<String, Int>? {
        if (hopIndex < 0 || hopIndex >= route.hops.size) return null
        val next = route.hops.getOrNull(hopIndex + 1) ?: return null
        val current = route.hops[hopIndex]
        if (next.line == current.line) return null
        return current.to to next.line
    }

    /**
     * The next transfer strictly ahead of the current position:
     * (transfer station id, line to board there), or null when the rest of
     * the route stays on one line.
     */
    fun nextTransfer(route: Route, hopIndex: Int): Pair<String, Int>? {
        var i = (hopIndex + 1).coerceAtLeast(0)
        while (i >= 0 && i < route.hops.size - 1) {
            if (route.hops[i].line != route.hops[i + 1].line) {
                return route.hops[i].to to route.hops[i + 1].line
            }
            i++
        }
        return null
    }
}

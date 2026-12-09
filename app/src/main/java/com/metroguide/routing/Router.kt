package com.metroguide.routing

import com.metroguide.data.Edge
import com.metroguide.data.MetroNetwork

/**
 * A directed hop along the network: travel from `from` to `to` on `line`.
 * `directionStation` is the line terminus in the direction of travel.
 */
data class Hop(
    val from: String,
    val to: String,
    val line: Int,
    val directionStation: String
)

/** A continuous stretch on one line between the chosen boarding and exit stations. */
data class Segment(
    val line: Int,
    val from: String,
    val to: String,
    val stations: List<String>,
    val directionStation: String
)

data class Route(
    val origin: String,
    val destination: String,
    val hops: List<Hop>,
    val segments: List<Segment>,
    val transfers: Int,
    val totalStations: Int
)

/**
 * Dijkstra router over an expanded graph of (station, line) states.
 *
 * Riding two different lines is only possible at stations listed on both
 * lines, which stops unrelated lines from being implicitly connected.
 *
 * Edge weight = 1 stop; a line change costs [transferPenaltyStops] extra so
 * routes with fewer transfers win equal-length ties.
 */
object Router {

    private data class State(val station: String, val line: Int)

    class RouteNotFoundException(val reason: Reason) : Exception(reason.message) {
        enum class Reason(val message: String) {
            NO_SUCH_ORIGIN("origin station unknown"),
            NO_SUCH_DESTINATION("destination station unknown"),
            DISCONNECTED("no route between the two stations")
        }
    }

    fun findRoute(
        network: MetroNetwork,
        originId: String,
        destId: String,
        transferPenaltyStops: Double = 2.0
    ): Route {
        if (originId == destId) {
            return Route(originId, destId, emptyList(), emptyList(), 0, 0)
        }
        if (originId !in network.stations)
            throw RouteNotFoundException(RouteNotFoundException.Reason.NO_SUCH_ORIGIN)
        if (destId !in network.stations)
            throw RouteNotFoundException(RouteNotFoundException.Reason.NO_SUCH_DESTINATION)

        val adj = mutableMapOf<String, MutableList<Pair<String, Int>>>()
        for (edge in network.edges) {
            adj.getOrPut(edge.from) { mutableListOf() }.add(edge.to to edge.line)
            adj.getOrPut(edge.to) { mutableListOf() }.add(edge.from to edge.line)
        }

        val dist = mutableMapOf<State, Double>()
        val prev = mutableMapOf<State, Pair<State, Edge>>()
        val visited = mutableSetOf<State>()

        val originLines = network.stations.getValue(originId).lines
        for (line in originLines) dist[State(originId, line)] = 0.0

        while (true) {
            val u = dist.entries
                .filter { it.key !in visited }
                .minByOrNull { it.value }?.key ?: break
            visited.add(u)

            // ride one stop on the current line
            for ((vStation, vLine) in adj[u.station].orEmpty()) {
                if (vLine != u.line) continue
                relax(u, State(vStation, vLine), Edge(u.station, vStation, vLine, 1.0), dist, prev)
            }
            // change lines at this interchange station
            for (vLine in network.stations.getValue(u.station).lines) {
                if (vLine == u.line) continue
                relax(
                    u,
                    State(u.station, vLine),
                    Edge(u.station, u.station, vLine, transferPenaltyStops),
                    dist, prev
                )
            }
        }

        val destStates = network.stations.getValue(destId).lines.map { State(destId, it) }
        val destState = destStates
            .filter { dist.containsKey(it) }
            .minByOrNull { dist.getValue(it) }
            ?: throw RouteNotFoundException(RouteNotFoundException.Reason.DISCONNECTED)

        val pathEdges = mutableListOf<Edge>()
        var cursor = destState
        while (cursor in prev) {
            val (prevState, edge) = prev.getValue(cursor)
            pathEdges.add(edge)
            cursor = prevState
        }
        pathEdges.reverse()

        val termini = lineTermini(network)
        val hops = pathEdges.mapNotNull { e ->
            if (e.from == e.to) null // transfer marker, not a real hop
            else {
                val (tA, tB) = termini.getValue(e.line)
                // Direction = the terminus the hop travels TOWARD. BFS distance
                // from terminus A strictly decreases while heading to A.
                val dA = distanceFromTerminusA(network, e.line, tA)
                val dv = dA[e.to] ?: Int.MAX_VALUE
                val du = dA[e.from] ?: Int.MAX_VALUE
                val dir = if (dv < du) tA else tB
                Hop(e.from, e.to, e.line, dir)
            }
        }

        val segments = foldSegments(hops)
        return Route(
            origin = originId,
            destination = destId,
            hops = hops,
            segments = segments,
            transfers = (segments.size - 1).coerceAtLeast(0),
            totalStations = hops.size
        )
    }

    private fun relax(
        fromState: State,
        toState: State,
        edge: Edge,
        dist: MutableMap<State, Double>,
        prev: MutableMap<State, Pair<State, Edge>>
    ) {
        val newCost = (dist[fromState] ?: return) + edge.distanceKm
        val old = dist[toState]
        if (old == null || newCost < old) {
            dist[toState] = newCost
            prev[toState] = fromState to edge
        }
    }

    /**
     * Adjacency restricted to a single line's edges.
     */
    private fun lineAdjacency(network: MetroNetwork): Map<Int, Map<String, List<String>>> {
        val adj = mutableMapOf<Int, MutableMap<String, MutableList<String>>>()
        for (edge in network.edges) {
            val m = adj.getOrPut(edge.line) { mutableMapOf() }
            m.getOrPut(edge.from) { mutableListOf() }.add(edge.to)
            m.getOrPut(edge.to) { mutableListOf() }.add(edge.from)
        }
        return adj
    }

    private fun bfsDistances(adj: Map<String, List<String>>, source: String): Map<String, Int> {
        val dist = mutableMapOf(source to 0)
        val queue = ArrayDeque<String>()
        queue.addLast(source)
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            for (m in adj[n].orEmpty()) {
                if (m !in dist) {
                    dist[m] = dist.getValue(n) + 1
                    queue.addLast(m)
                }
            }
        }
        return dist
    }

    /** BFS distances from terminus A along one line; stations on other branches stay absent. */
    private fun distanceFromTerminusA(
        network: MetroNetwork,
        line: Int,
        terminusA: String
    ): Map<String, Int> {
        val adj = lineAdjacency(network)[line] ?: return emptyMap()
        return bfsDistances(adj, terminusA)
    }

    /**
     * Line -> (terminusA, terminusB), derived from the graph: endpoints of the
     * longest path between degree-1 stations. Choosing the *farthest* pair
     * keeps branched lines (e.g. L1 with the airport stub) anchored on the
     * main corridor instead of the stub.
     */
    private fun lineTermini(network: MetroNetwork): Map<Int, Pair<String, String>> {
        val adjByLine = lineAdjacency(network)
        val termini = mutableMapOf<Int, Pair<String, String>>()
        for ((line, adj) in adjByLine) {
            val endpoints = adj.filterValues { it.size == 1 }.keys.toList()
            if (endpoints.isEmpty()) {
                // closed loop (no dataset line is one today): any two stations
                val keys = adj.keys.toList()
                if (keys.size >= 2) termini[line] = keys[0] to keys[1]
                continue
            }
            var best = endpoints.first() to endpoints.last()
            var bestDist = -1
            for (a in endpoints) {
                val dist = bfsDistances(adj, a)
                for (b in endpoints) {
                    if (a == b) continue
                    val d = dist[b] ?: -1
                    if (d > bestDist) {
                        bestDist = d
                        best = a to b
                    }
                }
            }
            termini[line] = best
        }
        return termini
    }

    /** Folds consecutive same-line hops into segments; shared with persistence. */
    fun foldSegments(hops: List<Hop>): List<Segment> {
        val segments = mutableListOf<Segment>()
        var current: Segment? = null
        for (hop in hops) {
            val seg = current
            current = if (seg != null && seg.line == hop.line) {
                seg.copy(stations = seg.stations + hop.to, to = hop.to, directionStation = hop.directionStation)
            } else {
                seg?.let { segments.add(it) }
                Segment(hop.line, hop.from, hop.to, listOf(hop.from, hop.to), hop.directionStation)
            }
        }
        current?.let { segments.add(it) }
        return segments
    }
}

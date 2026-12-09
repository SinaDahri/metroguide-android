package com.metroguide.persistence

import com.metroguide.routing.Hop
import com.metroguide.routing.Route
import com.metroguide.routing.Router
import org.json.JSONArray
import org.json.JSONObject

/**
 * JSON (de)serialization of a [Route] for storage. Replaces the earlier CSV
 * format: station ids may legally contain `,`, `;` or `|` characters, which
 * made positional splitting fragile. Pure Kotlin (org.json only) so the
 * round-trip is unit-testable on the JVM.
 */
object RouteCodec {

    fun encode(route: Route): String {
        val root = JSONObject()
        root.put("origin", route.origin)
        root.put("destination", route.destination)
        val hops = JSONArray()
        for (hop in route.hops) {
            val h = JSONObject()
            h.put("from", hop.from)
            h.put("to", hop.to)
            h.put("line", hop.line)
            h.put("dir", hop.directionStation)
            hops.put(h)
        }
        root.put("hops", hops)
        return root.toString()
    }

    fun decode(serialized: String): Route? {
        return try {
            val root = JSONObject(serialized)
            val origin = root.optString("origin", "")
            val dest = root.optString("destination", "")
            if (origin.isEmpty() || dest.isEmpty()) return null
            val hopsJson = root.optJSONArray("hops") ?: JSONArray()
            val hops = mutableListOf<Hop>()
            for (i in 0 until hopsJson.length()) {
                val h = hopsJson.getJSONObject(i)
                val from = h.optString("from", "")
                val to = h.optString("to", "")
                val line = h.optInt("line", -1)
                if (from.isEmpty() || to.isEmpty() || line <= 0) return null
                hops.add(Hop(from, to, line, h.optString("dir", "")))
            }
            val segments = Router.foldSegments(hops)
            Route(
                origin = origin,
                destination = dest,
                hops = hops,
                segments = segments,
                transfers = (segments.size - 1).coerceAtLeast(0),
                totalStations = hops.size
            )
        } catch (_: Exception) {
            null
        }
    }
}

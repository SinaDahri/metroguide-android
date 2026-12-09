package com.metroguide.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.hypot

/**
 * Loads and caches the verified Tehran Metro data from app assets.
 * The bundled snapshot matches the upstream JSON on 2026-10-10. See
 * DATA_SOURCE.md for provenance and integrity information.
 *
 * Loader rules (verified against upstream data before committing to code):
 *  - Only stations with `disabled == false` enter the routing graph.
 *  - Only relations between two *open* stations that also share a line are
 *    added as edges (upstream encodes adjacency in `relations`).
 *  - Cross-line `relations` (~1 km "walking links" to closed stations such as
 *    Ayatollah Kashani) are deliberately skipped to avoid fake transfers.
 *  - Degenerate references to stations that don't exist are skipped.
 */
class StationRepository(private val context: Context) {

    @Volatile
    private var cached: MetroNetwork? = null

    suspend fun load(): MetroNetwork {
        cached?.let { return it }
        return withContext(Dispatchers.IO) {
            val raw = context.assets.open("stations.json").bufferedReader().use { it.readText() }
            parseNetwork(raw).also { cached = it }
        }
    }

    fun loadBlocking(): MetroNetwork {
        cached?.let { return it }
        val raw = context.assets.open("stations.json").bufferedReader().use { it.readText() }
        return parseNetwork(raw).also { cached = it }
    }

    companion object {
        fun parseNetwork(raw: String): MetroNetwork {
            val root = JSONObject(raw)
            val stations = mutableMapOf<String, Station>()
            val lines = mutableMapOf<Int, MetroLine>()

            for (key in root.keys()) {
                val entry = root.getJSONObject(key)
                val disabled = entry.optBoolean("disabled", false)
                if (disabled) continue
                val fa = entry.optJSONObject("translations")?.optString("fa")?.takeIf { it.isNotEmpty() } ?: key
                val lineNums = entry.optJSONArray("lines")?.let { arr ->
                    (0 until arr.length()).mapNotNull { arr.optInt(it, -1).takeIf { v -> v > 0 } }
                } ?: emptyList()
                val colors = entry.optJSONArray("colors")?.let { arr ->
                    (0 until arr.length()).mapNotNull { arr.optString(it, "").takeIf(String::isNotEmpty) }
                } ?: emptyList()

                val station = Station(
                    id = entry.optString("name", key).ifEmpty { key },
                    nameFa = fa,
                    nameEn = entry.optString("name", key),
                    lines = lineNums,
                    relations = entry.optJSONArray("relations")?.let { arr ->
                        (0 until arr.length()).mapNotNull { arr.optString(it, "").takeIf(String::isNotEmpty) }
                    } ?: emptyList(),
                    latitude = entry.optDouble("latitude", 0.0),
                    longitude = entry.optDouble("longitude", 0.0),
                    disabled = disabled,
                    colorHex = colors.firstOrNull() ?: "#757575"
                )
                stations[station.id] = station
                for ((idx, line) in lineNums.withIndex()) {
                    if (line !in lines) {
                        lines[line] = MetroLine(
                            number = line,
                            nameFa = "خط $line",
                            colorHex = colors.getOrNull(idx) ?: "#757575"
                        )
                    }
                }
            }

            val edges = mutableListOf<Edge>()
            val seen = mutableSetOf<Pair<String, String>>()
            for ((_, station) in stations) {
                for (rel in station.relations) {
                    val other = stations[rel] ?: continue
                    if (other.disabled) continue
                    val shared = station.lines.intersect(other.lines.toSet())
                    if (shared.isEmpty()) continue
                    val key = if (station.id < other.id) station.id to other.id else other.id to station.id
                    if (!seen.add(key)) continue
                    for (line in shared) {
                        edges.add(
                            Edge(
                                from = station.id,
                                to = other.id,
                                line = line,
                                distanceKm = distanceKm(station, other)
                            )
                        )
                    }
                }
            }

            return MetroNetwork(
                stations = stations,
                lines = lines.filterValues { it.number in 1..7 }.toSortedMap(),
                edges = edges
            )
        }

        fun distanceKm(a: Station, b: Station): Double {
            val dy = (a.latitude - b.latitude) * 111.32
            val dx = (a.longitude - b.longitude) * 111.32 * 0.82 // rough lat-35° lon scale
            return hypot(dx, dy)
        }
    }
}

package com.metroguide.data

/**
 * A single Tehran Metro station, parsed from assets/stations.json.
 *
 * Source: https://github.com/mostafa-kheibary/tehran-metro-data
 * `relations` lists explicitly-connected neighbouring stations.
 * Multi-line entries (e.g. lines=[4,5]) represent an interchange station; the
 * routing engine handles that by treating movement between the two lines as
 * a zero-hop transfer.
 */
data class Station(
    val id: String,
    val nameFa: String,
    val nameEn: String,
    val lines: List<Int>,
    val relations: List<String>,
    val latitude: Double,
    val longitude: Double,
    val disabled: Boolean,
    val colorHex: String
)

/** A metro line, as listed on the network map. */
data class MetroLine(
    val number: Int,
    val nameFa: String,
    val colorHex: String
)

/** An undirected connection between two consecutive stations, typed by line. */
data class Edge(
    val from: String,
    val to: String,
    val line: Int,
    val distanceKm: Double
)

/** A graph of stations + edges, built after filtering out disabled stations. */
data class MetroNetwork(
    val stations: Map<String, Station>,
    val lines: Map<Int, MetroLine>,
    val edges: List<Edge>
) {
    /** Edges touching the given station. */
    fun edgesOf(stationId: String): List<Edge> =
        edges.filter { it.from == stationId || it.to == stationId }

    /** True when this station has edges on more than one line (or lists >1 line). */
    fun isInterchange(stationId: String): Boolean =
        (stations[stationId]?.lines?.size ?: 0) > 1
}

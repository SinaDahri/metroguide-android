package com.metroguide.data

/**
 * Name-to-id lookup helpers, shared by UI and tests. Search tolerates the
 *最常见的 Persian orthographic variants by normalizing Arabic-vs-Persian
 * letterforms (ي/ی, ك/ک) and by matching either the Persian or English name.
 */
object StationLookup {

    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch.isLetterOrDigit()) {
                when (ch) {
                    '\u064A' -> sb.append('\u06CC') // Arabic yeh -> Persian yeh
                    '\u0643' -> sb.append('\u06A9') // Arabic kaf -> Persian kaf
                    '\u200C', '\u200F', '\u200E' -> {}   // zero-width trim
                    else -> sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    fun search(network: MetroNetwork, query: String, limit: Int = 30): List<Station> {
        val q = normalize(query)
        if (q.isEmpty()) {
            return network.stations.values.sortedBy { it.nameFa }.take(limit)
        }
        val results = network.stations.values.filter { s ->
            normalize(s.nameFa).contains(q) || normalize(s.nameEn).contains(q, ignoreCase = true)
        }
        return results.sortedBy { it.nameFa }.take(limit)
    }

    fun findStationByName(network: MetroNetwork, name: String): String? {
        val q = normalize(name)
        val exact = network.stations.values.firstOrNull {
            normalize(it.nameFa) == q || it.nameEn.equals(name, ignoreCase = true)
        }
        return exact?.id ?: search(network, name, 1).firstOrNull()?.id
    }
}

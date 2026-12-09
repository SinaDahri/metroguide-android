package com.metroguide.ui

import com.metroguide.data.MetroNetwork

/**
 * Resolves line number -> human-line-name and colour assets. Line identity is
 * shown in text as well as colour so colorblind or B/W screens still work.
 */
object LineNames {
    private val names = mapOf(
        1 to "خط ۱",
        2 to "خط ۲",
        3 to "خط ۳",
        4 to "خط ۴",
        5 to "خط ۵",
        6 to "خط ۶",
        7 to "خط ۷"
    )

    fun nameFa(line: Int): String = names[line] ?: "خط $line"

    fun colorHex(network: MetroNetwork, line: Int): String {
        val lineMeta = network.lines[line]
        val firstMatch = network.stations.values.firstOrNull { line in it.lines }
        return lineMeta?.colorHex ?: firstMatch?.colorHex ?: "#757575"
    }
}

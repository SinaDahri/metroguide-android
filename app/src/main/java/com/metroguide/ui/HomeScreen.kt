package com.metroguide.ui

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.metroguide.R
import com.metroguide.data.MetroNetwork
import com.metroguide.persistence.JourneyPersistence

/**
 * Home screen: Persian title, origin/destination selectors backed by the
 * searchable [StationPicker], a swap action, validation, and the Find Route
 * button. Pure classic Views; every label is Persian and the layout is RTL.
 */
class HomeScreen private constructor(
    private val context: Context,
    network: MetroNetwork,
    host: Host,
    persistence: JourneyPersistence
) {

    interface Host {
        fun findRoute(originId: String, destId: String)
    }

    private var selection = StationSelection(null, null)
    private lateinit var originCard: TextView
    private lateinit var destCard: TextView
    private lateinit var status: TextView

    private val root: View = buildRoot(network, host, persistence)

    fun view(): View = root

    /** Inline error shown under the selectors (routing failures etc.). */
    fun showError(message: String) {
        status.text = message
        status.visibility = View.VISIBLE
    }

    private fun buildRoot(
        network: MetroNetwork,
        host: Host,
        persistence: JourneyPersistence
    ): View {
        val dp = { v: Int -> Ui.dp(context, v) }

        val scroll = ScrollView(context).apply {
            setBackgroundColor(Ui.BG)
            isFillViewport = true
        }
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        scroll.addView(
            root,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        root.addView(Ui.text(context, context.getString(R.string.app_name), 28f, Ui.BRAND, bold = true))
        root.addView(
            Ui.text(context, context.getString(R.string.tagline), 14f, Ui.MUTED).apply {
                setPadding(0, dp(2), 0, dp(16))
            }
        )

        originCard = selectorCard(context.getString(R.string.from_station))
        originCard.setOnClickListener {
            StationPicker.show(context, network) { station ->
                selection = selection.copy(originId = station.id)
                refreshCards(network)
            }
        }
        root.addView(originCard, Ui.params(root, l = 0, t = 4, r = 0, b = 4))

        val swap = Ui.button(
            context,
            context.getString(R.string.swap_button),
            0xFFE0F2F3.toInt(),
            Ui.BRAND
        )
        swap.setOnClickListener {
            selection = selection.swapped()
            refreshCards(network)
        }
        root.addView(swap, Ui.params(root, t = 10, b = 10))

        destCard = selectorCard(context.getString(R.string.to_station))
        destCard.setOnClickListener {
            StationPicker.show(context, network) { station ->
                selection = selection.copy(destId = station.id)
                refreshCards(network)
            }
        }
        root.addView(destCard, Ui.params(root, l = 0, t = 4, r = 0, b = 4))

        status = Ui.text(context, "", 14f, Ui.ERROR).apply {
            visibility = View.GONE
            setPadding(dp(4), dp(8), dp(4), dp(4))
        }
        root.addView(status)

        val find = Ui.button(context, context.getString(R.string.find_route), Ui.BRAND)
        find.setOnClickListener {
            status.visibility = View.GONE
            when (val problem = selection.validate()) {
                null -> {
                    val origin = selection.originId
                    val dest = selection.destId
                    if (origin != null && dest != null) host.findRoute(origin, dest)
                }
                else -> showError(problem.message)
            }
        }
        root.addView(find, Ui.params(root, t = 12, b = 8))

        val recents = persistence.getRecent()
            .filter { it.first in network.stations && it.second in network.stations }
            .take(4)
        if (recents.isNotEmpty()) {
            root.addView(
                Ui.text(context, context.getString(R.string.recent_journeys), 14f, Ui.MUTED, bold = true)
                    .apply { setPadding(dp(4), dp(20), dp(4), dp(6)) }
            )
            for (pair in recents) {
                val from = Ui.stationLabel(network, pair.first)
                val to = Ui.stationLabel(network, pair.second)
                val row = TextView(context).apply {
                    text = context.getString(R.string.recent_entry, from, to)
                    textSize = 15f
                    setTextColor(Ui.TEXT)
                    background = Ui.card(context)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                }
                row.setOnClickListener {
                    selection = StationSelection(pair.first, pair.second)
                    refreshCards(network)
                }
                root.addView(row, Ui.params(root, t = 6))
            }
        }

        root.addView(
            Ui.text(context, context.getString(R.string.manual_note_short), 12f, Ui.MUTED)
                .apply { setPadding(dp(4), dp(24), dp(4), 0) }
        )

        return scroll
    }

    /** Card shows the role ("مبدأ"/"مقصد") plus the picked station, or a hint. */
    private fun selectorCard(role: String): TextView =
        TextView(context).apply {
            textSize = 16f
            setTextColor(Ui.MUTED)
            background = Ui.card(context)
            setPadding(Ui.dp(context, 16), Ui.dp(context, 18), Ui.dp(context, 16), Ui.dp(context, 18))
            tag = role
            text = role + " — " + context.getString(R.string.pick_station_generic)
        }

    private fun refreshCards(network: MetroNetwork) {
        val role = originCard.tag as String
        originCard.text = selection.originId?.let {
            role + ": " + Ui.stationLabel(network, it)
        } ?: role + " — " + context.getString(R.string.pick_station_generic)
        originCard.setTextColor(if (selection.originId == null) Ui.MUTED else Ui.TEXT)

        val roleDest = destCard.tag as String
        destCard.text = selection.destId?.let {
            roleDest + ": " + Ui.stationLabel(network, it)
        } ?: roleDest + " — " + context.getString(R.string.pick_station_generic)
        destCard.setTextColor(if (selection.destId == null) Ui.MUTED else Ui.TEXT)
    }

    companion object {
        fun build(
            context: Context,
            network: MetroNetwork,
            host: Host,
            persistence: JourneyPersistence
        ): HomeScreen = HomeScreen(context, network, host, persistence)
    }
}

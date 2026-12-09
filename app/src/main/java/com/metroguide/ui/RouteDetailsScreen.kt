package com.metroguide.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.metroguide.R
import com.metroguide.data.MetroNetwork
import com.metroguide.routing.Route

/**
 * Route-details screen: ordered station sequence straight from the real
 * routing engine, grouped per line segment, with transfer stations visually
 * distinguished and a Start Journey action. No invented travel times — only
 * what the dataset supports (stations, lines, directions, transfers).
 */
class RouteDetailsScreen private constructor(
    private val context: Context,
    private val network: MetroNetwork,
    private val route: Route,
    host: Host
) {

    interface Host {
        fun startJourney()
        fun leaveRouteDetails()
    }

    private val root: View = buildRoot(host)

    fun view(): View = root

    private fun buildRoot(host: Host): View {
        val dp = { v: Int -> Ui.dp(context, v) }

        val scroll = ScrollView(context).apply {
            setBackgroundColor(Ui.BG)
            isFillViewport = true
        }
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        scroll.addView(
            root,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val back = Ui.button(
            context,
            context.getString(R.string.back_to_selection),
            Color.WHITE,
            Ui.BRAND
        ).apply {
            background = Ui.card(context)
            gravity = Gravity.CENTER
        }
        back.setOnClickListener { host.leaveRouteDetails() }
        root.addView(back, Ui.params(root, l = 0, t = 0, r = 0, b = 12))

        root.addView(Ui.text(context, context.getString(R.string.route_details), 22f, Ui.BRAND, bold = true))

        // ---- summary card ----
        val summary = Ui.cardContainer(context)
        summary.addView(
            Ui.text(
                context,
                context.getString(R.string.route_from_to,
                    Ui.stationLabel(network, route.origin),
                    Ui.stationLabel(network, route.destination)),
                17f, Ui.TEXT, bold = true
            )
        )
        val linesUsed = route.segments.map { it.line }.distinct()
        summary.addView(
            Ui.linePills(context, network, linesUsed),
            Ui.params(summary, t = 10)
        )
        summary.addView(
            Ui.text(
                context,
                context.getString(R.string.route_summary_counts,
                    route.totalStations, route.transfers),
                14f, Ui.MUTED
            ).apply { setPadding(0, dp(10), 0, 0) }
        )
        root.addView(summary, Ui.params(root, t = 12, b = 8))

        if (route.hops.isEmpty()) {
            root.addView(
                Ui.text(context, context.getString(R.string.same_origin_dest), 14f, Ui.MUTED),
                Ui.params(root, t = 8)
            )
        }

        // ---- per-segment cards with transfer banners between them ----
        for ((index, segment) in route.segments.withIndex()) {
            if (index > 0) {
                val prev = route.segments[index - 1]
                val transferCard = Ui.cardContainer(context, 0xFFFFF3E0.toInt())
                transferCard.background = Ui.card(context, 0xFFFFF3E0.toInt())
                transferCard.addView(
                    Ui.text(
                        context,
                        context.getString(R.string.transfer_banner,
                            Ui.stationLabel(network, prev.to),
                            LineNames.nameFa(segment.line)),
                        14f, Ui.TRANSFER, bold = true
                    )
                )
                root.addView(transferCard, Ui.params(root, t = 8, b = 8))
            }
            root.addView(segmentCard(segment), Ui.params(root, t = 4, b = 4))
        }

        val start = Ui.button(context, context.getString(R.string.start_journey), Ui.BRAND)
        start.setOnClickListener { host.startJourney() }
        root.addView(start, Ui.params(root, t = 16))

        val otherRoute = Ui.text(
            context, context.getString(R.string.choose_other_route), 14f, Ui.BRAND, bold = true
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
            setOnClickListener { host.leaveRouteDetails() }
        }
        root.addView(otherRoute)

        return scroll
    }

    /** One continuous stretch on a single line, with its station list. */
    private fun segmentCard(segment: com.metroguide.routing.Segment): View {
        val context = this.context
        val dp = { v: Int -> Ui.dp(context, v) }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = Ui.card(context)
        }
        // colored rail marking the line
        card.addView(View(context).apply { setBackgroundColor(Ui.lineColor(network, segment.line)) },
            LinearLayout.LayoutParams(dp(5), ViewGroup.LayoutParams.MATCH_PARENT))

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        card.addView(content, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val headerRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        headerRow.addView(Ui.linePills(context, network, listOf(segment.line)))
        headerRow.addView(
            Ui.text(
                context,
                context.getString(R.string.toward, Ui.stationLabel(network, segment.directionStation)),
                13f, Ui.MUTED
            ).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), 0, 0, 0) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        content.addView(headerRow)

        content.addView(
            Ui.text(
                context,
                context.getString(R.string.stations_count, segment.stations.size - 1),
                12f, Ui.MUTED
            ).apply { setPadding(0, dp(2), 0, dp(4)) }
        )

        val transferStations = mutableSetOf<String>()
        if (route.segments.size > 1) {
            // boarding/exit of interior segments are the transfer points
            if (segment !== route.segments.first()) transferStations.add(segment.from)
            if (segment !== route.segments.last()) transferStations.add(segment.to)
        }
        for (stationId in segment.stations) {
            val isTransfer = stationId in transferStations
            content.addView(
                Ui.text(
                    context,
                    if (isTransfer) "⇄ " + Ui.stationLabel(network, stationId)
                    else "• " + Ui.stationLabel(network, stationId),
                    15f,
                    if (isTransfer) Ui.TRANSFER else Ui.TEXT,
                    bold = isTransfer
                ).apply { setPadding(dp(6), dp(3), dp(6), dp(3)) }
            )
        }
        return card
    }

    companion object {
        fun build(
            context: Context,
            network: MetroNetwork,
            route: Route,
            host: Host
        ): RouteDetailsScreen = RouteDetailsScreen(context, network, route, host)
    }
}

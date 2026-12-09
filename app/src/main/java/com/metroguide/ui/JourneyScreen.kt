package com.metroguide.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import com.metroguide.R
import com.metroguide.data.MetroNetwork
import com.metroguide.journey.Journey
import com.metroguide.journey.JourneyInfo
import com.metroguide.journey.JourneyState
import com.metroguide.routing.Route

/**
 * Active-journey screen. Advancement is strictly manual: the passenger taps
 * «رسیدم» once per station. GPS is NOT used (unreliable underground), and the
 * UI says so explicitly. Handles READY/RUNNING/PAUSED/COMPLETED without
 * crashing, restores from persistence, and guards against duplicate taps.
 */
class JourneyScreen private constructor(
    private val context: Context,
    private val host: Host
) {

    interface Host {
        fun network(): MetroNetwork?
        fun currentRoute(): Route?
        fun journey(): Journey?
        fun voiceEnabled(): Boolean
        fun persianVoiceAvailable(): Boolean

        fun confirmArrival()
        fun pauseResumeToggled()
        fun restartJourney()
        fun endJourneyRequested()
        fun leaveJourney()
        fun voiceToggled(enabled: Boolean)
    }

    private var cooldownUntil = 0L

    private lateinit var progressBar: ProgressBar
    private lateinit var statusCard: LinearLayout
    private lateinit var confirmButton: Button
    private lateinit var pauseButton: Button
    private lateinit var restartButton: Button
    private lateinit var endButton: Button

    private val root: View = buildRoot()

    fun view(): View = root

    /** Re-reads journey state from the host and refreshes every label. */
    fun bind() {
        val route = host.currentRoute()
        val journey = host.journey()
        val network = host.network()
        if (route == null || journey == null || network == null) {
            statusCard.removeAllViews()
            statusCard.addView(
                Ui.text(context, context.getString(R.string.journey_unavailable), 15f, Ui.MUTED)
            )
            confirmButton.isEnabled = false
            return
        }

        val snap = journey.snapshot()
        val state = journey.state
        val hopIndex = snap.hopIndex
        val dp = { v: Int -> Ui.dp(context, v) }

        progressBar.progress = (journey.progressFraction() * 100).toInt()

        statusCard.removeAllViews()

        if (state == JourneyState.COMPLETED) {
            statusCard.addView(
                Ui.text(context, context.getString(R.string.journey_completed), 20f, Ui.OK_GREEN, bold = true)
            )
            statusCard.addView(
                Ui.text(
                    context,
                    context.getString(
                        R.string.route_from_to,
                        Ui.stationLabel(network, route.origin),
                        Ui.stationLabel(network, route.destination)
                    ),
                    14f, Ui.MUTED
                ).apply { setPadding(0, dp(6), 0, 0) }
            )
        } else {
            val currentId = JourneyInfo.currentStationId(route, hopIndex, state)
            val nextId = journey.nextStation()
            val line = JourneyInfo.currentLine(route, hopIndex, state)
            val transferNow = JourneyInfo.transferNow(route, hopIndex)
            val nextTransfer = JourneyInfo.nextTransfer(route, hopIndex)

            if (state == JourneyState.PAUSED) {
                val paused = Ui.cardContainer(context, 0xFFFFF3E0.toInt())
                paused.background = Ui.card(context, 0xFFFFF3E0.toInt())
                paused.addView(
                    Ui.text(context, context.getString(R.string.journey_paused), 14f, Ui.TRANSFER, bold = true)
                )
                statusCard.addView(paused, Ui.params(statusCard, b = 10))
            }

            if (transferNow != null) {
                val banner = Ui.cardContainer(context, 0xFFFFF3E0.toInt())
                banner.background = Ui.card(context, 0xFFFFF3E0.toInt())
                banner.addView(
                    Ui.text(
                        context,
                        context.getString(
                            R.string.transfer_now,
                            Ui.stationLabel(network, transferNow.first),
                            LineNames.nameFa(transferNow.second)
                        ),
                        14f, Ui.TRANSFER, bold = true
                    )
                )
                statusCard.addView(banner, Ui.params(statusCard, b = 10))
            }

            statusCard.addView(
                Ui.text(
                    context,
                    context.getString(R.string.current_station, Ui.stationLabel(network, currentId ?: route.origin)),
                    18f, Ui.TEXT, bold = true
                )
            )

            if (line != null) {
                val lineRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                lineRow.addView(Ui.linePills(context, network, listOf(line)))
                val directionId = directionFor(route, hopIndex, state)
                if (directionId != null) {
                    lineRow.addView(
                        Ui.text(
                            context,
                            context.getString(R.string.toward, Ui.stationLabel(network, directionId)),
                            13f, Ui.MUTED
                        ).apply {
                            gravity = android.view.Gravity.CENTER_VERTICAL
                            setPadding(dp(8), 0, 0, 0)
                        }
                    )
                }
                statusCard.addView(lineRow, Ui.params(statusCard, t = 8))
            }

            statusCard.addView(
                Ui.text(
                    context,
                    context.getString(R.string.next_station_is, Ui.stationLabel(network, nextId ?: route.destination)),
                    20f, Ui.BRAND, bold = true
                ).apply { setPadding(0, dp(12), 0, 0) }
            )

            if (nextTransfer != null) {
                statusCard.addView(
                    Ui.text(
                        context,
                        context.getString(
                            R.string.transfer_upcoming,
                            Ui.stationLabel(network, nextTransfer.first),
                            LineNames.nameFa(nextTransfer.second)
                        ),
                        13f, Ui.MUTED
                    ).apply { setPadding(0, dp(6), 0, 0) }
                )
            }

            statusCard.addView(
                Ui.text(
                    context,
                    context.getString(R.string.stations_remaining, journey.stationsRemaining()),
                    14f, Ui.TEXT
                ).apply { setPadding(0, dp(10), 0, 0) }
            )
        }

        confirmButton.isEnabled = state == JourneyState.RUNNING &&
            System.currentTimeMillis() >= cooldownUntil
        pauseButton.visibility = if (state == JourneyState.RUNNING || state == JourneyState.PAUSED)
            View.VISIBLE else View.GONE
        pauseButton.text = if (state == JourneyState.PAUSED)
            context.getString(R.string.resume) else context.getString(R.string.pause)
        restartButton.visibility = if (state == JourneyState.COMPLETED) View.GONE else View.VISIBLE
    }

    private fun directionFor(route: Route, hopIndex: Int, state: JourneyState): String? = when {
        route.hops.isEmpty() -> null
        state == JourneyState.COMPLETED -> route.hops.last().directionStation
        hopIndex >= 0 -> route.hops[hopIndex].directionStation
        route.hops.isNotEmpty() -> route.hops.first().directionStation
        else -> null
    }

    private fun buildRoot(): View {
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

        root.addView(Ui.text(context, context.getString(R.string.journey_active), 22f, Ui.BRAND, bold = true))

        progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
        }
        root.addView(progressBar, Ui.params(root, t = 10, b = 10))

        statusCard = Ui.cardContainer(context)
        root.addView(statusCard, Ui.params(root, t = 4, b = 12))

        confirmButton = Ui.button(context, context.getString(R.string.confirm_arrival), Ui.BRAND).apply {
            textSize = 18f
            setPadding(dp(16), dp(18), dp(16), dp(18))
        }
        confirmButton.setOnClickListener { button ->
            if (!button.isEnabled) return@setOnClickListener
            button.isEnabled = false
            cooldownUntil = System.currentTimeMillis() + COOLDOWN_MS
            host.confirmArrival()
            bind()
            button.postDelayed({ bind() }, COOLDOWN_MS + 50)
        }
        root.addView(confirmButton, Ui.params(root, t = 4, b = 6))

        root.addView(
            Ui.text(context, context.getString(R.string.manual_note_long), 12f, Ui.MUTED)
                .apply { setPadding(dp(4), 0, dp(4), dp(8)) }
        )

        val buttonsRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        pauseButton = Ui.button(context, context.getString(R.string.pause), 0xFFE0F2F3.toInt(), Ui.BRAND)
        pauseButton.setOnClickListener { host.pauseResumeToggled(); bind() }
        restartButton = Ui.button(context, context.getString(R.string.restart), 0xFFE0F2F3.toInt(), Ui.BRAND)
        restartButton.setOnClickListener { host.restartJourney(); bind() }
        endButton = Ui.button(context, context.getString(R.string.end_journey), 0xFFFFEBEE.toInt(), Ui.ERROR)
        endButton.setOnClickListener { host.endJourneyRequested() }

        buttonsRow.addView(pauseButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(0, 0, dp(6), 0)
        })
        buttonsRow.addView(restartButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(dp(6), 0, dp(6), 0)
        })
        buttonsRow.addView(endButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(dp(6), 0, 0, 0)
        })
        root.addView(buttonsRow, Ui.params(root, t = 4, b = 12))

        val voiceRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        voiceRow.addView(
            Ui.text(context, context.getString(R.string.voice_announcements), 15f, Ui.TEXT),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                gravity = android.view.Gravity.CENTER_VERTICAL
            }
        )
        val voiceSwitch = Switch(context).apply {
            isChecked = host.voiceEnabled()
            setOnCheckedChangeListener { _, checked -> host.voiceToggled(checked) }
        }
        voiceRow.addView(voiceSwitch)
        root.addView(voiceRow, Ui.params(root, t = 4))
        if (!host.persianVoiceAvailable()) {
            root.addView(
                Ui.text(context, context.getString(R.string.voice_unavailable_note), 12f, Ui.MUTED)
                    .apply { setPadding(dp(4), dp(2), dp(4), 0) }
            )
        }

        val backHome = Ui.text(
            context, context.getString(R.string.back_to_selection), 14f, Ui.BRAND, bold = true
        ).apply {
            gravity = android.view.Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
            setOnClickListener { host.leaveJourney() }
        }
        root.addView(backHome)

        return scroll
    }

    companion object {
        private const val COOLDOWN_MS = 800L

        fun build(context: Context, host: Host): JourneyScreen = JourneyScreen(context, host)
    }
}

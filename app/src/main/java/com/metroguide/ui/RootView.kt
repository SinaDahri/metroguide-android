package com.metroguide.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import com.metroguide.R
import com.metroguide.data.MetroNetwork
import com.metroguide.persistence.JourneyPersistence
import com.metroguide.routing.Route

/**
 * Screen host for the single-activity app. Swaps between LOADING / LOAD_ERROR
 * / HOME / ROUTE_DETAILS / JOURNEY. Classic Views only (no Compose) so the
 * build can run on the mirror-only toolchain; the whole tree is forced RTL.
 */
class RootView(
    context: Context,
    private val networkProvider: () -> MetroNetwork?,
    private val persistence: JourneyPersistence,
    private val homeHost: HomeScreen.Host,
    private val routeHost: RouteDetailsScreen.Host,
    private val journeyHost: JourneyScreen.Host
) : FrameLayout(context) {

    enum class Screen { LOADING, LOAD_ERROR, HOME, ROUTE_DETAILS, JOURNEY }

    private var screen = Screen.LOADING
    private var homeScreen: HomeScreen? = null
    private var journeyScreen: JourneyScreen? = null

    fun currentScreen(): Screen = screen

    fun showLoading() {
        screen = Screen.LOADING
        removeAllViews()
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Ui.BG)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        box.addView(ProgressBar(context))
        box.addView(
            Ui.text(context, context.getString(R.string.loading_network), 14f, Ui.MUTED)
                .apply { setPadding(0, Ui.dp(context, 12), 0, 0) }
        )
        addView(box, matchParent())
    }

    fun showLoadError(message: String) {
        screen = Screen.LOAD_ERROR
        removeAllViews()
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Ui.BG)
            setPadding(Ui.dp(context, 24), 0, Ui.dp(context, 24), 0)
        }
        box.addView(Ui.text(context, message, 16f, Ui.ERROR, bold = true).apply {
            gravity = Gravity.CENTER
        })
        addView(box, matchParent())
    }

    fun showHome() {
        val network = networkProvider()
        if (network == null) {
            showLoadError(context.getString(R.string.error_loading))
            return
        }
        screen = Screen.HOME
        removeAllViews()
        val home = HomeScreen.build(context, network, homeHost, persistence)
        homeScreen = home
        journeyScreen = null
        addView(home.view(), matchParent())
    }

    /** Inline routing failure on the home screen (e.g. disconnected corner). */
    fun showHomeError(message: String) {
        if (screen == Screen.HOME) {
            homeScreen?.showError(message)
        } else {
            showHome()
            homeScreen?.showError(message)
        }
    }

    fun showRouteDetails(route: Route) {
        val network = networkProvider() ?: return
        screen = Screen.ROUTE_DETAILS
        removeAllViews()
        homeScreen = null
        addView(RouteDetailsScreen.build(context, network, route, routeHost).view(), matchParent())
    }

    fun showJourney() {
        screen = Screen.JOURNEY
        removeAllViews()
        val journey = JourneyScreen.build(context, journeyHost)
        journeyScreen = journey
        addView(journey.view(), matchParent())
        journey.bind()
    }

    fun refreshJourney() {
        journeyScreen?.bind()
    }

    private fun matchParent(): LayoutParams =
        LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
}

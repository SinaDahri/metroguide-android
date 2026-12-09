package com.metroguide

import android.Manifest
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.metroguide.data.MetroNetwork
import com.metroguide.data.StationRepository
import com.metroguide.journey.Journey
import com.metroguide.journey.JourneyInfo
import com.metroguide.journey.JourneyState
import com.metroguide.notify.JourneyNotifier
import com.metroguide.persistence.JourneyPersistence
import com.metroguide.routing.Route
import com.metroguide.routing.Router
import com.metroguide.ui.HomeScreen
import com.metroguide.ui.JourneyScreen
import com.metroguide.ui.LineNames
import com.metroguide.ui.RootView
import com.metroguide.ui.RouteDetailsScreen
import com.metroguide.ui.Ui
import com.metroguide.voice.VoiceGuide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Single-activity host. Owns the loaded [MetroNetwork], the active
 * [Journey], persistence and voice, and wires the three screens (home,
 * route details, journey) together through [RootView].
 *
 * The interface is Persian-first: the base context is forced to `fa` with
 * RTL direction regardless of the device language.
 */
class MainActivity : AppCompatActivity(),
    HomeScreen.Host, RouteDetailsScreen.Host, JourneyScreen.Host {

    private lateinit var rootHost: RootView
    private lateinit var network: MetroNetwork
    private var networkReady = false
    private lateinit var persistence: JourneyPersistence
    private lateinit var voice: VoiceGuide
    private lateinit var notifier: JourneyNotifier
    private val router = Router

    private var currentRoute: Route? = null
    private var journey: Journey? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* notifications stay optional; posting checks the grant itself */ }

    override fun attachBaseContext(newBase: Context) {
        val persian = Locale("fa")
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(persian)
        config.setLayoutDirection(persian)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        persistence = JourneyPersistence(this)
        voice = VoiceGuide(this)
        voice.enabled = persistence.isVoiceEnabled()
        notifier = JourneyNotifier(this)

        rootHost = RootView(
            this,
            networkProvider = { if (networkReady) network else null },
            persistence = persistence,
            homeHost = this,
            routeHost = this,
            journeyHost = this
        )
        setContentView(rootHost)
        rootHost.showLoading()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (rootHost.currentScreen()) {
                    RootView.Screen.ROUTE_DETAILS -> leaveRouteDetails()
                    RootView.Screen.JOURNEY -> leaveJourney()
                    else -> finish()
                }
            }
        })

        lifecycleScope.launch {
            try {
                network = StationRepository(this@MainActivity).load()
                networkReady = true
                restoreOrHome()
            } catch (e: Exception) {
                rootHost.showLoadError(getString(R.string.error_loading))
            }
        }
    }

    override fun onDestroy() {
        voice.shutdown()
        super.onDestroy()
    }

    /** Reopen an in-progress journey saved by a previous run, else go home. */
    private fun restoreOrHome() {
        val saved = persistence.loadRoute()
        if (saved != null) {
            val (route, snap) = saved
            val state = JourneyState.values().getOrElse(snap.stateOrdinal) { JourneyState.READY }
            if (state == JourneyState.RUNNING || state == JourneyState.PAUSED) {
                currentRoute = route
                journey = Journey.fromSnapshot(route, snap)
                rootHost.showJourney()
                Toast.makeText(this, R.string.journey_restored, Toast.LENGTH_LONG).show()
                return
            }
            persistence.clear()
        }
        rootHost.showHome()
    }

    // ---- HomeScreen.Host ----

    override fun findRoute(originId: String, destId: String) {
        if (!networkReady) return
        val net = network
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val route = router.findRoute(net, originId, destId)
                persistence.addRecent(originId, destId)
                withContext(Dispatchers.Main) {
                    currentRoute = route
                    rootHost.showRouteDetails(route)
                }
            } catch (e: Router.RouteNotFoundException) {
                val message = when (e.reason) {
                    Router.RouteNotFoundException.Reason.DISCONNECTED -> getString(R.string.unreachable)
                    else -> getString(R.string.empty_search)
                }
                withContext(Dispatchers.Main) { rootHost.showHomeError(message) }
            }
        }
    }

    // ---- RouteDetailsScreen.Host ----

    override fun startJourney() {
        val route = currentRoute ?: return
        val started = Journey(route)
        started.start()
        journey = started
        persistence.saveRoute(route, started.snapshot())
        voice.speak(getString(R.string.journey_started))
        announceNext()
        if (notifier.permissionGranted()) {
            notifier.post(getString(R.string.app_name), getString(R.string.notif_journey_started))
        } else if (Build.VERSION.SDK_INT >= 33) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        rootHost.showJourney()
    }

    override fun leaveRouteDetails() {
        rootHost.showHome()
    }

    // ---- JourneyScreen.Host ----

    override fun network(): MetroNetwork? = if (networkReady) network else null

    override fun currentRoute(): Route? = currentRoute

    override fun journey(): Journey? = journey

    override fun voiceEnabled(): Boolean = voice.enabled

    override fun persianVoiceAvailable(): Boolean = voice.isPersianSupported()

    override fun confirmArrival() {
        val active = journey ?: return
        val route = currentRoute ?: return
        val moved = active.advance()
        if (active.isCompleted) {
            persistence.clear() // completed journeys are not restored
            voice.speak(getString(R.string.congratulate))
            notifier.post(getString(R.string.app_name), getString(R.string.congratulate))
        } else if (moved) {
            announceArrival(route, active)
            persistence.saveRoute(route, active.snapshot())
        }
        rootHost.refreshJourney()
    }

    override fun pauseResumeToggled() {
        val active = journey ?: return
        val route = currentRoute ?: return
        when {
            active.isRunning -> {
                active.pause()
                persistence.saveRoute(route, active.snapshot())
                voice.speak(getString(R.string.spoken_paused))
            }
            active.isPaused -> {
                active.resume()
                persistence.saveRoute(route, active.snapshot())
                voice.speak(getString(R.string.spoken_resumed))
            }
        }
        rootHost.refreshJourney()
    }

    override fun restartJourney() {
        val active = journey ?: return
        val route = currentRoute ?: return
        active.restart()
        persistence.saveRoute(route, active.snapshot())
        voice.speak(getString(R.string.journey_started))
        announceNext()
        rootHost.refreshJourney()
    }

    override fun endJourneyRequested() {
        if (journey == null) {
            rootHost.showHome()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.end_journey)
            .setMessage(R.string.end_journey_confirm)
            .setPositiveButton(R.string.ok) { _, _ -> abandonJourney() }
            .setNegativeButton(R.string.skip, null)
            .show()
    }

    override fun leaveJourney() {
        if (journey?.isCompleted == true) abandonJourney() else rootHost.showHome()
    }

    override fun voiceToggled(enabled: Boolean) {
        voice.enabled = enabled
        persistence.setVoiceEnabled(enabled)
        if (!enabled) voice.stop()
    }

    /** Drops the active journey (manual end or leaving a completed one). */
    private fun abandonJourney() {
        voice.speak(getString(R.string.spoken_journey_ended))
        persistence.clear()
        journey = null
        currentRoute = null
        rootHost.showHome()
    }

    // ---- Voice announcements ----

    /** Guidance right after starting / restarting: next stop (+ transfer warning). */
    private fun announceNext() {
        val active = journey ?: return
        val route = currentRoute ?: return
        val nextId = active.nextStation() ?: return
        val nextLabel = Ui.stationLabel(network, nextId)
        val ahead = JourneyInfo.nextTransfer(route, active.snapshot().hopIndex)
        val text = if (ahead != null && ahead.first == nextId) {
            getString(R.string.spoken_transfer_ahead, nextLabel, LineNames.nameFa(ahead.second))
        } else {
            getString(R.string.spoken_next_station, nextLabel)
        }
        voice.speak(text)
    }

    /** Spoken confirmation when the passenger confirms arrival at a station. */
    private fun announceArrival(route: Route, active: Journey) {
        val hopIndex = active.snapshot().hopIndex
        val stationId = JourneyInfo.currentStationId(route, hopIndex, active.state) ?: return
        val sb = StringBuilder(getString(R.string.spoken_arrived_at, Ui.stationLabel(network, stationId)))
        val now = JourneyInfo.transferNow(route, hopIndex)
        val ahead = JourneyInfo.nextTransfer(route, hopIndex)
        when {
            now != null -> sb.append("، ").append(
                getString(R.string.spoken_transfer_now, LineNames.nameFa(now.second))
            )
            ahead != null && ahead.first == active.nextStation() -> sb.append("، ").append(
                getString(
                    R.string.spoken_transfer_ahead,
                    Ui.stationLabel(network, active.nextStation() ?: ""),
                    LineNames.nameFa(ahead.second)
                )
            )
        }
        voice.speak(sb.toString())
    }
}

package com.metroguide.journey

import com.metroguide.routing.Route

enum class JourneyState { READY, RUNNING, PAUSED, COMPLETED }

/**
 * Mutable per-run journey state with manual advancement.
 *
 * `advance()` moves one hop forward and is idempotent at the end. A second
 * advance() after the trip already finished has no effect instead of crashing.
 */
class Journey(private val route: Route) {

    private var hopIndex: Int = -1         // -1 = at origin, not yet on train
    var state: JourneyState = JourneyState.READY
        private set

    val isCompleted: Boolean get() = state == JourneyState.COMPLETED
    val isPaused: Boolean get() = state == JourneyState.PAUSED
    val isRunning: Boolean get() = state == JourneyState.RUNNING

    fun start() {
        if (state == JourneyState.READY) {
            hopIndex = -1
            state = JourneyState.RUNNING
        }
    }

    fun pause() { if (state == JourneyState.RUNNING) state = JourneyState.PAUSED }
    fun resume() { if (state == JourneyState.PAUSED) state = JourneyState.RUNNING }

    fun restart() {
        hopIndex = -1
        state = JourneyState.RUNNING
    }

    fun end() {
        state = JourneyState.COMPLETED
        hopIndex = route.hops.size - 1
    }

    /** True when the passenger presses "I've arrived at this station". */
    fun advance(): Boolean {
        if (state != JourneyState.RUNNING) return false
        if (hopIndex >= route.hops.size - 1) {
            state = JourneyState.COMPLETED
            return false
        }
        hopIndex++
        if (hopIndex >= route.hops.size - 1) state = JourneyState.COMPLETED
        return true
    }

    /**
     * The next station the train will arrive at, or the destination when the
     * journey is already complete.
     */
    fun nextStation(): String? = when {
        state == JourneyState.READY -> route.hops.firstOrNull()?.to
        state == JourneyState.COMPLETED -> route.hops.lastOrNull()?.to
        else -> route.hops.getOrNull(hopIndex + 1)?.to
    }

    /** Current hop, or null at origin / when completed. */
    fun currentHop(): com.metroguide.routing.Hop? = route.hops.getOrNull(hopIndex)

    /** Number of stations still to pass before the destination. */
    fun stationsRemaining(): Int = when {
        state == JourneyState.COMPLETED -> 0
        else -> (route.hops.size - 1 - hopIndex).coerceAtLeast(0)
    }

    /**
     * Progress along the route as a fraction 0..1 for a progress bar.
     */
    fun progressFraction(): Float =
        if (route.hops.isEmpty()) 0f
        else (hopIndex + 1f) / route.hops.size

    /**
     * Snapshot for persistence. Recreate with [fromSnapshot].
     */
    fun snapshot(): Snapshot = Snapshot(
        hopIndex = hopIndex,
        stateOrdinal = state.ordinal
    )

    fun restore(snap: Snapshot) {
        hopIndex = snap.hopIndex.coerceIn(-1, route.hops.size - 1)
        state = JourneyState.values().getOrElse(snap.stateOrdinal) { JourneyState.READY }
    }

    data class Snapshot(val hopIndex: Int, val stateOrdinal: Int)

    companion object {
        fun fromSnapshot(route: Route, snap: Snapshot): Journey =
            Journey(route).also { it.restore(snap) }
    }
}

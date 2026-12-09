package com.metroguide.persistence

import android.content.Context
import com.metroguide.routing.Route

/**
 * Saves and restores the active journey's route + progress across app
 * restarts, plus a short list of recent journeys and the voice-guidance
 * preference. Route payloads are (de)serialized by [RouteCodec].
 */
class JourneyPersistence(context: Context) {

    private val prefs = context.getSharedPreferences("metroguide_journey", Context.MODE_PRIVATE)

    fun saveRoute(route: Route, journeySnapshot: com.metroguide.journey.Journey.Snapshot) {
        prefs.edit()
            .putString(KEY_ROUTE, RouteCodec.encode(route))
            .putInt(KEY_HOP_INDEX, journeySnapshot.hopIndex)
            .putInt(KEY_STATE, journeySnapshot.stateOrdinal)
            .apply()
    }

    fun loadRoute(): Pair<Route, com.metroguide.journey.Journey.Snapshot>? {
        val serialized = prefs.getString(KEY_ROUTE, null) ?: return null
        val route = RouteCodec.decode(serialized) ?: return null
        val snap = com.metroguide.journey.Journey.Snapshot(
            prefs.getInt(KEY_HOP_INDEX, -1),
            prefs.getInt(KEY_STATE, 0)
        )
        return route to snap
    }

    fun clear() {
        prefs.edit().remove(KEY_ROUTE).remove(KEY_HOP_INDEX).remove(KEY_STATE).apply()
    }

    fun setVoiceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOICE, enabled).apply()
    }

    fun isVoiceEnabled(): Boolean = prefs.getBoolean(KEY_VOICE, true)

    fun addRecent(origin: String, dest: String) {
        val existing: MutableList<String> = getRecent().map { "${it.first}>${it.second}" }.toMutableList()
        val entry = "$origin>$dest"
        existing.remove(entry)
        existing.add(0, entry)
        prefs.edit()
            .putString(KEY_RECENT, existing.take(10).joinToString("|"))
            .apply()
    }

    fun getRecent(): List<Pair<String, String>> =
        prefs.getString(KEY_RECENT, "")
            ?.split("|")
            ?.filter { it.contains(">") }
            ?.mapNotNull { entry ->
                val p = entry.split(">")
                if (p.size == 2) Pair(p[0], p[1]) else null
            }
            ?: emptyList()

    private companion object {
        const val KEY_ROUTE = "activeRoute"
        const val KEY_HOP_INDEX = "hopIndex"
        const val KEY_STATE = "journeyState"
        const val KEY_RECENT = "recentJourneys"
        const val KEY_VOICE = "voiceEnabled"
    }
}

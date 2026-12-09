package com.metroguide.ui

/**
 * Pure (Android-free) holder for the two selected station ids on the home
 * screen. Kept free of Android types so selection validation and the
 * origin/destination swap are unit-testable.
 */
data class StationSelection(val originId: String?, val destId: String?) {

    /** New selection with origin and destination exchanged. */
    fun swapped(): StationSelection = StationSelection(destId, originId)

    sealed class Problem(val message: String) {
        object Missing : Problem("ابتدا مبدأ و مقصد را انتخاب کنید")
        object Identical : Problem("مبدأ و مقصد نمی‌توانند یکسان باشند")
    }

    /**
     * Returns the first validation problem, or null when the pair is ready
     * to be routed.
     */
    fun validate(): Problem? = when {
        originId == null || destId == null -> Problem.Missing
        originId == destId -> Problem.Identical
        else -> null
    }
}

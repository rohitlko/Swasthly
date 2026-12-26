package com.rohitlko.swasthly.domain

/** Today's calories. */
data class CaloriesLeft(
    val target: Int,
    val eaten: Int,
    val burnt: Int,
    /** Off unless the user turned it on: the target already includes their usual activity. */
    val addsBurnt: Boolean,
) {
    /** Negative when more was eaten. */
    val left: Int get() = allowed - eaten

    /** From 0 to 1. */
    val progress: Float get() = (eaten / allowed.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    private val allowed: Int get() = target + if (addsBurnt) burnt else 0
}

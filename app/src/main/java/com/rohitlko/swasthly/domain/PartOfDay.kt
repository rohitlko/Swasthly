package com.rohitlko.swasthly.domain

import java.time.LocalTime

/** For the greeting on Home. */
enum class PartOfDay {
    Morning, Afternoon, Evening;

    companion object {
        /** Late at night is still evening: "good night" would send people to bed. */
        fun at(time: LocalTime): PartOfDay = when (time.hour) {
            in 4..11 -> Morning
            in 12..16 -> Afternoon
            else -> Evening
        }
    }
}

package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class PartOfDayTest {

    @Test
    fun `the greeting follows the clock`() {
        for ((time, part) in mapOf(
            "03:59" to PartOfDay.Evening, "04:00" to PartOfDay.Morning, "11:59" to PartOfDay.Morning,
            "12:00" to PartOfDay.Afternoon, "16:59" to PartOfDay.Afternoon, "17:00" to PartOfDay.Evening,
            "23:59" to PartOfDay.Evening, "00:00" to PartOfDay.Evening,
        )) assertEquals(time, part, PartOfDay.at(LocalTime.parse(time)))
    }
}

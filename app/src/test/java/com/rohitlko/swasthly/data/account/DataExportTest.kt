package com.rohitlko.swasthly.data.account

import com.google.firebase.Timestamp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DataExportTest {

    @Test
    fun `everything is in the file, with readable times`() {
        val time = Instant.parse("2026-12-26T10:00:00Z")
        val food = mapOf("name" to "Dal \"tadka\"", "grams" to 150.5, "at" to Timestamp(time.epochSecond, 0), "note" to null)
        val data = mapOf(
            "profile" to null,
            "foodLog" to mapOf("f1" to food),
            "habits" to mapOf("h1" to mapOf("done" to listOf("2026-12-25", Timestamp(time.epochSecond, 0)))),
        )

        val file = JSONObject(exportText("me@example.com", time, data))

        assertEquals("me@example.com", file.getString("email"))
        assertEquals("2026-12-26T10:00:00Z", file.getString("exportedAt"))
        val saved = file.getJSONObject("data")
        assertTrue(saved.isNull("profile"))
        val dal = saved.getJSONObject("foodLog").getJSONObject("f1")
        assertEquals("Dal \"tadka\"", dal.getString("name"))
        assertEquals(150.5, dal.getDouble("grams"), 0.0)
        assertEquals("2026-12-26T10:00:00Z", dal.getString("at"))
        val done = saved.getJSONObject("habits").getJSONObject("h1").getJSONArray("done")
        assertEquals(listOf("2026-12-25", "2026-12-26T10:00:00Z"), List(done.length()) { done.getString(it) })
    }
}

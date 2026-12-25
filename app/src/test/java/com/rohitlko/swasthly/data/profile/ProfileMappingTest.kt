package com.rohitlko.swasthly.data.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileMappingTest {

    private val maintain = testProfile.copy(
        firstName = null,
        goal = Goal.Maintain,
        targetWeightKg = null,
        weeklyPaceKg = null,
    )

    @Test
    fun `a profile survives being saved and loaded`() {
        assertEquals(testProfile, testProfile.toFields().toProfile())
        assertEquals(maintain, maintain.toFields().toProfile())
    }

    @Test
    fun `empty optional fields are left out, as the security rules require`() {
        val fields = maintain.toFields()
        listOf("firstName", "targetWeightKg", "weeklyPaceKg").forEach {
            assertFalse(it, fields.containsKey(it))
        }
    }

    @Test
    fun `whole numbers from the server are accepted`() {
        val fields = testProfile.toFields() + ("weightKg" to 70L)
        assertEquals(70.0, fields.toProfile()!!.weightKg, 0.0)
    }

    @Test
    fun `missing or broken data gives no profile instead of a crash`() {
        assertNull(emptyMap<String, Any?>().toProfile())
        assertNull((testProfile.toFields() - "heightCm").toProfile())
        assertNull((testProfile.toFields() + ("birthDate" to "soon")).toProfile())
        assertNull((testProfile.toFields() + ("goal" to "fly")).toProfile())
    }
}

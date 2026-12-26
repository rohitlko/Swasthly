package com.rohitlko.swasthly.reminders

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.rohitlko.swasthly.MainActivity
import com.rohitlko.swasthly.domain.ReminderKind
import com.rohitlko.swasthly.domain.ReminderSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

/** With the real Android alarms and notifications. */
class NotificationsTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notifier = Notifier(context)

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes().decodeToString() }

    private fun titles() = manager.activeNotifications.map { it.notification.extras.getString(Notification.EXTRA_TITLE) }

    private fun waitFor(seconds: Int, condition: () -> Boolean): Boolean {
        repeat(seconds * 10) {
            if (condition()) return true
            Thread.sleep(100)
        }
        return condition()
    }

    @Before
    @After
    fun clean() {
        notifier.hideAll()
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
        waitFor(5) { titles().isEmpty() }
    }

    @Test
    fun everyReminderCanBeShownAndHidden() {
        ReminderKind.entries.forEach(notifier::show)
        assertTrue(waitFor(5) { titles().filterNotNull().distinct().size >= ReminderKind.entries.size })
        notifier.hideAll()
        assertTrue(waitFor(5) { titles().isEmpty() })
    }

    @Test
    fun alarmsAreSetAndCancelled() {
        val alarms = AndroidReminderAlarms(context, notifier)
        val action = "com.rohitlko.swasthly.REMIND_lunch"
        fun isSet() = shell("dumpsys alarm").substringBefore("Past-due").lines()
            .any { action in it && "tag=" in it }
        alarms.set(ReminderKind.Lunch, LocalDateTime.now().plusHours(5))
        assertTrue(waitFor(5) { isSet() })
        alarms.set(ReminderKind.Lunch, null)
        assertTrue(waitFor(5) { !isSet() })
    }

    @Test
    fun theRestTimerSignalsOnALockedPhone() {
        context.startActivity(
            android.content.Intent(context, MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        Thread.sleep(2_000)
        val alert = AndroidRestAlert(context, notifier)

        // Skipped: nothing may appear.
        alert.set(System.currentTimeMillis() + 1_500)
        alert.set(null)
        shell("input keyevent KEYCODE_SLEEP")
        Thread.sleep(3_000)
        assertTrue(titles().isEmpty())

        val end = System.currentTimeMillis() + 6_000
        alert.set(end)
        assertTrue(waitFor(12) { "Rest is over" in titles() })
        val late = System.currentTimeMillis() - end
        assertTrue("Came $late ms late", late in 0..2_500)
        alert.set(null)
        assertTrue(waitFor(5) { titles().isEmpty() })
    }

    @Test
    fun settingsStayOnThePhoneForOneAccount() {
        val store = PhoneReminderStore(context)
        val before = context.getSharedPreferences("reminders", Context.MODE_PRIVATE).all
        assertTrue("This phone has real reminders", before.isEmpty())
        val settings = ReminderSettings(
            on = setOf(ReminderKind.Weight, ReminderKind.Water),
            times = mapOf(ReminderKind.Weight to LocalTime.of(6, 45)),
            waterUntil = LocalTime.of(21, 30),
            waterEveryHours = 3,
        )
        try {
            store.save("me", settings)
            assertEquals(settings, PhoneReminderStore(context).load("me"))
            assertFalse(store.load("other").on.isNotEmpty())
        } finally {
            store.clear()
        }
        assertEquals(ReminderSettings(), store.load("me"))
    }
}

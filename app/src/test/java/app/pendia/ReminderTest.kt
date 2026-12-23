package app.pendia

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import app.pendia.data.AppData
import app.pendia.data.Injection
import app.pendia.data.Medication
import app.pendia.data.Reminder
import app.pendia.reminder.Reminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.time.ZoneId

/** Paket 4: Die Erinnerung kommt genau einmal, auch wenn das Handy aus war. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "de")
class ReminderTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val nm get() = ctx.getSystemService(NotificationManager::class.java)
    private val monday9 = LocalDateTime.of(2026, 12, 21, 9, 0)

    private fun shown() = shadowOf(nm).allNotifications
    private fun text() = shown().single().extras.getString(Notification.EXTRA_TEXT)!!
    private fun set(interval: Int = 7, vararg injections: String) = ctx.repo.update {
        AppData(
            setupDone = true,
            medications = listOf(Medication("m", "x", startDate = "2026-01-01", intervalDays = interval)),
            injections = injections.map { Injection(dateTime = it, medicationId = "m") },
            reminder = Reminder(true, 1, 9, 0),
        )
    }

    @Before
    fun start() {
        set()
        Reminders.sync(ctx, monday9.minusDays(2))
        assertTrue(shown().isEmpty())
    }

    @Test
    fun kommtPuenktlichUndNurEinmal() {
        Reminders.sync(ctx, monday9.minusMinutes(1))
        assertTrue(shown().isEmpty())
        Reminders.sync(ctx, monday9.plusSeconds(5))
        assertTrue(text().startsWith("Heute ist dein Spritztag"))
        nm.cancelAll()
        Reminders.sync(ctx, monday9.plusHours(1))
        assertTrue(shown().isEmpty())
        val alarm = shadowOf(ctx.getSystemService(AlarmManager::class.java)).scheduledAlarms.single()
        assertEquals(monday9.plusWeeks(1).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), alarm.triggerAtMs)
    }

    @Test
    fun handyWarAusAmSelbenTag() {
        Reminders.sync(ctx, monday9.plusHours(5))
        assertTrue(text().startsWith("Heute ist dein Spritztag"))
    }

    @Test
    fun handyWarZweiTageAus() {
        Reminders.sync(ctx, monday9.plusDays(2))
        assertTrue(text(), text().startsWith("Dein Spritztag war am 21.12.2026"))
    }

    @Test
    fun nachVierTagenNichtMehr() {
        Reminders.sync(ctx, monday9.plusDays(4))
        assertTrue(shown().isEmpty())
    }

    @Test
    fun taeglichNurZwoelfStundenNachholen() {
        set(interval = 1)
        Reminders.sync(ctx, monday9.minusHours(1))
        Reminders.sync(ctx, monday9.plusHours(23))
        assertTrue(shown().isEmpty())
        Reminders.sync(ctx, monday9.plusHours(25))
        assertEquals(1, shown().size)
    }

    @Test
    fun schonEingetragenAlsoKeineErinnerung() {
        set(7, "2026-12-21T08:00")
        Reminders.sync(ctx, monday9.plusMinutes(1))
        assertTrue(shown().isEmpty())
    }

    @Test
    fun eintragenRaeumtHinweisWeg() {
        Reminders.sync(ctx, monday9.plusMinutes(1))
        assertEquals(1, shown().size)
        set(7, "2026-12-21T09:30")
        Reminders.sync(ctx, monday9.plusMinutes(40))
        assertTrue(shown().isEmpty())
    }

    @Test
    fun neuEingestelltFeuertNichtRueckwirkend() {
        ctx.repo.update { it.copy(reminder = Reminder(true, 1, 8, 0)) }
        Reminders.sync(ctx, monday9)
        assertTrue(shown().isEmpty())
    }

    @Test
    fun ohneErlaubnisGehtDieErinnerungNichtVerloren() {
        shadowOf(nm).setNotificationsEnabled(false)
        Reminders.sync(ctx, monday9.plusMinutes(1))
        assertTrue(shown().isEmpty())
        shadowOf(nm).setNotificationsEnabled(true)
        Reminders.sync(ctx, monday9.plusHours(2))
        assertEquals(1, shown().size)
    }
}

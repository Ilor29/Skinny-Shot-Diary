package app.pendia

import app.pendia.data.AppData
import app.pendia.data.DataCheck
import app.pendia.data.Medication
import app.pendia.data.Reminder
import app.pendia.data.Repository
import app.pendia.reminder.Reminders
import app.pendia.ui.Fmt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDateTime
import java.util.Locale

/** Hält das Verhalten von 0.2.0 fest, das so bleiben soll. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoreTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val monday9 = LocalDateTime.of(2026, 12, 21, 9, 0)

    private fun data(interval: Int = 7, on: Boolean = true) = AppData(
        setupDone = true,
        medications = listOf(Medication(productKey = "x", startDate = "2026-01-01", intervalDays = interval)),
        reminder = Reminder(on, 1, 9, 0),
    )

    @Test
    fun gespeichertesIstNachNeustartWiederDa() {
        val d = TestData.tenWeeks()
        Repository(ctx).update { d }
        assertEquals(d, Repository(ctx).data.value)
    }

    @Test
    fun sicherungAus020WirdVollstaendigGelesen() {
        val r = Repository(ctx)
        r.update { (DataCheck.readBackup(TestData.backup020()) as DataCheck.Backup.Ok).data }
        val d = r.data.value
        assertEquals(listOf(2, 3, 2, 1, 3), listOf(d.medications.size, d.injections.size, d.weights.size, d.sideEffects.size, d.glucose.size))
        assertEquals("m2", d.activeMedication?.id)
        assertEquals("Erste Spritze", d.injections.first().note)
        assertEquals(Reminder(true, 1, 19, 30), d.reminder)
        assertEquals(21, d.pen.limitDays)
    }

    @Test
    fun exportLaesstSichWiederImportieren() {
        val r = Repository(ctx)
        val d = TestData.tenWeeks()
        r.update { d }
        val text = r.exportJson()
        r.deleteAll()
        assertEquals(AppData(), r.data.value)
        r.update { (DataCheck.readBackup(text) as DataCheck.Backup.Ok).data }
        assertEquals(d, r.data.value)
    }

    @Test
    fun erinnerungWoechentlichUndTaeglich() {
        assertEquals(monday9, Reminders.nextTrigger(data(), monday9.minusMinutes(1)))
        assertEquals(monday9.plusWeeks(1), Reminders.nextTrigger(data(), monday9))
        assertEquals(monday9.plusWeeks(1), Reminders.nextTrigger(data(), monday9.plusDays(3)))
        assertEquals(monday9.plusDays(1), Reminders.nextTrigger(data(interval = 1), monday9.plusHours(2)))
        assertNull(Reminders.nextTrigger(data(on = false), monday9))
        assertNull(Reminders.nextTrigger(AppData(reminder = Reminder(true)), monday9))
    }

    @Test
    fun zahlenMitKommaUndPunkt() {
        assertEquals(82.5, Fmt.parse(" 82,5 ")!!, 0.0)
        assertEquals(82.5, Fmt.parse("82.5")!!, 0.0)
        assertNull(Fmt.parse("8,2,5"))
        assertEquals("0,25", Fmt.num(0.25, Locale.GERMANY))
        assertEquals("0.25", Fmt.num(0.25, Locale.UK))
    }
}

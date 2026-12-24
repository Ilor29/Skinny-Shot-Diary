package app.pendia.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Eine gemeinsame Antwort auf „Wann ist die nächste Spritze?“, für Startseite und Erinnerung. */
object Schedule {
    /** Mindestabstand in Tagen zwischen zwei wöchentlichen Spritzen, siehe FAQ „Spritze vergessen“. */
    private const val MIN_GAP = 3L

    /**
     * Tag der nächsten Spritze, null ohne bisherige Spritze mit dem aktuellen Medikament.
     *
     * Mit eingeschalteter Wochen-Erinnerung gilt der feste Spritztag: Wer sich verspätet, macht am
     * gewohnten Tag weiter. Ohne festen Tag zählt der Abstand ab der letzten Spritze.
     */
    fun nextDay(data: AppData): LocalDate? {
        val med = data.activeMedication ?: return null
        val days = data.injections.filter { it.medicationId == med.id }.map { LocalDateTime.parse(it.dateTime).toLocalDate() }
        val last = days.maxOrNull() ?: return null
        if (med.intervalDays != 7 || !data.reminder.enabled) return last.plusDays(med.intervalDays.toLong())

        val slot = last.with(TemporalAdjusters.previousOrSame(DayOfWeek.of(data.reminder.dayOfWeek)))
        val late = ChronoUnit.DAYS.between(slot, last)
        // War für diesen Spritztag schon gespritzt, ist eine Spritze kurz vor dem nächsten dessen vorgezogene.
        val slotWasDone = days.any { it < last && it >= slot.minusDays(MIN_GAP) }
        val early = 7 - late < MIN_GAP || (slotWasDone && 7 - late <= MIN_GAP)
        return slot.plusWeeks(if (early) 2 else 1)
    }
}

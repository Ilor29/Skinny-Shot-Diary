package app.pendia.data

import kotlinx.serialization.json.jsonObject
import java.time.LocalDate
import java.time.LocalDateTime

/** Prüft gespeicherte und importierte Daten, bevor die App damit arbeitet. */
object DataCheck {
    /** Höchste Fassung des Dateiformats, die diese App versteht. */
    const val SCHEMA = 1

    sealed interface Backup {
        data class Ok(val data: AppData) : Backup
        data object NotPendia : Backup
        data object TooNew : Backup
        data class Broken(val count: Int) : Backup
    }

    /** Liest eine Sicherung streng: Was nicht stimmt, wird abgelehnt, nie stillschweigend verändert. */
    fun readBackup(text: String): Backup {
        val data = try {
            val keys = Repository.json.parseToJsonElement(text).jsonObject.keys
            // Pendia schreibt immer alle Felder. Fehlen sie, stammt die Datei nicht von Pendia.
            if (!keys.containsAll(listOf("schema", "setupDone", "medications", "injections"))) return Backup.NotPendia
            Repository.json.decodeFromString(AppData.serializer(), text)
        } catch (e: IllegalArgumentException) { // auch SerializationException
            return Backup.NotPendia
        }
        if (data.schema > SCHEMA) return Backup.TooNew
        if (!data.setupDone || data.medications.isEmpty()) return Backup.NotPendia
        val (_, removed) = repair(data)
        return if (removed == 0) Backup.Ok(data) else Backup.Broken(removed)
    }

    /** Entfernt nur, was die App zum Absturz brächte. Liefert die Daten und die Zahl der Fehler. */
    fun repair(d: AppData): Pair<AppData, Int> {
        var bad = 0
        fun <T> List<T>.keep(id: (T) -> String, ok: (T) -> Boolean): List<T> =
            filter(ok).distinctBy(id).also { bad += size - it.size }

        val medications = d.medications.keep({ it.id }) { isDate(it.startDate) && (it.endDate == null || isDate(it.endDate)) && it.intervalDays in 1..365 }
        val injections = d.injections.keep({ it.id }) { isDateTime(it.dateTime) && (it.doseMg == null || isPositive(it.doseMg)) }
        val weights = d.weights.keep({ it.id }) { isDate(it.date) && isPositive(it.kg) && (it.waistCm == null || isPositive(it.waistCm)) }
        val sideEffects = d.sideEffects.keep({ it.id }) { isDate(it.date) }
        val glucose = d.glucose.keep({ it.id }) { isDateTime(it.dateTime) && isPositive(it.value) }
        val reminder = d.reminder.takeIf { it.dayOfWeek in 1..7 && it.hour in 0..23 && it.minute in 0..59 } ?: Reminder().also { bad++ }
        val pen = d.pen.takeIf { p -> listOfNotNull(p.openedDate, p.unrefrigeratedSince).all(::isDate) } ?: PenInfo(limitDays = d.pen.limitDays).also { bad++ }

        val fixed = d.copy(
            // Ohne Medikament kann die App nicht arbeiten: Dann noch einmal durch die Einrichtung.
            setupDone = d.setupDone && medications.isNotEmpty(),
            medications = medications, injections = injections, weights = weights,
            sideEffects = sideEffects, glucose = glucose, reminder = reminder, pen = pen,
        )
        return fixed to bad
    }

    private fun isDate(s: String) = runCatching { LocalDate.parse(s).year in 1900..2200 }.getOrDefault(false)
    private fun isDateTime(s: String) = runCatching { LocalDateTime.parse(s).year in 1900..2200 }.getOrDefault(false)
    private fun isPositive(v: Double) = v.isFinite() && v > 0
}

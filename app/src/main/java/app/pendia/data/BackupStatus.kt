package app.pendia.data

import android.content.Context
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Merkt sich auf diesem Gerät, wann zuletzt gesichert wurde. Gehört nicht in die Sicherung selbst. */
class BackupStatus(context: Context) {
    private val prefs = context.getSharedPreferences("sicherung", Context.MODE_PRIVATE)

    val last: LocalDate? get() = date("last")

    private fun date(key: String) = prefs.getString(key, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun saved(data: AppData, today: LocalDate) {
        prefs.edit().putString("last", today.toString()).putInt("content", data.hashCode()).remove("later").apply()
    }

    fun later(today: LocalDate) {
        prefs.edit().putString("later", today.plusDays(14).toString()).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    /** Hinweis zeigen? Erst wenn es etwas zu verlieren gibt und sich seit der letzten Sicherung etwas geändert hat. */
    fun isDue(data: AppData, today: LocalDate): Boolean {
        val entries = data.injections.size + data.weights.size + data.sideEffects.size + data.glucose.size
        if (entries < MIN_ENTRIES) return false
        if (date("later")?.isAfter(today) == true) return false
        val last = last ?: return true
        return ChronoUnit.DAYS.between(last, today) >= MAX_AGE_DAYS && prefs.getInt("content", 0) != data.hashCode()
    }

    companion object {
        const val MIN_ENTRIES = 5
        const val MAX_AGE_DAYS = 30
    }
}

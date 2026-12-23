package app.pendia

import app.pendia.data.AppData
import app.pendia.data.GlucoseEntry
import app.pendia.data.GlucoseKind
import app.pendia.data.Injection
import app.pendia.data.Medication
import app.pendia.data.PenInfo
import app.pendia.data.Reminder
import app.pendia.data.SideEffectEntry
import app.pendia.data.Site
import app.pendia.data.WeightEntry
import java.time.LocalDate

/** Gemeinsame Beispieldaten für alle Tests. */
object TestData {
    /** Echte Sicherung, erzeugt mit dem unveränderten Code von 0.2.0. Nicht anpassen. */
    fun backup020(): String = javaClass.getResource("/sicherung_0.2.0.json")!!.readText()

    fun tenWeeks(today: LocalDate = LocalDate.now()): AppData {
        val start = today.minusWeeks(10)
        val med = Medication(productKey = "tirz_mounjaro", startDate = start.toString())
        val sites = listOf(Site.BELLY_LEFT_LOWER, Site.BELLY_RIGHT_LOWER, Site.THIGH_LEFT, Site.THIGH_RIGHT, Site.BELLY_LEFT_UPPER)
        return AppData(
            setupDone = true, disclaimerAccepted = true, diabetesMode = true,
            medications = listOf(med),
            injections = (0..9).map { w ->
                Injection(
                    dateTime = start.plusWeeks(w.toLong()).atTime(19, 30).toString(),
                    medicationId = med.id,
                    doseMg = if (w < 4) 2.5 else if (w < 8) 5.0 else 7.5,
                    site = sites[w % sites.size].name,
                )
            },
            weights = (0..10).map { w -> WeightEntry(date = start.plusWeeks(w.toLong()).toString(), kg = 104.0 - w * 0.9 - (w % 3) * 0.2) },
            sideEffects = listOf(
                SideEffectEntry(date = today.minusDays(3).toString(), type = "NAUSEA", severity = 2, note = "nach dem Abendessen"),
                SideEffectEntry(date = today.minusDays(10).toString(), type = "CONSTIPATION", severity = 1),
            ),
            glucose = listOf(
                GlucoseEntry(dateTime = today.minusDays(14).atTime(7, 0).toString(), kind = GlucoseKind.FASTING, value = 142.0, unit = "mgdl"),
                GlucoseEntry(dateTime = today.minusDays(7).atTime(7, 0).toString(), kind = GlucoseKind.FASTING, value = 128.0, unit = "mgdl"),
                GlucoseEntry(dateTime = today.minusDays(1).atTime(7, 0).toString(), kind = GlucoseKind.FASTING, value = 117.0, unit = "mgdl"),
                GlucoseEntry(dateTime = today.minusDays(5).atTime(9, 0).toString(), kind = GlucoseKind.HBA1C, value = 7.1, unit = "percent"),
            ),
            reminder = Reminder(true, start.dayOfWeek.value, 19, 0),
            pen = PenInfo(openedDate = today.minusDays(5).toString(), limitDays = 21),
        )
    }
}

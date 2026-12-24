package app.pendia

import app.pendia.data.AppData
import app.pendia.data.BackupStatus
import app.pendia.data.DataCheck
import app.pendia.data.DataCheck.Backup
import app.pendia.data.LoadIssue
import app.pendia.data.Repository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/** Paket 2 und 3: Nichts geht verloren, und nur echte Sicherungen kommen herein. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StorageTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val dir get() = ctx.filesDir
    private val main get() = File(dir, "pendia.json")
    private val second get() = File(dir, "pendia-zweitschrift.json")
    private fun broken() = dir.list()!!.filter { it.startsWith("pendia-defekt-") }
    private val old = TestData.backup020()

    @Test
    fun beschaedigteDateiLaedtZweitschriftUndHebtDefekteAuf() {
        val d = TestData.tenWeeks()
        Repository(ctx).update { d }
        val cut = main.readText().dropLast(20)
        main.writeText(cut)

        val r = Repository(ctx)
        assertEquals(d, r.data.value)
        assertEquals(LoadIssue.RESTORED, r.loadIssue.value)
        assertEquals(cut, File(dir, broken().single()).readText())
        // Beim nächsten Start ist alles wieder normal
        assertEquals(d, Repository(ctx).data.value)
        assertNull(Repository(ctx).loadIssue.value)
    }

    @Test
    fun fehlendeHauptdateiLaedtZweitschrift() {
        val d = TestData.tenWeeks()
        Repository(ctx).update { d }
        main.delete()
        assertEquals(d, Repository(ctx).data.value)
    }

    @Test
    fun updateVon020OhneZweitschrift() {
        main.writeText(old)
        val r = Repository(ctx)
        assertEquals(3, r.data.value.injections.size)
        assertNull(r.loadIssue.value)
        r.update { it }
        assertTrue(second.exists())
    }

    @Test
    fun beideDateienDefekt() {
        main.writeText("{kaputt")
        second.writeText("")
        val r = Repository(ctx)
        assertEquals(AppData(), r.data.value)
        assertEquals(LoadIssue.LOST, r.loadIssue.value)
        r.update { it.copy(setupDone = true) }
        assertEquals("{kaputt", File(dir, broken().single()).readText())
    }

    @Test
    fun einzelnerDefekterEintragKostetNurDiesenEintrag() {
        main.writeText(old.replace("2026-08-10T08:00", "10.08.2026"))
        val r = Repository(ctx)
        assertEquals(listOf("i1", "i2"), r.data.value.injections.map { it.id })
        assertEquals(2, r.data.value.weights.size)
        assertEquals(LoadIssue.REPAIRED, r.loadIssue.value)
        assertEquals(1, broken().size)
    }

    @Test
    fun vollerSpeicherStuerztNichtAbUndBehaeltAltenStand() {
        val r = Repository(ctx)
        val d = TestData.tenWeeks()
        r.update { d }
        // Ein Ordner anstelle der Zwischendatei lässt das Schreiben scheitern
        File(dir, "pendia.json.new").mkdirs()
        assertFalse(r.update { AppData() })
        assertEquals(d, r.data.value)
    }

    @Test
    fun allesLoeschenEntferntAuchKopien() {
        main.writeText("{kaputt")
        val r = Repository(ctx)
        r.update { TestData.tenWeeks() }
        assertTrue(r.deleteAll())
        assertTrue(broken().isEmpty())
        assertFalse((main.readText() + second.readText()).contains("Abendessen"))
        assertEquals(AppData(), Repository(ctx).data.value)
    }

    @Test
    fun fremdeDateienWerdenAbgelehnt() {
        listOf("", "Hallo", "{}", "[]", "{\"foo\":1}", "null", old.dropLast(30), "{\"schema\":1,\"setupDone\":true}").forEach {
            assertEquals(it.take(20), Backup.NotPendia, DataCheck.readBackup(it))
        }
        assertEquals(Backup.NotPendia, DataCheck.readBackup(Repository.json.encodeToString(AppData.serializer(), AppData())))
    }

    @Test
    fun fehlerhafteWerteWerdenAbgelehnt() {
        assertEquals(Backup.Broken(1), DataCheck.readBackup(old.replace("2026-08-10T08:00", "31.10.2026")))
        assertEquals(Backup.Broken(1), DataCheck.readBackup(old.replace("\"i2\"", "\"i1\"")))
        assertEquals(Backup.Broken(1), DataCheck.readBackup(old.replace("\"hour\": 19", "\"hour\": 99")))
        assertEquals(Backup.Broken(1), DataCheck.readBackup(old.replace("97.4", "-5")))
        assertEquals(Backup.TooNew, DataCheck.readBackup(old.replace("\"schema\": 1", "\"schema\": 2")))
        assertTrue(DataCheck.readBackup(old) is Backup.Ok)
    }

    @Test
    fun sicherungshinweisNurWennNoetig() {
        val today = LocalDate.of(2026, 12, 24)
        val status = BackupStatus(ctx)
        val d = TestData.tenWeeks()
        assertFalse("fast leer", status.isDue(d.copy(injections = d.injections.take(2), weights = emptyList(), sideEffects = emptyList(), glucose = emptyList()), today))
        assertTrue("nie gesichert", status.isDue(d, today))
        status.later(today)
        assertFalse(status.isDue(d, today.plusDays(13)))
        assertTrue(status.isDue(d, today.plusDays(14)))
        status.saved(d, today)
        val changed = d.copy(weights = d.weights.drop(1))
        assertFalse("frisch gesichert", status.isDue(changed, today.plusDays(29)))
        assertTrue("alt und geändert", status.isDue(changed, today.plusDays(30)))
        assertFalse("alt, aber unverändert", status.isDue(d, today.plusDays(90)))
        assertEquals(today, BackupStatus(ctx).last)
    }
}

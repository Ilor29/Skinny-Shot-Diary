package app.pendia

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import app.pendia.data.AppData
import app.pendia.data.Injection
import app.pendia.data.Medication
import app.pendia.data.SideEffectEntry
import app.pendia.report.PdfReport
import app.pendia.report.ReportLayout
import app.pendia.report.ReportLayout.Style
import app.pendia.ui.screens.writeBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.time.LocalDate

/** Paket 6: vollständiger Bericht, ehrlicher Export, gründliches Löschen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "de")
class ReportTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private val note = "Nach dem Abendessen leichte Übelkeit, am nächsten Morgen wieder weg.\nDafür Kopfschmerzen bis zum Nachmittag, zweimal Wasser nachgetrunken."

    private fun long() = TestData.tenWeeks().let { d ->
        val start = LocalDate.parse("2024-01-01")
        d.copy(
            injections = (0 until 120).map { Injection("i$it", start.plusWeeks(it.toLong()).atTime(9, 0).toString(), d.medications[0].id, 5.0, "BELLY_RIGHT_UPPER", if (it % 5 == 0) note else "") },
            sideEffects = listOf(SideEffectEntry("s", "2026-01-01", "INJECTION_SITE", 3, "Donaudampfschifffahrtsgesellschaftskapitänsmützenabzeichen".repeat(3))),
        )
    }

    @Test
    fun langeNotizenStehenVollstaendigImBericht() {
        val pages = ReportLayout(ctx, long()).pages
        fun joined(s: String) = s.replace(Regex("\\s"), "")
        val notes = pages.flatMap { it.texts }.filter { it.x == ReportLayout.M + 390f && it.style == Style.BODY }.joinToString("") { it.text }
        assertEquals(24, Regex(Regex.escape(joined(note))).findAll(joined(notes)).count())
        assertTrue(pages.flatMap { it.texts }.none { it.text.contains("…") })
    }

    @Test
    fun nichtsRagtUeberDenRandUndKopfWiederholtSich() {
        val pages = ReportLayout(ctx, long()).pages
        assertTrue(pages.size > 2)
        pages.forEachIndexed { i, p ->
            p.texts.forEach { assertTrue("Seite ${i + 1}: $it", it.x + it.style.paint.measureText(it.text) <= ReportLayout.W - 39f && it.y <= ReportLayout.H - 20f) }
        }
        assertTrue(pages[1].texts.any { it.style == Style.HEAD && it.text == "Dosis (mg)" })
        val dir = File("build/screens").apply { mkdirs() }
        pages.take(2).forEachIndexed { i, p ->
            val b = Bitmap.createBitmap(ReportLayout.W * 2, ReportLayout.H * 2, Bitmap.Config.ARGB_8888)
            p.draw(Canvas(b).apply { drawColor(Color.WHITE); scale(2f, 2f) })
            File(dir, "40_bericht_${i + 1}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun leererBerichtFunktioniert() {
        val t = ReportLayout(ctx, AppData(medications = listOf(Medication(productKey = "other", startDate = "2026-01-01")))).pages.single().texts
        assertEquals(3, t.count { it.text == "keine Einträge" })
    }

    @Test
    fun loeschenEntferntBerichte() {
        val f = File(ctx.cacheDir, "reports/pendia_2026-01-01.pdf").apply { parentFile!!.mkdirs(); writeText("x") }
        PdfReport.deleteFiles(ctx)
        assertFalse(f.exists())
    }

    @Test
    fun exportMeldetErfolgNurWennGeschrieben() {
        val out = ByteArrayOutputStream()
        assertTrue(writeBackup("ä") { out })
        assertEquals("ä", out.toString("UTF-8"))
        assertFalse(writeBackup("x") { null })
        assertFalse(writeBackup("x") { throw FileNotFoundException() })
        assertTrue(writeBackup("x") { if (it == "wt") throw FileNotFoundException() else ByteArrayOutputStream() })
    }
}

package app.pendia

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import app.pendia.data.AppData
import app.pendia.data.DataCheck
import app.pendia.data.GlucoseUnit
import app.pendia.data.Injection
import app.pendia.data.Medication
import app.pendia.ui.AppClock
import app.pendia.ui.Fmt
import app.pendia.ui.chartPositions
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/** Paket 5, 7 und 8: richtige Anzeigen, Bearbeiten, Position behalten. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "de-rDE-w400dp-h860dp-xxhdpi")
class ScreenLogicTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()
    private val data get() = rule.activity.repo.data.value

    private fun load020() = set((DataCheck.readBackup(TestData.backup020()) as DataCheck.Backup.Ok).data)
    private fun set(d: AppData) {
        rule.activity.repo.update { d }
        rule.waitForIdle()
    }

    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label, substring = true)).performScrollTo()
    private fun edit(description: String) {
        rule.onNode(hasText("Tagebuch") and hasClickAction()).performClick()
        val target = hasContentDescription("Bearbeiten $description", substring = true)
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(target)
        rule.onNode(target).performClick()
    }

    private fun save() {
        rule.onNodeWithText("Speichern").performClick()
        rule.waitForIdle()
    }

    @After
    fun resetClock() {
        AppClock.now = LocalDateTime::now
    }

    // ---- Paket 5

    @Test
    fun heuteStimmtNachMitternacht() {
        val today = LocalDate.now()
        set(
            AppData(
                setupDone = true, medications = listOf(Medication("m", "tirz_mounjaro", startDate = "2026-01-01")),
                injections = listOf(Injection("i", today.minusDays(7).atTime(9, 0).toString(), "m")),
            )
        )
        rule.onNodeWithText("Heute").assertExists()
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        AppClock.now = { LocalDateTime.now().plusDays(1) }
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
        rule.onNodeWithText("seit 1 Tag fällig").assertExists()
    }

    @Test
    fun nachtragenGehtAnsDamaligeMedikament() {
        load020()
        fun at(d: String) = data.medicationAt(LocalDate.parse(d))?.id
        assertEquals(listOf("m1", "m1", "m1", "m2", "m2"), listOf("2026-01-01", "2026-05-04", "2026-08-02", "2026-08-03", "2026-12-01").map(::at))
        assertNull(AppData().medicationAt(LocalDate.now()))
    }

    @Test
    fun formularSchlaegtAktuellesVorUndLaesstWaehlen() {
        load020()
        rule.onNodeWithText("Spritze eintragen").performClick()
        rule.onNodeWithText("Mounjaro").assertIsSelected()
        rule.onNodeWithText("Ozempic").performClick()
        field("Andere Dosis").assertExists()
        rule.onNode(hasSetTextAction() and hasText("0,25")).assertExists()
        save()
        assertEquals("m1" to 0.25, data.injections.last().let { it.medicationId to it.doseMg })
        assertEquals(4, data.injections.size)
    }

    @Test
    fun kurveHaeltZeitabstaendeEin() {
        val d = LocalDate.of(2026, 1, 1).atStartOfDay()
        assertEquals(listOf(0f, 0.1f, 1f), chartPositions(listOf(d, d.plusDays(1), d.plusDays(10))))
        assertEquals(listOf(0f, 0.5f, 1f), chartPositions(listOf(d, d, d)))
    }

    @Test
    fun blutzuckerInBeidenEinheitenSichtbar() {
        load020() // 142 mg/dl und 3,2 mmol/l
        rule.onNodeWithText("Verlauf").performClick()
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Letzter HbA1c", substring = true))
        rule.onNodeWithContentDescription("Blutzucker").assertExists()
        assertEquals(57.7, GlucoseUnit.convert(3.2, "mmol", "mgdl"), 0.05)
        assertEquals(7.88, GlucoseUnit.convert(142.0, "mgdl", "mmol"), 0.01)
    }

    // ---- Paket 7

    @Test
    fun spritzeBearbeiten() {
        load020()
        val before = data.injections
        edit("Spritze 04.05.2026")
        rule.onNodeWithText("Spritze bearbeiten").assertExists()
        rule.onNodeWithText("Ozempic").assertIsSelected()
        field("Andere Dosis").performTextReplacement("0,5")
        rule.onNodeWithText("Bauch rechts oben").performScrollTo().performClick()
        save()
        assertEquals(listOf(before[0].copy(doseMg = 0.5, site = "BELLY_RIGHT_UPPER"), before[1], before[2]), data.injections)
    }

    @Test
    fun gewichtBearbeiten() {
        load020()
        edit("Gewicht 04.05.2026")
        field("Gewicht (kg)").performTextReplacement("103,25")
        save()
        assertEquals(listOf(103.25 to 112.5, 97.4 to null), data.weights.map { it.kg to it.waistCm })
        assertEquals(listOf("w1", "w2"), data.weights.map { it.id })
    }

    @Test
    fun beschwerdeBearbeiten() {
        load020()
        edit("Beschwerde")
        rule.onNodeWithText("Kopfschmerzen").performClick()
        rule.onNodeWithText("stark").performClick()
        save()
        val s = data.sideEffects.single()
        assertEquals(listOf("s1", "HEADACHE", 3, "nach dem Essen"), listOf(s.id, s.type, s.severity, s.note))
    }

    @Test
    fun blutzuckerBearbeitenBehaeltEinheit() {
        load020()
        edit("Blutzucker 06.08.2026")
        field("Wert").performTextReplacement("3,4")
        save()
        assertEquals(3, data.glucose.size)
        val g = data.glucose.last()
        assertEquals(listOf("g3", 3.4, "mmol", true), listOf(g.id, g.value, g.unit, g.hypo))
    }

    @Test
    fun unveraendertSpeichernAendertNichts() {
        load020()
        val before = data
        listOf("Spritze 10.08.2026", "Gewicht 10.08.2026", "Beschwerde", "Blutzucker 05.05.2026").forEach {
            edit(it)
            save()
        }
        assertEquals(before, data)
    }

    @Test
    fun eingabeUndLesenPassenZusammen() {
        for (loc in listOf(Locale.GERMANY, Locale.UK, Locale.FRANCE)) for (v in listOf(0.25, 7.5, 1234.5, 0.125, 82.0))
            assertEquals(v, Fmt.parse(Fmt.input(v, loc))!!, 0.0)
    }

    // ---- Paket 8

    @Test
    fun wissenBleibtAnDerStelle() {
        load020()
        rule.onNodeWithText("Wissen").performClick()
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Fälschungen vermeiden"))
        rule.onNodeWithText("Fälschungen vermeiden").performClick()
        rule.onNodeWithContentDescription("Zurück").performClick()
        rule.onNodeWithText("Fälschungen vermeiden").assertIsDisplayed()
        rule.onNodeWithText("Start").performClick()
        rule.onNodeWithText("Wissen").performClick()
        rule.onNodeWithText("Fälschungen vermeiden").assertIsDisplayed()
    }

    @Test
    fun neuesFormularStartetLeer() {
        load020()
        repeat(2) {
            rule.onNodeWithText("Beschwerde").performClick()
            rule.onNode(hasSetTextAction() and hasText("nur ein Versuch")).assertDoesNotExist()
            field("Notiz").performTextReplacement("nur ein Versuch")
            rule.onNodeWithContentDescription("Zurück").performClick()
        }
        assertEquals(1, data.sideEffects.size)
    }
}

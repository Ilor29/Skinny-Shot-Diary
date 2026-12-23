package app.pendia

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Startet die echten Bildschirme in Robolectric, klickt sich durch
 * und speichert Screenshots nach app/build/screens.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "de-rDE-w400dp-h860dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        var bmp: Bitmap? = null
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(android.graphics.Canvas(it)) }
        }
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun seed() {
        rule.activity.repo.update { TestData.tenWeeks() }
    }

    @Test
    fun setupFlow() {
        shot("01_einrichtung_1")
        rule.onNodeWithText("Ich habe das gelesen und verstanden").performClick()
        rule.onNodeWithText("Weiter").performClick()
        shot("02_einrichtung_2")
        rule.onNodeWithText("Weiter").performClick()
        shot("03_einrichtung_3")
        rule.onNodeWithText("Pendia starten").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("NÄCHSTE SPRITZE").assertExists()
        shot("04_start_leer")
    }

    @Test
    fun mainScreens() {
        seed()
        shot("10_start")
        rule.onNodeWithText("Tagebuch").performClick()
        shot("11_tagebuch")
        rule.onNodeWithText("Verlauf").performClick()
        shot("12_verlauf")
        rule.onNodeWithText("Wissen").performClick()
        shot("13_wissen")
        rule.onNodeWithText("Spritze vergessen – was jetzt?").performClick()
        shot("14_wissen_eintrag")
        rule.onNodeWithContentDescription("Zurück").performClick()
        rule.onNodeWithText("Start").performClick()
        rule.onNodeWithText("Spritze eintragen").performClick()
        shot("15_spritze_eintragen")
        rule.onNodeWithText("Bauch links oben").performScrollTo().performClick()
        rule.onNodeWithText("Speichern").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Heute").assertExists()
        rule.onNodeWithContentDescription("Einstellungen").performClick()
        shot("16_einstellungen")
    }

    @Test
    @Config(qualifiers = "en-rGB-w400dp-h860dp-xxhdpi")
    fun englishScreens() {
        seed()
        shot("20_home_en")
        rule.onNodeWithText("Knowledge").performClick()
        shot("21_knowledge_en")
    }

    @Test
    @Config(qualifiers = "de-rDE-w400dp-h860dp-night-xxhdpi")
    fun darkScreens() {
        seed()
        shot("30_start_dunkel")
        rule.onNodeWithText("Verlauf").performClick()
        shot("31_verlauf_dunkel")
    }
}

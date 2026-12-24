package app.pendia

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import app.pendia.data.AppData
import app.pendia.data.BackupStatus
import app.pendia.data.DataCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

/** Sichern, Einspielen bei der Einrichtung und Öffnen aus der Benachrichtigung. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "de-rDE-w400dp-h860dp-xxhdpi")
class BackupUiTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()
    private val activity get() = rule.activity
    private val data get() = activity.repo.data.value
    private val uri = Uri.parse("content://test/sicherung.json")

    /** Tut so, als hätte der Nutzer im Android-Dateidialog [uri] gewählt. */
    private fun answerFileDialog(action: String) {
        rule.waitForIdle()
        val started = shadowOf(activity).nextStartedActivityForResult.intent
        assertEquals(action, started.action)
        rule.runOnUiThread { shadowOf(activity).receiveResult(started, Activity.RESULT_OK, Intent().setData(uri)) }
        rule.waitForIdle()
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        rule.runOnUiThread {
            val v = activity.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }
            File("build/screens").mkdirs()
            File("build/screens/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun offer(text: String) = shadowOf(activity.contentResolver).registerInputStream(uri, text.byteInputStream())

    @Test
    fun sicherungBeiDerEinrichtungEinspielen() {
        rule.onNodeWithText("Sicherung einspielen").assertIsNotEnabled()
        shot("50_einrichtung_sicherung")
        rule.onNodeWithText("Ich habe das gelesen und verstanden").performClick()
        offer(TestData.backup020())
        rule.onNodeWithText("Sicherung einspielen").performScrollTo().performClick()
        answerFileDialog(Intent.ACTION_OPEN_DOCUMENT)
        rule.onNodeWithText("Spritzen: 3, Gewichte: 2", substring = true).assertExists()
        assertFalse(data.setupDone)
        rule.onAllNodes(hasText("Sicherung einspielen"))[1].performClick()
        rule.waitForIdle()
        assertEquals((DataCheck.readBackup(TestData.backup020()) as DataCheck.Backup.Ok).data, data)
        rule.onNodeWithText("NÄCHSTE SPRITZE").assertExists()
        assertEquals(LocalDate.now(), BackupStatus(activity).last)
    }

    @Test
    fun falscheDateiBeiDerEinrichtungAendertNichts() {
        rule.onNodeWithText("Ich habe das gelesen und verstanden").performClick()
        offer("{\"foo\":1}")
        rule.onNodeWithText("Sicherung einspielen").performScrollTo().performClick()
        answerFileDialog(Intent.ACTION_OPEN_DOCUMENT)
        assertEquals(AppData(), data)
        rule.onNodeWithText("Willkommen bei Pendia").assertExists()
    }

    @Test
    fun hinweisSichertUndVerschwindet() {
        activity.repo.update { TestData.tenWeeks() }
        rule.waitForIdle()
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Jetzt sichern"))
        shot("51_sicherungshinweis")
        val out = ByteArrayOutputStream()
        shadowOf(activity.contentResolver).registerOutputStream(uri, out)
        rule.onNodeWithText("Jetzt sichern").performClick()
        answerFileDialog(Intent.ACTION_CREATE_DOCUMENT)
        assertEquals(data, (DataCheck.readBackup(out.toString("UTF-8")) as DataCheck.Backup.Ok).data)
        rule.onNodeWithText("Jetzt sichern").assertDoesNotExist()
        rule.onNodeWithContentDescription("Einstellungen").performClick()
        rule.onNodeWithText("Letzte Sicherung: ", substring = true).performScrollTo()
    }

    @Test
    fun hinweisLaesstSichVerschieben() {
        activity.repo.update { TestData.tenWeeks() }
        rule.waitForIdle()
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("In 2 Wochen erinnern"))
        rule.onNodeWithText("In 2 Wochen erinnern").performClick()
        rule.onNodeWithText("Jetzt sichern").assertDoesNotExist()
    }

    private fun open(target: String) {
        rule.runOnUiThread { activity.startFromNotification(target) }
        rule.waitForIdle()
    }

    private fun MainActivity.startFromNotification(target: String) {
        val m = MainActivity::class.java.getDeclaredMethod("onNewIntent", Intent::class.java)
        m.isAccessible = true
        m.invoke(this, Intent(this, MainActivity::class.java).putExtra(MainActivity.OPEN, target))
    }

    @Test
    fun benachrichtigungOeffnetFormularUndKenntNurBekannteZiele() {
        activity.repo.update { TestData.tenWeeks() }
        rule.waitForIdle()
        open("settings")
        rule.onNodeWithText("NÄCHSTE SPRITZE").assertExists()
        open(MainActivity.INJECTION)
        open(MainActivity.INJECTION) // zweimal antippen stapelt nichts
        rule.onNode(hasSetTextAction() and hasText("Andere Dosis", substring = true)).assertExists()
        rule.onNodeWithContentDescription("Zurück").performClick()
        rule.onNodeWithText("NÄCHSTE SPRITZE").assertExists()
        open(MainActivity.MISSED_DOSE)
        rule.onNodeWithText("Spritze vergessen – was jetzt?").assertExists()
        assertTrue(data.injections.size == 10)
    }
}

package app.pendia

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.pendia.ui.PendiaRoot
import app.pendia.ui.theme.PendiaTheme

/** AppCompatActivity, damit die Sprache in der App umgestellt werden kann. */
class MainActivity : AppCompatActivity() {
    /** Bildschirm, den eine Benachrichtigung öffnen will. Wird genau einmal ausgeführt. */
    private var requested by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Beim Drehen oder beim Öffnen über „Letzte Apps“ kommt derselbe alte Auftrag noch einmal: nicht wiederholen.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) request(intent)
        setContent {
            PendiaTheme {
                PendiaRoot(repo, requested) { requested = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        request(intent)
    }

    private fun request(intent: Intent) {
        // Andere Apps können diese Activity auch starten, deshalb nur bekannte Ziele annehmen
        requested = intent.getStringExtra(OPEN)?.takeIf { it == INJECTION || it == MISSED_DOSE }
    }

    companion object {
        const val OPEN = "open"
        const val INJECTION = "injection"
        const val MISSED_DOSE = "faq:missed_dose"
    }
}

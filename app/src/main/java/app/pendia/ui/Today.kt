package app.pendia.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** Austauschbar für Tests. */
object AppClock {
    var now: () -> LocalDateTime = LocalDateTime::now
}

/** Das heutige Datum für alle Anzeigen. Bleibt auch richtig, wenn die App über Nacht offen war. */
val LocalToday = compositionLocalOf<LocalDate> { error("LocalToday fehlt") }

@Composable
fun rememberToday(): LocalDate {
    var today by remember { mutableStateOf(AppClock.now().toLocalDate()) }
    LifecycleResumeEffect(Unit) {
        today = AppClock.now().toLocalDate()
        onPauseOrDispose { }
    }
    LaunchedEffect(today) {
        while (AppClock.now().toLocalDate() == today) {
            val midnight = today.plusDays(1).atStartOfDay()
            delay(Duration.between(AppClock.now(), midnight).toMillis().coerceAtLeast(0) + 500)
        }
        today = AppClock.now().toLocalDate()
    }
    return today
}

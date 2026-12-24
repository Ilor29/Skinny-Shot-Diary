package app.pendia.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.pendia.R
import app.pendia.data.AppData
import app.pendia.data.BackupStatus
import app.pendia.data.DataCheck
import app.pendia.reminder.Reminders
import app.pendia.repo
import app.pendia.save
import java.io.OutputStream

/** true nur, wenn wirklich geschrieben wurde. "wt" kürzt eine vorhandene Datei, das können nicht alle Speicherorte. */
fun writeBackup(text: String, open: (mode: String) -> OutputStream?): Boolean = try {
    val out = try {
        open("wt")
    } catch (e: Exception) {
        open("w")
    }
    out?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
} catch (e: Exception) {
    false
}

/** Liefert eine Funktion, die den Speicherort erfragt und die Sicherung schreibt. */
@Composable
fun rememberBackupExport(onSaved: () -> Unit = {}): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val data = ctx.repo.data.value
        if (writeBackup(ctx.repo.exportJson()) { mode -> ctx.contentResolver.openOutputStream(uri, mode) }) {
            BackupStatus(ctx).saved(data, AppClock.now().toLocalDate())
            Toast.makeText(ctx, R.string.export_ok, Toast.LENGTH_SHORT).show()
            onSaved()
        } else {
            Toast.makeText(ctx, R.string.export_failed, Toast.LENGTH_LONG).show()
        }
    }
    return { launcher.launch("pendia_backup_${AppClock.now().toLocalDate()}.json") }
}

/**
 * Liefert eine Funktion, die eine Sicherung auswählen lässt, prüft, den Inhalt zeigt und sie übernimmt.
 * [replaces] = false bei der Einrichtung: Da gibt es noch nichts, was ersetzt würde.
 */
@Composable
fun rememberBackupImport(replaces: Boolean): () -> Unit {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<AppData?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = try {
            ctx.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) }
        } catch (e: Exception) {
            null
        }
        val problem = when (val r = DataCheck.readBackup(text.orEmpty())) {
            is DataCheck.Backup.Ok -> {
                pending = r.data
                null
            }
            is DataCheck.Backup.Broken -> ctx.getString(R.string.import_broken, r.count)
            DataCheck.Backup.TooNew -> ctx.getString(R.string.import_too_new)
            DataCheck.Backup.NotPendia -> ctx.getString(R.string.import_failed)
        }
        if (problem != null) Toast.makeText(ctx, problem, Toast.LENGTH_LONG).show()
    }

    pending?.let { incoming ->
        val summary = stringResource(R.string.import_summary, incoming.injections.size, incoming.weights.size, incoming.sideEffects.size, incoming.glucose.size)
        ConfirmDialog(
            title = stringResource(if (replaces) R.string.import_confirm_title else R.string.restore_confirm_title),
            text = stringResource(if (replaces) R.string.import_confirm_text else R.string.restore_confirm_text, summary),
            confirm = stringResource(if (replaces) R.string.import_replace else R.string.restore_backup),
            destructive = replaces,
            onConfirm = {
                pending = null
                if (ctx.save { incoming }) {
                    BackupStatus(ctx).saved(incoming, AppClock.now().toLocalDate())
                    Reminders.sync(ctx)
                    Toast.makeText(ctx, R.string.import_ok, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { pending = null },
        )
    }
    return { launcher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
}

/** Karte auf der Startseite, wenn lange nicht gesichert wurde. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupHint(data: AppData, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val today = LocalToday.current
    val status = remember { BackupStatus(ctx) }
    var due by remember(data, today) { mutableStateOf(status.isDue(data, today)) }
    val export = rememberBackupExport { due = false }
    if (!due) return
    SectionCard(stringResource(R.string.backup_card_title), modifier) {
        Text(stringResource(R.string.backup_card_text), style = MaterialTheme.typography.bodyMedium)
        Text(backupStatusText(status), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = export) { Text(stringResource(R.string.backup_now)) }
            TextButton(onClick = {
                status.later(today)
                due = false
            }) { Text(stringResource(R.string.backup_later)) }
        }
    }
}

@Composable
fun backupStatusText(status: BackupStatus): String =
    status.last?.let { stringResource(R.string.backup_last, Fmt.date(it, locale())) } ?: stringResource(R.string.backup_never)

package app.pendia.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import app.pendia.BuildConfig
import app.pendia.R
import app.pendia.data.AppData
import app.pendia.data.Catalog
import app.pendia.data.DataCheck
import app.pendia.data.GlucoseUnit
import app.pendia.reminder.Reminders
import app.pendia.report.PdfReport
import app.pendia.repo
import app.pendia.save
import app.pendia.ui.ConfirmDialog
import app.pendia.ui.FormScreen
import app.pendia.ui.Fmt
import app.pendia.ui.NumberField
import app.pendia.ui.PickerField
import app.pendia.ui.SectionCard
import app.pendia.ui.locale
import app.pendia.ui.pickDate
import java.io.OutputStream
import java.time.LocalDate

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.size(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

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

@Composable
fun SettingsScreen(data: AppData, onBack: () -> Unit, open: (String) -> Unit) {
    val ctx = LocalContext.current
    val loc = locale()
    val repo = ctx.repo
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<AppData?>(null) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(ctx, R.string.notif_denied, Toast.LENGTH_LONG).show()
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (writeBackup(repo.exportJson()) { mode -> ctx.contentResolver.openOutputStream(uri, mode) }) {
            Toast.makeText(ctx, R.string.export_ok, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(ctx, R.string.export_failed, Toast.LENGTH_LONG).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = try {
            ctx.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) }
        } catch (e: Exception) {
            null
        }
        val problem = when (val r = DataCheck.readBackup(text.orEmpty())) {
            is DataCheck.Backup.Ok -> {
                pendingImport = r.data
                null
            }
            is DataCheck.Backup.Broken -> ctx.getString(R.string.import_broken, r.count)
            DataCheck.Backup.TooNew -> ctx.getString(R.string.import_too_new)
            DataCheck.Backup.NotPendia -> ctx.getString(R.string.import_failed)
        }
        if (problem != null) Toast.makeText(ctx, problem, Toast.LENGTH_LONG).show()
    }

    FormScreen(title = stringResource(R.string.settings), onBack = onBack, onSave = null) {
        SectionCard(stringResource(R.string.settings_language)) {
            val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            listOf("" to stringResource(R.string.lang_system), "de" to stringResource(R.string.lang_de), "en" to stringResource(R.string.lang_en))
                .forEach { (tag, label) ->
                    RadioRow(label, current.startsWith(tag) && (tag.isNotEmpty() || current.isEmpty())) {
                        AppCompatDelegate.setApplicationLocales(
                            if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
                        )
                    }
                }
        }

        SectionCard(stringResource(R.string.settings_reminder)) {
            ReminderEditor(data.reminder, Reminders.isDaily(data)) { r ->
                ctx.save { it.copy(reminder = r) }
                Reminders.sync(ctx)
                if (r.enabled && Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(ctx)) {
                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            ReminderBlockedHint(data.reminder)
        }

        SectionCard(stringResource(R.string.settings_med)) {
            data.activeMedication?.let {
                Text(Catalog.displayName(it, stringResource(R.string.med_other)), style = MaterialTheme.typography.bodyLarge)
            }
            OutlinedButton(onClick = { open("changeMed") }) { Text(stringResource(R.string.settings_change_med)) }
        }

        SectionCard {
            SwitchRow(stringResource(R.string.settings_diabetes), stringResource(R.string.setup_diabetes_hint), data.diabetesMode) { on ->
                ctx.save { it.copy(diabetesMode = on) }
            }
            if (data.diabetesMode) {
                Text(stringResource(R.string.settings_glucose_unit), style = MaterialTheme.typography.labelLarge)
                RadioRow(stringResource(R.string.unit_mgdl), data.glucoseUnit == GlucoseUnit.MGDL) { ctx.save { it.copy(glucoseUnit = GlucoseUnit.MGDL) } }
                RadioRow(stringResource(R.string.unit_mmol), data.glucoseUnit == GlucoseUnit.MMOL) { ctx.save { it.copy(glucoseUnit = GlucoseUnit.MMOL) } }
            }
        }

        SectionCard(stringResource(R.string.settings_pen)) {
            val notSet = stringResource(R.string.not_set)
            PickerField(stringResource(R.string.pen_opened), data.pen.openedDate?.let { Fmt.date(LocalDate.parse(it), loc) } ?: notSet) {
                pickDate(ctx, data.pen.openedDate?.let(LocalDate::parse) ?: LocalDate.now()) { d -> ctx.save { it.copy(pen = it.pen.copy(openedDate = d.toString())) } }
            }
            PickerField(stringResource(R.string.pen_unrefrigerated), data.pen.unrefrigeratedSince?.let { Fmt.date(LocalDate.parse(it), loc) } ?: notSet) {
                pickDate(ctx, data.pen.unrefrigeratedSince?.let(LocalDate::parse) ?: LocalDate.now()) { d -> ctx.save { it.copy(pen = it.pen.copy(unrefrigeratedSince = d.toString())) } }
            }
            var limit by remember(data.pen.limitDays) { mutableStateOf(data.pen.limitDays?.toString() ?: "") }
            NumberField(stringResource(R.string.pen_limit), limit, { v ->
                limit = v.filter { it.isDigit() }
                ctx.save { it.copy(pen = it.pen.copy(limitDays = limit.toIntOrNull()?.takeIf { d -> d in 1..365 })) }
            }, null)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { ctx.save { it.copy(pen = it.pen.copy(openedDate = LocalDate.now().toString(), unrefrigeratedSince = null)) } }) {
                    Text(stringResource(R.string.pen_new))
                }
                TextButton(onClick = { ctx.save { it.copy(pen = it.pen.copy(openedDate = null, unrefrigeratedSince = null)) } }) {
                    Text(stringResource(R.string.pen_clear))
                }
            }
        }

        SectionCard(stringResource(R.string.settings_data)) {
            OutlinedButton(onClick = {
                try {
                    PdfReport.share(ctx, PdfReport.create(ctx, data))
                } catch (e: Exception) {
                    Toast.makeText(ctx, R.string.report_failed, Toast.LENGTH_LONG).show()
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.report_pdf)) }
            OutlinedButton(onClick = { exportLauncher.launch("pendia_backup_${LocalDate.now()}.json") }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.export_json))
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.import_json))
            }
            TextButton(onClick = { confirmDeleteAll = true }) {
                Text(stringResource(R.string.delete_all), color = MaterialTheme.colorScheme.error)
            }
        }

        SectionCard(stringResource(R.string.settings_about)) {
            Text(stringResource(R.string.privacy_title), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.privacy_text), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { open("faq:about") }) { Text(stringResource(R.string.disclaimer_title) + ": " + stringResource(R.string.settings_about)) }
            Text(stringResource(R.string.med_trademarks), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (confirmDeleteAll) {
        ConfirmDialog(
            title = stringResource(R.string.delete_all_confirm_title),
            text = stringResource(R.string.delete_all_confirm_text),
            confirm = stringResource(R.string.delete_all_button),
            onConfirm = {
                if (repo.deleteAll()) {
                    PdfReport.deleteFiles(ctx)
                    Reminders.sync(ctx)
                } else Toast.makeText(ctx, R.string.save_failed, Toast.LENGTH_LONG).show()
                confirmDeleteAll = false
            },
            onDismiss = { confirmDeleteAll = false },
        )
    }

    pendingImport?.let { incoming ->
        ConfirmDialog(
            title = stringResource(R.string.import_confirm_title),
            text = stringResource(
                R.string.import_confirm_text,
                stringResource(R.string.import_summary, incoming.injections.size, incoming.weights.size, incoming.sideEffects.size, incoming.glucose.size),
            ),
            confirm = stringResource(R.string.import_replace),
            onConfirm = {
                if (ctx.save { incoming }) {
                    Reminders.sync(ctx)
                    Toast.makeText(ctx, R.string.import_ok, Toast.LENGTH_SHORT).show()
                }
                pendingImport = null
            },
            onDismiss = { pendingImport = null },
        )
    }
}

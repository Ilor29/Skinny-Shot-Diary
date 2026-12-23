package app.pendia.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pendia.R
import app.pendia.data.AppData
import app.pendia.data.Catalog
import app.pendia.data.GlucoseEntry
import app.pendia.data.GlucoseKind
import app.pendia.data.GlucoseUnit
import app.pendia.data.Injection
import app.pendia.data.Medication
import app.pendia.data.SideEffect
import app.pendia.data.SideEffectEntry
import app.pendia.data.Site
import app.pendia.data.WeightEntry
import app.pendia.data.newId
import app.pendia.data.upsert
import app.pendia.reminder.Reminders
import app.pendia.save
import app.pendia.ui.BodyMap
import app.pendia.ui.FormScreen
import app.pendia.ui.Fmt
import app.pendia.ui.NumberField
import app.pendia.ui.PickerField
import app.pendia.ui.locale
import app.pendia.ui.pickDate
import app.pendia.ui.pickTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
private fun DateTimeFields(date: LocalDate, time: LocalTime?, onDate: (LocalDate) -> Unit, onTime: (LocalTime) -> Unit) {
    val ctx = LocalContext.current
    val loc = locale()
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PickerField(stringResource(R.string.entry_date), Fmt.date(date, loc), Modifier.weight(1f)) { pickDate(ctx, date, onPick = onDate) }
        if (time != null) {
            PickerField(stringResource(R.string.entry_time), Fmt.time(time, loc), Modifier.weight(1f)) { pickTime(ctx, time, onTime) }
        }
    }
}

private fun saved(ctx: android.content.Context) = Toast.makeText(ctx, R.string.saved, Toast.LENGTH_SHORT).show()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InjectionEntryScreen(data: AppData, entryId: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val loc = locale()
    val old = remember { data.injections.firstOrNull { it.id == entryId } }
    val oldTime = old?.let { LocalDateTime.parse(it.dateTime) }
    val id = rememberSaveable { old?.id ?: newId() }
    val recent = data.injections.filter { it.id != id }.sortedByDescending { it.dateTime }.mapNotNull { Site.of(it.site) }.distinct().take(4)

    var date by rememberSaveable { mutableStateOf((oldTime?.toLocalDate() ?: LocalDate.now()).toString()) }
    var time by rememberSaveable { mutableStateOf((oldTime?.toLocalTime() ?: LocalTime.now().withSecond(0).withNano(0)).toString()) }
    // null heißt jeweils: noch nicht angefasst, dann gilt der Vorschlag
    var medId by rememberSaveable { mutableStateOf(old?.medicationId) }
    var typedDose by rememberSaveable { mutableStateOf(old?.let { o -> o.doseMg?.let { Fmt.input(it, loc) } ?: "" }) }
    var site by rememberSaveable { mutableStateOf(old?.site) }
    var note by rememberSaveable { mutableStateOf(old?.note ?: "") }

    val med = data.medications.firstOrNull { it.id == medId } ?: data.medicationAt(LocalDate.parse(date)) ?: return
    val product = Catalog.product(med.productKey)
    val lastDose = data.injections.filter { it.medicationId == med.id }.maxByOrNull { it.dateTime }?.doseMg
    val dose = typedDose ?: lastDose?.let { Fmt.input(it, loc) } ?: ""
    var doseError by remember { mutableStateOf(false) }

    FormScreen(
        title = stringResource(if (old == null) R.string.entry_injection_title else R.string.edit_injection_title),
        onBack = onClose,
        onSave = {
            val mg = if (dose.isBlank()) null else Fmt.parse(dose)
            if (dose.isNotBlank() && (mg == null || mg <= 0)) {
                doseError = true
                return@FormScreen
            }
            val ok = ctx.save {
                it.copy(
                    injections = it.injections.upsert(Injection(
                        id = id,
                        dateTime = LocalDate.parse(date).atTime(LocalTime.parse(time)).toString(),
                        medicationId = med.id, doseMg = mg, site = site, note = note.trim(),
                    )) { e -> e.id }
                )
            }
            if (!ok) return@FormScreen
            Reminders.sync(ctx)
            saved(ctx)
            onClose()
        },
    ) {
        val other = stringResource(R.string.med_other)
        if (data.medications.size == 1) {
            Text(Catalog.displayName(med, other), style = MaterialTheme.typography.titleMedium)
        } else {
            Text(stringResource(R.string.entry_med), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                data.medications.forEach { m ->
                    FilterChip(selected = m.id == med.id, onClick = { medId = m.id }, label = { Text(Catalog.shortName(m, other)) })
                }
            }
        }
        DateTimeFields(LocalDate.parse(date), LocalTime.parse(time), { date = it.toString() }, { time = it.toString() })

        Text(stringResource(R.string.entry_dose), style = MaterialTheme.typography.labelLarge)
        if (product.doses.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                product.doses.forEach { d ->
                    val label = Fmt.num(d, loc)
                    FilterChip(selected = Fmt.parse(dose) == d, onClick = { typedDose = Fmt.input(d, loc); doseError = false }, label = { Text("$label mg") })
                }
            }
        }
        NumberField(
            stringResource(R.string.entry_dose_custom), dose, { typedDose = it; doseError = false },
            if (doseError) stringResource(R.string.error_number) else null, suffix = "mg"
        )

        Text(stringResource(R.string.entry_site), style = MaterialTheme.typography.labelLarge)
        Text(stringResource(R.string.entry_site_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val selected = Site.of(site)
        BodyMap(
            selected = selected, recent = recent,
            modifier = Modifier.fillMaxWidth(0.75f).align(Alignment.CenterHorizontally),
            description = stringResource(R.string.entry_site),
            onSelect = { site = it.name },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Site.entries.forEach { s ->
                FilterChip(selected = selected == s, onClick = { site = if (selected == s) null else s.name }, label = { Text(stringResource(s.label)) })
            }
        }
        OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.entry_note)) }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun WeightEntryScreen(data: AppData, entryId: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val loc = locale()
    val old = remember { data.weights.firstOrNull { it.id == entryId } }
    val id = rememberSaveable { old?.id ?: newId() }
    var date by rememberSaveable { mutableStateOf(old?.date ?: LocalDate.now().toString()) }
    var kg by rememberSaveable { mutableStateOf(old?.let { Fmt.input(it.kg, loc) } ?: "") }
    var waist by rememberSaveable { mutableStateOf(old?.waistCm?.let { Fmt.input(it, loc) } ?: "") }
    var kgError by remember { mutableStateOf(false) }
    var waistError by remember { mutableStateOf(false) }

    FormScreen(
        title = stringResource(if (old == null) R.string.entry_weight_title else R.string.edit_weight_title),
        onBack = onClose,
        onSave = {
            val k = Fmt.parse(kg)
            val w = if (waist.isBlank()) null else Fmt.parse(waist)
            kgError = k == null || k <= 0 || k > 500
            waistError = waist.isNotBlank() && (w == null || w <= 0)
            if (kgError || waistError) return@FormScreen
            val ok = ctx.save { it.copy(weights = it.weights.upsert(WeightEntry(id, date, k!!, w)) { e -> e.id }) }
            if (!ok) return@FormScreen
            saved(ctx)
            onClose()
        },
    ) {
        DateTimeFields(LocalDate.parse(date), null, { date = it.toString() }, {})
        NumberField(stringResource(R.string.entry_weight_kg), kg, { kg = it; kgError = false }, if (kgError) stringResource(R.string.error_number) else null, suffix = "kg")
        NumberField(stringResource(R.string.entry_waist), waist, { waist = it; waistError = false }, if (waistError) stringResource(R.string.error_number) else null, suffix = "cm")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SideEffectEntryScreen(data: AppData, entryId: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val old = remember { data.sideEffects.firstOrNull { it.id == entryId } }
    val id = rememberSaveable { old?.id ?: newId() }
    var date by rememberSaveable { mutableStateOf(old?.date ?: LocalDate.now().toString()) }
    var type by rememberSaveable { mutableStateOf(old?.let { SideEffect.of(it.type).name } ?: SideEffect.NAUSEA.name) }
    var severity by rememberSaveable { mutableStateOf(old?.severity?.coerceIn(1, 3) ?: 1) }
    var note by rememberSaveable { mutableStateOf(old?.note ?: "") }

    FormScreen(
        title = stringResource(if (old == null) R.string.entry_se_title else R.string.edit_se_title),
        onBack = onClose,
        onSave = {
            val ok = ctx.save { it.copy(sideEffects = it.sideEffects.upsert(SideEffectEntry(id, date, type, severity, note.trim())) { e -> e.id }) }
            if (!ok) return@FormScreen
            saved(ctx)
            onClose()
        },
    ) {
        DateTimeFields(LocalDate.parse(date), null, { date = it.toString() }, {})
        Text(stringResource(R.string.entry_se_type), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SideEffect.entries.forEach { s ->
                FilterChip(selected = type == s.name, onClick = { type = s.name }, label = { Text(stringResource(s.label)) })
            }
        }
        Text(stringResource(R.string.entry_severity), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(R.string.severity_1, R.string.severity_2, R.string.severity_3).forEachIndexed { i, label ->
                FilterChip(selected = severity == i + 1, onClick = { severity = i + 1 }, label = { Text(stringResource(label)) }, modifier = Modifier.widthIn(min = 80.dp))
            }
        }
        OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.entry_note)) }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun GlucoseEntryScreen(data: AppData, entryId: String?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val loc = locale()
    val old = remember { data.glucose.firstOrNull { it.id == entryId } }
    val oldTime = old?.let { LocalDateTime.parse(it.dateTime) }
    val id = rememberSaveable { old?.id ?: newId() }
    // Beim Bearbeiten bleibt die Einheit, in der eingetragen wurde
    val unit = old?.unit?.takeIf { old.kind != GlucoseKind.HBA1C } ?: data.glucoseUnit
    var date by rememberSaveable { mutableStateOf((oldTime?.toLocalDate() ?: LocalDate.now()).toString()) }
    var time by rememberSaveable { mutableStateOf((oldTime?.toLocalTime() ?: LocalTime.now().withSecond(0).withNano(0)).toString()) }
    var kind by rememberSaveable { mutableStateOf(old?.kind ?: GlucoseKind.FASTING) }
    var value by rememberSaveable { mutableStateOf(old?.let { Fmt.input(it.value, loc) } ?: "") }
    var hypo by rememberSaveable { mutableStateOf(old?.hypo ?: false) }
    var note by rememberSaveable { mutableStateOf(old?.note ?: "") }
    var error by remember { mutableStateOf(false) }
    val unitLabel = when {
        kind == GlucoseKind.HBA1C -> stringResource(R.string.unit_percent)
        unit == GlucoseUnit.MMOL -> stringResource(R.string.unit_mmol)
        else -> stringResource(R.string.unit_mgdl)
    }

    FormScreen(
        title = stringResource(if (old == null) R.string.entry_glucose_title else R.string.edit_glucose_title),
        onBack = onClose,
        onSave = {
            val v = Fmt.parse(value)
            error = v == null || v <= 0
            if (error) return@FormScreen
            val ok = ctx.save {
                it.copy(
                    glucose = it.glucose.upsert(GlucoseEntry(
                        id = id,
                        dateTime = LocalDate.parse(date).atTime(LocalTime.parse(time)).toString(),
                        kind = kind, value = v!!,
                        unit = if (kind == GlucoseKind.HBA1C) "percent" else unit,
                        hypo = hypo && kind != GlucoseKind.HBA1C, note = note.trim(),
                    )) { e -> e.id }
                )
            }
            if (!ok) return@FormScreen
            saved(ctx)
            onClose()
        },
    ) {
        DateTimeFields(LocalDate.parse(date), LocalTime.parse(time), { date = it.toString() }, { time = it.toString() })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(GlucoseKind.FASTING to R.string.glucose_fasting, GlucoseKind.OTHER to R.string.glucose_other, GlucoseKind.HBA1C to R.string.glucose_hba1c)
                .forEach { (k, label) -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(stringResource(label)) }) }
        }
        NumberField(stringResource(R.string.glucose_value), value, { value = it; error = false }, if (error) stringResource(R.string.error_number) else null, suffix = unitLabel)
        if (kind != GlucoseKind.HBA1C) {
            Row(
                Modifier.fillMaxWidth().toggleable(hypo, role = Role.Checkbox) { hypo = it },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = hypo, onCheckedChange = null)
                Spacer(Modifier.size(12.dp))
                Text(stringResource(R.string.glucose_hypo))
            }
        }
        OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.entry_note)) }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun ChangeMedicationScreen(data: AppData, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val loc = locale()
    var productKey by rememberSaveable { mutableStateOf(Catalog.products.first().key) }
    var customName by rememberSaveable { mutableStateOf("") }
    var interval by rememberSaveable { mutableStateOf(7) }
    var startDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var nameError by remember { mutableStateOf(false) }

    FormScreen(
        title = stringResource(R.string.settings_change_med),
        onBack = onClose,
        onSave = {
            if (productKey == Catalog.OTHER && customName.isBlank()) {
                nameError = true
                return@FormScreen
            }
            val ok = ctx.save { d ->
                val ended = d.medications.map { if (it.endDate == null) it.copy(endDate = startDate) else it }
                d.copy(medications = ended + Medication(productKey = productKey, customName = customName.trim(), startDate = startDate, intervalDays = interval))
            }
            if (!ok) return@FormScreen
            Reminders.sync(ctx)
            saved(ctx)
            onClose()
        },
    ) {
        Text(stringResource(R.string.settings_change_med_hint), style = MaterialTheme.typography.bodyMedium)
        MedPicker(
            productKey = productKey,
            onProduct = { productKey = it; interval = Catalog.product(it).intervalDays },
            customName = customName, onCustomName = { customName = it; nameError = false },
            interval = interval, onInterval = { interval = it }, nameError = nameError,
        )
        PickerField(stringResource(R.string.setup_start_date), Fmt.date(LocalDate.parse(startDate), loc)) {
            // Nicht vor dem Beginn des bisherigen Medikaments, sonst stimmt die Reihenfolge im Verlauf nicht
            val min = data.activeMedication?.let { LocalDate.parse(it.startDate) }?.takeIf { it <= LocalDate.now() }
            pickDate(ctx, LocalDate.parse(startDate), min = min) { startDate = it.toString() }
        }
    }
}

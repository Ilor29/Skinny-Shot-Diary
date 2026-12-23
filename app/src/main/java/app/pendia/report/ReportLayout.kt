package app.pendia.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import app.pendia.R
import app.pendia.data.AppData
import app.pendia.data.Catalog
import app.pendia.data.GlucoseKind
import app.pendia.data.GlucoseUnit
import app.pendia.data.SideEffect
import app.pendia.data.Site
import app.pendia.ui.Fmt
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Verteilt den Bericht auf A4-Seiten, unabhängig von der PDF-Ausgabe.
 * So lässt sich im Test prüfen, was wo steht.
 */
class ReportLayout(private val ctx: Context, private val data: AppData) {

    enum class Style(size: Float, bold: Boolean, color: Long) {
        TITLE(20f, true, 0xFF2D6A4F),
        HEADING(13f, true, 0xFF2D6A4F),
        BODY(9.5f, false, 0xFF1B1F1F),
        HEAD(9.5f, true, 0xFF1B1F1F),
        SMALL(8f, false, 0xFF5F6B6B);

        val paint = Paint().apply {
            textSize = size
            isAntiAlias = true
            this.color = color.toInt()
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val lineHeight = size + 5
    }

    data class Text(val text: String, val x: Float, val y: Float, val style: Style)

    class Page {
        val texts = mutableListOf<Text>()
        val rules = mutableListOf<Float>()

        fun draw(c: Canvas) {
            rules.forEach { c.drawLine(M, it, W - M, it, RULE) }
            texts.forEach { c.drawText(it.text, it.x, it.y, it.style.paint) }
        }
    }

    val pages = mutableListOf<Page>()
    private var y = 0f
    private var tableHead: Pair<List<String>, List<Float>>? = null

    init {
        build()
    }

    private fun newPage() {
        pages += Page()
        y = M
        put("Pendia · ${pages.size}", W - M - 50f, H - 20f, Style.SMALL)
        // Läuft eine Tabelle weiter, steht der Kopf auch auf der neuen Seite
        tableHead?.let { (cols, xs) -> cells(cols, xs, Style.HEAD) }
    }

    private fun put(text: String, x: Float, y: Float, style: Style) {
        pages.last().texts += Text(text, x, y, style)
    }

    private fun ensure(height: Float) {
        if (y + height > H - M) newPage()
    }

    private fun line(text: String, style: Style = Style.BODY, gapBefore: Float = 0f) {
        y += gapBefore
        wrap(text, style.paint, W - 2 * M).forEach {
            ensure(style.lineHeight)
            y += style.lineHeight
            put(it, M, y, style)
        }
    }

    private fun cells(cols: List<String>, xs: List<Float>, style: Style) {
        val wrapped = cols.mapIndexed { i, s -> wrap(s, style.paint, (if (i + 1 < xs.size) xs[i + 1] - 8 else W - 2 * M) - xs[i]) }
        val rows = wrapped.maxOf { it.size }
        // Zeile zusammenhalten, solange sie überhaupt auf eine Seite passt
        ensure(minOf(rows * style.lineHeight + 2, H - 4 * M))
        y += 2
        for (r in 0 until rows) {
            ensure(style.lineHeight)
            y += style.lineHeight
            wrapped.forEachIndexed { i, lines -> lines.getOrNull(r)?.let { put(it, M + xs[i], y, style) } }
        }
    }

    private fun header(cols: List<String>, xs: List<Float>) {
        cells(cols, xs, Style.HEAD)
        tableHead = cols to xs
    }

    private fun row(cols: List<String>, xs: List<Float>) = cells(cols, xs, Style.BODY)

    private fun section(name: String) {
        tableHead = null
        y += 14
        ensure(70f) // Überschrift nie allein am Seitenende
        line(name, Style.HEADING)
        y += 3
        pages.last().rules += y
    }

    private fun build() {
        val loc = ctx.resources.configuration.locales[0]
        newPage()
        line(ctx.getString(R.string.report_title), Style.TITLE)
        line(ctx.getString(R.string.report_created, Fmt.date(LocalDate.now(), loc)), Style.SMALL, 4f)
        line(ctx.getString(R.string.report_disclaimer), Style.SMALL)

        val other = ctx.getString(R.string.med_other)

        section(ctx.getString(R.string.report_meds))
        if (data.medications.isEmpty()) line(ctx.getString(R.string.report_none))
        data.medications.sortedBy { it.startDate }.forEach { m ->
            val since = ctx.getString(R.string.report_since, Fmt.date(LocalDate.parse(m.startDate), loc))
            val until = m.endDate?.let { ", " + ctx.getString(R.string.report_until, Fmt.date(LocalDate.parse(it), loc)) } ?: ""
            line("• ${Catalog.displayName(m, other)}: $since$until")
        }

        section(ctx.getString(R.string.report_injections))
        val injections = data.injections.sortedByDescending { it.dateTime }
        if (injections.isEmpty()) line(ctx.getString(R.string.report_none))
        else {
            val xs = listOf(0f, 105f, 215f, 275f, 390f)
            header(
                listOf(
                    ctx.getString(R.string.entry_date), ctx.getString(R.string.settings_med),
                    ctx.getString(R.string.entry_dose), ctx.getString(R.string.entry_site), ctx.getString(R.string.report_note)
                ), xs
            )
            injections.forEach { inj ->
                val med = data.medications.firstOrNull { it.id == inj.medicationId }
                row(
                    listOf(
                        Fmt.dateTime(LocalDateTime.parse(inj.dateTime), loc),
                        med?.let { Catalog.shortName(it, other) } ?: "–",
                        inj.doseMg?.let { Fmt.num(it, loc) + " mg" } ?: "–",
                        Site.of(inj.site)?.let { ctx.getString(it.label) } ?: "–",
                        inj.note,
                    ), xs
                )
            }
        }

        section(ctx.getString(R.string.report_weights))
        val weights = data.weights.sortedByDescending { it.date }
        if (weights.isEmpty()) line(ctx.getString(R.string.report_none))
        else {
            val xs = listOf(0f, 105f, 215f)
            header(listOf(ctx.getString(R.string.entry_date), ctx.getString(R.string.entry_weight_kg), ctx.getString(R.string.entry_waist)), xs)
            weights.forEach { w ->
                row(listOf(Fmt.date(LocalDate.parse(w.date), loc), Fmt.num(w.kg, loc, 1), w.waistCm?.let { Fmt.num(it, loc, 1) } ?: "–"), xs)
            }
        }

        section(ctx.getString(R.string.report_side_effects))
        val ses = data.sideEffects.sortedByDescending { it.date }
        if (ses.isEmpty()) line(ctx.getString(R.string.report_none))
        else {
            val xs = listOf(0f, 105f, 260f, 330f)
            header(listOf(ctx.getString(R.string.entry_date), ctx.getString(R.string.entry_se_type), ctx.getString(R.string.entry_severity), ctx.getString(R.string.report_note)), xs)
            val sev = listOf(R.string.severity_1, R.string.severity_2, R.string.severity_3)
            ses.forEach { s ->
                row(
                    listOf(
                        Fmt.date(LocalDate.parse(s.date), loc),
                        ctx.getString(SideEffect.of(s.type).label),
                        ctx.getString(sev[(s.severity - 1).coerceIn(0, 2)]),
                        s.note,
                    ), xs
                )
            }
        }

        if (data.glucose.isNotEmpty() || data.diabetesMode) {
            section(ctx.getString(R.string.report_glucose))
            val gl = data.glucose.sortedByDescending { it.dateTime }
            if (gl.isEmpty()) line(ctx.getString(R.string.report_none))
            else {
                val xs = listOf(0f, 105f, 215f, 300f)
                header(listOf(ctx.getString(R.string.entry_date), ctx.getString(R.string.entry_se_type), ctx.getString(R.string.glucose_value), ctx.getString(R.string.report_note)), xs)
                gl.forEach { g ->
                    val kind = when (g.kind) {
                        GlucoseKind.FASTING -> R.string.glucose_fasting
                        GlucoseKind.HBA1C -> R.string.glucose_hba1c
                        else -> R.string.glucose_other
                    }
                    val unit = when {
                        g.kind == GlucoseKind.HBA1C -> "%"
                        g.unit == GlucoseUnit.MMOL -> ctx.getString(R.string.unit_mmol)
                        else -> ctx.getString(R.string.unit_mgdl)
                    }
                    val note = listOfNotNull(
                        if (g.hypo) ctx.getString(R.string.hypo_flag) else null,
                        g.note.ifBlank { null },
                    ).joinToString(" · ")
                    row(listOf(Fmt.dateTime(LocalDateTime.parse(g.dateTime), loc), ctx.getString(kind), Fmt.num(g.value, loc, 1) + " " + unit, note), xs)
                }
            }
        }
    }

    companion object {
        const val W = 595
        const val H = 842
        const val M = 40f
        private val RULE = Paint().apply { color = 0xFFD5DCDB.toInt(); strokeWidth = 0.7f }

        /** Bricht an Wortgrenzen um. Nur Wörter, die allein zu breit sind, werden getrennt. */
        fun wrap(text: String, p: Paint, max: Float): List<String> {
            val lines = mutableListOf<String>()
            text.split('\n').forEach { paragraph ->
                var cur = ""
                paragraph.split(' ').filter { it.isNotEmpty() }.forEach { word ->
                    val joined = if (cur.isEmpty()) word else "$cur $word"
                    if (p.measureText(joined) <= max) {
                        cur = joined
                    } else {
                        if (cur.isNotEmpty()) lines += cur
                        cur = word
                        while (p.measureText(cur) > max) {
                            val n = p.breakText(cur, true, max, null).coerceAtLeast(1)
                            lines += cur.take(n)
                            cur = cur.drop(n)
                        }
                    }
                }
                lines += cur
            }
            return lines
        }
    }
}

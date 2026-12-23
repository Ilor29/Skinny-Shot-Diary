package app.pendia.report

import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import app.pendia.R
import app.pendia.data.AppData
import java.io.File
import java.time.LocalDate

/** Schreibt den Bericht für die Arztpraxis als PDF und gibt ihn zum Teilen frei. */
object PdfReport {

    private fun dir(ctx: Context) = File(ctx.cacheDir, "reports")

    fun create(ctx: Context, data: AppData): File {
        val doc = PdfDocument()
        try {
            ReportLayout(ctx, data).pages.forEachIndexed { i, content ->
                val page = doc.startPage(PdfDocument.PageInfo.Builder(ReportLayout.W, ReportLayout.H, i + 1).create())
                content.draw(page.canvas)
                doc.finishPage(page)
            }
            deleteFiles(ctx)
            val file = File(dir(ctx).apply { mkdirs() }, "pendia_${LocalDate.now()}.pdf")
            file.outputStream().use { doc.writeTo(it) }
            return file
        } finally {
            doc.close()
        }
    }

    /** Entfernt Berichte aus dem Zwischenspeicher. Sie enthalten Gesundheitsdaten. */
    fun deleteFiles(ctx: Context) {
        dir(ctx).listFiles()?.forEach { it.delete() }
    }

    fun share(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, ctx.getString(R.string.report_pdf)))
    }
}

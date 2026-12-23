package app.pendia.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/** Was beim Laden schiefging. Die Oberfläche sagt es dem Nutzer. */
enum class LoadIssue { RESTORED, REPAIRED, LOST }

/**
 * Speichert alles in einer Datei im privaten App-Speicher und hält davon eine Zweitschrift.
 * Schreibt atomar, damit bei Absturz oder leerem Akku nichts kaputtgeht.
 * Eine beschädigte Datei wird nie überschrieben, sondern unter neuem Namen aufgehoben.
 */
class Repository(context: Context) {

    private val dir = context.filesDir
    private val main = File(dir, "pendia.json")
    private val second = File(dir, "pendia-zweitschrift.json")

    private val _loadIssue = MutableStateFlow<LoadIssue?>(null)
    val loadIssue: StateFlow<LoadIssue?> = _loadIssue.asStateFlow()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    /** null heißt: Datei nicht lesbar. */
    private fun read(f: File): Pair<AppData, Int>? = try {
        DataCheck.repair(json.decodeFromString(AppData.serializer(), String(AtomicFile(f).readFully(), Charsets.UTF_8)))
    } catch (e: Exception) {
        null
    }

    private fun load(): AppData {
        // AtomicFile kann den letzten Stand auch unter .bak liegen haben (ältere Android-Versionen).
        val existed = main.exists() || File(main.path + ".bak").exists()
        if (!existed && !second.exists()) return AppData()

        val first = if (existed) read(main) else null
        if (first != null && first.second == 0) return first.first

        if (existed) keepBroken()
        val (data, issue) = when {
            first != null -> first.first to LoadIssue.REPAIRED
            else -> read(second)?.let { it.first to LoadIssue.RESTORED } ?: (AppData() to LoadIssue.LOST)
        }
        _loadIssue.value = issue
        if (issue == LoadIssue.LOST) main.delete() else runCatching { write(main, data) }
        return data
    }

    private fun keepBroken() {
        runCatching { main.copyTo(File(dir, "$BROKEN${System.currentTimeMillis()}.json"), overwrite = true) }
        brokenFiles().sortedByDescending { it.name }.drop(3).forEach { it.delete() }
    }

    private fun brokenFiles() = dir.listFiles { f -> f.name.startsWith(BROKEN) }.orEmpty().toList()

    fun issueSeen() {
        _loadIssue.value = null
    }

    /** Liefert false, wenn nicht gespeichert werden konnte. Dann bleibt der alte Stand gültig. */
    @Synchronized
    fun update(transform: (AppData) -> AppData): Boolean {
        val next = transform(_data.value)
        try {
            write(main, next)
        } catch (e: IOException) {
            Log.w("Pendia", "Speichern fehlgeschlagen", e)
            return false
        }
        _data.value = next
        runCatching { write(second, next) }
        return true
    }

    private fun write(f: File, d: AppData) {
        val file = AtomicFile(f)
        val out = file.startWrite()
        try {
            out.write(json.encodeToString(AppData.serializer(), d).toByteArray(Charsets.UTF_8))
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    fun exportJson(): String = json.encodeToString(AppData.serializer(), _data.value)

    fun deleteAll(): Boolean {
        val ok = update { AppData() }
        if (ok) brokenFiles().forEach { it.delete() }
        return ok
    }

    companion object {
        private const val BROKEN = "pendia-defekt-"

        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }
    }
}

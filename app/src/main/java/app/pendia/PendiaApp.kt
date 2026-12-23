package app.pendia

import android.app.Application
import android.content.Context
import android.widget.Toast
import app.pendia.data.AppData
import app.pendia.data.Repository
import app.pendia.reminder.Reminders

class PendiaApp : Application() {
    lateinit var repo: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repository(this)
        Reminders.createChannel(this)
        Reminders.schedule(this)
    }
}

val Context.repo: Repository
    get() = (applicationContext as PendiaApp).repo

/** Speichert und sagt Bescheid, wenn es nicht geklappt hat. Aus der Oberfläche immer diesen Weg nehmen. */
fun Context.save(transform: (AppData) -> AppData): Boolean {
    val ok = repo.update(transform)
    if (!ok) Toast.makeText(this, R.string.save_failed, Toast.LENGTH_LONG).show()
    return ok
}

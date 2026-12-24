package app.pendia.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.pendia.MainActivity
import app.pendia.R
import app.pendia.data.AppData
import app.pendia.data.Schedule
import app.pendia.repo
import app.pendia.ui.Fmt
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

object Reminders {
    const val CHANNEL = "reminders"
    private const val REQUEST = 1001
    private const val NOTIFICATION_ID = 1

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, ctx.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    /** Nächster Erinnerungszeitpunkt. Täglich bei Liraglutid, sonst am gewählten Wochentag. */
    fun nextTrigger(data: AppData, now: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        val r = data.reminder
        if (!r.enabled || data.activeMedication == null) return null
        val time = LocalTime.of(r.hour, r.minute)
        if (isDaily(data)) {
            val t = now.toLocalDate().atTime(time)
            return if (t.isAfter(now)) t else t.plusDays(1)
        }
        val day = DayOfWeek.of(r.dayOfWeek.coerceIn(1, 7))
        val t = now.toLocalDate().with(TemporalAdjusters.nextOrSame(day)).atTime(time)
        return if (t.isAfter(now)) t else t.plusWeeks(1)
    }

    fun isDaily(data: AppData) = (data.activeMedication?.intervalDays ?: 7) == 1

    sealed interface Decision {
        data object Nothing : Decision
        /** Für diesen Termin ist nichts mehr zu tun, weil schon eingetragen wurde. */
        data class Done(val slot: LocalDateTime) : Decision
        data class Show(val slot: LocalDateTime) : Decision
    }

    /**
     * Ist seit [handled] ein Termin fällig geworden, der noch keine Erinnerung hatte?
     * Holt verpasste Termine nach (Handy war aus), aber nur kurz: täglich 12 Stunden, wöchentlich 3 Tage.
     */
    fun decide(data: AppData, now: LocalDateTime, handled: LocalDateTime): Decision {
        val daily = isDaily(data)
        val slot = nextTrigger(data, now)?.minusDays(if (daily) 1 else 7) ?: return Decision.Nothing
        if (!slot.isAfter(handled)) return Decision.Nothing
        // Gleiche Rechnung wie auf der Startseite: Ist erst später wieder dran, wird nicht erinnert.
        val notYet = Schedule.nextDay(data)?.isAfter(slot.toLocalDate()) == true
        if (notYet || loggedSince(data, slot)) return Decision.Done(slot)
        val until = if (daily) slot.plusHours(12) else slot.plusDays(3)
        return if (now.isAfter(until)) Decision.Nothing else Decision.Show(slot)
    }

    private fun loggedSince(data: AppData, slot: LocalDateTime) =
        data.injections.any { !LocalDateTime.parse(it.dateTime).toLocalDate().isBefore(slot.toLocalDate()) }

    /** Zeigt eine fällige Erinnerung und plant die nächste. Darf jederzeit und beliebig oft laufen. */
    fun sync(ctx: Context, now: LocalDateTime = LocalDateTime.now()) {
        val data = ctx.repo.data.value
        val prefs = ctx.getSharedPreferences("erinnerung", Context.MODE_PRIVATE)
        val plan = "${data.reminder}|${isDaily(data)}"
        // Neu eingestellt, erster Start oder Uhr zurückgestellt: ab jetzt zählen, nichts nachholen.
        val handled = prefs.getString("handled", null)
            ?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
            ?.takeIf { prefs.getString("plan", null) == plan && !it.isAfter(now) }
            ?: now

        val done = when (val d = decide(data, now, handled)) {
            is Decision.Show -> if (show(ctx, d.slot, now)) d.slot else handled
            is Decision.Done -> {
                NotificationManagerCompat.from(ctx).cancel(NOTIFICATION_ID)
                d.slot
            }
            Decision.Nothing -> {
                // Nach der Erinnerung eingetragen: Hinweis wegräumen
                if (loggedSince(data, handled)) NotificationManagerCompat.from(ctx).cancel(NOTIFICATION_ID)
                handled
            }
        }
        prefs.edit().putString("plan", plan).putString("handled", done.toString()).apply()
        planNext(ctx, nextTrigger(data, now))
    }

    private fun planNext(ctx: Context, next: LocalDateTime?) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(ctx)
        am.cancel(pi)
        if (next == null) return
        val millis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Kein exakter Alarm nötig: wenige Minuten Verzögerung sind bei einer Spritzen-Erinnerung in Ordnung.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }

    private fun pendingIntent(ctx: Context): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, REQUEST, Intent(ctx, ReminderReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    /** false, wenn die Erlaubnis fehlt oder Benachrichtigungen in Android abgeschaltet sind. */
    fun canNotify(ctx: Context): Boolean {
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return false
        val channel = ctx.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun opens(ctx: Context, request: Int, screen: String): PendingIntent = PendingIntent.getActivity(
        ctx, request,
        Intent(ctx, MainActivity::class.java).putExtra(MainActivity.OPEN, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun show(ctx: Context, slot: LocalDateTime, now: LocalDateTime): Boolean {
        if (!canNotify(ctx)) return false
        // Vor Android 13 kennt nur der Bildschirm die in der App gewählte Sprache, der Hintergrund nicht.
        val texts = ContextCompat.getContextForLanguage(ctx)
        val missed = slot.toLocalDate() != now.toLocalDate()
        val text = when {
            missed ->
                texts.getString(R.string.notif_text_missed, Fmt.date(slot.toLocalDate(), texts.resources.configuration.locales[0]))
            isDaily(ctx.repo.data.value) -> texts.getString(R.string.notif_text_daily)
            else -> texts.getString(R.string.notif_text)
        }
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(texts.getString(R.string.notif_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(opens(ctx, 1, MainActivity.INJECTION))
            .setAutoCancel(true)
            .apply { if (missed) addAction(0, texts.getString(R.string.notif_action_missed), opens(ctx, 2, MainActivity.MISSED_DOSE)) }
            .build()
        return try {
            NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, n)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.sync(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.sync(context)
    }
}

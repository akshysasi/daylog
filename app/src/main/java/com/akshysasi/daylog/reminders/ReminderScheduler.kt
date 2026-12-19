package com.akshysasi.daylog.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.akshysasi.daylog.MainActivity
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Daily reminders via WorkManager one-time work that reschedules itself.
 *
 * Trade-off (deliberate): this is battery-friendly and needs no exact-alarm
 * permission, but delivery is inexact - Android may defer a reminder under
 * Doze/battery restrictions. Exact alarms were avoided for a calm daily
 * nudge where a few minutes' drift does not matter. WorkManager persists
 * scheduled work across reboots and app restarts; no background service runs.
 */
object ReminderScheduler {
    const val KIND_JOURNAL = "journal"
    const val KIND_ROUTINE = "routine"
    const val KIND_DAILY = "daily"

    private const val JOURNAL_WORK = "daylog_journal_reminder"
    private const val ROUTINE_WORK = "daylog_routine_reminder"
    private const val DAILY_WORK = "daylog_daily_reminder"

    fun scheduleJournal(context: Context, hour: Int, minute: Int) =
        schedule(context, KIND_JOURNAL, JOURNAL_WORK, hour, minute)

    fun scheduleRoutine(context: Context, hour: Int, minute: Int) =
        schedule(context, KIND_ROUTINE, ROUTINE_WORK, hour, minute)

    fun scheduleDaily(context: Context, hour: Int, minute: Int) =
        schedule(context, KIND_DAILY, DAILY_WORK, hour, minute)

    fun cancelJournal(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(JOURNAL_WORK)
    }

    fun cancelRoutine(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(ROUTINE_WORK)
    }

    fun cancelDaily(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(DAILY_WORK)
    }

    private fun schedule(context: Context, kind: String, uniqueName: String, hour: Int, minute: Int) {
        val appContext = context.applicationContext
        val delay = nextReminderDelayMillis(hour, minute, LocalDateTime.now())
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    ReminderWorker.KEY_KIND to kind,
                    ReminderWorker.KEY_HOUR to hour.coerceIn(0, 23),
                    ReminderWorker.KEY_MINUTE to minute.coerceIn(0, 59)
                )
            )
            .build()
        // REPLACE guarantees changing the time never leaves a duplicate behind.
        WorkManager.getInstance(appContext).enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, request)
    }
}

class ReminderWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val kind = inputData.getString(KEY_KIND) ?: ReminderScheduler.KIND_JOURNAL
        val hour = inputData.getInt(KEY_HOUR, 20)
        val minute = inputData.getInt(KEY_MINUTE, 0)
        ReminderNotifications.show(applicationContext, kind)
        // Reschedule the next daily occurrence.
        when (kind) {
            ReminderScheduler.KIND_ROUTINE -> ReminderScheduler.scheduleRoutine(applicationContext, hour, minute)
            ReminderScheduler.KIND_DAILY -> ReminderScheduler.scheduleDaily(applicationContext, hour, minute)
            else -> ReminderScheduler.scheduleJournal(applicationContext, hour, minute)
        }
        return Result.success()
    }

    companion object {
        const val KEY_KIND = "reminder_kind"
        const val KEY_HOUR = "reminder_hour"
        const val KEY_MINUTE = "reminder_minute"
    }
}

object ReminderNotifications {
    private const val CHANNEL_ID = "daylog_reminders"
    private const val JOURNAL_NOTIFICATION_ID = 1001
    private const val ROUTINE_NOTIFICATION_ID = 1002

    suspend fun show(context: Context, kind: String) {
        val appContext = context.applicationContext
        ensureChannel(appContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        if (kind == ReminderScheduler.KIND_DAILY) {
            showDaily(appContext)
            return
        }

        val (title, body, notificationId) = if (kind == ReminderScheduler.KIND_ROUTINE) {
            Triple("Small steps matter.", "Have you completed today's routines?", ROUTINE_NOTIFICATION_ID)
        } else {
            Triple("Take a moment for yourself.", "How was your day?", JOURNAL_NOTIFICATION_ID)
        }

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = "daylog://reminder/$kind".toUri()
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(appContext).notify(notificationId, notification)
    }

    private const val DAILY_NOTIFICATION_ID = 1003

    /** Daily check-in: summarises what is still waiting today, from live Room data. */
    private suspend fun showDaily(context: Context) {
        val database = com.akshysasi.daylog.data.DaylogDatabase.get(context)
        val todayIso = java.time.LocalDate.now().toString()
        val diaryDone = database.journalDao().getAll().any { it.date == todayIso }
        val gratitudeDone = database.gratitudeDao().getAll().any { it.date == todayIso }
        val routines = database.routineDao().getAllRoutines()
        val completedToday = database.routineDao().getAllCompletions()
            .filter { it.completed && it.date == todayIso }
            .map { it.routineId }
            .count { id -> routines.any { it.id == id } }
        val waiting = mutableListOf<String>()
        if (!diaryDone) waiting.add("today's diary")
        if (!gratitudeDone) waiting.add("your gratitude entry")
        if (completedToday < routines.size) waiting.add("${routines.size - completedToday} routine(s)")

        val body = if (waiting.isEmpty()) {
            "Everything is done for today. Well kept."
        } else {
            "Still waiting today: " + waiting.joinToString(", ") + "."
        }
        notify(context, "A quiet moment is waiting.", body, DAILY_NOTIFICATION_ID, ReminderScheduler.KIND_DAILY)
    }

    private fun notify(context: Context, title: String, body: String, notificationId: Int, kind: String) {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = "daylog://reminder/$kind".toUri()
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Daylog reminders", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Optional daily journal and routine reminders" }
            )
        }
    }
}

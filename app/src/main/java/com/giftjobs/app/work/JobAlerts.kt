package com.giftjobs.app.work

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
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.giftjobs.app.MainActivity
import com.giftjobs.app.R
import com.giftjobs.app.data.Job
import com.giftjobs.app.data.JobRepository
import com.giftjobs.app.data.Prefs
import java.util.concurrent.TimeUnit

/** Runs about once a day in the background: downloads the list and alerts about new jobs. */
class JobCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        val feed = runCatching { JobRepository(applicationContext).fetch() }.getOrElse { return Result.retry() }

        val firstRun = !prefs.hasAlertedList
        val alerted = prefs.alertedIds
        val newJobs = feed.jobs.filter { it.id !in alerted }
        // Keep the list bounded to jobs still in the feed.
        prefs.alertedIds = feed.jobs.map { it.id }.toSet()

        if (!firstRun && prefs.alertsEnabled) {
            val wanted = newJobs.filter(prefs::wantsAlertFor)
            if (wanted.isNotEmpty()) JobAlerts.showNewJobs(applicationContext, wanted)
        }
        return Result.success()
    }
}

object JobAlerts {
    private const val CHANNEL_ID = "new_jobs"
    private const val WORK_NAME = "daily_job_check"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<JobCheckWorker>(24, TimeUnit.HOURS, 3, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInitialDelay(6, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.notif_channel_desc) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun showNewJobs(context: Context, jobs: List<Job>) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val govt = jobs.count { it.isGovt }
        val priv = jobs.size - govt
        val title = if (jobs.size == 1) "New job: ${jobs[0].title}" else "${jobs.size} new jobs added today"
        val parts = buildList {
            if (priv > 0) add("$priv private")
            if (govt > 0) add("$govt government")
        }.joinToString(" • ")

        val style = NotificationCompat.InboxStyle()
        jobs.take(5).forEach { style.addLine("${it.title} — ${it.organization}") }
        if (jobs.size > 5) style.setSummaryText("+${jobs.size - 5} more")

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(title)
            .setContentText(if (jobs.size == 1) jobs[0].organization else "$parts • Tap to view and apply")
            .setStyle(style)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(1001, notification)
    }
}

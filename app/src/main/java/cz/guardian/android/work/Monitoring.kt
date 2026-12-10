package cz.guardian.android.work

import android.Manifest
import android.annotation.SuppressLint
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
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import cz.guardian.android.MainActivity
import cz.guardian.android.R
import cz.guardian.android.data.EventRow
import cz.guardian.android.data.GuardianDb
import cz.guardian.android.data.Prefs
import cz.guardian.android.scan.Scanner
import cz.guardian.android.scan.Severity
import java.util.concurrent.TimeUnit

/**
 * Plánované kontroly přes WorkManager. Android NEZARUČUJE přesné intervaly –
 * úlohy odkládá podle baterie, režimu spánku a pravidel výrobce.
 */
object Monitoring {
    private const val WORK = "guardian_periodic_scan"

    fun apply(ctx: Context, replace: Boolean) {
        val wm = WorkManager.getInstance(ctx)
        if (!Prefs.monitoring(ctx)) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val req = PeriodicWorkRequestBuilder<ScanWorker>(Prefs.mode(ctx).hours, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK, if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun cancel(ctx: Context) = WorkManager.getInstance(ctx).cancelUniqueWork(WORK)
}

class ScanWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        val report = Scanner.run(applicationContext, "Plánovaná kontrola (${Prefs.mode(applicationContext).label})")
        val threshold = Prefs.mode(applicationContext).notifyFrom
        Notifier.notifyChanges(applicationContext, report.changes.filter { it.severity.ordinal >= threshold.ordinal })
        Result.success()
    } catch (t: Throwable) {
        GuardianDb.get(applicationContext).addEvent(
            EventRow(ts = System.currentTimeMillis(), type = "Chyba plánované kontroly", source = "WorkManager",
                result = "Kontrola se nedokončila (${t.javaClass.simpleName}).", severity = Severity.INFO,
                recommendation = "Spusť kontrolu ručně.")
        )
        Result.success()
    }
}

object Notifier {
    const val CHANNEL = "guardian_alerts"

    fun createChannel(ctx: Context) {
        val ch = NotificationChannel(CHANNEL, ctx.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
        ch.description = ctx.getString(R.string.notif_channel_desc)
        ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
    }

    fun canNotify(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission") // ověřeno v canNotify()
    fun notifyChanges(ctx: Context, changes: List<EventRow>) {
        if (changes.isEmpty() || !canNotify(ctx)) return
        val top = changes.sortedByDescending { it.severity.ordinal }
        val pi = PendingIntent.getActivity(ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val text = top.take(5).joinToString("\n") { "• ${it.type}: ${it.result}" }
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(if (changes.size == 1) "Guardian: 1 nová změna k prověření" else "Guardian: ${changes.size} nových změn k prověření")
            .setContentText(top.first().result)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            // Na zamčené obrazovce bez podrobností – ochrana před okolím.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_shield)
                    .setContentTitle("Guardian: nové bezpečnostní zjištění").build()
            )
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(1001, n)
        } catch (_: SecurityException) {
            // Oprávnění bylo mezitím odebráno – nic neděláme.
        }
    }
}

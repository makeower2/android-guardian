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

/** Připomene opakování úklidu přístupů jednou za ~30 dní (nejvýš jednou týdně). */
fun cleanupReminder(ctx: Context) {
    val done = Prefs.cleanupCompletedAt(ctx) ?: return
    val now = System.currentTimeMillis()
    val day = 24L * 3600 * 1000
    if (now - done > cz.guardian.android.scan.Cleanup.REMINDER_DAYS * day && now - Prefs.cleanupReminderAt(ctx) > 7 * day) {
        Prefs.setCleanupReminderAt(ctx, now)
        Notifier.urgent(ctx, "Čas zopakovat úklid přístupů",
            "Od posledního úklidu uplynulo více než ${cz.guardian.android.scan.Cleanup.REMINDER_DAYS} dní. Odhlas ostatní zařízení a zkontroluj účty.",
            Notifier.TARGET_CLEANUP)
    }
}

/**
 * Ochrana identity: připomene opakování ruční kontroly digitální stopy a kontrolu
 * žádostí po lhůtě. Guardian internet sám neprohledává – jen připomíná.
 */
fun identityReminders(ctx: Context) {
    val store = cz.guardian.android.identity.IdentityStore(ctx)
    val items = store.items()
    if (items.isEmpty()) return
    val now = System.currentTimeMillis()
    val day = 24L * 3600 * 1000
    if (now - Prefs.idRemindedAt(ctx) < 7 * day) return
    val overdue = store.requests().filter {
        it.status == cz.guardian.android.identity.RequestStatus.SENT && it.followUpTs != null && now > it.followUpTs
    }
    val last = store.searches(1).firstOrNull()?.ts ?: 0L
    when {
        overdue.isNotEmpty() -> {
            Prefs.setIdRemindedAt(ctx, now)
            Notifier.info(ctx, "Žádost o odstranění údajů je po lhůtě",
                "${overdue.first().service}: od odeslání uplynulo ${cz.guardian.android.identity.Templates.FOLLOW_UP_DAYS} dní. Zkontroluj, zda byly údaje odstraněny.",
                Notifier.TARGET_REQUESTS)
        }
        now - last > Prefs.idReminderDays(ctx) * day -> {
            Prefs.setIdRemindedAt(ctx, now)
            Notifier.info(ctx, "Čas zkontrolovat digitální stopu",
                "Od poslední kontroly tvých veřejných údajů uplynulo více než ${Prefs.idReminderDays(ctx)} dní.",
                Notifier.TARGET_IDENTITY)
        }
    }
}

/** Automatická kontrola aktualizací – jen pokud ji uživatel zapnul, nejvýš jednou denně. */
fun updateCheck(ctx: Context) {
    if (!Prefs.updateAuto(ctx)) return
    val now = System.currentTimeMillis()
    if (now - Prefs.updateCheckedAt(ctx) < 20L * 3600 * 1000) return
    Prefs.setUpdateCheckedAt(ctx, now)
    val info = cz.guardian.android.update.Updater.fetch(ctx).getOrNull() ?: return
    if (cz.guardian.android.update.Updater.isNewer(info)) {
        Prefs.setUpdateLatest(ctx, info.versionName)
        if (Prefs.updateNotifiedCode(ctx) < info.versionCode) {
            Prefs.setUpdateNotifiedCode(ctx, info.versionCode)
            Notifier.info(ctx, "Je dostupná nová verze Guardianu ${info.versionName}",
                "Otevři Nastavení → Aktualizace a stáhni ji. Nainstaluje se přes současnou verzi.", Notifier.TARGET_UPDATE)
        }
    }
}

class ScanWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        val report = Scanner.run(applicationContext, "Plánovaná kontrola (${Prefs.mode(applicationContext).label})")
        val ctx = applicationContext
        cz.guardian.android.firewall.Firewall.refresh(ctx, report)
        val threshold = Prefs.mode(ctx).notifyFrom
        Notifier.notifyChanges(ctx, report.changes.filter { it.severity.ordinal >= threshold.ordinal })
        cleanupReminder(ctx)
        identityReminders(ctx)
        updateCheck(ctx)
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
    const val CHANNEL_URGENT = "guardian_urgent"
    const val CHANNEL_WATCH = "guardian_watch"
    const val EXTRA_TARGET = "guardian_target"
    const val TARGET_HOME = "home"
    const val TARGET_FIREWALL = "firewall"
    const val TARGET_CLEANUP = "cleanup"
    const val TARGET_HISTORY = "history"
    const val TARGET_IDENTITY = "identity"
    const val TARGET_REQUESTS = "id_requests"
    const val TARGET_UPDATE = "update"

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, ctx.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = ctx.getString(R.string.notif_channel_desc) })
        nm.createNotificationChannel(NotificationChannel(CHANNEL_URGENT, "Naléhavá bezpečnostní upozornění", NotificationManager.IMPORTANCE_HIGH)
            .apply { description = "Nové přihlášení do účtu, vypnutý firewall, nová služba usnadnění" })
        nm.createNotificationChannel(NotificationChannel(CHANNEL_WATCH, "Okamžitý dohled (trvalé oznámení)", NotificationManager.IMPORTANCE_LOW)
            .apply { description = "Android vyžaduje viditelné oznámení, dokud dohled běží"; setShowBadge(false) })
    }

    fun canNotify(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    }

    fun openIntent(ctx: Context, target: String): PendingIntent = PendingIntent.getActivity(
        ctx, target.hashCode(),
        Intent(ctx, MainActivity::class.java).putExtra(EXTRA_TARGET, target)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun publicVersion(ctx: Context, channel: String) =
        NotificationCompat.Builder(ctx, channel).setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("Guardian: nové bezpečnostní zjištění").build()

    @SuppressLint("MissingPermission") // ověřeno v canNotify()
    fun notifyChanges(ctx: Context, changes: List<EventRow>, urgent: Boolean = false) {
        if (changes.isEmpty() || !canNotify(ctx)) return
        val top = changes.sortedByDescending { it.severity.ordinal }
        val channel = if (urgent && top.first().severity.ordinal >= Severity.HIGH.ordinal) CHANNEL_URGENT else CHANNEL
        val text = top.take(5).joinToString("\n") { "• ${it.type}: ${it.result}" }
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(if (changes.size == 1) "Guardian: 1 nová změna k prověření" else "Guardian: ${changes.size} nových změn k prověření")
            .setContentText(top.first().result)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openIntent(ctx, TARGET_HISTORY))
            .setAutoCancel(true)
            // Na zamčené obrazovce bez podrobností – ochrana před okolím.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion(ctx, channel))
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(1001, n)
        } catch (_: SecurityException) {
        }
    }

    /** Běžné (netlumené, ale ne naléhavé) upozornění – připomínky a aktualizace. */
    @SuppressLint("MissingPermission")
    fun info(ctx: Context, title: String, text: String, target: String) {
        if (!canNotify(ctx)) return
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openIntent(ctx, target))
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion(ctx, CHANNEL))
            .build()
        try { NotificationManagerCompat.from(ctx).notify((title + target).hashCode(), n) } catch (_: SecurityException) { }
    }

    @SuppressLint("MissingPermission")
    fun urgent(ctx: Context, title: String, text: String, target: String) {
        if (!canNotify(ctx)) return
        val n = NotificationCompat.Builder(ctx, CHANNEL_URGENT)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openIntent(ctx, target))
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion(ctx, CHANNEL_URGENT))
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify((title + target).hashCode(), n)
        } catch (_: SecurityException) {
        }
    }
}

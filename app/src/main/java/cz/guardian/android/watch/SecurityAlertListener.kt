package cz.guardian.android.watch

import android.app.Notification
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import cz.guardian.android.data.EventRow
import cz.guardian.android.data.GuardianDb
import cz.guardian.android.data.Prefs
import cz.guardian.android.scan.AlertMatcher
import cz.guardian.android.work.Notifier

/**
 * Hlídání bezpečnostních upozornění. Prochází POUZE oznámení Googlu, WhatsAppu,
 * Telegramu, Signalu, Mety a výchozí SMS aplikace. Text drží jen v paměti po dobu
 * vyhodnocení; neukládá ho, nezapisuje do historie ani do logu. Ostatní oznámení
 * se vůbec nečtou. Guardian nemá oprávnění k internetu, takže nic nemůže odeslat.
 */
class SecurityAlertListener : NotificationListenerService() {

    private var smsPackage: String? = null
    private val recent = HashMap<String, Long>()

    override fun onListenerConnected() {
        smsPackage = runCatching { Telephony.Sms.getDefaultSmsPackage(this) }.getOrNull()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (Prefs.alertsPaused(this)) return
        val pkg = sbn.packageName ?: return
        val isSms = pkg == smsPackage
        if (!isSms && pkg !in AlertMatcher.WATCHED_PACKAGES) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()
        val m = AlertMatcher.match(pkg, title, text, isSms) ?: return

        // Stejné upozornění se často aktualizuje – nehlásit opakovaně do 10 minut.
        val key = "${m.service}:${sbn.key}"
        val now = System.currentTimeMillis()
        if ((recent[key] ?: 0L) > now - 10 * 60_000) return
        recent[key] = now

        GuardianDb.get(this).addEvent(
            EventRow(ts = now, type = "Bezpečnostní upozornění: ${m.service.label}", source = "Oznámení služby (obsah se neukládá)",
                result = m.kind, severity = m.severity,
                recommendation = "Pokud jsi to nebyl(a) ty, spusť v Guardianu „Úklid přístupů“ pro ${m.service.label}.")
        )
        Notifier.urgent(this, "Pozor: ${m.service.label}", m.kind + " Pokud jsi to nebyl(a) ty, klepni a proveď úklid přístupů.", Notifier.TARGET_CLEANUP)
    }
}

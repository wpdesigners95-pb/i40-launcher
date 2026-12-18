package pl.i40.launcher.data

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Częstotliwość i nazwa stacji odczytana z aplikacji radia (jeśli ją udostępnia). */
data class RadioInfo(
    val frequency: String? = null,
    val station: String? = null,
)

/**
 * Usługa „dostęp do powiadomień”. Daje dwa źródła informacji o radiu:
 *  1) sesję multimediów (jeśli aplikacja radia ją ma),
 *  2) powiadomienie aplikacji radia (wiele radiów pokazuje w nim stację i częstotliwość).
 */
class MediaListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        try {
            activeNotifications?.forEach { store(it) }
        } catch (_: Exception) {
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn?.let { store(it) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.let { notificationTexts.remove(it.packageName) }
    }

    private fun store(sbn: StatusBarNotification) {
        val e = sbn.notification?.extras ?: return
        val texts = listOfNotNull(
            e.getCharSequence(Notification.EXTRA_TITLE),
            e.getCharSequence(Notification.EXTRA_TEXT),
            e.getCharSequence(Notification.EXTRA_SUB_TEXT),
            e.getCharSequence(Notification.EXTRA_INFO_TEXT),
            e.getCharSequence(Notification.EXTRA_BIG_TEXT),
            sbn.notification.tickerText,
        ).map { it.toString().trim() }.filter { it.isNotEmpty() }.distinct()
        if (texts.isNotEmpty()) notificationTexts[sbn.packageName] = texts
    }

    companion object {
        /** Ostatnie teksty powiadomień, wg pakietu aplikacji. */
        val notificationTexts = ConcurrentHashMap<String, List<String>>()
    }
}

class RadioInfoReader(private val context: Context) {

    private val component = ComponentName(context, MediaListenerService::class.java)

    fun isPermitted(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun openPermissionSettings() {
        try {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    private fun isRadioPkg(pkg: String, radioPackage: String?): Boolean {
        if (pkg == radioPackage) return true
        val p = pkg.lowercase()
        return p.contains("radio") || p.contains(".fm")
    }

    /** Wszystkie teksty o radiu: z sesji multimediów i z powiadomień. */
    private fun collectTexts(radioPackage: String?): List<String> {
        val out = mutableListOf<String>()
        sessionTexts().forEach { (pkg, texts) -> if (isRadioPkg(pkg, radioPackage)) out += texts }
        MediaListenerService.notificationTexts.forEach { (pkg, texts) ->
            if (isRadioPkg(pkg, radioPackage)) out += texts
        }
        return out.distinct()
    }

    /** Pakiet → teksty z każdej aktywnej sesji multimediów. */
    private fun sessionTexts(): List<Pair<String, List<String>>> {
        if (!isPermitted()) return emptyList()
        val msm = context.getSystemService(MediaSessionManager::class.java) ?: return emptyList()
        val sessions = try {
            msm.getActiveSessions(component)
        } catch (e: SecurityException) {
            return emptyList()
        }
        return sessions.map { c ->
            val md = c.metadata
            val texts = if (md == null) emptyList() else listOf(
                MediaMetadata.METADATA_KEY_TITLE,
                MediaMetadata.METADATA_KEY_DISPLAY_TITLE,
                MediaMetadata.METADATA_KEY_ARTIST,
                MediaMetadata.METADATA_KEY_ALBUM,
                MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,
                MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION,
            ).mapNotNull { key -> md.getString(key)?.trim()?.takeIf { it.isNotEmpty() } }
            c.packageName to texts
        }
    }

    fun read(radioPackage: String?): RadioInfo? {
        if (!isPermitted()) return null
        val texts = collectTexts(radioPackage)
        if (texts.isEmpty()) return RadioInfo()

        var frequency: String? = null
        for (t in texts) {
            for (m in FREQ.findAll(t)) {
                val v = m.value.replace(',', '.').toDoubleOrNull() ?: continue
                if (v in 64.0..108.0) {
                    frequency = String.format(Locale.US, "%.2f", v)
                    break
                }
            }
            if (frequency != null) break
        }
        val station = texts
            .map {
                FREQ.replace(it, "")
                    .replace(Regex("(?i)\\b(fm|mhz|radio)\\b"), "")
                    .trim(' ', '-', '|', '·', ':')
            }
            .firstOrNull { it.length >= 2 }
        return RadioInfo(frequency = frequency, station = station)
    }

    /** Podgląd dla diagnostyki: co widzi launcher (wszystkie sesje i powiadomienia). */
    fun diagnostics(radioPackage: String?): String {
        if (!isPermitted()) return "Brak uprawnienia „dostęp do powiadomień”."
        val sb = StringBuilder()
        sb.append("Aplikacja radia: ").append(radioPackage ?: "nie wybrano").append("\n\n")
        sb.append("SESJE MULTIMEDIÓW:\n")
        val s = sessionTexts()
        if (s.isEmpty()) sb.append("(brak)\n")
        s.forEach { (pkg, t) -> sb.append("• ").append(pkg).append(": ").append(t.joinToString(" | ").ifEmpty { "(bez danych)" }).append("\n") }
        sb.append("\nPOWIADOMIENIA:\n")
        val n = MediaListenerService.notificationTexts
        if (n.isEmpty()) sb.append("(brak)\n")
        n.forEach { (pkg, t) -> sb.append("• ").append(pkg).append(": ").append(t.joinToString(" | ")).append("\n") }
        return sb.toString()
    }

    companion object {
        private val FREQ = Regex("\\b\\d{2,3}[.,]\\d{1,2}\\b")
    }
}

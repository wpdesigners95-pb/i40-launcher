package pl.i40.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat

/** Częstotliwość i nazwa stacji odczytana z aplikacji radia (jeśli ją udostępnia). */
data class RadioInfo(
    val frequency: String? = null,
    val station: String? = null,
)

/**
 * Pusta usługa – potrzebna tylko po to, żeby Android pozwolił odczytać,
 * co gra aplikacja radia (tzw. sesja multimediów).
 */
class MediaListenerService : NotificationListenerService()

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

    /**
     * Szuka sesji multimediów aplikacji radia i wyciąga z niej częstotliwość i nazwę stacji.
     * Zwraca null, gdy brak uprawnienia albo radio niczego nie udostępnia.
     */
    fun read(radioPackage: String?): RadioInfo? {
        if (!isPermitted()) return null
        val msm = context.getSystemService(MediaSessionManager::class.java) ?: return null
        val sessions = try {
            msm.getActiveSessions(component)
        } catch (e: SecurityException) {
            return null
        }
        val controller = sessions.firstOrNull { it.packageName == radioPackage }
            ?: sessions.firstOrNull { c ->
                val p = c.packageName.lowercase()
                p.contains("radio") || p.contains(".fm")
            }
            ?: return null
        val md = controller.metadata ?: return RadioInfo()

        val texts = listOf(
            MediaMetadata.METADATA_KEY_TITLE,
            MediaMetadata.METADATA_KEY_DISPLAY_TITLE,
            MediaMetadata.METADATA_KEY_ARTIST,
            MediaMetadata.METADATA_KEY_ALBUM,
            MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,
            MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION,
        ).mapNotNull { key -> md.getString(key)?.trim()?.takeIf { it.isNotEmpty() } }.distinct()

        var frequency: String? = null
        for (t in texts) {
            val m = FREQ.find(t) ?: continue
            val v = m.value.replace(',', '.').toDoubleOrNull() ?: continue
            if (v in 64.0..108.0) {
                frequency = String.format(java.util.Locale.US, "%.2f", v)
                break
            }
        }
        val station = texts
            .map { FREQ.replace(it, "").replace(Regex("(?i)\\b(fm|mhz)\\b"), "").trim(' ', '-', '|', '·') }
            .firstOrNull { it.length >= 2 }

        return RadioInfo(frequency = frequency, station = station)
    }

    companion object {
        private val FREQ = Regex("\\b\\d{2,3}[.,]\\d{1,2}\\b")
    }
}

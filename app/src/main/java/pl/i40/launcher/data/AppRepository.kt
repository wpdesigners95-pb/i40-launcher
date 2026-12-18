package pl.i40.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.text.Collator
import java.util.Locale

/** Jedna aplikacja zainstalowana w radiu. */
data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap,
)

/**
 * Lista zainstalowanych aplikacji i zapamiętane skróty w doku.
 * Launcher sam pyta Androida o aplikacje, więc nic nie trzeba wpisywać ręcznie.
 */
class AppRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager
    private val prefs = context.getSharedPreferences("skroty", Context.MODE_PRIVATE)

    fun loadApps(): List<AppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val collator = Collator.getInstance(Locale.forLanguageTag("pl-PL"))
        return pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { ri ->
                AppInfo(
                    packageName = ri.activityInfo.packageName,
                    label = ri.loadLabel(pm).toString(),
                    icon = ri.loadIcon(pm).toBitmap(128, 128).asImageBitmap(),
                )
            }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    fun launch(packageName: String): Boolean {
        val intent = pm.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    // ---------- Skróty (dok + karta radia) ----------

    fun getShortcut(key: String): String? = prefs.getString(key, null)

    fun setShortcut(key: String, packageName: String) {
        prefs.edit().putString(key, packageName).apply()
    }

    /**
     * Gdy skrót nie był jeszcze ustawiony, próbujemy zgadnąć aplikację po nazwie.
     * Zawsze można to zmienić, przytrzymując przycisk.
     */
    fun resolveShortcut(key: String, apps: List<AppInfo>): AppInfo? {
        getShortcut(key)?.let { saved -> apps.firstOrNull { it.packageName == saved }?.let { return it } }
        val keywords = DEFAULT_KEYWORDS[key] ?: return null
        for (kw in keywords) {
            apps.firstOrNull {
                it.label.lowercase().contains(kw) || it.packageName.lowercase().contains(kw)
            }?.let { return it }
        }
        return null
    }

    companion object {
        const val KEY_RADIO = "radio"
        val DOCK_KEYS = listOf("dok0", "dok1", "dok2", "dok3", "dok4", "dok5")

        /** Domyślne podpisy pustych przycisków w doku. */
        val DOCK_DEFAULT_LABELS = listOf(
            "Nawigacja", "Telefon", "Android Auto / CarPlay", "Muzyka", "Wideo", "Ustawienia",
        )

        private val DEFAULT_KEYWORDS = mapOf(
            "dok0" to listOf("navi", "nawig", "maps", "mapy", "waze"),
            "dok1" to listOf("bluetooth", "telefon", "phone", "dialer", "bt"),
            "dok2" to listOf("carplay", "car play", "zlink", "carlink", "androidauto", "android auto", "plugin"),
            "dok3" to listOf("muzyka", "music", "spotify", "audio"),
            "dok4" to listOf("wideo", "video", "film"),
            "dok5" to listOf("ustawienia", "settings"),
            KEY_RADIO to listOf("radio", "fm"),
        )
    }
}

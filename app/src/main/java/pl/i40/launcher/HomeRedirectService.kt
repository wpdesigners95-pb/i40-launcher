package pl.i40.launcher

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent

/**
 * Przekierowanie przycisku Home.
 *
 * Radio ma przycisk Home przypisany na sztywno do fabrycznego launchera.
 * Ta usługa (Ułatwienia dostępu) widzi, kiedy na ekranie pojawia się fabryczny launcher,
 * i od razu przełącza na Launcher i40.
 */
class HomeRedirectService : AccessibilityService() {

    /** Pakiety innych launcherów (fabrycznych), wykrywane automatycznie. */
    private var factoryLaunchers: Set<String> = emptySet()

    override fun onServiceConnected() {
        super.onServiceConnected()
        factoryLaunchers = findOtherLaunchers()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (pkg !in factoryLaunchers) return

        // Ochrona przed zapętleniem: najwyżej jedno przełączenie na 800 ms.
        val now = System.currentTimeMillis()
        if (now - lastRedirect < 800) return
        lastRedirect = now

        val intent = Intent(this, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_NO_ANIMATION
        )
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    override fun onInterrupt() {}

    private fun findOtherLaunchers(): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.queryIntentActivities(home, 0)
            .map { it.activityInfo.packageName }
            .filter { it != packageName && it != "com.android.settings" }
            .toSet()
    }

    companion object {
        @Volatile
        private var lastRedirect = 0L

        /** Czy użytkownik włączył usługę w Ułatwieniach dostępu. */
        fun isEnabled(context: Context): Boolean {
            val expected = ComponentName(context, HomeRedirectService::class.java).flattenToString()
            val enabled = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabled)
            return splitter.any { it.equals(expected, ignoreCase = true) }
        }

        fun openSettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }
}

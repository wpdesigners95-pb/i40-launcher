package pl.i40.launcher

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.i40.launcher.data.AppInfo
import pl.i40.launcher.data.AppRepository
import pl.i40.launcher.data.FytRadio
import pl.i40.launcher.data.LocationTracker
import pl.i40.launcher.data.RadioInfoReader
import pl.i40.launcher.data.WeatherRepository
import pl.i40.launcher.ui.AppDrawer
import pl.i40.launcher.ui.DesignScale
import pl.i40.launcher.ui.HomeScreen

class MainActivity : ComponentActivity() {

    private lateinit var repo: AppRepository
    private lateinit var tracker: LocationTracker
    private lateinit var weatherRepo: WeatherRepository
    private lateinit var radioReader: RadioInfoReader
    private lateinit var fytRadio: FytRadio

    private var apps by mutableStateOf<List<AppInfo>>(emptyList())
    private var showDrawer by mutableStateOf(false)
    private var homeRedirectOn by mutableStateOf(true)

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tracker.start() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Rysujemy na całym ekranie, także pod paskiem z ikonami systemu (Wi-Fi, godzina).
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        repo = AppRepository(this)
        tracker = LocationTracker(this)
        weatherRepo = WeatherRepository(this)
        radioReader = RadioInfoReader(this)
        fytRadio = FytRadio(this)
        fytRadio.connect()

        // Launcher: przycisk Wstecz tylko zamyka listę aplikacji.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showDrawer = false
            }
        })

        setContent {
            val speed by tracker.speed.collectAsStateWithLifecycle()
            val fyt by fytRadio.state.collectAsStateWithLifecycle()
            var weather by remember { mutableStateOf(weatherRepo.cached()) }

            // Sprawdzanie, czy GPS wciąż ma sygnał.
            LaunchedEffect(Unit) {
                while (true) {
                    tracker.markStaleIfNeeded()
                    delay(1000)
                }
            }
            // Pogoda co 30 minut (gdy jest lokalizacja i internet).
            LaunchedEffect(Unit) {
                while (true) {
                    val loc = tracker.lastLocation
                    if (loc != null) {
                        weatherRepo.fetch(loc.latitude, loc.longitude)?.let { weather = it }
                        delay(if (weather != null) 30 * 60_000L else 60_000L)
                    } else {
                        delay(30_000L)
                    }
                }
            }

            DesignScale {
                HomeScreen(
                    apps = apps,
                    repo = repo,
                    speed = speed,
                    weather = weather,
                    onOpenDrawer = { showDrawer = true },
                    onRadioPrev = { if (!fytRadio.prevStation()) sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
                    onRadioNext = { if (!fytRadio.nextStation()) sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) },
                    onMessage = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() },
                    homeRedirectOn = homeRedirectOn,
                    onEnableHomeRedirect = { openHomeRedirectSettings() },
                    radioReader = radioReader,
                    fytConnected = fyt.connected,
                    fytInfo = fyt.info,
                    fytDiagnostics = { fytRadio.diagnostics() },
                )
                if (showDrawer) {
                    AppDrawer(
                        apps = apps,
                        onLaunch = { app ->
                            showDrawer = false
                            repo.launch(app.packageName)
                        },
                        onClose = { showDrawer = false },
                    )
                }
            }
        }

        requestLocationIfNeeded()
    }

    private fun requestLocationIfNeeded() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            tracker.start()
        } else {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    private fun openHomeRedirectSettings() {
        Toast.makeText(
            this,
            "Włącz „Launcher i40 – przycisk Home” w Ułatwieniach dostępu",
            Toast.LENGTH_LONG,
        ).show()
        HomeRedirectService.openSettings(this)
    }

    override fun onResume() {
        super.onResume()
        homeRedirectOn = HomeRedirectService.isEnabled(this)
        // Odświeżenie listy aplikacji (np. po zainstalowaniu nowej).
        lifecycleScope.launch {
            apps = withContext(Dispatchers.IO) { repo.loadApps() }
        }
    }

    /** Naciśnięcie Home, gdy launcher jest już otwarty, zamyka listę aplikacji. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        showDrawer = false
    }

    override fun onDestroy() {
        tracker.stop()
        super.onDestroy()
    }

    /** Następna/poprzednia stacja – radio w tych jednostkach zwykle reaguje na klawisze multimediów. */
    private fun sendMediaKey(code: Int) {
        val am = getSystemService(AudioManager::class.java) ?: return
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
}

package pl.i40.launcher.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

/** Prędkość z GPS radia. Działa bez internetu. */
data class SpeedState(
    val kmh: Int? = null,
    val hasFix: Boolean = false,
    val lastFixMillis: Long = 0L,
)

class LocationTracker(context: Context) {

    private val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _speed = MutableStateFlow(SpeedState())
    val speed: StateFlow<SpeedState> = _speed

    var lastLocation: Location? = null
        private set

    private var running = false

    // Pełna implementacja (a nie lambda), bo radio może mieć pod spodem starszy Android,
    // w którym wszystkie metody LocationListener są obowiązkowe.
    private val listener = object : LocationListener {
        override fun onLocationChanged(loc: Location) {
            lastLocation = loc
            // Poniżej ~2 km/h GPS „pływa”, więc pokazujemy 0.
            val kmh = if (loc.hasSpeed()) (loc.speed * 3.6f).roundToInt().let { if (it < 2) 0 else it } else 0
            _speed.value = SpeedState(kmh = kmh, hasFix = true, lastFixMillis = System.currentTimeMillis())
        }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Wymagane na starszych wersjach Androida")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    private val networkListener = object : LocationListener {
        override fun onLocationChanged(loc: Location) {
            if (lastLocation == null) lastLocation = loc
        }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Wymagane na starszych wersjach Androida")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    /** Wywołać dopiero po przyznaniu uprawnień do lokalizacji. */
    @SuppressLint("MissingPermission")
    fun start() {
        if (running) return
        running = true
        try {
            lastLocation = bestLastKnown()
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            }
            // Sieć tylko jako zapas do pogody (rzadko).
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 60_000L, 100f, networkListener, Looper.getMainLooper())
            }
        } catch (e: SecurityException) {
            running = false
        }
    }

    /** Brak nowego odczytu przez 5 s = brak sygnału GPS (np. w garażu). */
    fun markStaleIfNeeded() {
        val s = _speed.value
        if (s.hasFix && System.currentTimeMillis() - s.lastFixMillis > 5000) {
            _speed.value = s.copy(hasFix = false)
        }
    }

    @SuppressLint("MissingPermission")
    private fun bestLastKnown(): Location? = try {
        lm.getProviders(true)
            .mapNotNull { lm.getLastKnownLocation(it) }
            .maxByOrNull { it.time }
    } catch (e: SecurityException) {
        null
    }

    fun stop() {
        if (!running) return
        lm.removeUpdates(listener)
        lm.removeUpdates(networkListener)
        running = false
    }
}

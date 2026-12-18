package pl.i40.launcher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

data class Weather(
    val temp: Int,
    val feelsLike: Int,
    val code: Int,
) {
    val description: String get() = describe(code)
}

/**
 * Pogoda z darmowego serwisu Open-Meteo (bez klucza API).
 * Potrzebuje internetu (karta SIM w radiu albo hotspot z telefonu).
 * Bez sieci pokazuje ostatnie zapamiętane dane.
 */
class WeatherRepository(context: Context) {

    private val prefs = context.getSharedPreferences("pogoda", Context.MODE_PRIVATE)

    fun cached(): Weather? {
        if (!prefs.contains("temp")) return null
        return Weather(prefs.getInt("temp", 0), prefs.getInt("feels", 0), prefs.getInt("code", 3))
    }

    suspend fun fetch(lat: Double, lon: Double): Weather? = withContext(Dispatchers.IO) {
        try {
            val url = URL(
                String.format(
                    Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                        "&current=temperature_2m,apparent_temperature,weather_code&timezone=auto",
                    lat, lon,
                )
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val cur = JSONObject(body).getJSONObject("current")
            val w = Weather(
                temp = cur.getDouble("temperature_2m").roundToInt(),
                feelsLike = cur.getDouble("apparent_temperature").roundToInt(),
                code = cur.getInt("weather_code"),
            )
            prefs.edit().putInt("temp", w.temp).putInt("feels", w.feelsLike).putInt("code", w.code).apply()
            w
        } catch (e: Exception) {
            null
        }
    }
}

/** Kody pogody WMO → opis po polsku. */
fun describe(code: Int): String = when (code) {
    0 -> "Bezchmurnie"
    1 -> "Przeważnie słonecznie"
    2 -> "Częściowe zachmurzenie"
    3 -> "Pochmurno"
    45, 48 -> "Mgła"
    51, 53, 55 -> "Mżawka"
    56, 57 -> "Marznąca mżawka"
    61, 63 -> "Deszcz"
    65 -> "Ulewa"
    66, 67 -> "Marznący deszcz"
    71, 73, 75 -> "Śnieg"
    77 -> "Krupa śnieżna"
    80, 81, 82 -> "Przelotny deszcz"
    85, 86 -> "Przelotny śnieg"
    95 -> "Burza"
    96, 99 -> "Burza z gradem"
    else -> "—"
}

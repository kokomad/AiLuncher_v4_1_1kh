package com.ailuncher.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class HourPoint(val label: String, val temp: Double, val code: Int, val day: Boolean)
data class DayPoint(val label: String, val max: Double, val min: Double, val code: Int, val rain: Int)
data class WeatherData(
    val place: String, val temp: Double, val feels: Double, val code: Int, val day: Boolean,
    val humidity: Int, val windKmh: Int, val pressure: Int,
    val hours: List<HourPoint>, val days: List<DayPoint>
)
data class CityHit(val name: String, val detail: String, val lat: Double, val lon: Double)

/** الطقس المباشر عبر Open-Meteo (مجاني وبلا مفتاح). كل شيء هنا بلا مكتبات خارجية. */
object WeatherKit {

    fun text(code: Int): String = when (code) {
        0 -> "صافٍ"
        1 -> "غالبًا صافٍ"
        2 -> "غائم جزئيًا"
        3 -> "غائم"
        45, 48 -> "ضباب"
        51, 53, 55 -> "رذاذ"
        56, 57 -> "رذاذ متجمد"
        61 -> "مطر خفيف"
        63 -> "مطر"
        65 -> "مطر غزير"
        66, 67 -> "مطر متجمد"
        71 -> "ثلج خفيف"
        73 -> "ثلج"
        75 -> "ثلج كثيف"
        77 -> "حبيبات ثلج"
        80 -> "زخات مطر خفيفة"
        81 -> "زخات مطر"
        82 -> "زخات مطر غزيرة"
        85, 86 -> "زخات ثلج"
        95 -> "عاصفة رعدية"
        96, 99 -> "عاصفة رعدية وبرَد"
        else -> "—"
    }

    fun emoji(code: Int, day: Boolean): String = when (code) {
        0, 1 -> if (day) "☀️" else "🌙"
        2 -> if (day) "⛅" else "☁️"
        3 -> "☁️"
        45, 48 -> "🌫️"
        51, 53, 55, 56, 57 -> "🌦️"
        61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
        71, 73, 75, 77, 85, 86 -> "❄️"
        95, 96, 99 -> "⛈️"
        else -> "🌡️"
    }

    /** نوع المؤثر الجوي المناسب للحالة: 3 مطر، 2 ثلج، 5 نجوم، أو null. */
    fun fxKind(code: Int, day: Boolean): Int? = when {
        code in 51..67 || code in 80..82 || code in 95..99 -> 3
        code in 71..77 || code in 85..86 -> 2
        (code == 0 || code == 1) && !day -> 5
        else -> null
    }

    fun temp(celsius: Double, fahrenheit: Boolean): String {
        val v = if (fahrenheit) celsius * 9.0 / 5.0 + 32.0 else celsius
        return "${v.roundToInt()}°"
    }

    fun parse(json: String, place: String): WeatherData? = runCatching {
        val o = JSONObject(json)
        val cur = o.getJSONObject("current")
        val h = o.getJSONObject("hourly")
        val d = o.getJSONObject("daily")

        val nowKey = cur.getString("time").take(13)
        val times = h.getJSONArray("time")
        var start = 0
        for (i in 0 until times.length()) {
            if (times.getString(i).startsWith(nowKey)) { start = i; break }
        }
        val temps = h.getJSONArray("temperature_2m")
        val codes = h.getJSONArray("weather_code")
        val flags = h.getJSONArray("is_day")
        val hours = (start until minOf(start + 12, times.length())).map { i ->
            HourPoint(times.getString(i).substring(11, 16), temps.getDouble(i), codes.getInt(i), flags.getInt(i) == 1)
        }

        val dt = d.getJSONArray("time")
        val dMax = d.getJSONArray("temperature_2m_max")
        val dMin = d.getJSONArray("temperature_2m_min")
        val dCode = d.getJSONArray("weather_code")
        val dRain = d.optJSONArray("precipitation_probability_max")
        val parseDay = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayName = SimpleDateFormat("EEEE", Locale("ar"))
        val days = (0 until dt.length()).map { i ->
            val label = if (i == 0) "اليوم" else dayName.format(parseDay.parse(dt.getString(i))!!)
            DayPoint(label, dMax.getDouble(i), dMin.getDouble(i), dCode.getInt(i), dRain?.optInt(i, 0) ?: 0)
        }

        WeatherData(
            place = place,
            temp = cur.getDouble("temperature_2m"),
            feels = cur.getDouble("apparent_temperature"),
            code = cur.getInt("weather_code"),
            day = cur.getInt("is_day") == 1,
            humidity = cur.getInt("relative_humidity_2m"),
            windKmh = cur.getDouble("wind_speed_10m").roundToInt(),
            pressure = cur.getDouble("surface_pressure").roundToInt(),
            hours = hours,
            days = days
        )
    }.getOrNull()

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 9000
            c.readTimeout = 9000
            c.setRequestProperty("User-Agent", "AiLuncher/4.1")
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    fun fetchForecast(lat: Double, lon: Double): String = get(
        "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,surface_pressure,wind_speed_10m" +
            "&hourly=temperature_2m,weather_code,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=7&wind_speed_unit=kmh"
    )

    fun searchCity(query: String): List<CityHit> = runCatching {
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=" +
            URLEncoder.encode(query.trim(), "UTF-8") + "&count=6&language=ar&format=json"
        val arr = JSONObject(get(url)).optJSONArray("results") ?: return@runCatching emptyList<CityHit>()
        (0 until arr.length()).map { i ->
            val r = arr.getJSONObject(i)
            val detail = listOf(r.optString("admin1"), r.optString("country")).filter { it.isNotBlank() }.joinToString("، ")
            CityHit(r.optString("name"), detail, r.getDouble("latitude"), r.getDouble("longitude"))
        }
    }.getOrDefault(emptyList())

    fun hasLocationPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun lastKnown(lm: LocationManager): Pair<Double, Double>? {
        var best: Location? = null
        for (p in lm.getProviders(true)) {
            val l = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || l.time > best.time) best = l
        }
        return best?.let { it.latitude to it.longitude }
    }

    /** آخر موقع معروف، وإن لم يوجد يطلب تحديثًا واحدًا بمهلة 12 ثانية. */
    @SuppressLint("MissingPermission")
    suspend fun deviceLocation(ctx: Context): Pair<Double, Double>? {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        lastKnown(lm)?.let { return it }
        val provider = when {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> return null
        }
        return withTimeoutOrNull(12_000L) {
            suspendCancellableCoroutine<Pair<Double, Double>?> { cont ->
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        lm.removeUpdates(this)
                        if (cont.isActive) cont.resume(location.latitude to location.longitude)
                    }
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                    @Suppress("OVERRIDE_DEPRECATION")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                }
                cont.invokeOnCancellation { runCatching { lm.removeUpdates(listener) } }
                runCatching { lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper()) }
                    .onFailure { if (cont.isActive) cont.resume(null) }
            }
        }
    }

    fun placeName(ctx: Context, lat: Double, lon: Double): String? = runCatching {
        if (!Geocoder.isPresent()) return@runCatching null
        @Suppress("DEPRECATION")
        val list: List<Address>? = Geocoder(ctx, Locale("ar")).getFromLocation(lat, lon, 1)
        val a = list?.firstOrNull()
        a?.locality ?: a?.subAdminArea ?: a?.adminArea
    }.getOrNull()
}

/** يحدّث الطقس: يستخدم الذاكرة المؤقتة 20 دقيقة ما لم يُطلب التحديث الفوري. */
suspend fun LauncherState.refreshWeather(ctx: Context, force: Boolean = false) {
    val mustReload = force || weatherForce
    weatherForce = false
    val fresh = weather != null && System.currentTimeMillis() - weatherAt < 20 * 60_000L
    if (!mustReload && fresh) return
    weatherBusy = true
    try {
        val target: Triple<Double, Double, String>? = withContext(Dispatchers.IO) {
            var t: Triple<Double, Double, String>? = null
            if (weatherAuto && WeatherKit.hasLocationPermission(ctx)) {
                val loc = WeatherKit.deviceLocation(ctx)
                if (loc != null) {
                    t = Triple(loc.first, loc.second, WeatherKit.placeName(ctx, loc.first, loc.second) ?: "موقعك الحالي")
                }
            }
            if (t == null && cityName.isNotBlank()) t = Triple(cityLat, cityLon, cityName)
            t
        }
        if (target == null) {
            weatherError = if (weatherAuto && !WeatherKit.hasLocationPermission(ctx))
                "اسمح بالوصول إلى الموقع أو اختر مدينة"
            else "تعذّر تحديد الموقع، اختر مدينة يدويًا"
            return
        }
        val json = withContext(Dispatchers.IO) { WeatherKit.fetchForecast(target.first, target.second) }
        val parsed = WeatherKit.parse(json, target.third)
        if (parsed == null) {
            weatherError = "تعذّرت قراءة بيانات الطقس"
        } else {
            weather = parsed
            storeWeather(json, target.third, System.currentTimeMillis())
            weatherError = null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        weatherError = if (weather == null) "تحقق من الاتصال بالإنترنت" else null
    } finally {
        weatherBusy = false
    }
}

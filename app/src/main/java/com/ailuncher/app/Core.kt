package com.ailuncher.app

import android.content.SharedPreferences
import android.graphics.Bitmap
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject

/** تطبيق مثبت على الجهاز. */
data class AppEntry(val title: String, val packageName: String, val icon: Bitmap) {
    val image: ImageBitmap by lazy(LazyThreadSafetyMode.NONE) { icon.asImageBitmap() }
}

class AppActions(
    val launch: (String) -> Unit,
    val info: (String) -> Unit,
    val uninstall: (String) -> Unit,
    val requestLocation: () -> Unit = {}
)

/** صفحة جانبية بجانب الرئيسية. type: 0 تطبيقات، 1 طقس، 2 ملاحظات. */
data class LPage(val id: String, val name: String, val type: Int, val apps: List<String> = emptyList(), val note: String = "")

const val MAX_PAGES = 6

/** لوحة فنية تُستخدم كخلفية، ومنها يُشتق لون التمييز ونمط النص. */
data class Art(val res: Int, val thumb: Int, val name: String, val accent: Color, val light: Boolean)

val ARTS: List<Art> = listOf(
    Art(R.drawable.wp01, R.drawable.wp01_t, "سفينة العاج", Color(0xFFD4AF6A), false),
    Art(R.drawable.wp02, R.drawable.wp02_t, "أزهار الجليد", Color(0xFF2F8FE0), true),
    Art(R.drawable.wp03, R.drawable.wp03_t, "قمر الشتاء", Color(0xFFFF8A2B), false),
    Art(R.drawable.wp04, R.drawable.wp04_t, "الخزف الأزرق", Color(0xFF5B85D6), false),
    Art(R.drawable.wp05, R.drawable.wp05_t, "حلقة الذهب", Color(0xFFB98A45), true),
    Art(R.drawable.wp06, R.drawable.wp06_t, "حلقة الياقوت", Color(0xFF4C74C9), true),
    Art(R.drawable.wp07, R.drawable.wp07_t, "شجرة الصقيع", Color(0xFFFF8A1F), false),
    Art(R.drawable.wp08, R.drawable.wp08_t, "قمم الذهب الأبيض", Color(0xFFC98A1E), true),
    Art(R.drawable.wp09, R.drawable.wp09_t, "شلال الغيم", Color(0xFFC9955C), false),
    Art(R.drawable.wp10, R.drawable.wp10_t, "معبد الغيوم", Color(0xFFD9A441), false),
    Art(R.drawable.wp11, R.drawable.wp11_t, "نهر اللؤلؤ", Color(0xFFCF9540), true),
    Art(R.drawable.wp12, R.drawable.wp12_t, "رمال الذهب", Color(0xFFD8A21E), false),
    Art(R.drawable.wp13, R.drawable.wp13_t, "قمر الحبر", Color(0xFFB8862B), true),
    Art(R.drawable.wp14, R.drawable.wp14_t, "جبال اليشم", Color(0xFFE0A53A), false),
    Art(R.drawable.wp15, R.drawable.wp15_t, "ساكورا والكركي", Color(0xFFE2475F), true),
    Art(R.drawable.wp16, R.drawable.wp16_t, "أرجوان الغسق", Color(0xFFB58CFF), false),
    Art(R.drawable.wp17, R.drawable.wp17_t, "ورق أحمر", Color(0xFFE5352B), false),
    Art(R.drawable.wp18, R.drawable.wp18_t, "قمر الخريف", Color(0xFFE0A070), false),
    Art(R.drawable.wp19, R.drawable.wp19_t, "ليل القمر الذهبي", Color(0xFFD8B25A), false)
)

/** كل إعدادات اللانشر في مكان واحد، قابلة للحفظ والاستيراد والتصدير. */
class LauncherState(private val prefs: SharedPreferences) {
    var art by mutableIntStateOf(prefs.getInt("art", ARTS.lastIndex).coerceIn(0, ARTS.lastIndex))
    var systemBg by mutableStateOf(prefs.getBoolean("system_bg", false))
    var dim by mutableFloatStateOf(prefs.getFloat("dim", 0.32f))
    var columns by mutableIntStateOf(prefs.getInt("columns", 4).coerceIn(3, 5))
    var iconShape by mutableIntStateOf(prefs.getInt("icon_shape", 1).coerceIn(0, 2))
    var iconSize by mutableFloatStateOf(prefs.getFloat("icon_size", 58f).coerceIn(44f, 74f))
    var showClock by mutableStateOf(prefs.getBoolean("show_clock", true))
    var showCard by mutableStateOf(prefs.getBoolean("show_card", true))
    var showLabels by mutableStateOf(!prefs.getBoolean("compact_labels", false))
    var fxKind by mutableIntStateOf(prefs.getInt("fx_kind", if (prefs.getBoolean("dust", true)) 1 else 0).coerceIn(0, 6))
    var fxDensity by mutableFloatStateOf(prefs.getFloat("fx_density", 0.5f).coerceIn(0.05f, 1f))
    var fxSpeed by mutableFloatStateOf(prefs.getFloat("fx_speed", 1f).coerceIn(0.3f, 2.5f))
    var fxColor by mutableIntStateOf(prefs.getInt("fx_color", 0).coerceIn(0, 5))
    var fxByWeather by mutableStateOf(prefs.getBoolean("fx_by_weather", false))
    var pageFx by mutableIntStateOf(prefs.getInt("page_fx", 1).coerceIn(0, 5))
    var fxPower by mutableFloatStateOf(prefs.getFloat("fx_power", 0.7f).coerceIn(0.2f, 1f))
    var tilt3d by mutableStateOf(prefs.getBoolean("tilt3d", true))
    var tiltPower by mutableFloatStateOf(prefs.getFloat("tilt_power", 1f).coerceIn(0.2f, 2f))
    var tiltPanels by mutableStateOf(prefs.getBoolean("tilt_panels", true))
    var tiltInvert by mutableStateOf(prefs.getBoolean("tilt_invert", false))
    var iconDepth by mutableIntStateOf(prefs.getInt("icon_depth", 1).coerceIn(0, 2))
    var showWeather by mutableStateOf(prefs.getBoolean("show_weather", true))
    var weatherAuto by mutableStateOf(prefs.getBoolean("weather_auto", true))
    var fahrenheit by mutableStateOf(prefs.getBoolean("fahrenheit", false))
    var cityName by mutableStateOf(prefs.getString("city_name", "").orEmpty())
    var cityLat by mutableDoubleStateOf(prefs.getFloat("city_lat", 0f).toDouble())
    var cityLon by mutableDoubleStateOf(prefs.getFloat("city_lon", 0f).toDouble())
    var pages by mutableStateOf(readPages(prefs.getString("pages", null)))

    // حالة غير محفوظة (وقت التشغيل فقط)
    var tiltX by mutableFloatStateOf(0f)
    var tiltY by mutableFloatStateOf(0f)
    var sensorsOn by mutableStateOf(true)
    var homeTick by mutableIntStateOf(0)
    var weatherTick by mutableIntStateOf(0)
    var weatherForce = false
    var weatherBusy by mutableStateOf(false)
    var weatherError by mutableStateOf<String?>(null)
    var weatherAt = 0L
    var weather by mutableStateOf<WeatherData?>(null)

    init {
        val cached = prefs.getString("weather_json", null)
        if (cached != null) {
            weather = WeatherKit.parse(cached, prefs.getString("weather_place", "").orEmpty())
            weatherAt = prefs.getLong("weather_at", 0L)
        }
    }

    fun reloadWeather() { weatherForce = true; weatherTick++ }

    fun storeWeather(json: String, place: String, at: Long) {
        weatherAt = at
        prefs.edit().putString("weather_json", json).putString("weather_place", place).putLong("weather_at", at).apply()
    }

    private fun readPages(raw: String?): List<LPage> {
        if (raw == null) return listOf(LPage("w0", "الطقس", 1))
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                LPage(
                    o.getString("id"), o.optString("name", "صفحة"), o.optInt("type", 0),
                    o.optJSONArray("apps")?.let { arr -> (0 until arr.length()).map { arr.getString(it) } } ?: emptyList(),
                    o.optString("note", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun pagesJson(): JSONArray = JSONArray().also { arr ->
        pages.forEach { p ->
            arr.put(JSONObject().put("id", p.id).put("name", p.name).put("type", p.type)
                .put("apps", JSONArray(p.apps)).put("note", p.note))
        }
    }
    var parallax by mutableStateOf(prefs.getBoolean("parallax", true))
    var rtl by mutableStateOf(prefs.getBoolean("rtl", true))
    var hidden by mutableStateOf(prefs.getStringSet("hidden_apps", emptySet()).orEmpty().toSet())
    var locked by mutableStateOf(prefs.getStringSet("locked_apps", emptySet()).orEmpty().toSet())
    var pinned by mutableStateOf(readList("pinned"))
    var dock by mutableStateOf(readList("dock"))
    var refreshTick by mutableIntStateOf(0)
    val usage = mutableStateMapOf<String, Int>().also { map ->
        runCatching {
            val o = JSONObject(prefs.getString("usage", "{}") ?: "{}")
            o.keys().forEach { map[it] = o.getInt(it) }
        }
    }

    private fun readList(key: String): List<String> =
        prefs.getString(key, "").orEmpty().split(",").filter { it.isNotBlank() }

    fun save() {
        prefs.edit()
            .putInt("art", art).putBoolean("system_bg", systemBg).putFloat("dim", dim)
            .putInt("columns", columns).putInt("icon_shape", iconShape).putFloat("icon_size", iconSize)
            .putBoolean("show_clock", showClock).putBoolean("show_card", showCard)
            .putBoolean("compact_labels", !showLabels)
            .putInt("fx_kind", fxKind).putFloat("fx_density", fxDensity).putFloat("fx_speed", fxSpeed)
            .putInt("fx_color", fxColor).putBoolean("fx_by_weather", fxByWeather)
            .putInt("page_fx", pageFx).putFloat("fx_power", fxPower)
            .putBoolean("tilt3d", tilt3d).putFloat("tilt_power", tiltPower)
            .putBoolean("tilt_panels", tiltPanels).putBoolean("tilt_invert", tiltInvert).putInt("icon_depth", iconDepth)
            .putBoolean("show_weather", showWeather).putBoolean("weather_auto", weatherAuto)
            .putBoolean("fahrenheit", fahrenheit).putString("city_name", cityName)
            .putFloat("city_lat", cityLat.toFloat()).putFloat("city_lon", cityLon.toFloat())
            .putString("pages", pagesJson().toString())
            .putBoolean("parallax", parallax).putBoolean("rtl", rtl)
            .putStringSet("hidden_apps", hidden).putStringSet("locked_apps", locked)
            .putString("pinned", pinned.joinToString(",")).putString("dock", dock.joinToString(","))
            .apply()
    }

    fun bump(pkg: String) {
        usage[pkg] = (usage[pkg] ?: 0) + 1
        prefs.edit().putString("usage", JSONObject(usage.toMap()).toString()).apply()
    }

    fun toJson(): JSONObject = JSONObject()
        .put("app", "Ai luncher").put("version", "4.1.0")
        .put("art", art).put("system_bg", systemBg).put("dim", dim.toDouble())
        .put("columns", columns).put("icon_shape", iconShape).put("icon_size", iconSize.toDouble())
        .put("show_clock", showClock).put("show_card", showCard).put("show_labels", showLabels)
        .put("parallax", parallax).put("rtl", rtl)
        .put("fx_kind", fxKind).put("fx_density", fxDensity.toDouble()).put("fx_speed", fxSpeed.toDouble())
        .put("fx_color", fxColor).put("fx_by_weather", fxByWeather).put("page_fx", pageFx)
        .put("fx_power", fxPower.toDouble()).put("tilt3d", tilt3d).put("tilt_power", tiltPower.toDouble())
        .put("tilt_panels", tiltPanels).put("tilt_invert", tiltInvert).put("icon_depth", iconDepth)
        .put("show_weather", showWeather).put("weather_auto", weatherAuto).put("fahrenheit", fahrenheit)
        .put("city_name", cityName).put("city_lat", cityLat).put("city_lon", cityLon)
        .put("pages", pagesJson())
        .put("hidden_apps", JSONArray(hidden.toList())).put("locked_apps", JSONArray(locked.toList()))
        .put("pinned", JSONArray(pinned)).put("dock", JSONArray(dock))

    private fun JSONObject.strings(key: String): List<String> {
        val a = optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).map { a.getString(it) }
    }

    fun applyJson(o: JSONObject) {
        art = o.optInt("art", art).coerceIn(0, ARTS.lastIndex)
        systemBg = o.optBoolean("system_bg", systemBg)
        dim = o.optDouble("dim", dim.toDouble()).toFloat().coerceIn(0f, 0.8f)
        columns = o.optInt("columns", columns).coerceIn(3, 5)
        iconShape = o.optInt("icon_shape", iconShape).coerceIn(0, 2)
        iconSize = o.optDouble("icon_size", iconSize.toDouble()).toFloat().coerceIn(44f, 74f)
        showClock = o.optBoolean("show_clock", showClock)
        showCard = o.optBoolean("show_card", showCard)
        showLabels = o.optBoolean("show_labels", showLabels)
        if (o.has("fx_kind")) fxKind = o.optInt("fx_kind", fxKind).coerceIn(0, 6)
        else if (o.has("dust")) fxKind = if (o.optBoolean("dust")) 1 else 0
        fxDensity = o.optDouble("fx_density", fxDensity.toDouble()).toFloat().coerceIn(0.05f, 1f)
        fxSpeed = o.optDouble("fx_speed", fxSpeed.toDouble()).toFloat().coerceIn(0.3f, 2.5f)
        fxColor = o.optInt("fx_color", fxColor).coerceIn(0, 5)
        fxByWeather = o.optBoolean("fx_by_weather", fxByWeather)
        pageFx = o.optInt("page_fx", pageFx).coerceIn(0, 5)
        fxPower = o.optDouble("fx_power", fxPower.toDouble()).toFloat().coerceIn(0.2f, 1f)
        tilt3d = o.optBoolean("tilt3d", tilt3d)
        tiltPower = o.optDouble("tilt_power", tiltPower.toDouble()).toFloat().coerceIn(0.2f, 2f)
        tiltPanels = o.optBoolean("tilt_panels", tiltPanels)
        tiltInvert = o.optBoolean("tilt_invert", tiltInvert)
        iconDepth = o.optInt("icon_depth", iconDepth).coerceIn(0, 2)
        showWeather = o.optBoolean("show_weather", showWeather)
        weatherAuto = o.optBoolean("weather_auto", weatherAuto)
        fahrenheit = o.optBoolean("fahrenheit", fahrenheit)
        cityName = o.optString("city_name", cityName)
        cityLat = o.optDouble("city_lat", cityLat)
        cityLon = o.optDouble("city_lon", cityLon)
        if (o.has("pages")) pages = readPages(o.getJSONArray("pages").toString())
        parallax = o.optBoolean("parallax", parallax)
        rtl = o.optBoolean("rtl", rtl)
        hidden = o.strings("hidden_apps").toSet()
        locked = o.strings("locked_apps").toSet()
        pinned = o.strings("pinned")
        dock = o.strings("dock")
        save()
    }
}

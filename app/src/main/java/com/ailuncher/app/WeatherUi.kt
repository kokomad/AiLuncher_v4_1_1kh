package com.ailuncher.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** بطاقة الطقس الصغيرة في الشاشة الرئيسية؛ اللمس يفتح الطقس الكامل. */
@Composable
fun WeatherCompact(s: LauncherState, ui: Ui, onClick: () -> Unit) {
    val w = s.weather
    GlassPanel(ui, Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (w != null) {
                Text(WeatherKit.emoji(w.code, w.day), fontSize = 36.sp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(WeatherKit.temp(w.temp, s.fahrenheit), color = ui.fg, fontSize = 30.sp, fontWeight = FontWeight.Light)
                    Text(WeatherKit.text(w.code), color = ui.muted, fontSize = 12.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(w.place, color = ui.fg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val d = w.days.firstOrNull()
                    if (d != null) {
                        Text("↑${WeatherKit.temp(d.max, s.fahrenheit)}  ↓${WeatherKit.temp(d.min, s.fahrenheit)}", color = ui.muted, fontSize = 12.sp)
                    }
                }
            } else {
                Text("🌤️", fontSize = 32.sp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("الطقس المباشر", color = ui.fg, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (s.weatherBusy) "جارٍ التحميل…" else (s.weatherError ?: "اضغط لإعداد الموقع"),
                        color = ui.muted, fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun Stat(icon: String, label: String, value: String, ui: Ui, modifier: Modifier) {
    GlassPanel(ui, modifier, radius = 18.dp) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 20.sp)
            Text(value, color = ui.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(label, color = ui.muted, fontSize = 10.sp)
        }
    }
}

/** الطقس الكامل: الحالة الحالية، 12 ساعة قادمة، 7 أيام، وإعدادات الموقع والوحدة. */
@Composable
fun WeatherFull(s: LauncherState, ui: Ui, actions: AppActions, title: String, onBack: (() -> Unit)?, onEdit: (() -> Unit)?) {
    var cityDialog by remember { mutableStateOf(false) }
    val w = s.weather

    LazyColumn(
        Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            ScreenHeader(title, ui, onBack) {
                if (onEdit != null) IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "تعديل الصفحة", tint = ui.fg) }
                IconButton(onClick = { s.reloadWeather() }) { Icon(Icons.Default.Refresh, "تحديث", tint = ui.accent) }
            }
        }

        if (w == null) {
            item {
                GlassPanel(ui, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🌤️ الطقس المباشر", color = ui.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (s.weatherBusy) "جارٍ تحميل بيانات الطقس…" else (s.weatherError ?: "لا توجد بيانات بعد."),
                            color = ui.muted, fontSize = 13.sp
                        )
                        if (s.weatherAuto) Button(
                            onClick = { actions.requestLocation() },
                            colors = ButtonDefaults.buttonColors(containerColor = ui.accent, contentColor = ui.onAccent)
                        ) { Icon(Icons.Default.MyLocation, null); Spacer(Modifier.width(8.dp)); Text("السماح باستخدام موقعي") }
                    }
                }
            }
        } else {
            item {
                GlassPanel(ui, Modifier.fillMaxWidth(), radius = 28.dp) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, null, tint = ui.accent, modifier = Modifier.size(16.dp))
                            Text(" ${w.place}", color = ui.muted, fontSize = 13.sp)
                        }
                        Text(WeatherKit.emoji(w.code, w.day), fontSize = 64.sp)
                        Text(WeatherKit.temp(w.temp, s.fahrenheit), color = ui.fg, fontSize = 64.sp, fontWeight = FontWeight.ExtraLight)
                        Text(WeatherKit.text(w.code), color = ui.accent, fontSize = 16.sp)
                        Text("تبدو كأنها ${WeatherKit.temp(w.feels, s.fahrenheit)}", color = ui.muted, fontSize = 12.sp)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat("💧", "الرطوبة", "${w.humidity}%", ui, Modifier.weight(1f))
                    Stat("💨", "الرياح", "${w.windKmh} كم/س", ui, Modifier.weight(1f))
                    Stat("⏲️", "الضغط", "${w.pressure} hPa", ui, Modifier.weight(1f))
                }
            }
            item {
                GlassPanel(ui, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 12.dp)) {
                        Text("الساعات القادمة", color = ui.fg, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp))
                        LazyRow(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                            items(w.hours) { h ->
                                Column(Modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(h.label, color = ui.muted, fontSize = 11.sp)
                                    Text(WeatherKit.emoji(h.code, h.day), fontSize = 22.sp)
                                    Text(WeatherKit.temp(h.temp, s.fahrenheit), color = ui.fg, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
            item {
                GlassPanel(ui, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("الأسبوع القادم", color = ui.fg, fontWeight = FontWeight.Bold)
                        w.days.forEach { d ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(d.label, color = ui.fg, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                if (d.rain > 0) Text("💧${d.rain}%  ", color = ui.muted, fontSize = 11.sp)
                                Text(WeatherKit.emoji(d.code, true), fontSize = 18.sp)
                                Text(
                                    "  ${WeatherKit.temp(d.min, s.fahrenheit)} / ${WeatherKit.temp(d.max, s.fahrenheit)}",
                                    color = ui.fg, fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الموقع والوحدات", color = ui.fg, fontWeight = FontWeight.Bold)
                    SettingSwitch("الموقع التلقائي", "يستخدم موقع الجهاز التقريبي", s.weatherAuto, ui) { v ->
                        s.weatherAuto = v
                        if (v) actions.requestLocation() else s.reloadWeather()
                    }
                    OutlinedButton(onClick = { cityDialog = true }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Search, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (s.cityName.isBlank()) "اختيار مدينة يدويًا" else "المدينة: ${s.cityName}")
                    }
                    Row {
                        Choice(!s.fahrenheit, "°C", ui) { s.fahrenheit = false }
                        Choice(s.fahrenheit, "°F", ui) { s.fahrenheit = true }
                    }
                    Text("مصدر البيانات: Open-Meteo • يتجدد كل 30 دقيقة", color = ui.muted, fontSize = 10.sp)
                }
            }
        }
    }

    if (cityDialog) CityDialog(s, onClose = { cityDialog = false })
}

@Composable
private fun CityDialog(s: LauncherState, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<CityHit>()) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    fun doSearch() {
        if (q.isBlank() || busy) return
        busy = true
        note = ""
        scope.launch {
            val r = withContext(Dispatchers.IO) { WeatherKit.searchCity(q) }
            results = r
            busy = false
            if (r.isEmpty()) note = "لا نتائج. تحقق من الاسم والاتصال بالإنترنت."
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("اختيار مدينة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    q, { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("اسم المدينة") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { doSearch() }),
                    trailingIcon = { IconButton(onClick = { doSearch() }) { Icon(Icons.Default.Search, "بحث") } }
                )
                if (busy) Text("جارٍ البحث…", fontSize = 12.sp)
                if (note.isNotBlank()) Text(note, fontSize = 12.sp)
                results.forEach { hit ->
                    Column(
                        Modifier.fillMaxWidth().clickable {
                            s.cityName = hit.name
                            s.cityLat = hit.lat
                            s.cityLon = hit.lon
                            s.weatherAuto = false
                            s.reloadWeather()
                            onClose()
                        }.padding(vertical = 8.dp)
                    ) {
                        Text(hit.name, fontWeight = FontWeight.SemiBold)
                        if (hit.detail.isNotBlank()) Text(hit.detail, fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onClose) { Text("إغلاق") } }
    )
}

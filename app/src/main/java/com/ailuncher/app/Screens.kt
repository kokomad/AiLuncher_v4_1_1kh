package com.ailuncher.app

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 0..4 -> "ليلة هادئة"
    in 5..11 -> "صباح الخير"
    in 12..16 -> "نهارك سعيد"
    in 17..20 -> "مساء الخير"
    else -> "تصبح على خير"
}

private fun battery(ctx: Context): Pair<Int, Boolean> {
    val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val st = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
    return (if (level >= 0) level * 100 / scale else 0) to charging
}

@Composable
fun HomeScreen(
    s: LauncherState, ui: Ui, visible: List<AppEntry>, byPkg: Map<String, AppEntry>, dockPkgs: List<String>,
    actions: AppActions, openApps: () -> Unit, openAssistant: () -> Unit,
    openSettings: () -> Unit, openGallery: () -> Unit, openWeather: () -> Unit
) {
    val ctx = LocalContext.current
    val now by produceState(System.currentTimeMillis()) {
        while (true) { value = System.currentTimeMillis(); delay(60_000L - value % 60_000L + 50L) }
    }
    val date = Date(now)
    val homeApps = remember(s.pinned, visible, s.columns) {
        if (s.pinned.isNotEmpty()) s.pinned.mapNotNull { p -> visible.firstOrNull { it.packageName == p } }
        else visible.take(s.columns * 2)
    }
    val frequent = remember(visible, s.usage.toMap()) {
        visible.filter { (s.usage[it.packageName] ?: 0) > 0 }.sortedByDescending { s.usage[it.packageName] ?: 0 }.take(5)
    }
    val dockApps = dockPkgs.mapNotNull { byPkg[it] }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(SimpleDateFormat("EEEE، d MMMM", Locale("ar")).format(date), color = ui.muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = openGallery) { Icon(Icons.Default.Palette, "اللوحات", tint = ui.accent) }
            IconButton(onClick = openAssistant) { Icon(Icons.Default.AutoAwesome, "المساعد", tint = ui.accent) }
            IconButton(onClick = openSettings) { Icon(Icons.Default.Settings, "الإعدادات", tint = ui.fg) }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(s.columns), modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (s.showClock) item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.tilt3d(s, 1.3f), verticalAlignment = Alignment.Bottom) {
                    Text(SimpleDateFormat("hh:mm", Locale.getDefault()).format(date), color = ui.fg, fontSize = 78.sp, fontWeight = FontWeight.ExtraLight)
                    Text(SimpleDateFormat("a", Locale.getDefault()).format(date), color = ui.accent, fontSize = 16.sp,
                        modifier = Modifier.padding(start = 8.dp, bottom = 16.dp))
                }
            }
            if (s.showCard) item(span = { GridItemSpan(maxLineSpan) }) {
                val (level, charging) = remember(now) { battery(ctx) }
                val alarm = remember(now) {
                    (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).nextAlarmClock?.triggerTime
                        ?.let { SimpleDateFormat("EEE hh:mm", Locale("ar")).format(Date(it)) }
                }
                GlassPanel(ui, Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(greeting(), color = ui.fg, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                            Text(ARTS[s.art].name, color = ui.muted, fontSize = 12.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (charging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd, null, tint = ui.accent, modifier = Modifier.size(18.dp))
                                Text(" $level%", color = ui.fg, fontSize = 14.sp)
                            }
                            if (alarm != null) Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Alarm, null, tint = ui.accent, modifier = Modifier.size(18.dp))
                                Text(" $alarm", color = ui.fg, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            if (s.showWeather) item(span = { GridItemSpan(maxLineSpan) }) { WeatherCompact(s, ui, openWeather) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                GlassPanel(ui, Modifier.fillMaxWidth().clickable(onClick = openAssistant), radius = 28.dp) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, null, tint = ui.accent)
                        Text("اسأل المساعد أو ابحث في تطبيقاتك…", color = ui.muted, fontSize = 14.sp, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
            if (frequent.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { Text("الأكثر استخدامًا", color = ui.fg, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    GlassPanel(ui, Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp)) {
                            for (i in 0 until 5) {
                                val app = frequent.getOrNull(i)
                                if (app != null) AppTile(app, s, ui, actions, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text("تطبيقاتك", color = ui.fg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (s.pinned.isEmpty()) Text("اضغط مطوّلًا على أي تطبيق لتثبيته هنا", color = ui.muted, fontSize = 11.sp)
                }
            }
            gridItems(homeApps, key = { "home-${it.packageName}" }) { AppTile(it, s, ui, actions) }
        }
        GlassPanel(ui, Modifier.fillMaxWidth(), radius = 30.dp) {
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                val half = (dockApps.size + 1) / 2
                dockApps.take(half).forEach { DockApp(it, s, ui, actions) }
                Box(
                    Modifier.size(54.dp).clip(CircleShape).border(1.dp, ui.border, CircleShape).clickable(onClick = openApps),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.GridView, "كل التطبيقات", tint = ui.accent, modifier = Modifier.size(28.dp)) }
                dockApps.drop(half).forEach { DockApp(it, s, ui, actions) }
            }
        }
        Text("اسحب للأعلى للتطبيقات • من اليمين لليسار للصفحات • انقر مرتين للإعدادات", color = ui.muted, fontSize = 9.sp,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp), textAlign = TextAlign.Center)
    }
}

@Composable
private fun DockApp(app: AppEntry, s: LauncherState, ui: Ui, actions: AppActions) {
    val shape = tileShape(s.iconShape, 50f)
    Image(
        app.image, app.title,
        Modifier.size(50.dp).tilt3d(s, 1.5f).iconDepth(s, ui, shape).clip(shape).clickable { actions.launch(app.packageName) }
    )
}

private sealed class DrawerRow {
    data class Header(val ch: Char) : DrawerRow()
    data class Item(val app: AppEntry) : DrawerRow()
}

@Composable
fun AppsScreen(s: LauncherState, ui: Ui, apps: List<AppEntry>, actions: AppActions, back: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val searching = query.isNotBlank()
    val results = remember(apps, query) { if (searching) Assistant.search(query, apps) else apps }
    val grouped = remember(apps) {
        apps.groupBy { a -> a.title.trim().firstOrNull()?.takeIf { it.isLetter() }?.uppercaseChar() ?: '#' }.toSortedMap()
    }
    val rows = remember(results, searching, grouped) {
        if (searching) results.map { DrawerRow.Item(it) }
        else grouped.flatMap { (ch, list) -> listOf<DrawerRow>(DrawerRow.Header(ch)) + list.map { DrawerRow.Item(it) } }
    }
    val gridState = rememberLazyGridState()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("درج التطبيقات", ui, back)
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), colors = ui.fieldColors(),
            placeholder = { Text("ابحث: اسم، أو «كاميرا»، «متصفح»…") },
            leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(20.dp))
        Spacer(Modifier.height(10.dp))
        Box(Modifier.weight(1f)) {
            LazyVerticalGrid(
                GridCells.Fixed(4), state = gridState, modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp, end = if (searching) 0.dp else 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                rows.forEach { r ->
                    when (r) {
                        is DrawerRow.Header -> item(key = "h-${r.ch}", span = { GridItemSpan(maxLineSpan) }) {
                            Text(r.ch.toString(), color = ui.accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        is DrawerRow.Item -> item(key = r.app.packageName) { AppTile(r.app, s, ui, actions) }
                    }
                }
            }
            if (!searching) FastScroller(grouped.keys.toList(), rows, gridState, ui, Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Composable
private fun FastScroller(letters: List<Char>, rows: List<DrawerRow>, state: LazyGridState, ui: Ui, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    var h by remember { mutableIntStateOf(1) }
    fun jump(y: Float) {
        val i = (y / h * letters.size).toInt().coerceIn(0, letters.lastIndex)
        val idx = rows.indexOfFirst { it is DrawerRow.Header && it.ch == letters[i] }
        if (idx >= 0) scope.launch { state.scrollToItem(idx) }
    }
    Column(
        modifier.fillMaxHeight(0.8f).width(20.dp).onSizeChanged { h = it.height.coerceAtLeast(1) }
            .pointerInput(letters, rows) {
                detectVerticalDragGestures(
                    onDragStart = { jump(it.y) },
                    onVerticalDrag = { change, _ -> jump(change.position.y) }
                )
            },
        verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally
    ) { letters.forEach { Text(it.toString(), color = ui.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold) } }
}

@Composable
fun AssistantScreen(
    s: LauncherState, ui: Ui, apps: List<AppEntry>, actions: AppActions,
    openGallery: () -> Unit, openSettings: () -> Unit, webSearch: (String) -> Unit, back: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var found by remember { mutableStateOf(emptyList<AppEntry>()) }
    var webQuery by remember { mutableStateOf<String?>(null) }

    fun submit(q: String) {
        val n = Assistant.normalize(q)
        webQuery = null; found = emptyList()
        when {
            n.isBlank() -> message = "اكتب اسم التطبيق أو ما تريد فعله، مثل: افتح الكاميرا."
            listOf("خلفيه", "لوحه", "ثيم", "wallpaper", "theme").any { n.contains(it) } -> { message = "فتحت لك معرض اللوحات."; openGallery() }
            n.contains("اعدادات اللانشر") || n.contains("launcher settings") -> { message = "فتحت إعدادات اللانشر."; openSettings() }
            else -> {
                found = Assistant.search(q, apps).take(8)
                message = when {
                    found.isEmpty() -> "لم أجد تطبيقًا مطابقًا. هل تريد البحث عنه في الويب؟"
                    found.size == 1 -> "وجدت ${found.first().title}. اضغط عليه لفتحه."
                    else -> "وجدت ${found.size} تطبيقات مطابقة، اختر المناسب."
                }
                if (found.isEmpty()) webQuery = Assistant.tokens(q).joinToString(" ").ifBlank { q }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("المساعد الذكي", ui, back)
        GlassPanel(ui, Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Icon(Icons.Default.AutoAwesome, null, tint = ui.accent, modifier = Modifier.size(32.dp))
                Text("اطلب بلغتك", color = ui.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("يفهم الأسماء والمرادفات والأخطاء الإملائية البسيطة، ويعمل بالكامل على جهازك دون إرسال أي بيانات.", color = ui.muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), colors = ui.fieldColors(), singleLine = true,
            placeholder = { Text("مثلاً: افتح الكاميرا، غيّر الخلفية") }, shape = RoundedCornerShape(20.dp),
            trailingIcon = { IconButton(onClick = { submit(query) }) { Icon(Icons.Default.Send, "بحث") } })
        LazyRow(Modifier.padding(vertical = 8.dp)) {
            items(listOf("الكاميرا", "الرسائل", "المتصفح", "الصور", "غيّر الخلفية")) { chip ->
                Choice(false, chip, ui) { query = chip; submit(chip) }
            }
        }
        if (message.isNotBlank()) Text(message, color = ui.fg, modifier = Modifier.padding(vertical = 8.dp))
        webQuery?.let { q ->
            Button(onClick = { webSearch(q) }, colors = ButtonDefaults.buttonColors(containerColor = ui.accent, contentColor = ui.onAccent)) {
                Icon(Icons.Default.Language, null); Spacer(Modifier.width(8.dp)); Text("ابحث في الويب عن «$q»")
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(found, key = { it.packageName }) { app ->
                GlassPanel(ui, Modifier.fillMaxWidth().clickable { actions.launch(app.packageName) }, radius = 18.dp) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(app.image, null, Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)))
                        Text(app.title, color = ui.fg, modifier = Modifier.padding(start = 12.dp).weight(1f))
                        Icon(Icons.Default.PlayArrow, null, tint = ui.accent)
                    }
                }
            }
        }
    }
}

@Composable
fun GalleryScreen(s: LauncherState, ui: Ui, applySystem: (Int) -> Unit, liveWallpaper: () -> Unit, back: () -> Unit) {
    LazyVerticalGrid(
        GridCells.Fixed(3), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { ScreenHeader("معرض اللوحات", ui, back) }
        item(span = { GridItemSpan(maxLineSpan) }) {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ARTS[s.art].name, color = ui.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("ألوان الواجهة والأيقونات تتكيّف تلقائيًا مع اللوحة المختارة.", color = ui.muted, fontSize = 12.sp)
                    SliderRow("قوة التعتيم", s.dim, 0f..0.75f, "${(s.dim * 100).toInt()}%", ui) { s.dim = it }
                    Button({ applySystem(ARTS[s.art].res) }, Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ui.accent, contentColor = ui.onAccent)) {
                        Icon(Icons.Default.Wallpaper, null); Spacer(Modifier.width(8.dp)); Text("تعيينها كخلفية للنظام")
                    }
                    OutlinedButton(liveWallpaper, Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Animation, null); Spacer(Modifier.width(8.dp)); Text("خلفية حية متحركة")
                    }
                }
            }
        }
        gridItems(ARTS.indices.toList()) { i ->
            val a = ARTS[i]
            val sel = i == s.art
            Box(
                Modifier.aspectRatio(9f / 16f).clip(RoundedCornerShape(16.dp))
                    .border(if (sel) 3.dp else 1.dp, if (sel) ui.accent else ui.fg.copy(alpha = .25f), RoundedCornerShape(16.dp))
                    .clickable { s.art = i; s.systemBg = false }
            ) {
                Image(painterResource(a.thumb), a.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (sel) Icon(Icons.Default.CheckCircle, null, tint = a.accent, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp))
            }
        }
    }
}

@Composable
fun SettingsScreen(
    s: LauncherState, ui: Ui, back: () -> Unit, openGallery: () -> Unit, openManage: () -> Unit,
    makeDefault: () -> Unit, liveWallpaper: () -> Unit, exportFile: () -> Unit, importFile: () -> Unit,
    openFx: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { ScreenHeader("الإعدادات • 4.1", ui, back) }
        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("مؤثرات ثلاثية الأبعاد", color = ui.fg, fontWeight = FontWeight.Bold)
                    Text("انتقال الصفحات (مكعب، أسطوانة، قلب…)، ميل مع حركة الهاتف، عمق الأيقونات، وجسيمات الأجواء.", color = ui.muted, fontSize = 11.sp)
                    Button(openFx, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = ui.accent, contentColor = ui.onAccent)) {
                        Icon(Icons.Default.Animation, null); Spacer(Modifier.width(8.dp)); Text("تخصيص المؤثرات")
                    }
                }
            }
        }
        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("اللانشر والخلفية", color = ui.fg, fontWeight = FontWeight.Bold)
                    Button(makeDefault, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = ui.accent, contentColor = ui.onAccent)) {
                        Icon(Icons.Default.Home, null); Spacer(Modifier.width(8.dp)); Text("تعيين Ai luncher كشاشة رئيسية")
                    }
                    OutlinedButton(openGallery, Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Palette, null); Spacer(Modifier.width(8.dp)); Text("معرض اللوحات: ${ARTS[s.art].name}")
                    }
                    OutlinedButton(liveWallpaper, Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Animation, null); Spacer(Modifier.width(8.dp)); Text("خلفية حية متحركة")
                    }
                    SettingSwitch("استخدام خلفية النظام", "اعرض خلفية أندرويد بدل اللوحة الداخلية", s.systemBg, ui) { s.systemBg = it }
                }
            }
        }
        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("المظهر", color = ui.fg, fontWeight = FontWeight.Bold)
                    SliderRow("قوة التعتيم", s.dim, 0f..0.75f, "${(s.dim * 100).toInt()}%", ui) { s.dim = it }
                    SliderRow("حجم الأيقونات", s.iconSize, 44f..74f, "${s.iconSize.toInt()}", ui) { s.iconSize = it }
                    Text("شكل الأيقونات", color = ui.muted, fontSize = 12.sp)
                    Row { listOf("دائرة", "مربع ناعم", "مربع").forEachIndexed { i, n -> Choice(s.iconShape == i, n, ui) { s.iconShape = i } } }
                    Text("أعمدة الشاشة الرئيسية", color = ui.muted, fontSize = 12.sp)
                    Row { listOf(3, 4, 5).forEach { n -> Choice(s.columns == n, "$n", ui) { s.columns = n } } }
                    SettingSwitch("بارالاكس وتكبير سينمائي", "تتحرك اللوحة مع ميل الهاتف", s.parallax, ui) { s.parallax = it }
                    SettingSwitch("أسماء التطبيقات", "إظهار الأسماء تحت الأيقونات", s.showLabels, ui) { s.showLabels = it }
                    SettingSwitch("اتجاه عربي (RTL)", "اجعل الواجهة من اليمين لليسار", s.rtl, ui) { s.rtl = it }
                }
            }
        }
        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("الشاشة الرئيسية", color = ui.fg, fontWeight = FontWeight.Bold)
                    SettingSwitch("الساعة", "الوقت والتاريخ", s.showClock, ui) { s.showClock = it }
                    SettingSwitch("بطاقة اليوم", "تحية، البطارية، وأقرب منبه", s.showCard, ui) { s.showCard = it }
                    SettingSwitch("بطاقة الطقس", "درجة الحرارة والحالة الحالية؛ اللمس يفتح الطقس الكامل", s.showWeather, ui) { s.showWeather = it }
                    OutlinedButton({ s.pinned = emptyList(); s.dock = emptyList() }, Modifier.fillMaxWidth()) { Text("إعادة ضبط التثبيت والشريط السفلي") }
                }
            }
        }
        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الخصوصية", color = ui.fg, fontWeight = FontWeight.Bold)
                    Text("الإخفاء داخل اللانشر فقط، والقفل يستخدم مصادقة أندرويد الحيوية.", color = ui.muted, fontSize = 11.sp)
                    OutlinedButton(openManage, Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Lock, null); Spacer(Modifier.width(8.dp)); Text("إدارة الإخفاء والقفل (${s.hidden.size} مخفي • ${s.locked.size} مقفل)")
                    }
                }
            }
        }
        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("النسخ الاحتياطي", color = ui.fg, fontWeight = FontWeight.Bold)
                    Text("احفظ كل إعداداتك في ملف JSON ثم استرجعها وقتما شئت.", color = ui.muted, fontSize = 11.sp)
                    Button(exportFile, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = ui.accent, contentColor = ui.onAccent)) {
                        Icon(Icons.Default.Backup, null); Spacer(Modifier.width(8.dp)); Text("تصدير إلى ملف")
                    }
                    OutlinedButton(importFile, Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Restore, null); Spacer(Modifier.width(8.dp)); Text("استيراد من ملف")
                    }
                }
            }
        }
        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("حول Ai luncher", color = ui.fg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("الإصدار 4.1.0", color = ui.accent)
                    Text("المطور: khader abo salha", color = ui.fg)
                    Text("البريد: mankhader@gmail.com", color = ui.fg)
                }
            }
        }
    }
}

@Composable
fun ManageScreen(s: LauncherState, ui: Ui, apps: List<AppEntry>, back: () -> Unit) {
    var mode by remember { mutableStateOf("hidden") }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("الإخفاء والقفل", ui, back)
        Row(Modifier.padding(bottom = 8.dp)) {
            Choice(mode == "hidden", "إخفاء", ui) { mode = "hidden" }
            Choice(mode == "locked", "قفل بالبصمة", ui) { mode = "locked" }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(apps, key = { "manage-${it.packageName}" }) { app ->
                val pkg = app.packageName
                val on = if (mode == "hidden") pkg in s.hidden else pkg in s.locked
                fun set(v: Boolean) {
                    if (mode == "hidden") s.hidden = if (v) s.hidden + pkg else s.hidden - pkg
                    else s.locked = if (v) s.locked + pkg else s.locked - pkg
                }
                Row(Modifier.fillMaxWidth().clickable { set(!on) }.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(app.image, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                    Text(app.title, color = ui.fg, modifier = Modifier.weight(1f).padding(start = 12.dp), fontSize = 14.sp)
                    Checkbox(on, { set(it) }, colors = CheckboxDefaults.colors(checkedColor = ui.accent, checkmarkColor = ui.onAccent, uncheckedColor = ui.muted))
                }
            }
        }
    }
}

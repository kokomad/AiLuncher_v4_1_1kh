package com.ailuncher.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** ألوان الواجهة المشتقة من اللوحة المختارة. */
@Immutable
class Ui(val art: Art) {
    val light = art.light
    val accent = art.accent
    val fg = if (light) Color(0xFF1C1B22) else Color.White
    val muted = fg.copy(alpha = 0.68f)
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF1C1B22) else Color.White
    val glass = Brush.verticalGradient(
        if (light) listOf(Color(0xC4FFFFFF), Color(0x8CFFFFFF)) else listOf(Color(0x9A121218), Color(0x72121218))
    )
    val tile = Brush.linearGradient(
        if (light) listOf(Color(0xCCFFFFFF), Color(0x80FFFFFF)) else listOf(Color(0x66FFFFFF), Color(0x1AFFFFFF))
    )
    val border = Brush.linearGradient(listOf(Color.White.copy(alpha = if (light) .95f else .42f), accent.copy(alpha = .5f)))
}

fun tileShape(kind: Int, size: Float): androidx.compose.ui.graphics.Shape = when (kind) {
    0 -> CircleShape
    1 -> RoundedCornerShape((size * 0.32f).dp)
    else -> RoundedCornerShape((size * 0.12f).dp)
}

fun Modifier.glass(ui: Ui, radius: Dp = 24.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.clip(shape).background(ui.glass).border(1.dp, ui.border, shape)
}

/** حالة اللانشر متاحة لأي عنصر (لميل الأبعاد الثلاثة). */
val LocalState = compositionLocalOf<LauncherState?> { null }

@Composable
fun GlassPanel(ui: Ui, modifier: Modifier = Modifier, radius: Dp = 24.dp, content: @Composable BoxScope.() -> Unit) {
    val st = LocalState.current
    val m = if (st != null && st.tiltPanels) modifier.tilt3d(st, 0.6f) else modifier
    Box(m.glass(ui, radius), content = content)
}

@Composable
fun Ui.fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = fg, unfocusedTextColor = fg, cursorColor = accent,
    focusedBorderColor = accent, unfocusedBorderColor = fg.copy(alpha = .35f),
    focusedPlaceholderColor = muted, unfocusedPlaceholderColor = muted,
    focusedLeadingIconColor = accent, unfocusedLeadingIconColor = muted,
    focusedTrailingIconColor = accent, unfocusedTrailingIconColor = muted
)

@Composable
fun Choice(selected: Boolean, label: String, ui: Ui, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) },
        modifier = Modifier.padding(end = 6.dp),
        colors = FilterChipDefaults.filterChipColors(
            labelColor = ui.fg, selectedLabelColor = ui.fg, selectedContainerColor = ui.accent.copy(alpha = .38f)
        )
    )
}

@Composable
fun SettingSwitch(title: String, subtitle: String, checked: Boolean, ui: Ui, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = ui.fg, fontSize = 14.sp)
            Text(subtitle, color = ui.muted, fontSize = 11.sp)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = ui.accent, checkedThumbColor = ui.onAccent))
    }
}

@Composable
fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, ui: Ui, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row { Text(title, color = ui.fg, fontSize = 14.sp, modifier = Modifier.weight(1f)); Text(label, color = ui.accent, fontSize = 13.sp) }
        Slider(value, onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = ui.accent, activeTrackColor = ui.accent, inactiveTrackColor = ui.fg.copy(alpha = .2f)))
    }
}

@Composable
fun ScreenHeader(title: String, ui: Ui, onBack: (() -> Unit)?, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع", tint = ui.fg)
        }
        Text(title, color = ui.fg, fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** أيقونة تطبيق مع قائمة الضغط المطوّل: تثبيت، شريط سفلي، قفل، إخفاء، معلومات، إلغاء تثبيت. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(app: AppEntry, s: LauncherState, ui: Ui, actions: AppActions, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    val shape = tileShape(s.iconShape, s.iconSize)
    val pkg = app.packageName
    Box(modifier) {
        Column(
            Modifier.fillMaxWidth().combinedClickable(onClick = { actions.launch(pkg) }, onLongClick = { menu = true }),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(s.iconSize.dp).tilt3d(s, 1.5f).iconDepth(s, ui, shape)
                    .clip(shape).background(ui.tile).border(1.dp, ui.border, shape).padding((s.iconSize * 0.09f).dp)
            ) {
                Image(app.image, app.title, Modifier.fillMaxSize().clip(shape))
                if (pkg in s.locked) Icon(Icons.Default.Lock, null, tint = ui.accent, modifier = Modifier.align(Alignment.BottomEnd).size(13.dp))
            }
            if (s.showLabels) {
                Spacer(Modifier.height(5.dp))
                Text(app.title, color = ui.fg, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            val pinnedNow = pkg in s.pinned
            val inDock = pkg in s.dock
            DropdownMenuItem(
                text = { Text(if (pinnedNow) "إزالة من الشاشة الرئيسية" else "تثبيت في الشاشة الرئيسية") },
                leadingIcon = { Icon(Icons.Default.PushPin, null) },
                onClick = { s.pinned = if (pinnedNow) s.pinned - pkg else s.pinned + pkg; menu = false })
            DropdownMenuItem(
                text = { Text(if (inDock) "إزالة من الشريط السفلي" else "إضافة للشريط السفلي") },
                leadingIcon = { Icon(Icons.Default.Dock, null) },
                onClick = { if (inDock) s.dock = s.dock - pkg else if (s.dock.size < 4) s.dock = s.dock + pkg; menu = false })
            DropdownMenuItem(
                text = { Text(if (pkg in s.locked) "إلغاء القفل" else "قفل بالبصمة") },
                leadingIcon = { Icon(Icons.Default.Lock, null) },
                onClick = { s.locked = if (pkg in s.locked) s.locked - pkg else s.locked + pkg; menu = false })
            DropdownMenuItem(
                text = { Text("إخفاء من اللانشر") },
                leadingIcon = { Icon(Icons.Default.VisibilityOff, null) },
                onClick = { s.hidden = s.hidden + pkg; menu = false })
            DropdownMenuItem(
                text = { Text("معلومات التطبيق") },
                leadingIcon = { Icon(Icons.Default.Info, null) },
                onClick = { actions.info(pkg); menu = false })
            DropdownMenuItem(
                text = { Text("إلغاء التثبيت") },
                leadingIcon = { Icon(Icons.Default.Delete, null) },
                onClick = { actions.uninstall(pkg); menu = false })
        }
    }
}

/** خلفية اللوحة: انتقال متلاشٍ، تكبير بطيء، بارالاكس من حساس الميل، تعتيم وغبار ذهبي. */
@Composable
fun ArtBackground(s: LauncherState, ui: Ui) {
    val ctx = LocalContext.current
    var tx by remember { mutableFloatStateOf(0f) }
    var ty by remember { mutableFloatStateOf(0f) }
    DisposableEffect(s.parallax) {
        if (!s.parallax) return@DisposableEffect onDispose { }
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                tx += (-e.values[0] - tx) * 0.08f
                ty += ((e.values[1] - 6f) - ty) * 0.08f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    val zoomAnim by rememberInfiniteTransition(label = "kenburns")
        .animateFloat(1.10f, 1.16f, infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Reverse), label = "zoom")
    val parallaxOn = s.parallax

    Box(Modifier.fillMaxSize()) {
        if (!s.systemBg) {
            Crossfade(s.art, animationSpec = tween(700), label = "art") { i ->
                Image(
                    painterResource(ARTS[i].res), null,
                    Modifier.fillMaxSize().graphicsLayer {
                        val z = if (parallaxOn) zoomAnim else 1.08f
                        scaleX = z; scaleY = z
                        if (parallaxOn) { translationX = tx * 1.2f * density; translationY = ty * 1.2f * density }
                    },
                    contentScale = ContentScale.Crop
                )
            }
        }
        val base = if (ui.light) Color.White else Color.Black
        val k = s.dim
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
            base.copy(alpha = (k * .7f).coerceIn(0f, 1f)),
            base.copy(alpha = (k * .35f).coerceIn(0f, 1f)),
            base.copy(alpha = (k * 1.15f).coerceIn(0f, 1f))
        ))))
        val kind = if (s.fxByWeather) s.weather?.let { WeatherKit.fxKind(it.code, it.day) } ?: s.fxKind else s.fxKind
        AmbientFx(kind, s.fxDensity, s.fxSpeed, fxTint(kind, s.fxColor, ui.accent), Modifier.fillMaxSize())
    }
}

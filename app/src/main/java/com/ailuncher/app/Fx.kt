package com.ailuncher.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

val FX_NAMES = listOf("بدون", "غبار ذهبي", "ثلج", "مطر", "يراعات", "نجوم", "فقاعات")
val FX_PAGE_NAMES = listOf("كلاسيكي", "مكعب", "أسطوانة", "قلب", "تقريب", "مكدّس")
val ICON_DEPTH_NAMES = listOf("مسطّح", "ظل ناعم", "توهّج")
val FX_COLORS: List<Pair<String, Color?>> = listOf(
    "تلقائي" to null,
    "أبيض" to Color.White,
    "ذهبي" to Color(0xFFFFD27A),
    "أزرق" to Color(0xFF7CC4FF),
    "وردي" to Color(0xFFFF9CC8),
    "أخضر" to Color(0xFF8CFFB0)
)

/** لون الجسيمات: المختار يدويًا، وإلا حسب نوع المؤثر، وإلا لون اللوحة. */
fun fxTint(kind: Int, colorIndex: Int, accent: Color): Color =
    FX_COLORS.getOrNull(colorIndex)?.second ?: when (kind) {
        2 -> Color.White
        3 -> Color(0xFFBFD9FF)
        5 -> Color(0xFFFFF4D6)
        else -> accent
    }

// ───────────────────────── جسيمات الأجواء ─────────────────────────

private class Spark(val x: Float, val y: Float, val r: Float, val v: Float, val ph: Float)

/** kind: 1 غبار، 2 ثلج، 3 مطر، 4 يراعات، 5 نجوم، 6 فقاعات. */
@Composable
fun AmbientFx(kind: Int, density: Float, speed: Float, color: Color, modifier: Modifier = Modifier) {
    if (kind <= 0) return
    val count = (16 + 84 * density).toInt().coerceIn(8, 110)
    val sparks = remember(count) {
        List(count) {
            Spark(Random.nextFloat(), Random.nextFloat(), 0.8f + Random.nextFloat() * 2.2f, 0.45f + Random.nextFloat() * 0.9f, Random.nextFloat() * 6.28f)
        }
    }
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { t = (it - start) / 1_000_000_000f }
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val tt = t * speed
        sparks.forEach { p ->
            when (kind) {
                1 -> {
                    val y = (((p.y - tt * 0.02f * p.v) % 1f) + 1f) % 1f
                    val x = p.x + 0.018f * sin(tt * 0.6f + p.ph)
                    val a = 0.18f + 0.6f * (0.5f + 0.5f * sin(tt * 1.3f + p.ph))
                    drawCircle(color.copy(alpha = (a * 0.75f).coerceIn(0f, 1f)), p.r.dp.toPx(), Offset(x * w, y * h))
                }
                2 -> {
                    val y = (p.y + tt * 0.045f * p.v) % 1f
                    val x = p.x + 0.03f * sin(tt * 0.7f + p.ph)
                    drawCircle(color.copy(alpha = 0.55f + 0.3f * p.v.coerceAtMost(1f)), (p.r * 1.1f).dp.toPx(), Offset(x * w, y * h))
                }
                3 -> {
                    val y = (p.y + tt * 0.7f * p.v) % 1f
                    val x = (p.x + y * 0.05f) % 1f
                    val len = (14f + 14f * p.v).dp.toPx()
                    val from = Offset(x * w, y * h)
                    drawLine(color.copy(alpha = 0.5f), from, Offset(from.x - len * 0.18f, from.y + len), strokeWidth = 1.2f.dp.toPx())
                }
                4 -> {
                    val x = (p.x + 0.06f * sin(tt * 0.25f * p.v + p.ph) + 1f) % 1f
                    val y = (p.y + 0.05f * sin(tt * 0.31f * p.v + p.ph * 1.7f) + 1f) % 1f
                    val a = (0.5f + 0.5f * sin(tt * 1.1f + p.ph)).coerceIn(0f, 1f)
                    val c = Offset(x * w, y * h)
                    drawCircle(color.copy(alpha = 0.16f * a), (p.r * 5f).dp.toPx(), c)
                    drawCircle(color.copy(alpha = 0.35f + 0.6f * a), (p.r * 1.1f).dp.toPx(), c)
                }
                5 -> {
                    val a = (0.25f + 0.75f * abs(sin(tt * 0.6f * p.v + p.ph))).coerceIn(0f, 1f)
                    val c = Offset(p.x * w, p.y * h * 0.8f)
                    drawCircle(color.copy(alpha = a), (p.r * 0.7f).dp.toPx(), c)
                    if (p.r > 2.4f) {
                        val s = (p.r * 2.2f).dp.toPx()
                        drawLine(color.copy(alpha = a * 0.6f), Offset(c.x - s, c.y), Offset(c.x + s, c.y), strokeWidth = 0.8f.dp.toPx())
                        drawLine(color.copy(alpha = a * 0.6f), Offset(c.x, c.y - s), Offset(c.x, c.y + s), strokeWidth = 0.8f.dp.toPx())
                    }
                }
                else -> {
                    val y = (((p.y - tt * 0.03f * p.v) % 1f) + 1f) % 1f
                    val x = p.x + 0.025f * sin(tt * 0.8f + p.ph)
                    drawCircle(color.copy(alpha = 0.4f), (p.r * 3.2f).dp.toPx(), Offset(x * w, y * h), style = Stroke(width = 1.dp.toPx()))
                }
            }
        }
    }
}

// ───────────────────────── الميل ثلاثي الأبعاد ─────────────────────────

/**
 * يقرأ الجيروسكوب (أو مقياس التسارع إن لم يوجد) ويحوّله إلى ميل ناعم بين -1 و1.
 * الجيروسكوب يعطي إحساس "التحرك حول الجسم" ثم يعود للمركز تدريجيًا.
 */
@Composable
fun TiltSensor(s: LauncherState) {
    val ctx = LocalContext.current
    val on = s.tilt3d && s.sensorsOn
    DisposableEffect(on) {
        if (!on) {
            s.tiltX = 0f
            s.tiltY = 0f
            return@DisposableEffect onDispose { }
        }
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var last = 0L
        var yaw = 0f
        var pitch = 0f
        var fastX = 0f
        var fastY = 0f
        var baseX = 0f
        var baseY = 0f
        var ready = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                if (e.sensor.type == Sensor.TYPE_GYROSCOPE) {
                    if (last != 0L) {
                        val dt = ((e.timestamp - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                        val keep = 1f - (dt * 1.6f).coerceAtMost(1f)
                        yaw = ((yaw + e.values[1] * dt) * keep).coerceIn(-0.6f, 0.6f)
                        pitch = ((pitch + e.values[0] * dt) * keep).coerceIn(-0.6f, 0.6f)
                        s.tiltX = (-yaw / 0.3f).coerceIn(-1f, 1f)
                        s.tiltY = (pitch / 0.3f).coerceIn(-1f, 1f)
                    }
                    last = e.timestamp
                } else {
                    val ax = e.values[0]
                    val ay = e.values[1]
                    if (!ready) { fastX = ax; fastY = ay; baseX = ax; baseY = ay; ready = true }
                    fastX += (ax - fastX) * 0.15f
                    fastY += (ay - fastY) * 0.15f
                    baseX += (ax - baseX) * 0.004f
                    baseY += (ay - baseY) * 0.004f
                    s.tiltX = ((fastX - baseX) / 3f).coerceIn(-1f, 1f)
                    s.tiltY = ((fastY - baseY) / 3f).coerceIn(-1f, 1f)
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        val source = gyro ?: accel
        if (source != null) sm.registerListener(listener, source, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sm.unregisterListener(listener)
            s.tiltX = 0f
            s.tiltY = 0f
        }
    }
}

/** يميل العنصر ثلاثي الأبعاد مع حركة الهاتف. depth أكبر = ميل أقوى (طبقات مختلفة العمق). */
fun Modifier.tilt3d(s: LauncherState, depth: Float = 1f): Modifier {
    if (!s.tilt3d) return this
    return graphicsLayer {
        val k = s.tiltPower * depth * (if (s.tiltInvert) -1f else 1f)
        rotationY = s.tiltX * 8f * k
        rotationX = s.tiltY * 8f * k
        cameraDistance = 14f * density
    }
}

/** عمق الأيقونة: 0 مسطّح، 1 ظل ناعم، 2 توهّج بلون اللوحة. */
fun Modifier.iconDepth(s: LauncherState, ui: Ui, shape: Shape): Modifier = when (s.iconDepth) {
    1 -> this.shadow(8.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
    2 -> this.shadow(12.dp, shape, ambientColor = ui.accent, spotColor = ui.accent)
    else -> this
}

// ───────────────────────── انتقالات الصفحات ثلاثية الأبعاد ─────────────────────────

/**
 * offset: 0 = الصفحة في المنتصف، +1 = الصفحة التالية على اليمين، -1 = السابقة على اليسار.
 * style: 0 كلاسيكي، 1 مكعب، 2 أسطوانة، 3 قلب، 4 تقريب، 5 مكدّس.
 */
fun GraphicsLayerScope.applyPageEffect(offset: Float, style: Int, power: Float) {
    val o = offset.coerceIn(-1f, 1f)
    val a = abs(o)
    val w = size.width
    when (style) {
        1 -> {
            cameraDistance = (26f - 16f * power) * density
            transformOrigin = TransformOrigin(if (o < 0f) 1f else 0f, 0.5f)
            rotationY = 90f * o
        }
        2 -> {
            cameraDistance = (30f - 14f * power) * density
            rotationY = 42f * power * o
            val sc = 1f - 0.14f * power * a
            scaleX = sc
            scaleY = sc
            alpha = 1f - 0.45f * a
        }
        3 -> {
            cameraDistance = (30f - 14f * power) * density
            if (a < 0.5f) translationX += -o * w
            rotationY = 180f * o
            alpha = if (a < 0.5f) 1f else 0f
        }
        4 -> {
            cameraDistance = (30f - 14f * power) * density
            val sc = 1f - 0.2f * power * a
            scaleX = sc
            scaleY = sc
            alpha = 1f - 0.5f * a
            rotationY = -o * 16f * power
        }
        5 -> if (o < 0f) {
            translationX += -o * w * 0.65f * (1f - a)
            val sc = 1f + 0.12f * o
            scaleX = sc
            scaleY = sc
            alpha = 1f + 0.5f * o
        }
    }
}

fun Modifier.pageEffect(state: PagerState, page: Int, style: Int, power: Float): Modifier =
    if (style == 0) this
    else graphicsLayer { applyPageEffect(page - (state.currentPage + state.currentPageOffsetFraction), style, power) }

/** معاينة حية للتأثير: صفحتان تتبادلان الظهور بنفس معادلات التأثير الفعلي. */
@Composable
fun FxPreview(style: Int, power: Float, ui: Ui, modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "fxPreview")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "t")
    Box(modifier.clipToBounds()) {
        for (i in 0..1) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val o = if (i == 0) -t else 1f - t
                    translationX = o * size.width
                    applyPageEffect(o, style, power)
                },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 6.dp).glass(ui, 20.dp), contentAlignment = Alignment.Center) {
                    Text(if (i == 0) "الرئيسية" else "صفحة ٢", color = ui.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ───────────────────────── شاشة تخصيص المؤثرات ─────────────────────────

@Composable
fun FxScreen(s: LauncherState, ui: Ui, back: () -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { ScreenHeader("مؤثرات ثلاثية الأبعاد", ui, back) }

        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("انتقال الصفحات", color = ui.fg, fontWeight = FontWeight.Bold)
                    Text("اسحب من اليمين لليسار في الشاشة الرئيسية لتتنقل بين الصفحات.", color = ui.muted, fontSize = 11.sp)
                    FxPreview(s.pageFx, s.fxPower, ui, Modifier.fillMaxWidth().height(120.dp))
                    LazyRow { items(FX_PAGE_NAMES.indices.toList()) { i -> Choice(s.pageFx == i, FX_PAGE_NAMES[i], ui) { s.pageFx = i } } }
                    SliderRow("قوة التأثير والمنظور", s.fxPower, 0.2f..1f, "${(s.fxPower * 100).toInt()}%", ui) { s.fxPower = it }
                }
            }
        }

        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الميل ثلاثي الأبعاد", color = ui.fg, fontWeight = FontWeight.Bold)
                    SettingSwitch("ميل مع حركة الهاتف", "الأيقونات والبطاقات تدور قليلًا كأنها مجسّمات", s.tilt3d, ui) { s.tilt3d = it }
                    if (s.tilt3d) {
                        SliderRow("شدة الميل", s.tiltPower, 0.2f..2f, "${(s.tiltPower * 100).toInt()}%", ui) { s.tiltPower = it }
                        SettingSwitch("ميل البطاقات واللوحات", "الساعة والطقس والشريط السفلي", s.tiltPanels, ui) { s.tiltPanels = it }
                        SettingSwitch("عكس اتجاه الميل", "إن بدا الاتجاه معاكسًا لحركتك", s.tiltInvert, ui) { s.tiltInvert = it }
                    }
                    Text("عمق الأيقونات", color = ui.muted, fontSize = 12.sp)
                    Row { ICON_DEPTH_NAMES.forEachIndexed { i, n -> Choice(s.iconDepth == i, n, ui) { s.iconDepth = i } } }
                }
            }
        }

        item {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("مؤثرات الأجواء", color = ui.fg, fontWeight = FontWeight.Bold)
                    LazyRow { items(FX_NAMES.indices.toList()) { i -> Choice(s.fxKind == i, FX_NAMES[i], ui) { s.fxKind = i } } }
                    if (s.fxKind > 0) {
                        SliderRow("الكثافة", s.fxDensity, 0.05f..1f, "${(s.fxDensity * 100).toInt()}%", ui) { s.fxDensity = it }
                        SliderRow("السرعة", s.fxSpeed, 0.3f..2.5f, "${"%.1f".format(s.fxSpeed)}×", ui) { s.fxSpeed = it }
                        Text("لون الجسيمات", color = ui.muted, fontSize = 12.sp)
                        LazyRow { items(FX_COLORS.indices.toList()) { i -> Choice(s.fxColor == i, FX_COLORS[i].first, ui) { s.fxColor = i } } }
                    }
                    SettingSwitch("حسب الطقس الحقيقي", "مطر أو ثلج أو نجوم تلقائيًا بحسب حالة الجو", s.fxByWeather, ui) { s.fxByWeather = it }
                }
            }
        }

        item {
            OutlinedButtonReset(s, ui)
        }
    }
}

@Composable
private fun OutlinedButtonReset(s: LauncherState, ui: Ui) {
    androidx.compose.material3.OutlinedButton(
        onClick = {
            s.pageFx = 1; s.fxPower = 0.7f; s.tilt3d = true; s.tiltPower = 1f; s.tiltPanels = true
            s.tiltInvert = false; s.iconDepth = 1; s.fxKind = 1; s.fxDensity = 0.5f; s.fxSpeed = 1f
            s.fxColor = 0; s.fxByWeather = false
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("إعادة المؤثرات للوضع الافتراضي", color = ui.fg) }
}

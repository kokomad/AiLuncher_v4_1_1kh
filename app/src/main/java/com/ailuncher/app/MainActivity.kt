package com.ailuncher.app

import android.Manifest
import android.app.SearchManager
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : FragmentActivity() {
    private val prefs by lazy { getSharedPreferences("ai_luncher_v3", Context.MODE_PRIVATE) }
    private val state by lazy { LauncherState(prefs) }

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            contentResolver.openOutputStream(uri)?.use { it.write(state.toJson().toString(2).toByteArray()) }
            toast("تم حفظ النسخة الاحتياطية")
        }.onFailure { toast("تعذّر حفظ الملف") }
    }
    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            state.applyJson(JSONObject(text))
            toast("تم استرجاع الإعدادات")
        }.onFailure { toast("الملف غير صالح") }
    }

    private val locationLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { state.reloadWeather() }

    private fun requestLocation() {
        if (WeatherKit.hasLocationPermission(this)) state.reloadWeather()
        else locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        val actions = AppActions(::openApp, ::openInfo, ::uninstall, ::requestLocation)
        setContent {
            AiLauncher(
                s = state, loadApps = { installedApps() }, resolveDock = { defaultDock(it) }, actions = actions,
                makeDefault = { requestDefaultLauncher() }, liveWallpaper = { openLiveWallpaperPicker() },
                applySystem = { applySystemWallpaper(it) },
                exportBackup = { exportLauncher.launch("ai-luncher-backup.json") },
                importBackup = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                webSearch = { webSearch(it) }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        state.sensorsOn = true
        state.refreshTick++
    }

    override fun onPause() {
        super.onPause()
        state.sensorsOn = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) state.homeTick++
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun openApp(pkg: String) {
        val go = {
            packageManager.getLaunchIntentForPackage(pkg)?.let { state.bump(pkg); startActivity(it) }
            Unit
        }
        if (pkg in state.locked) authenticate(go) else go()
    }

    private fun openInfo(pkg: String) {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
    }

    private fun uninstall(pkg: String) {
        runCatching { startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg"))) }
    }

    private fun webSearch(q: String) {
        try {
            startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q))
        } catch (_: Exception) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)))) }
        }
    }

    private fun requestDefaultLauncher() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    if (!rm.isRoleHeld(RoleManager.ROLE_HOME)) startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 4101)
                    return
                }
            }
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun openLiveWallpaperPicker() {
        val component = ComponentName(this, AiLiveWallpaperService::class.java)
        try {
            startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component))
        } catch (_: Exception) {
            try { startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }
            catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun applySystemWallpaper(res: Int) {
        toast("جارٍ تطبيق الخلفية…")
        thread {
            val ok = runCatching {
                val bmp = BitmapFactory.decodeResource(resources, res)
                WallpaperManager.getInstance(this).setBitmap(bmp)
            }.isSuccess
            runOnUiThread { toast(if (ok) "تم تعيين الخلفية للنظام" else "تعذّر تعيين الخلفية") }
        }
    }

    private fun authenticate(onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder().setTitle("Ai luncher")
                .setSubtitle("تحقق من هويتك لفتح التطبيق").setNegativeButtonText("إلغاء").build()
        )
    }

    private fun installedApps(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .mapNotNull { item ->
                val title = item.loadLabel(packageManager)?.toString() ?: return@mapNotNull null
                AppEntry(title, item.activityInfo.packageName, item.loadIcon(packageManager).toBitmap())
            }
            .distinctBy { it.packageName }
            .sortedBy { it.title.lowercase(Locale.getDefault()) }
    }

    /** الهاتف، الرسائل، الكاميرا، المتصفح: يُستخرج من التطبيقات الافتراضية في الجهاز. */
    private fun defaultDock(installed: Set<String>): List<String> {
        val probes = listOf(
            Intent(Intent.ACTION_DIAL), Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE), Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
        )
        return probes.mapNotNull { packageManager.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }
            .filter { it in installed }.distinct()
    }
}

private fun Drawable.toBitmap(): Bitmap {
    val size = 144
    return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
        val canvas = Canvas(it)
        setBounds(0, 0, size, size)
        draw(canvas)
    }
}

@Composable
fun AiLauncher(
    s: LauncherState, loadApps: () -> List<AppEntry>, resolveDock: (Set<String>) -> List<String>, actions: AppActions,
    makeDefault: () -> Unit, liveWallpaper: () -> Unit, applySystem: (Int) -> Unit,
    exportBackup: () -> Unit, importBackup: () -> Unit, webSearch: (String) -> Unit
) {
    var apps by remember { mutableStateOf(emptyList<AppEntry>()) }
    LaunchedEffect(s.refreshTick) { apps = withContext(Dispatchers.Default) { loadApps() } }
    val ctx = LocalContext.current
    LaunchedEffect(
        s.art, s.systemBg, s.dim, s.columns, s.iconShape, s.iconSize, s.showClock, s.showCard,
        s.showLabels, s.parallax, s.rtl, s.hidden, s.locked, s.pinned, s.dock
    ) { s.save() }
    LaunchedEffect(
        s.fxKind, s.fxDensity, s.fxSpeed, s.fxColor, s.fxByWeather, s.pageFx, s.fxPower,
        s.tilt3d, s.tiltPower, s.tiltPanels, s.tiltInvert, s.iconDepth, s.showWeather,
        s.weatherAuto, s.fahrenheit, s.cityName, s.cityLat, s.cityLon, s.pages
    ) { s.save() }
    // الطقس: عند الفتح (إن مضت 20 دقيقة) وعند الطلب، وكل 30 دقيقة
    LaunchedEffect(s.weatherTick, s.refreshTick) { s.refreshWeather(ctx) }
    LaunchedEffect(Unit) { while (true) { delay(30 * 60_000L); s.refreshWeather(ctx, force = true) } }
    TiltSensor(s)

    val ui = remember(s.art) { Ui(ARTS[s.art]) }
    val visible = remember(apps, s.hidden) { apps.filter { it.packageName !in s.hidden } }
    val byPkg = remember(apps) { apps.associateBy { it.packageName } }
    val dockPkgs = remember(apps, s.dock) {
        if (s.dock.isNotEmpty()) s.dock else resolveDock(apps.map { it.packageName }.toSet())
    }

    val nav = remember { mutableStateListOf("home") }
    val screen = nav.last()
    fun go(to: String) { if (nav.last() != to) nav.add(to) }
    fun back() { if (nav.size > 1) nav.removeAt(nav.lastIndex) }
    fun home() { nav.clear(); nav.add("home") }
    BackHandler(enabled = nav.size > 1) { back() }
    LaunchedEffect(s.homeTick) { if (s.homeTick > 0) home() }

    val scheme = if (ui.light)
        lightColorScheme(primary = ui.accent, onPrimary = ui.onAccent, surface = Color(0xFFFFFBF5), onSurface = Color(0xFF1C1B22))
    else darkColorScheme(primary = ui.accent, onPrimary = ui.onAccent, surface = Color(0xFF1B1A21), onSurface = Color.White)

    CompositionLocalProvider(
        LocalLayoutDirection provides if (s.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalState provides s
    ) {
        MaterialTheme(colorScheme = scheme) {
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(screen) {
                        var dx = 0f; var dy = 0f
                        detectDragGestures(
                            onDragStart = { dx = 0f; dy = 0f },
                            onDragEnd = {
                                val horizontal = kotlin.math.abs(dx) > kotlin.math.abs(dy)
                                if (screen == "home" && !horizontal && dy < -150f) go("apps")
                                else if (screen == "apps" && horizontal && dx > 130f) back()
                            },
                            onDrag = { change, drag -> dx += drag.x; dy += drag.y; change.consume() }
                        )
                    }
                    .pointerInput(screen) { detectTapGestures(onDoubleTap = { if (screen == "home") go("settings") }) }
            ) {
                ArtBackground(s, ui)
                Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp)) {
                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = { (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.96f)) togetherWith fadeOut(tween(160)) },
                        label = "pages"
                    ) { page ->
                        when (page) {
                            "apps" -> AppsScreen(s, ui, visible, actions) { back() }
                            "assistant" -> AssistantScreen(s, ui, visible, actions, { go("gallery") }, { go("settings") }, webSearch) { back() }
                            "gallery" -> GalleryScreen(s, ui, applySystem, liveWallpaper) { back() }
                            "manage" -> ManageScreen(s, ui, apps) { back() }
                            "fx" -> FxScreen(s, ui) { back() }
                            "settings" -> SettingsScreen(
                                s, ui, { back() }, { go("gallery") }, { go("manage") },
                                makeDefault, liveWallpaper, exportBackup, importBackup, { go("fx") }
                            )
                            else -> HomePager(
                                s, ui, visible, byPkg, dockPkgs, actions,
                                openApps = { go("apps") }, openAssistant = { go("assistant") },
                                openSettings = { go("settings") }, openGallery = { go("gallery") },
                                allApps = visible
                            )
                        }
                    }
                }
            }
        }
    }
}

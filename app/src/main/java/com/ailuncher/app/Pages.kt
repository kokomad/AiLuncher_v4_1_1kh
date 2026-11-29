package com.ailuncher.app

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val PAGE_TYPE_NAMES = listOf("تطبيقات", "الطقس", "ملاحظات")

@Composable
private fun Dot(on: Boolean, last: Boolean, ui: Ui) {
    val w: Dp by animateDpAsState(if (on) 18.dp else 6.dp, label = "dot")
    Box(
        Modifier.padding(horizontal = 3.dp).height(6.dp).width(w).clip(CircleShape)
            .background(if (on) ui.accent else ui.fg.copy(alpha = if (last) 0.18f else 0.38f))
    )
}

/** نقاط تدل على الصفحة الحالية؛ آخر نقطة باهتة هي صفحة «إضافة». */
@Composable
fun PageDots(count: Int, current: Int, ui: Ui, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until count) Dot(i == current, i == count - 1, ui)
    }
}

@Composable
fun PageHeader(title: String, ui: Ui, onEdit: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = ui.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (onEdit != null) IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "تعديل الصفحة", tint = ui.accent) }
    }
}

/** آخر صفحة في الصف: زر كبير لإضافة صفحة جديدة بجانب الرئيسية. */
@Composable
fun AddPageCard(ui: Ui, full: Boolean, onAdd: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        GlassPanel(ui, Modifier.clickable(enabled = !full, onClick = onAdd), radius = 32.dp) {
            Column(Modifier.padding(horizontal = 36.dp, vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Add, null, tint = ui.accent, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(8.dp))
                Text(if (full) "وصلت للحد الأقصى" else "إضافة صفحة", color = ui.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (full) "احذف صفحة لإضافة غيرها" else "تطبيقات • طقس • ملاحظات",
                    color = ui.muted, fontSize = 12.sp, textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun UserPage(page: LPage, s: LauncherState, ui: Ui, byPkg: Map<String, AppEntry>, actions: AppActions, onEdit: () -> Unit) {
    when (page.type) {
        1 -> WeatherFull(s, ui, actions, page.name, onBack = null, onEdit = onEdit)
        2 -> NotesPage(page, s, ui, onEdit)
        else -> AppsPage(page, s, ui, byPkg, actions, onEdit)
    }
}

@Composable
private fun AppsPage(page: LPage, s: LauncherState, ui: Ui, byPkg: Map<String, AppEntry>, actions: AppActions, onEdit: () -> Unit) {
    val chosen = remember(page.apps, byPkg, s.hidden) {
        page.apps.mapNotNull { byPkg[it] }.filter { it.packageName !in s.hidden }
    }
    Column(Modifier.fillMaxSize()) {
        PageHeader(page.name, ui, onEdit)
        if (chosen.isEmpty()) {
            GlassPanel(ui, Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("هذه الصفحة فارغة", color = ui.fg, fontWeight = FontWeight.Bold)
                    Text("اختر التطبيقات التي تريدها هنا.", color = ui.muted, fontSize = 12.sp)
                    Button(
                        onClick = onEdit,
                        colors = ButtonDefaults.buttonColors(containerColor = ui.accent, contentColor = ui.onAccent)
                    ) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("إضافة تطبيقات") }
                }
            }
        } else {
            LazyVerticalGrid(
                GridCells.Fixed(s.columns), Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                gridItems(chosen, key = { "pg-${page.id}-${it.packageName}" }) { AppTile(it, s, ui, actions) }
            }
        }
    }
}

@Composable
private fun NotesPage(page: LPage, s: LauncherState, ui: Ui, onEdit: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        PageHeader(page.name, ui, onEdit)
        GlassPanel(ui, Modifier.fillMaxWidth().weight(1f).padding(bottom = 8.dp)) {
            OutlinedTextField(
                value = page.note,
                onValueChange = { v -> s.pages = s.pages.map { p -> if (p.id == page.id) p.copy(note = v) else p } },
                modifier = Modifier.fillMaxSize().padding(4.dp),
                colors = ui.fieldColors(),
                placeholder = { Text("اكتب ملاحظاتك هنا…") }
            )
        }
    }
}

@Composable
fun AddPageDialog(ui: Ui, onCreate: (String, Int) -> Unit, onClose: () -> Unit) {
    var type by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("إضافة صفحة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    PAGE_TYPE_NAMES.forEachIndexed { i, n -> Choice(type == i, n, ui) { type = i } }
                }
                OutlinedTextField(
                    name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("اسم الصفحة (اختياري)") }
                )
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name.trim().ifBlank { PAGE_TYPE_NAMES[type] }, type) }) { Text("إضافة") } },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

@Composable
fun PageEditDialog(page: LPage, s: LauncherState, apps: List<AppEntry>, onClose: () -> Unit) {
    var name by remember(page.id) { mutableStateOf(page.name) }
    var chosen by remember(page.id) { mutableStateOf(page.apps) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("تعديل الصفحة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text("اسم الصفحة") })
                if (page.type == 0) {
                    Text("تطبيقات الصفحة (${chosen.size})", fontSize = 13.sp)
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(apps, key = { "pe-${it.packageName}" }) { app ->
                            val on = app.packageName in chosen
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { chosen = if (on) chosen - app.packageName else chosen + app.packageName }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(app.image, null, Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)))
                                Text(app.title, modifier = Modifier.weight(1f).padding(start = 10.dp), maxLines = 1, fontSize = 14.sp)
                                Checkbox(checked = on, onCheckedChange = { v -> chosen = if (v) chosen + app.packageName else chosen - app.packageName })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                s.pages = s.pages.map { p -> if (p.id == page.id) p.copy(name = name.trim().ifBlank { page.name }, apps = chosen.distinct()) else p }
                onClose()
            }) { Text("حفظ") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { s.pages = s.pages.filter { it.id != page.id }; onClose() }) {
                    Text("حذف الصفحة", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onClose) { Text("إلغاء") }
            }
        }
    )
}


/**
 * صف الصفحات: الرئيسية، ثم صفحاتك، ثم صفحة «إضافة».
 * اسحب من اليمين لليسار لتظهر الصفحة التالية (الحركة ثابتة بصرف النظر عن اتجاه RTL).
 */
@Composable
fun HomePager(
    s: LauncherState, ui: Ui, visible: List<AppEntry>, byPkg: Map<String, AppEntry>, dockPkgs: List<String>,
    actions: AppActions, openApps: () -> Unit, openAssistant: () -> Unit,
    openSettings: () -> Unit, openGallery: () -> Unit, allApps: List<AppEntry>
) {
    val total = s.pages.size + 2
    val state = rememberPagerState { total }
    val scope = rememberCoroutineScope()
    val dir = LocalLayoutDirection.current
    var addDialog by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<String?>(null) }

    // زر الرئيسية يعيدك إلى الصفحة الأولى
    LaunchedEffect(s.homeTick) { if (s.homeTick > 0) state.animateScrollToPage(0) }

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            HorizontalPager(
                state, Modifier.fillMaxSize(), beyondViewportPageCount = 1,
                key = { i -> if (i == 0) "home" else s.pages.getOrNull(i - 1)?.id ?: "add-$i" }
            ) { i ->
                Box(Modifier.fillMaxSize().pageEffect(state, i, s.pageFx, s.fxPower)) {
                    CompositionLocalProvider(LocalLayoutDirection provides dir) {
                        val page = if (i == 0) null else s.pages.getOrNull(i - 1)
                        when {
                            i == 0 -> HomeScreen(
                                s, ui, visible, byPkg, dockPkgs, actions, openApps, openAssistant, openSettings, openGallery,
                                openWeather = {
                                    val idx = s.pages.indexOfFirst { it.type == 1 }
                                    if (idx >= 0) scope.launch { state.animateScrollToPage(idx + 1) }
                                    else if (s.pages.size < MAX_PAGES) {
                                        s.pages = s.pages + LPage("w${System.currentTimeMillis()}", "الطقس", 1)
                                        scope.launch { state.animateScrollToPage(s.pages.size) }
                                    }
                                }
                            )
                            page != null -> Box(Modifier.fillMaxSize().padding(bottom = 18.dp)) {
                                UserPage(page, s, ui, byPkg, actions) { editId = page.id }
                            }
                            else -> AddPageCard(ui, s.pages.size >= MAX_PAGES) { addDialog = true }
                        }
                    }
                }
            }
        }
        PageDots(total, state.currentPage, ui, Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp))
    }

    if (addDialog) AddPageDialog(ui, onCreate = { name, type ->
        val page = LPage("p${System.currentTimeMillis()}", name, type)
        val target = s.pages.size + 1
        s.pages = s.pages + page
        addDialog = false
        scope.launch { state.animateScrollToPage(target) }
    }, onClose = { addDialog = false })

    editId?.let { id ->
        s.pages.firstOrNull { it.id == id }?.let { PageEditDialog(it, s, allApps) { editId = null } }
    }
}

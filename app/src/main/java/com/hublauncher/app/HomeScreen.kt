@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.hublauncher.app

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface Menu {
    data class PageApp(val page: Int, val app: AppEntry) : Menu
    data class PageFolder(val page: Int, val folder: FolderItem) : Menu
    data class FolderApp(val folderId: String, val app: AppEntry) : Menu
    data class DockApp(val app: AppEntry) : Menu
}

fun isDefaultLauncher(ctx: Context): Boolean {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val info = ctx.packageManager.resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
    return info?.activityInfo?.packageName == ctx.packageName
}

fun requestDefaultLauncher(ctx: Context, launcher: ActivityResultLauncher<Intent>) {
    try {
        val rm = ctx.getSystemService(RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
            launcher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
            return
        }
    } catch (e: Exception) {
        // fall through to the settings screen
    }
    try {
        ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
    }
}

@Composable
fun HomeScreen(vm: LauncherViewModel) {
    val layout by vm.layout.collectAsStateWithLifecycle()
    val lay = layout
    if (lay == null) {
        Box(Modifier.fillMaxSize())
        return
    }
    HomeContent(vm, lay)
}

@Composable
private fun HomeContent(vm: LauncherViewModel, lay: LayoutState) {
    val ctx = LocalContext.current
    val apps by vm.apps.collectAsStateWithLifecycle()
    val icons by vm.icons.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val replayTick by vm.replayTick.collectAsStateWithLifecycle()
    val homeTick by vm.homeTick.collectAsStateWithLifecycle()
    val swap by vm.swap.collectAsStateWithLifecycle()

    val layState = rememberUpdatedState(lay)
    val homePage = if (lay.pages.size > 1) 1 else 0
    val pager = rememberPagerState(initialPage = homePage) { layState.value.pages.size }
    val scope = rememberCoroutineScope()

    var menu by remember { mutableStateOf<Menu?>(null) }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var defaultCheck by remember { mutableIntStateOf(0) }

    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        defaultCheck += 1
    }
    val isDefault = remember(replayTick, defaultCheck) { isDefaultLauncher(ctx) }

    LaunchedEffect(homeTick) {
        menu = null
        openFolderId = null
        showSettings = false
        if (pager.currentPage != homePage) pager.animateScrollToPage(homePage)
    }

    BackHandler(enabled = swap != null || pager.currentPage != homePage) {
        if (swap != null) vm.cancelSwap() else scope.launch { pager.animateScrollToPage(homePage) }
    }

    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                    val pd = lay.pages[page]
                    PageContent(
                        vm = vm,
                        page = page,
                        pd = pd,
                        pager = pager,
                        apps = apps,
                        icons = icons,
                        settings = settings,
                        replayTick = replayTick,
                        swapActive = swap,
                        onMenu = { menu = it },
                        onOpenFolder = { openFolderId = it },
                        onBackgroundLong = { showSettings = true },
                    )
                }
                if (swap != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xE61A1B1F))
                            .clickable { vm.cancelSwap() }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text("اختار البلاصة الجديدة (ضغطة هنا للإلغاء)", color = Color.White, fontSize = 13.sp)
                    }
                }
            }

            if (!isDefault) {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xE61A1B1F))
                        .clickable { requestDefaultLauncher(ctx, roleLauncher) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text("خدمو كشاشة رئيسية (Home) ديال الهاتف", color = Color(0xFF4ADE9A), fontSize = 13.sp)
                }
            }

            PageDots(count = lay.pages.size, current = pager.currentPage)
            Spacer(Modifier.height(8.dp))

            // Dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0x40000000)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (key in lay.dock) {
                    val a = apps[key]
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        if (a != null) {
                            AppCell(
                                label = a.label,
                                icon = icons[key],
                                onClick = { vm.launchApp(a) },
                                onLongClick = { menu = Menu.DockApp(a) },
                                modifier = Modifier.fillMaxSize(),
                                showLabel = false,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }

    // ----- Dialogs -----
    val folderId = openFolderId
    if (folderId != null) {
        val folder = lay.pages.flatMap { it.items }.firstOrNull { it is FolderItem && it.id == folderId } as? FolderItem
        if (folder == null) {
            openFolderId = null
        } else {
            FolderDialog(
                folder = folder,
                apps = apps,
                icons = icons,
                settings = settings,
                onLaunch = { openFolderId = null; vm.launchApp(it) },
                onLong = { menu = Menu.FolderApp(folder.id, it) },
                onDismiss = { openFolderId = null },
            )
        }
    }

    val m = menu
    if (m != null) {
        when (m) {
            is Menu.PageApp -> MenuDialog(
                title = m.app.label,
                options = listOf(
                    "تبديل الموضع" to { vm.startSwap(m.page, m.app.key) },
                    "معلومات التطبيق" to { vm.openAppInfo(m.app) },
                    "حذف التطبيق" to { vm.uninstall(m.app) },
                ),
                onDismiss = { menu = null },
            )
            is Menu.PageFolder -> MenuDialog(
                title = m.folder.name,
                options = listOf("تبديل الموضع" to { vm.startSwap(m.page, itemId(m.folder)) }),
                onDismiss = { menu = null },
            )
            is Menu.FolderApp -> MenuDialog(
                title = m.app.label,
                options = listOf(
                    "إخراج من المجلد" to { vm.removeFromFolder(m.folderId, m.app.key) },
                    "معلومات التطبيق" to { vm.openAppInfo(m.app) },
                    "حذف التطبيق" to { vm.uninstall(m.app) },
                ),
                onDismiss = { menu = null },
            )
            is Menu.DockApp -> MenuDialog(
                title = m.app.label,
                options = listOf(
                    "معلومات التطبيق" to { vm.openAppInfo(m.app) },
                    "حذف التطبيق" to { vm.uninstall(m.app) },
                ),
                onDismiss = { menu = null },
            )
        }
    }

    if (showSettings) {
        SettingsDialog(
            settings = settings,
            isDefault = isDefault,
            onChange = { vm.updateSettings(it) },
            onReplay = { showSettings = false; vm.bumpReplay() },
            onMakeDefault = { requestDefaultLauncher(ctx, roleLauncher) },
            onReset = { showSettings = false; vm.resetLayout() },
            onDismiss = { showSettings = false },
        )
    }
}

@Composable
private fun PageContent(
    vm: LauncherViewModel,
    page: Int,
    pd: PageData,
    pager: PagerState,
    apps: Map<String, AppEntry>,
    icons: Map<String, androidx.compose.ui.graphics.ImageBitmap>,
    settings: LauncherSettings,
    replayTick: Int,
    swapActive: SwapSource?,
    onMenu: (Menu) -> Unit,
    onOpenFolder: (String) -> Unit,
    onBackgroundLong: () -> Unit,
) {
    val active = pager.currentPage == page
    val away = pager.settledPage != page && pager.currentPage != page
    val d = settings.rowDelayMs
    val gridRows = ROWS - pd.headerRows

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures(onLongPress = { onBackgroundLong() }) },
    ) {
        if (pd.headerRows > 0) {
            ClockHeader(
                modifier = Modifier.weight(pd.headerRows.toFloat()).fillMaxWidth(),
                settings = settings,
                active = active,
                away = away,
                replayTick = replayTick,
                onSearch = { vm.openSearch() },
            )
        }
        for (r in 0 until gridRows) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                for (c in 0 until COLS) {
                    val index = r * COLS + c
                    val item = pd.items.getOrNull(index)
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        if (item == null) {
                            if (swapActive != null) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .clickable { vm.moveSwapToPageEnd(page) },
                                )
                            }
                        } else {
                            val rowAbs = r + pd.headerRows
                            DropIn(
                                enabled = settings.animEnabled,
                                style = settings.style,
                                delayMs = rowAbs * d + c * d / 3,
                                active = active,
                                away = away,
                                replayTick = replayTick,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                val id = itemId(item)
                                val dim = swapActive != null && swapActive.page == page && swapActive.id == id
                                val cellMod = Modifier.fillMaxSize().alpha(if (dim) 0.4f else 1f)
                                when (item) {
                                    is AppItem -> {
                                        val a = apps[item.key]
                                        if (a != null) {
                                            AppCell(
                                                label = a.label,
                                                icon = icons[a.key],
                                                onClick = {
                                                    if (swapActive != null) vm.tapInSwap(page, id) else vm.launchApp(a)
                                                },
                                                onLongClick = { onMenu(Menu.PageApp(page, a)) },
                                                modifier = cellMod,
                                            )
                                        }
                                    }
                                    is FolderItem -> FolderTile(
                                        name = item.name,
                                        keys = item.keys,
                                        icons = icons,
                                        onClick = {
                                            if (swapActive != null) vm.tapInSwap(page, id) else onOpenFolder(item.id)
                                        },
                                        onLongClick = { onMenu(Menu.PageFolder(page, item)) },
                                        modifier = cellMod,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberNow(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(10_000)
    }
}

@Composable
private fun ClockHeader(
    modifier: Modifier,
    settings: LauncherSettings,
    active: Boolean,
    away: Boolean,
    replayTick: Int,
    onSearch: () -> Unit,
) {
    val now by rememberNow()
    val time = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)) }
    val date = remember(now) { SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date(now)) }
    val d = settings.rowDelayMs

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        DropIn(
            enabled = settings.animEnabled, style = settings.style, delayMs = 0,
            active = active, away = away, replayTick = replayTick,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = time,
                    color = Color.White,
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Light,
                    style = LabelShadow,
                )
                Text(text = date, color = Color(0xE6FFFFFF), fontSize = 15.sp, style = LabelShadow)
            }
        }
        Spacer(Modifier.height(14.dp))
        DropIn(
            enabled = settings.animEnabled, style = settings.style, delayMs = d,
            active = active, away = away, replayTick = replayTick,
        ) {
            Row(
                modifier = Modifier
                    .width(260.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x66000000))
                    .clickable { onSearch() }
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("G", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.width(12.dp))
                Text("Search", color = Color(0xCCFFFFFF), fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun PageDots(count: Int, current: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().height(14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until count) {
            Box(
                Modifier
                    .padding(horizontal = 3.dp)
                    .size(if (i == current) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(if (i == current) Color.White else Color(0x88FFFFFF)),
            )
        }
    }
}

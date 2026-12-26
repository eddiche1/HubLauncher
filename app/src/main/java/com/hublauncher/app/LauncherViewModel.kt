package com.hublauncher.app

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LauncherViewModel(private val app: Application) : AndroidViewModel(app) {

    private val repo = AppRepository(app)
    private val store = LauncherStore(app)
    private val mutex = Mutex()

    private val _apps = MutableStateFlow<Map<String, AppEntry>>(emptyMap())
    val apps: StateFlow<Map<String, AppEntry>> = _apps.asStateFlow()

    private val _icons = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val icons: StateFlow<Map<String, ImageBitmap>> = _icons.asStateFlow()

    private val _layout = MutableStateFlow<LayoutState?>(null)
    val layout: StateFlow<LayoutState?> = _layout.asStateFlow()

    private val _settings = MutableStateFlow(store.loadSettings())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    /** Each +1 replays the "icons fall in" animation on the visible page. */
    private val _replayTick = MutableStateFlow(0)
    val replayTick: StateFlow<Int> = _replayTick.asStateFlow()

    /** Each +1 sends the pager back to the main page (Home button pressed). */
    private val _homeTick = MutableStateFlow(0)
    val homeTick: StateFlow<Int> = _homeTick.asStateFlow()

    private val _swap = MutableStateFlow<SwapSource?>(null)
    val swap: StateFlow<SwapSource?> = _swap.asStateFlow()

    init {
        refresh()
    }

    fun onResume() {
        refresh()
        if (_settings.value.replayOnResume) bumpReplay()
    }

    fun onHomePressed() {
        _swap.value = null
        _homeTick.value = _homeTick.value + 1
        bumpReplay()
    }

    fun bumpReplay() {
        _replayTick.value = _replayTick.value + 1
    }

    // ---------- Loading ----------

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            mutex.withLock {
                val list = repo.loadApps()
                val newIcons = HashMap(_icons.value)
                for (a in list) {
                    if (a.key !in newIcons) {
                        val icon = repo.loadIcon(a)
                        if (icon != null) newIcons[a.key] = icon
                    }
                }
                var current = _layout.value ?: store.loadLayout()
                if (current == null) {
                    current = DefaultLayout.build(list, repo.defaultDock(list))
                }
                val reconciled = reconcile(current, list)
                if (reconciled != _layout.value) store.saveLayout(reconciled)

                _apps.value = list.associateBy { it.key }
                _icons.value = newIcons
                _layout.value = reconciled
            }
        }
    }

    // ---------- Settings ----------

    fun updateSettings(s: LauncherSettings) {
        _settings.value = s
        store.saveSettings(s)
    }

    fun resetLayout() {
        viewModelScope.launch(Dispatchers.IO) {
            store.resetLayout()
            _layout.value = null
            refresh()
        }
    }

    // ---------- Editing ----------

    private fun update(block: (LayoutState) -> LayoutState) {
        val cur = _layout.value ?: return
        val next = block(cur)
        _layout.value = next
        viewModelScope.launch(Dispatchers.IO) { store.saveLayout(next) }
    }

    fun startSwap(page: Int, id: String) {
        _swap.value = SwapSource(page, id)
    }

    fun cancelSwap() {
        _swap.value = null
    }

    fun tapInSwap(page: Int, id: String) {
        val src = _swap.value ?: return
        _swap.value = null
        if (src.page == page && src.id == id) return
        update { it.swap(src.page, src.id, page, id) }
    }

    fun moveSwapToPageEnd(page: Int) {
        val src = _swap.value ?: return
        _swap.value = null
        update { it.moveToEnd(src.page, src.id, page) }
    }

    fun removeFromFolder(folderId: String, key: String) {
        update { it.removeFromFolder(folderId, key) }
    }

    // ---------- Launching ----------

    fun launchApp(a: AppEntry) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(a.pkg, a.cls))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            app.startActivity(intent)
        } catch (e: Exception) {
            // app disappeared or can't be started: ignore
        }
    }

    fun openAppInfo(a: AppEntry) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.pkg))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
        } catch (e: Exception) {
        }
    }

    fun uninstall(a: AppEntry) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
        } catch (e: Exception) {
        }
    }

    fun openSearch() {
        val pm = app.packageManager
        val google = pm.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
        val intent = google ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
        } catch (e: Exception) {
        }
    }
}

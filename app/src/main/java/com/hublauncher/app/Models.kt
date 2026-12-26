package com.hublauncher.app

import org.json.JSONArray
import org.json.JSONObject

const val COLS = 4
const val ROWS = 6

/** One launchable app. key = "package/activity". */
data class AppEntry(
    val key: String,
    val pkg: String,
    val cls: String,
    val label: String,
    val isSystem: Boolean,
)

sealed interface Item
data class AppItem(val key: String) : Item
data class FolderItem(val id: String, val name: String, val keys: List<String>) : Item

fun itemId(item: Item): String = when (item) {
    is AppItem -> item.key
    is FolderItem -> "folder:" + item.id
}

/** headerRows = rows at the top reserved for the clock/search block (page 0 uses 3). */
data class PageData(val headerRows: Int, val items: List<Item>) {
    val capacity: Int get() = (ROWS - headerRows) * COLS
}

data class LayoutState(val pages: List<PageData>, val dock: List<String>)

data class LauncherSettings(
    val animEnabled: Boolean = true,
    val style: Int = 0, // 0 = bounce, 1 = soft fade
    val rowDelayMs: Int = 80,
    val replayOnResume: Boolean = true,
)

data class SwapSource(val page: Int, val id: String)

// ---------- Layout operations (pure functions, easy to reason about) ----------

fun LayoutState.appendApp(key: String): LayoutState {
    val list = pages.toMutableList()
    if (list.isEmpty() || list.last().items.size >= list.last().capacity) {
        list.add(PageData(0, emptyList()))
    }
    val last = list.last()
    val newItems: List<Item> = last.items + AppItem(key)
    list[list.size - 1] = last.copy(items = newItems)
    return copy(pages = list)
}

fun LayoutState.swap(p1: Int, id1: String, p2: Int, id2: String): LayoutState {
    if (p1 !in pages.indices || p2 !in pages.indices) return this
    val lists = pages.map { it.items.toMutableList() }
    val i1 = lists[p1].indexOfFirst { itemId(it) == id1 }
    val i2 = lists[p2].indexOfFirst { itemId(it) == id2 }
    if (i1 < 0 || i2 < 0) return this
    val a = lists[p1][i1]
    val b = lists[p2][i2]
    lists[p1][i1] = b
    lists[p2][i2] = a
    return copy(pages = pages.mapIndexed { idx, pd -> pd.copy(items = lists[idx]) })
}

/** Moves one item to the end of [target] page (if there is room). */
fun LayoutState.moveToEnd(fromPage: Int, id: String, target: Int): LayoutState {
    if (fromPage !in pages.indices || target !in pages.indices) return this
    val item = pages[fromPage].items.firstOrNull { itemId(it) == id } ?: return this
    if (fromPage != target && pages[target].items.size >= pages[target].capacity) return this
    val newPages = pages.mapIndexed { idx, pd ->
        when {
            idx == fromPage && idx == target -> pd.copy(items = pd.items.filter { itemId(it) != id } + item)
            idx == fromPage -> pd.copy(items = pd.items.filter { itemId(it) != id })
            idx == target -> pd.copy(items = pd.items + item)
            else -> pd
        }
    }
    return copy(pages = newPages)
}

fun LayoutState.removeFromFolder(folderId: String, key: String): LayoutState {
    val newPages = pages.map { pd ->
        pd.copy(
            items = pd.items.mapNotNull { item ->
                if (item is FolderItem && item.id == folderId) {
                    val rest = item.keys - key
                    if (rest.isEmpty()) null else item.copy(keys = rest)
                } else {
                    item
                }
            },
        )
    }
    return LayoutState(newPages, dock).appendApp(key)
}

/**
 * Keeps the saved layout in sync with what is really installed:
 * removed apps disappear, new apps are appended at the end of the last page.
 */
fun reconcile(layout: LayoutState, apps: List<AppEntry>): LayoutState {
    val valid = apps.map { it.key }.toSet()
    val cleaned = layout.pages.map { pd ->
        pd.copy(
            items = pd.items.mapNotNull { item ->
                when (item) {
                    is AppItem -> if (item.key in valid) item else null
                    is FolderItem -> {
                        val ks = item.keys.filter { it in valid }
                        if (ks.isEmpty()) null else item.copy(keys = ks)
                    }
                }
            },
        )
    }
    val dock = layout.dock.filter { it in valid }

    val placed = HashSet<String>(dock)
    for (pd in cleaned) {
        for (item in pd.items) {
            when (item) {
                is AppItem -> placed.add(item.key)
                is FolderItem -> placed.addAll(item.keys)
            }
        }
    }

    var result = LayoutState(cleaned, dock)
    for (app in apps) {
        if (app.key !in placed) result = result.appendApp(app.key)
    }

    // Drop empty pages at the end (but always keep the first two)
    val trimmed = result.pages.toMutableList()
    while (trimmed.size > 2 && trimmed.last().items.isEmpty() && trimmed.last().headerRows == 0) {
        trimmed.removeAt(trimmed.size - 1)
    }
    return LayoutState(trimmed, dock)
}

// ---------- JSON (saved in SharedPreferences) ----------

fun layoutToJson(l: LayoutState): String {
    val root = JSONObject()
    val dockArr = JSONArray()
    for (k in l.dock) dockArr.put(k)
    root.put("dock", dockArr)
    val pagesArr = JSONArray()
    for (p in l.pages) {
        val po = JSONObject()
        po.put("header", p.headerRows)
        val items = JSONArray()
        for (item in p.items) {
            val o = JSONObject()
            when (item) {
                is AppItem -> {
                    o.put("t", "a")
                    o.put("k", item.key)
                }
                is FolderItem -> {
                    o.put("t", "f")
                    o.put("id", item.id)
                    o.put("n", item.name)
                    val ka = JSONArray()
                    for (k in item.keys) ka.put(k)
                    o.put("k", ka)
                }
            }
            items.put(o)
        }
        po.put("items", items)
        pagesArr.put(po)
    }
    root.put("pages", pagesArr)
    return root.toString()
}

fun parseLayout(s: String): LayoutState? {
    return try {
        val root = JSONObject(s)
        val dockArr = root.getJSONArray("dock")
        val dock = (0 until dockArr.length()).map { dockArr.getString(it) }
        val pagesArr = root.getJSONArray("pages")
        val pages = (0 until pagesArr.length()).map { i ->
            val po = pagesArr.getJSONObject(i)
            val itemsArr = po.getJSONArray("items")
            val items: List<Item> = (0 until itemsArr.length()).map { j ->
                val o = itemsArr.getJSONObject(j)
                if (o.getString("t") == "f") {
                    val ka = o.getJSONArray("k")
                    FolderItem(
                        o.getString("id"),
                        o.getString("n"),
                        (0 until ka.length()).map { ka.getString(it) },
                    )
                } else {
                    AppItem(o.getString("k"))
                }
            }
            PageData(po.getInt("header"), items)
        }
        LayoutState(pages, dock)
    } catch (e: Exception) {
        null
    }
}

package com.hublauncher.app

/**
 * First-run layout. It copies the arrangement the user had on the Xiaomi launcher
 * (read from his screen recording): a "clock page" and a main page, with the
 * System apps / More apps / Google folders. Apps are matched by their label.
 */
object DefaultLayout {

    private sealed interface Slot
    private class App(val names: List<String>) : Slot
    private class Folder(val id: String, val name: String) : Slot

    private fun app(vararg names: String): Slot = App(names.toList())

    fun build(apps: List<AppEntry>, dock: List<String>): LayoutState {
        val placed = HashSet<String>(dock)

        fun take(names: List<String>): AppEntry? {
            // exact label first, then "starts with" (labels can be cut or have suffixes)
            for (n in names) {
                val hit = apps.firstOrNull { it.key !in placed && it.label.equals(n, ignoreCase = true) }
                if (hit != null) {
                    placed.add(hit.key)
                    return hit
                }
            }
            for (n in names) {
                val hit = apps.firstOrNull { it.key !in placed && it.label.startsWith(n, ignoreCase = true) }
                if (hit != null) {
                    placed.add(hit.key)
                    return hit
                }
            }
            return null
        }

        // Left page: clock + search on top (3 rows), then 3 rows of apps
        val clockPage: List<Slot> = listOf(
            app("Lock"), app("GetApps"), app("Music", "Mi Music"), Folder("google", "Google"),
            app("Game Center", "Games"), app("Themes"), app("Settings"), app("YouTube"),
            app("Security"), app("Play Store"), app("Mi Browser"), app("Gallery"),
        )
        // Main page
        val mainPage: List<Slot> = listOf(
            app("File Manager", "Files"), app("Mi Home"), Folder("system", "System apps"), Folder("more", "More apps"),
            app("Facebook"), app("Xiaomi Community", "Xiaomi Commu"), app("Mi Store"), app("Lite", "Facebook Lite"),
            app("Steam"), app("Discord"), app("WhatsApp"), app("Instagram"),
            app("Kick"), app("ChatGPT"), app("Authenticator"), app("Gemini"),
            app("SoundWire"), app("MP3 Video"), app("VN"), app("AudioRelay"),
            app("YT Studio"), app("Free Fire"),
        )

        fun materialize(slots: List<Slot>): List<Item> {
            val out = ArrayList<Item>()
            for (s in slots) {
                when (s) {
                    is App -> {
                        val hit = take(s.names)
                        if (hit != null) out.add(AppItem(hit.key))
                    }
                    is Folder -> out.add(FolderItem(s.id, s.name, emptyList()))
                }
            }
            return out
        }

        val page0 = materialize(clockPage)
        val page1 = materialize(mainPage)

        // Fill the folders with everything that is left
        val google = apps.filter { it.key !in placed && it.pkg.startsWith("com.google.") }
        placed.addAll(google.map { it.key })
        val system = apps.filter { it.key !in placed && it.isSystem }
        placed.addAll(system.map { it.key })
        val more = apps.filter { it.key !in placed }
        placed.addAll(more.map { it.key })

        val contents = mapOf(
            "google" to google.map { it.key },
            "system" to system.map { it.key },
            "more" to more.map { it.key },
        )

        fun fill(items: List<Item>): List<Item> = items.mapNotNull { item ->
            if (item is FolderItem) {
                val ks = contents[item.id].orEmpty()
                if (ks.isEmpty()) null else item.copy(keys = ks)
            } else {
                item
            }
        }

        return LayoutState(
            pages = listOf(PageData(3, fill(page0)), PageData(0, fill(page1))),
            dock = dock,
        )
    }
}

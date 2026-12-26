package com.hublauncher.app

import android.content.Context

/** Saves the icon layout and the animation settings in SharedPreferences. */
class LauncherStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("hub_launcher", Context.MODE_PRIVATE)

    fun loadLayout(): LayoutState? {
        val s = prefs.getString("layout", null) ?: return null
        return parseLayout(s)
    }

    fun saveLayout(layout: LayoutState) {
        prefs.edit().putString("layout", layoutToJson(layout)).apply()
    }

    fun resetLayout() {
        prefs.edit().remove("layout").apply()
    }

    fun loadSettings(): LauncherSettings = LauncherSettings(
        animEnabled = prefs.getBoolean("anim", true),
        style = prefs.getInt("style", 0),
        rowDelayMs = prefs.getInt("delay", 80),
        replayOnResume = prefs.getBoolean("replay", true),
    )

    fun saveSettings(s: LauncherSettings) {
        prefs.edit()
            .putBoolean("anim", s.animEnabled)
            .putInt("style", s.style)
            .putInt("delay", s.rowDelayMs)
            .putBoolean("replay", s.replayOnResume)
            .apply()
    }
}

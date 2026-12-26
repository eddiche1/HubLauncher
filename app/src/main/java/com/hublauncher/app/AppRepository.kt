package com.hublauncher.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** Reads the installed apps and their icons from the system. */
class AppRepository(context: Context) {

    private val appContext = context.applicationContext
    private val pm: PackageManager = appContext.packageManager

    fun loadApps(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val result = ArrayList<AppEntry>()
        for (ri in pm.queryIntentActivities(intent, 0)) {
            val ai = ri.activityInfo ?: continue
            if (ai.packageName == appContext.packageName) continue
            val system = (ai.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            result.add(
                AppEntry(
                    key = ai.packageName + "/" + ai.name,
                    pkg = ai.packageName,
                    cls = ai.name,
                    label = ri.loadLabel(pm).toString(),
                    isSystem = system,
                ),
            )
        }
        return result.sortedBy { it.label.lowercase() }
    }

    fun loadIcon(app: AppEntry): ImageBitmap? {
        return try {
            val drawable = pm.getActivityIcon(ComponentName(app.pkg, app.cls))
            drawable.toBitmap(144, 144).asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }

    /** Phone, browser, messages, camera: the system defaults if possible, else by name. */
    fun defaultDock(apps: List<AppEntry>): List<String> {
        fun byIntent(intent: Intent): String? {
            val matches = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            for (m in matches) {
                val pkg = m.activityInfo?.packageName ?: continue
                val app = apps.firstOrNull { it.pkg == pkg }
                if (app != null) return app.key
            }
            return null
        }

        fun byLabel(vararg names: String): String? {
            for (n in names) {
                val app = apps.firstOrNull { it.label.equals(n, ignoreCase = true) }
                if (app != null) return app.key
            }
            return null
        }

        val phone = byIntent(Intent(Intent.ACTION_DIAL)) ?: byLabel("Phone", "Dialer")
        val browser = byLabel("Chrome")
            ?: byIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")))
        val sms = byIntent(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))) ?: byLabel("Messages")
        val camera = byIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) ?: byLabel("Camera")
        return listOfNotNull(phone, browser, sms, camera).distinct()
    }
}

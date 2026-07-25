package com.gestureapp

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Build
import android.os.Process
import android.widget.Toast

class AppLauncher(
    private val context: Context,
    private val vibrationManager: VibrationManager
) {

    fun launchAppByPackage(pkg: String) {
        try {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                vibrationManager.vibrate(10L)
            } else {
                Toast.makeText(context, "アプリが見つかりません", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(context, "アプリの起動に失敗しました", Toast.LENGTH_SHORT).show()
        }
    }

    fun queryShortcutsForPkg(pkg: String): List<ShortcutInfo>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return null
        return try {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            val query = LauncherApps.ShortcutQuery()
            query.setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
            )
            query.setPackage(pkg)
            launcherApps.getShortcuts(query, Process.myUserHandle())
        } catch (_: Exception) {
            null
        }
    }

    fun resolveShortcut(pkg: String, shortcutId: String): ShortcutInfo? {
        return queryShortcutsForPkg(pkg)?.find { it.id == shortcutId }
    }

    fun launchShortcut(pkg: String, shortcutId: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) {
            launchAppByPackage(pkg)
            return
        }
        try {
            val shortcuts = queryShortcutsForPkg(pkg)
            val shortcut = shortcuts?.find { it.id == shortcutId }
            if (shortcut != null) {
                val intent = shortcut.intent
                intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent != null) {
                    context.startActivity(intent)
                    vibrationManager.vibrate(10L)
                    return
                }
            }
            launchAppByPackage(pkg)
        } catch (_: Exception) {
            launchAppByPackage(pkg)
        }
    }

    fun launchAssistant() {
        try {
            val intent = Intent(Intent.ACTION_ASSIST).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallbackIntent = Intent(Intent.ACTION_SEARCH_LONG_PRESS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    "アシスタントを起動できませんでした",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun addAppToGrid(pkg: String, items: MutableList<AppGridInfo>) {
        try {
            val info = context.packageManager.getApplicationInfo(pkg, 0)
            val label = context.packageManager.getApplicationLabel(info).toString()
            val icon = context.packageManager.getApplicationIcon(info)
            items.add(AppGridInfo(pkg, label, icon))
        } catch (_: Exception) {
            items.add(
                AppGridInfo(
                    pkg, pkg,
                    android.graphics.drawable.ColorDrawable(
                        android.graphics.Color.argb(100, 100, 100, 100)
                    )
                )
            )
        }
    }
}

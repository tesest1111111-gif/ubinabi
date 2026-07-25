package com.gestureapp

import android.accessibilityservice.AccessibilityService
import android.os.Build

/**
 * Executes gesture-based actions (BACK, HOME, RECENTS, etc.)
 * by delegating to AccessibilityService's performGlobalAction.
 */
class ActionExecutor(
    private val performGlobalAction: (Int) -> Boolean,
    private val appLauncher: AppLauncher,
    private val switchToPreviousApp: () -> Unit
) {

    fun executeAction(action: ActionType, zone: TriggerZone, slotIndex: Int) {
        try {
            when (action) {
                ActionType.BACK -> performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                ActionType.HOME -> performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                ActionType.RECENT, ActionType.APP_SWITCH -> performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
                ActionType.NOTIFY -> performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                ActionType.SCREENSHOT -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
                    }
                }
                ActionType.QUICK_SETTINGS -> performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
                ActionType.LAST_APP -> switchToPreviousApp()
                ActionType.LOCK_SCREEN -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                    }
                }
                ActionType.LAUNCH_APP -> {
                    if (slotIndex == 0) {
                        // Short swipe: launch the independently configured slot 0 app
                        val pkg = zone.slot0AppPackage
                        if (pkg.isNotEmpty()) {
                            val scId = zone.slot0AppShortcutId
                            if (scId.isNotEmpty()) {
                                appLauncher.launchShortcut(pkg, scId)
                            } else {
                                appLauncher.launchAppByPackage(pkg)
                            }
                        }
                    }
                    // slotIndex == 1 (long swipe): handled by app grid mode in GestureService
                }
                ActionType.ASSISTANT -> {
                    appLauncher.launchAssistant()
                }
            }
        } catch (_: SecurityException) {
        }
    }

    fun resolveAction(zone: TriggerZone, longActionTriggered: Boolean): ActionType? {
        val actions = zone.actions
        if (actions.isEmpty()) return null
        return if (longActionTriggered) {
            actions.getOrElse(1) { actions[0] }
        } else {
            actions[0]
        }
    }
}

package com.blackai.assistant

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional, user-enabled helper for simple, visible navigation in other apps.
 * It does not inspect or transmit screen contents.
 */
class BlackAiAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        BlackAiAccessibilityBridge.service = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No background screen scraping. Commands are only executed on explicit user request.
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (BlackAiAccessibilityBridge.service === this) {
            BlackAiAccessibilityBridge.service = null
        }
        return super.onUnbind(intent)
    }

    fun performUserCommand(command: String): Boolean {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post { performUserCommand(command) }
            return true
        }
        when {
            command == "back" -> return performGlobalAction(GLOBAL_ACTION_BACK)
            command == "home" -> return performGlobalAction(GLOBAL_ACTION_HOME)
            command == "scroll_down" -> {
                val root = rootInActiveWindow ?: return false
                return scrollNode(root, AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            }
            command == "scroll_up" -> {
                val root = rootInActiveWindow ?: return false
                return scrollNode(root, AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            }
            command.startsWith("tap:") -> {
                val label = command.removePrefix("tap:").trim()
                if (label.isBlank()) return false
                val root = rootInActiveWindow ?: return false
                val matches = root.findAccessibilityNodeInfosByText(label)
                for (match in matches) {
                    var target: AccessibilityNodeInfo? = match
                    while (target != null) {
                        if (target.isClickable) return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        target = target.parent
                    }
                }
                return false
            }
            else -> return false
        }
    }

    private fun scrollNode(node: AccessibilityNodeInfo, action: Int): Boolean {
        if (node.isScrollable && node.performAction(action)) return true
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            if (scrollNode(child, action)) return true
        }
        return false
    }
}

object BlackAiAccessibilityBridge {
    @Volatile
    var service: BlackAiAccessibilityService? = null
        internal set

    fun isConnected(): Boolean = service != null

    fun execute(command: String): Boolean = service?.performUserCommand(command) ?: false
}

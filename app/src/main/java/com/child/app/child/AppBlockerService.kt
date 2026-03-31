package com.child.app.child

import android.accessibilityservice.AccessibilityService
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.child.app.utils.ContentFilter
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar

class AppBlockerService : AccessibilityService() {

    private val childId = FirebaseAuth.getInstance().currentUser?.uid
    private var childName = "Child"
    private var shouldRestrict = true // Default to true if age not given or <= 18
    private var lastAlertTime = 0L
    private var lastScanTime = 0L
    private var lastRestrictionTime = 0L
    private var lastSleepAlertTime = 0L

    private val browserPackages = listOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.duckduckgo.mobile.android",
        "com.brave.browser",
        "com.viva.browser",
        "com.android.browser",
        "com.sec.android.app.sbrowser",
        "com.samsung.android.app.sbrowser"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (childId == null) return
        
        FirebaseFirestore.getInstance().collection("users").document(childId).get()
            .addOnSuccessListener { doc ->
                childName = doc.getString("name") ?: "Child"
                val bday = doc.getString("birthday")
                if (bday != null && bday.isNotEmpty()) {
                    try {
                        val yearStr = bday.split(" ").lastOrNull()
                        if (yearStr != null) {
                            val year = yearStr.toInt()
                            val currentYear = Calendar.getInstance().get(Calendar.YEAR)
                            val age = currentYear - year
                            if (age > 18) {
                                shouldRestrict = false
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("AppBlocker", "Failed to parse birthday, defaulting to restricted", e)
                    }
                }
            }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val eventType = event.eventType
        val packageName = event.packageName?.toString() ?: return

        // 1. App Blocker & Sleep Check (Always run)
        checkIfBlocked(packageName)
        checkSleepDisturbance()

        // 2. Real-time Browser Content Scanning
        if (shouldRestrict && isBrowser(packageName)) {
            // Skip typing/focus events to avoid blocking during search suggestions
            if (eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED || 
                eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED || 
                eventType == AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED) {
                return
            }

            val now = System.currentTimeMillis()
            // Throttle scanning to maintain performance, but keep it responsive for page loads
            if (now - lastScanTime < 300) return
            
            val match = findKeywordInEvent(event)
            if (match != null) {
                enforceRestriction(packageName, match)
            }
            lastScanTime = System.currentTimeMillis()
        }
    }

    private fun findKeywordInEvent(event: AccessibilityEvent): String? {
        // First check the event's own text (fast path)
        for (t in event.text) {
            val match = findKeywordMatch(t.toString())
            if (match != null) return match
        }

        // Deep scan the active window
        val rootNode = rootInActiveWindow ?: event.source ?: return null
        val match = scanNodeForKeywords(rootNode, 0)
        rootNode.recycle()
        return match
    }

    private fun isBrowser(pkg: String): Boolean {
        val lowerPkg = pkg.lowercase()
        return browserPackages.any { lowerPkg.contains(it) } || 
               lowerPkg.contains("browser") || 
               lowerPkg.contains("search") ||
               lowerPkg == "com.android.chrome"
    }

    private fun scanNodeForKeywords(node: AccessibilityNodeInfo?, depth: Int): String? {
        if (node == null || depth > 80) return null 
        
        val viewId = node.viewIdResourceName?.lowercase() ?: ""
        val className = node.className?.toString() ?: ""
        
        // Avoid scanning the address bar/omnibox to prevent false positives from user typing
        if (viewId.contains("omnibox") || 
            viewId.contains("url_bar") || 
            viewId.contains("location_bar") ||
            viewId.contains("search_box_text") ||
            className.contains("EditText")) {
            return null
        }

        // Check Text
        node.text?.let {
            val match = findKeywordMatch(it.toString())
            if (match != null) return match
        }
        
        // Check Content Description (often used for images/links)
        node.contentDescription?.let {
            val match = findKeywordMatch(it.toString())
            if (match != null) return match
        }

        // Recursive child scan
        for (i in 0 until node.childCount) {
            val childNode = node.getChild(i) ?: continue
            val match = scanNodeForKeywords(childNode, depth + 1)
            childNode.recycle()
            if (match != null) return match
        }
        return null
    }

    private fun findKeywordMatch(text: String): String? {
        return ContentFilter.findBlockedKeyword(text)
    }

    private fun checkSleepDisturbance() {
        if (childId == null) return
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        
        if (hour >= 22 || hour < 6) {
            val now = System.currentTimeMillis()
            if (now - lastSleepAlertTime > 30 * 60 * 1000) {
                lastSleepAlertTime = now
                sendAlert("Sleep Disturbance", "$childName is using the device during restricted sleep hours (10PM - 6AM)")
            }
        }
    }

    private fun enforceRestriction(packageName: String, keyword: String) {
        val now = System.currentTimeMillis()
        if (now - lastRestrictionTime < 4000) return
        lastRestrictionTime = now

        Log.d("AppBlocker", "Blocking restricted content: $keyword in $packageName")

        // 1. Log alert to Firestore
        sendAlert("Content Blocked", "$childName searched for '$keyword'")

        // 2. Redirect the browser to the Home Page (Google) to "close" the restricted content
        try {
            val safeIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com"))
            safeIntent.setPackage(packageName)
            safeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            startActivity(safeIntent)
        } catch (e: Exception) {
            Log.e("AppBlocker", "Redirection failed, falling back to Home Action", e)
            performGlobalAction(GLOBAL_ACTION_HOME)
        }

        // 3. Show a brief overlay notification (RestrictedToastActivity)
        // Using a Handler with a delay to ensure the overlay appears AFTER the browser has finished its transition
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            val intent = Intent(this, RestrictedToastActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            intent.putExtra("keyword", keyword)
            try {
                startActivity(intent)
            } catch (e: Exception) {
                Log.e("AppBlocker", "Overlay failed", e)
            }
        }, 700) // 700ms delay to allow browser redirection to settle
    }

    private fun sendAlert(type: String, message: String) {
        if (childId == null) return
        
        val now = System.currentTimeMillis()
        
        // Global throttle for any alert to prevent rapid fire (5 seconds)
        if (now - lastAlertTime < 5000) return
        lastAlertTime = now

        val alertData = hashMapOf(
            "type" to type,
            "message" to message,
            "timestamp" to now,
            "childName" to childName
        )

        // We use a history subcollection to allow the parent to see all past alerts
        FirebaseFirestore.getInstance()
            .collection("alerts")
            .document(childId)
            .collection("history")
            .add(alertData)
            .addOnFailureListener { e ->
                Log.e("AppBlocker", "Failed to send alert to Firestore", e)
            }
            
        // Also update the main document for the "Latest Alert" view
        FirebaseFirestore.getInstance()
            .collection("alerts")
            .document(childId)
            .set(hashMapOf("latest" to alertData))
    }

    override fun onInterrupt() {}

    private fun checkIfBlocked(pkg: String) {
        val blockedApps = listOf(
            "com.instagram.android",
            "com.facebook.katana"
        )
        if (blockedApps.contains(pkg)) {
            lockApp(pkg)
        }
    }

    private fun lockApp(packageName: String) {
        val intent = Intent(
            this,
            BlockedAppActivity::class.java
        )
        intent.putExtra("packageName", packageName)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }

    fun getUsageMinutes(pkg: String): Long {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val end = System.currentTimeMillis()
        val start = end - (24 * 60 * 60 * 1000)
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
        val app = stats.firstOrNull { it.packageName == pkg }
        return (app?.totalTimeInForeground ?: 0L) / 60000
    }
}
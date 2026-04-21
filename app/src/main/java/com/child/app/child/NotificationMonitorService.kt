package com.child.app.child

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.child.app.utils.ContentFilter
import com.google.firebase.firestore.FirebaseFirestore

class NotificationMonitorService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        
        val titleBlocked = ContentFilter.findBlockedKeyword(title)
        val textBlocked = ContentFilter.findBlockedKeyword(text)
        val blockedKeyword = titleBlocked ?: textBlocked
        
        if (blockedKeyword != null) {
            com.child.app.utils.NotificationHelper.showNotification(
                this,
                "Restricted Notification",
                "A notification from $pkg was flagged as inappropriate ($blockedKeyword).",
                com.child.app.utils.NotificationHelper.CHANNEL_ID_ALERTS
            )
            
            // Also send a security alert for the parent
            sendSecurityAlert(pkg, blockedKeyword)
            
            // Only upload violating notifications to Firestore to protect privacy
            val firestore = FirebaseFirestore.getInstance()
            val prefs = com.child.app.utils.CryptoPrefs.get(this)
            val childUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid 
                ?: prefs.getString("childUid", null) 
                ?: "unknown"

            firestore.collection("notifications")
                .document(childUid)
                .collection("history")
                .add(
                    mapOf(
                        "package" to pkg,
                        "title" to title,
                        "text" to text,
                        "isInappropriate" to true,
                        "blockedKeyword" to blockedKeyword,
                        "timestamp" to System.currentTimeMillis()
                    )
                )
        }
    }

    private fun sendSecurityAlert(pkg: String, keyword: String) {
        val prefs = com.child.app.utils.CryptoPrefs.get(this)
        val childUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid 
            ?: prefs.getString("childUid", null) 
            ?: return
        
        val childName = prefs.getString("childName", "Child") ?: "Child"

        val alertData = hashMapOf(
            "type" to "Inappropriate Notification",
            "message" to "$childName received a restricted notification from $pkg (Keyword: $keyword)",
            "timestamp" to System.currentTimeMillis(),
            "severity" to "Medium"
        )

        FirebaseFirestore.getInstance()
            .collection("alerts")
            .document(childUid)
            .collection("history")
            .add(alertData)
    }
}

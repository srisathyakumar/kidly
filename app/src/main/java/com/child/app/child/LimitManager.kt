package com.child.app.child

import android.content.Context
import android.content.Intent
import com.child.app.utils.NotificationHelper
import com.google.firebase.firestore.FirebaseFirestore

class LimitManager(private val context: Context) {

    private val firestore = FirebaseFirestore.getInstance()
    private val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    fun checkLimits(usageMap: Map<String, Long>) {
        val childUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid 
            ?: prefs.getString("childUid", null) 
            ?: return


        firestore.collection("limits")
            .document(childUid)
            .get()
            .addOnSuccessListener { snapshot ->
                val dailyLimit = snapshot.getLong("dailyLimitMinutes") ?: 0
                val appLimits = snapshot.get("appLimits") as? Map<*, *> ?: emptyMap<Any, Any>()

                var totalMillis = 0L

                for ((pkg, time) in usageMap) {
                    totalMillis += time
                    val minutes = time / 60000

                    val appLimit = (appLimits[pkg] as? Number)?.toLong()
                    if (appLimit != null && appLimit > 0 && minutes >= appLimit) {
                        NotificationHelper.showNotification(
                            context,
                            "App limit reached",
                            "Time limit exceeded for $pkg",
                            NotificationHelper.CHANNEL_ID_LIMITS,
                            pkg.hashCode()
                        )
                        // Trigger restricted toast or lock if needed
                        lockApp(pkg)
                    }
                }

                val totalMinutes = totalMillis / 60000
                if (dailyLimit in 1..totalMinutes) {
                    NotificationHelper.showNotification(
                        context,
                        "Parental Control",
                        "Daily screen time limit reached",
                        NotificationHelper.CHANNEL_ID_LIMITS,
                        1001
                    )
                    lockApp("Device")
                }
            }
    }

    private fun lockApp(packageName: String) {
        val intent = Intent(context, BlockedAppActivity::class.java).apply {
            putExtra("packageName", packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

package com.child.app.child

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class UnlockReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        Log.d("UnlockReceiver", "Received: ${intent.action}")
        
        if (intent.action == Intent.ACTION_USER_PRESENT || intent.action == Intent.ACTION_BOOT_COMPLETED) {
            startMonitoringService(context)
            
            // Log the unlock event to Firestore
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null && intent.action == Intent.ACTION_USER_PRESENT) {
                FirebaseFirestore.getInstance()
                    .collection("usage_events")
                    .document(uid)
                    .collection("unlocks")
                    .add(mapOf("timestamp" to System.currentTimeMillis()))
            }
        }
    }

    private fun startMonitoringService(context: Context) {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val role = prefs.getString("user_role", null)

        if (role == "parent") {
            Log.d("UnlockReceiver", "Skipping service start: User is a parent")
            return
        }

        if (role == null) {
            Log.d("UnlockReceiver", "Skipping service start: Role not yet persisted")
            return
        }

        val serviceIntent = Intent(context, LocationService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
            Log.d("UnlockReceiver", "Monitoring service started")
        } catch (e: Exception) {
            Log.e("UnlockReceiver", "Failed to start monitoring service", e)
        }
    }
}

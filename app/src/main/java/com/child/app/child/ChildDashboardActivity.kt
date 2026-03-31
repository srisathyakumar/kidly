package com.child.app.child

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import com.child.app.BaseActivity

class ChildDashboardActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        startMonitoringService()

        setContent {
            ChildDashboardScreen(
                onNavigateToStats = {
                    vibrateSubtle()
                    startWithTransition(Intent(this, UsageStatsActivity::class.java))
                },
                onNavigateToLocation = {
                    vibrateSubtle()
                    startWithTransition(Intent(this, ChildLocationActivity::class.java))
                },
                onNavigateToChat = {
                    vibrateSubtle()
                    startWithTransition(Intent(this, ChatActivity::class.java))
                }
            )
        }
    }

    private fun startMonitoringService() {
        if (hasAllPermissions()) {
            val serviceIntent = Intent(this, LocationService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(this, serviceIntent)
            } else {
                startService(serviceIntent)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // verify pairing status as well to ensure we don't show dashboard to unpaired users
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val isPaired = prefs.getBoolean("is_paired", false)
        val hasPairingData = prefs.contains("parentUid") || prefs.contains("childUid")

        if (!isPaired && !hasPairingData) {
            startActivity(Intent(this, EnterPairCodeActivity::class.java))
            finish()
            return
        }

        if (!hasAllPermissions()) {
            startActivity(Intent(this, UsagePermissionActivity::class.java))
        }
    }

    private fun hasAllPermissions(): Boolean {
        return hasUsagePermission() && hasForegroundLocationPermission() && hasBackgroundLocationPermission()
    }

    private fun hasUsagePermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun hasForegroundLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasBackgroundLocationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}

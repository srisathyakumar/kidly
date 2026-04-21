package com.child.app.viewmodel

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.child.app.child.AdvancedRiskCalculator
import com.child.app.utils.NotificationHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class AppRisk(
    val packageName: String,
    val appName: String,
    val riskScore: Int,
    val status: String,
    val reasons: List<String>
)

data class ScanUiState(
    val isScanning: Boolean = false,
    val progress: Int = 0,
    val currentAppName: String = "",
    val risksFound: List<AppRisk> = emptyList(),
    val scanComplete: Boolean = false,
    val developerOptionsEnabled: Boolean = false
)

class MaliciousAppViewModel : ViewModel() {
    var uiState by mutableStateOf(ScanUiState())
        private set

    fun checkDeveloperOptions(context: Context) {
        val enabled = android.provider.Settings.Global.getInt(
            context.contentResolver,
            android.provider.Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0
        ) != 0
        uiState = uiState.copy(developerOptionsEnabled = enabled)
    }

    fun startScan(context: Context) {
        if (uiState.isScanning) return
        
        uiState = uiState.copy(
            isScanning = true,
            progress = 0,
            risksFound = emptyList(),
            scanComplete = false
        )

        viewModelScope.launch {
            val pm = context.packageManager
            val userApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            
            val total = userApps.size
            userApps.forEachIndexed { index, app ->
                val appName = pm.getApplicationLabel(app).toString()
                uiState = uiState.copy(
                    currentAppName = appName,
                    progress = ((index + 1).toFloat() / total * 100).toInt()
                )

                val risk = analyzeApp(context, app)
                if (risk != null) {
                    uiState = uiState.copy(risksFound = uiState.risksFound + risk)
                }
                
                delay(50) // Simulate scanning effort for UI smoothness
            }

            uiState = uiState.copy(isScanning = false, scanComplete = true)
            if (uiState.risksFound.isNotEmpty()) {
                notifyParent(context)
            }
        }
    }

    private fun analyzeApp(context: Context, app: ApplicationInfo): AppRisk? {
        val pm = context.packageManager
        var installer: String? = null
        var permissions: Array<String>? = null
        
        try {
            installer = if (Build.VERSION.SDK_INT >= 30) {
                pm.getInstallSourceInfo(app.packageName).installingPackageName
            } else {
                pm.getInstallerPackageName(app.packageName)
            }
            val pkgInfo = pm.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            permissions = pkgInfo.requestedPermissions
        } catch (e: Exception) {}

        val result = AdvancedRiskCalculator.analyze(permissions, installer, app.packageName)
        
        if (result.extraRisk >= 45) {
            return AppRisk(
                packageName = app.packageName,
                appName = pm.getApplicationLabel(app).toString(),
                riskScore = result.extraRisk,
                status = if (result.extraRisk >= 75) "MALICIOUS" else "SUSPICIOUS",
                reasons = result.reasons
            )
        }
        return null
    }

    private fun notifyParent(context: Context) {
        val count = uiState.risksFound.size
        val message = "Found $count security threats on child's device."
        
        val alertData = hashMapOf(
            "type" to "Security Threat",
            "message" to message,
            "timestamp" to System.currentTimeMillis(),
            "severity" to if (uiState.risksFound.any { it.status == "MALICIOUS" }) "High" else "Medium"
        )

        val user = FirebaseAuth.getInstance().currentUser
        user?.let {
            FirebaseFirestore.getInstance().collection("alerts").document(it.uid)
                .collection("history").add(alertData)
        }

        NotificationHelper.showNotification(context, "Security Alert", message, NotificationHelper.CHANNEL_ID_ALERTS, 1002)
    }
}

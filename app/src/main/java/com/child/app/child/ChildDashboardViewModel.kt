package com.child.app.child

import android.app.Application
import android.util.Log
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import com.child.app.child.analysis.BehaviourAnalyzer
import com.child.app.child.analysis.GamingAnalyzer
import com.child.app.child.analysis.SleepAnalyzer
import com.child.app.child.analysis.SocialMediaAnalyzer
import com.child.app.utils.NetworkMonitor
import kotlinx.coroutines.flow.collectLatest

class ChildDashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val networkMonitor = NetworkMonitor(application)
    val isOffline = mutableStateOf(false)

    val userName = mutableStateOf("User")
    val avatarLetter = mutableStateOf("U")
    val avatarColor = mutableStateOf(androidx.compose.ui.graphics.Color(0xFF1D1B20))
    val profileImageUrl = mutableStateOf<String?>(null)
    
    val screenTimeToday = mutableStateOf("0 min")
    val screenTimeComparison = mutableStateOf("Calculating...")
    val lastUpdated = mutableStateOf("Last updated: --:--")
    
    val hourlyUsage = mutableStateListOf<Float>()
    val topAppsUsage = mutableStateListOf<AppUsage>()

    val selectedTab = mutableStateOf("DAY")

    // ── Additional Stats state ───────────────────────────────────────────────
    val sleepDisturbances = mutableIntStateOf(0)
    val sleepHourlyUsage = mutableStateListOf<Float>()
    val behaviourAlerts = mutableIntStateOf(0)
    
    val safetyScore = mutableIntStateOf(100)
    val safetyStatus = mutableStateOf("Healthy")
    val isHighlyAtRisk = mutableStateOf(false)

    // ── App Analysis Card state ──────────────────────────────────────────────
    /** Filter for the App Analysis card: "WEEK", or "MONTH" */
    val analysisFilter = mutableStateOf("WEEK")

    /** Category → total milliseconds snapshot for the donut chart */
    val categoryUsageMap = mutableStateOf<Map<String, Long>>(emptyMap())

    /** Ordered list of AppAnalysisEntry for the per-app rows */
    val analysisEntries = mutableStateListOf<AppAnalysisEntry>()
    
    data class AppUsage(val packageName: String, val minutes: Float, val icon: android.graphics.drawable.Drawable?)

    init {
        observeNetwork()
        loadProfile()
        startUsageUpdates()
    }

    private fun observeNetwork() {
        viewModelScope.launch {
            networkMonitor.isOnline.collectLatest { isOnline ->
                val wasOffline = isOffline.value
                isOffline.value = !isOnline
                if (isOnline) {
                    // Refresh profile when back online to ensure data freshness
                    loadProfile()
                    if (wasOffline) {
                        com.child.app.utils.NotificationHelper.showNotification(
                            getApplication(),
                            "Network Restored",
                            "The device is now back online and syncing."
                        )
                    }
                } else {
                    com.child.app.utils.NotificationHelper.showNotification(
                        getApplication(),
                        "Device Offline",
                        "Internet connection lost. Usage data will sync once reconnected."
                    )
                }
            }
        }
    }

    private fun loadProfile() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseFirestore.getInstance().collection("users").document(uid)
            .addSnapshotListener { doc, error ->
                if (error != null) {
                    Log.e("DashboardViewModel", "Profile sync failed", error)
                    return@addSnapshotListener
                }
                
                doc?.let { d ->
                    val name = d.getString("name") ?: d.getString("email")?.split("@")?.get(0) ?: "User"
                    userName.value = name
                    avatarLetter.value = name.take(1).uppercase()
                    profileImageUrl.value = d.getString("profileImage")
                }
            }
    }

    private fun startUsageUpdates() {
        viewModelScope.launch {
            while (true) {
                updateAndSyncUsage()
                delay(15000) // Sync every 15 seconds
            }
        }
    }

    fun onTabSelected(tab: String) {
        selectedTab.value = tab
        updateAndSyncUsage()
    }

    /** Called when the user taps DAY / WEEK / MONTH on the App Analysis card */
    fun onAnalysisFilterSelected(filter: String) {
        analysisFilter.value = filter
        updateAndSyncUsage()
    }

    fun sendSOS() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val alert = mapOf(
            "type" to "SOS",
            "message" to "SOS! Your child needs help!",
            "timestamp" to System.currentTimeMillis(),
            "severity" to "Critical"
        )
        FirebaseFirestore.getInstance().collection("alerts").document(uid)
            .collection("history").add(alert)
            .addOnSuccessListener {
                com.child.app.utils.NotificationHelper.showNotification(
                    getApplication(),
                    "SOS Sent",
                    "Your parent has been notified."
                )
            }
    }

    private fun updateAndSyncUsage() {
        val context = getApplication<Application>()
        val pm = context.packageManager
        
        // 1. Fetch main Stats Card data (Always TODAY now)
        val mainUsageDataResource = UsageHelper.getTodayUsageData(context)
        
        val totalMinutes = mainUsageDataResource.totalMs / 60000
        screenTimeToday.value = if (totalMinutes >= 60) "${totalMinutes / 60} h ${totalMinutes % 60} m" else "$totalMinutes min"
        
        // Calculate comparison
        val yesterdayData = UsageHelper.getYesterdayUsageData(context)
        val diffMs = mainUsageDataResource.totalMs - yesterdayData.totalMs
        val diffMin = kotlin.math.abs(diffMs / 60000)
        val diffStr = if (diffMin >= 60) "${diffMin / 60} h ${diffMin % 60} m" else "$diffMin m"
        
        val percent = if (yesterdayData.totalMs > 0) {
            (kotlin.math.abs(diffMs).toDouble() / yesterdayData.totalMs * 100).toInt()
        } else 0
        
        val arrow = if (diffMs >= 0) "↑" else "↓"
        val label = if (diffMs >= 0) "more than yesterday" else "less than yesterday"
        
        val prevMs = yesterdayData.totalMs
        val ph = prevMs / 3_600_000L
        val pmins = (prevMs % 3_600_000L) / 60_000L
        val prevStr = if (ph > 0) "${ph} h ${pmins} m" else "${pmins} m"

        screenTimeComparison.value = if (yesterdayData.totalMs > 0) {
            "$arrow $percent% ($prevStr) $label"
        } else {
            "No data for yesterday"
        }

        lastUpdated.value = "Last updated: " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        
        hourlyUsage.clear()
        hourlyUsage.addAll(mainUsageDataResource.bucketUsage.toList())

        // Top apps for the MAIN Stats Card (always based on today's data)
        val statsCardApps = mainUsageDataResource.appUsageMap.entries.sortedByDescending { it.value }.take(6)
        topAppsUsage.clear()
        for (entry in statsCardApps) {
            val icon = try { pm.getApplicationIcon(entry.key) } catch (_: Exception) { null }
            topAppsUsage.add(AppUsage(entry.key, entry.value / 60000f, icon))
        }

        // 2. Fetch App Analysis Card data (can be different filter: WEEK/MONTH)
        val analysisDataResource = when (analysisFilter.value) {
            "WEEK" -> UsageHelper.getWeeklyUsageData(context)
            "MONTH" -> UsageHelper.getMonthlyUsageData(context)
            else -> UsageHelper.getWeeklyUsageData(context)
        }

        // Populate analysisEntries for the App Analysis Card rows
        val sortedAnalysisApps = analysisDataResource.appUsageMap.entries.sortedByDescending { it.value }.take(10)
        analysisEntries.clear()
        for (entry in sortedAnalysisApps) {
            val appLabel = try {
                val appInfo = pm.getApplicationInfo(entry.key, 0)
                pm.getApplicationLabel(appInfo).toString()
            } catch (_: Exception) { entry.key }
            val icon = try { pm.getApplicationIcon(entry.key) } catch (_: Exception) { null }
            analysisEntries.add(AppAnalysisEntry(entry.key, appLabel, icon, entry.value))
        }

        // Remap categories
        categoryUsageMap.value = mapOf(
            "Gaming"        to (analysisDataResource.categoryUsage["Games"] ?: 0L),
            "Social Media"  to (analysisDataResource.categoryUsage["Social Media"] ?: 0L),
            "Entertainment" to (analysisDataResource.categoryUsage["Entertainment"] ?: 0L),
            "Productivity"  to (analysisDataResource.categoryUsage["Productivity"] ?: 0L),
            "Others"        to (analysisDataResource.categoryUsage["Others"] ?: 0L)
        )

        // 3. Analysis and Safety Score (based on Today's data for consistency)
        val todayData = if (selectedTab.value == "DAY") mainUsageDataResource else UsageHelper.getTodayUsageData(context)
        
        // Sleep disturbances (based on 24h today data)
        val todayBuckets = todayData.bucketUsage
        sleepHourlyUsage.clear()
        sleepHourlyUsage.addAll(todayBuckets.toList())
        
        var disturbances = 0
        if (todayBuckets.size >= 24) {
            for (i in 0..5) { if (todayBuckets[i] > 0) disturbances++ }
            for (i in 22..23) { if (todayBuckets[i] > 0) disturbances++ }
        }
        sleepDisturbances.intValue = disturbances

        // Risk detection
        val gamingRisk = GamingAnalyzer.detectRisk(todayData.categoryUsage["Games"]?.div(60000) ?: 0L)
        val socialRisk = SocialMediaAnalyzer.detectRisk(
            todayData.categoryUsage["Social Media"]?.div(60000) ?: 0L,
            todayData.totalMs / 60000
        )
        val sleepRisk = SleepAnalyzer.getSleepRisk(disturbances)

        val scoreStatus = BehaviourAnalyzer.calculateScore(gamingRisk, socialRisk, sleepRisk)
        safetyStatus.value = scoreStatus
        
        // Map status to a numeric score for the UI gauge
        safetyScore.intValue = when (scoreStatus) {
            "Healthy" -> 95
            "Moderate" -> 65
            "High Risk" -> 35
            else -> 100
        }
        isHighlyAtRisk.value = scoreStatus == "High Risk"

        // Mock behaviour alerts based on risks
        behaviourAlerts.intValue = if (isHighlyAtRisk.value) 2 else if (scoreStatus == "Moderate") 1 else 0

        // 4. Sync to Firestore (Daily snapshot info)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val syncData = mapOf(
            "totalTime" to todayData.totalMs,
            "safetyScore" to safetyScore.intValue,
            "safetyStatus" to scoreStatus,
            "lastUpdated" to System.currentTimeMillis()
        )
        FirebaseFirestore.getInstance().collection("usage").document(uid).set(syncData)
    }
}

package com.child.app.child

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import com.child.app.child.analysis.BehaviourAnalyzer
import com.child.app.child.analysis.GamingAnalyzer
import com.child.app.child.analysis.SleepAnalyzer
import com.child.app.child.analysis.SocialMediaAnalyzer
import com.child.app.utils.NetworkMonitor
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs

open class ChildDashboardViewModel(application: Application) : AndroidViewModel(application), DashboardViewModel {

    private val networkMonitor = NetworkMonitor(application)
    override val isOffline = mutableStateOf(false)

    override val userName = mutableStateOf("User")
    override val avatarLetter = mutableStateOf("U")
    override val avatarColor = mutableStateOf(androidx.compose.ui.graphics.Color(0xFF1D1B20))
    override val profileImageUrl = mutableStateOf<String?>(null)

    override val screenTimeToday = mutableStateOf("0 min")
    override val lastUpdated = mutableStateOf("Last updated: --:--")
    override val comparisonText = mutableStateOf("Calculating...")

    override val hourlyUsage = mutableStateListOf<Float>()
    override val topAppsUsage = mutableStateListOf<AppUsage>()

    override val selectedTab = mutableStateOf("DAY")

    // ── Additional Stats state ───────────────────────────────────────────────
    override val sleepDisturbances = mutableIntStateOf(0)
    override val sleepHourlyUsage = mutableStateListOf<Float>()
    override val sleepGraphPoints = mutableStateListOf<SleepGraphPoint>()
    override val sleepCurrentStage = mutableStateOf("--")
    override val isMoving = mutableStateOf(false)
    override val lightLevel = mutableStateOf(0f)
    override val behaviourAlerts = mutableIntStateOf(0)
    
    override val safetyScore = mutableIntStateOf(100)
    override val safetyStatus = mutableStateOf("Healthy")
    override val isHighlyAtRisk = mutableStateOf(false)

    // ── App Analysis Card state ──────────────────────────────────────────────
    /** Filter for the App Analysis card: "DAY", "WEEK", or "MONTH" */
    override val analysisFilter = mutableStateOf("WEEK")

    /** Category → total milliseconds snapshot for the donut chart */
    override val categoryUsageMap = mutableStateOf<Map<String, Long>>(emptyMap())

    /** Ordered list of AppAnalysisEntry for the per-app rows */
    override val analysisEntries = mutableStateListOf<AppAnalysisEntry>()

    override val analysisTotalTime = mutableStateOf("0h 0m")
    override val analysisTotalMs = mutableStateOf(0L)
    override val analysisComparison = mutableStateOf("Calculating...")
    override val analysisLastUpdated = mutableStateOf("Last updated: --:--")

    data class AppUsage(val packageName: String, val minutes: Float, val icon: android.graphics.drawable.Drawable?)

    init {
        initialize()
    }

    // ── Sleep BroadcastReceiver ──────────────────────────────────────────────
    private val sleepReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val score        = intent.getFloatExtra(SleepTrackingService.EXTRA_SLEEP_SCORE, 0f)
            val stage        = intent.getStringExtra(SleepTrackingService.EXTRA_SLEEP_STAGE) ?: "--"
            val disturbance  = intent.getBooleanExtra(SleepTrackingService.EXTRA_IS_DISTURBANCE, false)
            val ts           = intent.getLongExtra(SleepTrackingService.EXTRA_TIMESTAMP, System.currentTimeMillis())

            sleepCurrentStage.value = stage
            sleepGraphPoints.add(SleepGraphPoint(ts, score, disturbance))
            // Keep at most 200 points (100 minutes at 30s intervals)
            if (sleepGraphPoints.size > 200) sleepGraphPoints.removeAt(0)
            if (disturbance) sleepDisturbances.intValue++
        }
    }

    open fun initialize() {
        observeNetwork()
        loadProfile()
        startUsageUpdates()
        registerSleepReceiver()
        seedDemoSleepData()
    }

    private fun registerSleepReceiver() {
        val filter = IntentFilter(SleepTrackingService.ACTION_SLEEP_UPDATE)
        ContextCompat.registerReceiver(
            getApplication(),
            sleepReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onCleared() {
        try { getApplication<Application>().unregisterReceiver(sleepReceiver) } catch (_: Exception) {}
        super.onCleared()
    }

    /**
     * Populates a realistic 24-hour demo so the graph looks great on first launch
     * before real sensor data arrives.
     */
    private fun seedDemoSleepData() {
        if (sleepGraphPoints.isNotEmpty()) return
        val base = System.currentTimeMillis() - 20 * 3_600_000L // 20 hours ago
        val demo = listOf(
            // 16:00 awake, winding down
            87f, 72f, 55f, 38f, 22f, 12f,
            // ~19:00 falling asleep
            28f, 50f, 72f, 88f, 93f, 95f,
            // Deep sleep plateau
            94f, 93f, 95f, 92f, 94f, 91f, 93f, 92f, 90f, 91f, 92f, 90f,
            // ~07:00 lighter
            82f, 75f, 65f, 55f,
            // ~09:00 disturbance
            38f, 22f, 15f,
            // mini-nap
            48f, 62f, 58f,
            // ~13:00 current
            35f
        )
        val tempList = mutableListOf<SleepGraphPoint>()
        demo.forEachIndexed { i, score ->
            val isDisturbance = score < 20f && i > 0 && demo[i - 1] >= 20f
            tempList.add(
                SleepGraphPoint(
                    timestamp = base + i * 30 * 60_000L,
                    score = score,
                    isDisturbance = isDisturbance
                )
            )
        }
        sleepGraphPoints.addAll(tempList)
        sleepCurrentStage.value = "Light Sleep"
    }

    protected fun observeNetwork() {
        viewModelScope.launch {
            networkMonitor.isOnline.collectLatest { isOnline ->
                isOffline.value = !isOnline
                if (isOnline) {
                    // Refresh profile when back online to ensure data freshness
                    loadProfile()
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
            // Add a short delay on the first launch so that Jetpack Compose can finish
            // measuring and laying out the UI on the Main Thread without CPU contention
            // from heavy UsageStatsManager queries running in the background.
            delay(800)
            while (true) {
                updateAndSyncUsage()
                delay(15000) // Sync every 15 seconds
            }
        }
    }

    override fun onTabSelected(tab: String) {
        selectedTab.value = tab
        updateAndSyncUsage()
    }

    /** Called when the user taps DAY / WEEK / MONTH on the App Analysis card */
    override fun onAnalysisFilterSelected(filter: String) {
        analysisFilter.value = filter
        updateAndSyncUsage()
    }

    private var lastExtendedRefreshTime = 0L
    private val extendedRefreshInterval = 30 * 60 * 1000L // 30 minutes

    private var cachedWeeklyData: UsageHelper.PeriodicUsageData? = null
    private var cachedMonthlyData: UsageHelper.PeriodicUsageData? = null
    private var cachedComparisonData = mutableMapOf<String, Long>()

    private val labelCache = mutableMapOf<String, String>()
    private val iconCache = mutableMapOf<String, android.graphics.drawable.Drawable?>()
    private var cachedYesterdayData: UsageHelper.PeriodicUsageData? = null
    private var lastYesterdayRefreshDate: String = ""

    override fun updateAndSyncUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            val pm = context.packageManager
            val now = System.currentTimeMillis()
            val todayDateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now))
            
            // 1. Fetch Today's data (Lightweight, needed for main stats and safety score)
            val todayData = UsageHelper.getTodayUsageData(context)
            
            // 2. Extended data (Weekly/Monthly/Comparison) - Only refresh if needed
            val forceExtendedRefresh = now - lastExtendedRefreshTime > extendedRefreshInterval
            
            val currentTab = selectedTab.value
            val currentAnalysisFilter = analysisFilter.value

            if (forceExtendedRefresh || cachedWeeklyData == null) {
                cachedWeeklyData = UsageHelper.getWeeklyUsageData(context)
                lastExtendedRefreshTime = now
            }
            
            if (currentAnalysisFilter == "MONTH" && (forceExtendedRefresh || cachedMonthlyData == null)) {
                cachedMonthlyData = UsageHelper.getMonthlyUsageData(context)
            }

            // Cache yesterday's data until the day changes
            if (cachedYesterdayData == null || lastYesterdayRefreshDate != todayDateStr) {
                cachedYesterdayData = UsageHelper.getYesterdayUsageData(context)
                lastYesterdayRefreshDate = todayDateStr
            }
            val yesterdayData = cachedYesterdayData!!

            // 3. Prepare Stats Card data
            val mainUsageDataResource = if (currentTab == "DAY") todayData else cachedWeeklyData!!
            
            val totalMinutes = mainUsageDataResource.totalMs / 60000
            val screenTimeStr = if (totalMinutes >= 60) "${totalMinutes / 60} h ${totalMinutes % 60} m" else "$totalMinutes min"
            val lastUpdatedStr = "Last updated: " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            
            // 4. Prepare App Analysis Card data
            val analysisDataResource = when (currentAnalysisFilter) {
                "WEEK" -> cachedWeeklyData!!
                "MONTH" -> cachedMonthlyData ?: UsageHelper.getMonthlyUsageData(context).also { cachedMonthlyData = it }
                else -> todayData
            }

            val analysisMins = analysisDataResource.totalMs / 60000
            val analysisTotalTimeStr = if (analysisMins >= 60) "${analysisMins / 60}h ${analysisMins % 60}m" else "${analysisMins}m"
            val analysisTotalMsVal = analysisDataResource.totalMs
            val analysisLastUpdatedStr = "Last updated: " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

            // Comparison for analysis card (Cache it)
            val comparisonCacheKey = currentAnalysisFilter
            if (forceExtendedRefresh || !cachedComparisonData.containsKey(comparisonCacheKey)) {
                val compMins = if (currentAnalysisFilter == "WEEK") {
                    val calendar = Calendar.getInstance()
                    calendar.add(Calendar.WEEK_OF_YEAR, -1)
                    calendar.set(Calendar.DAY_OF_WEEK, calendar.firstDayOfWeek)
                    calendar.set(Calendar.HOUR_OF_DAY, 0)
                    val startOfLastWeek = calendar.timeInMillis
                    val endOfLastWeek = startOfLastWeek + (7 * 86400000L) - 1
                    UsageHelper.getUsageDataForRange(context, startOfLastWeek, endOfLastWeek, 7, 86400000L).totalMs / 60000
                } else {
                    val calendar = Calendar.getInstance()
                    calendar.add(Calendar.MONTH, -1)
                    calendar.set(Calendar.DAY_OF_MONTH, 1)
                    calendar.set(Calendar.HOUR_OF_DAY, 0)
                    val startOfLastMonth = calendar.timeInMillis
                    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                    val endOfLastMonth = startOfLastMonth + (daysInMonth.toLong() * 86400000L) - 1
                    UsageHelper.getUsageDataForRange(context, startOfLastMonth, endOfLastMonth, daysInMonth, 86400000L).totalMs / 60000
                }
                cachedComparisonData[comparisonCacheKey] = compMins
            }
            
            val comparisonMins = cachedComparisonData[comparisonCacheKey] ?: 0L
            val diff = abs(analysisMins - comparisonMins)
            val diffText = if (diff >= 60) "${diff / 60}h ${diff % 60}m" else "${diff}m"
            val filterName = if (currentAnalysisFilter == "WEEK") "last week" else "last month"
            val analysisComparisonStr = when {
                analysisMins > comparisonMins -> "$diffText more than $filterName"
                analysisMins < comparisonMins -> "$diffText less than $filterName"
                else -> "Same as $filterName"
            }

            // Prepare Top Apps list
            val sortedAnalysisApps = analysisDataResource.appUsageMap.entries.sortedByDescending { it.value }.take(10)
            val newAnalysisEntries = sortedAnalysisApps.map { entry ->
                val appLabel = labelCache.getOrPut(entry.key) {
                    try {
                        val appInfo = pm.getApplicationInfo(entry.key, 0)
                        pm.getApplicationLabel(appInfo).toString()
                    } catch (_: Exception) { entry.key }
                }
                val icon = iconCache.getOrPut(entry.key) {
                    try { pm.getApplicationIcon(entry.key) } catch (_: Exception) { null }
                }
                AppAnalysisEntry(entry.key, appLabel, icon, entry.value)
            }

            val mainSortedApps = mainUsageDataResource.appUsageMap.entries.sortedByDescending { it.value }.take(6)
            val newTopAppsUsage = mainSortedApps.map { entry ->
                val icon = iconCache.getOrPut(entry.key) {
                    try { pm.getApplicationIcon(entry.key) } catch (_: Exception) { null }
                }
                val minutes = entry.value / 60000f
                AppUsage(entry.key, minutes, icon)
            }

            val newCategoryUsageMap = mapOf(
                "Gaming"        to (analysisDataResource.categoryUsage["Games"] ?: 0L),
                "Social Media"  to (analysisDataResource.categoryUsage["Social Media"] ?: 0L),
                "Entertainment" to (analysisDataResource.categoryUsage["Entertainment"] ?: 0L),
                "Productivity"  to (analysisDataResource.categoryUsage["Productivity"] ?: 0L),
                "Others"        to (analysisDataResource.categoryUsage["Others"] ?: 0L)
            )

            // 5. Comparison and Safety Score
            val yesterdayMinutes = yesterdayData.totalMs / 60000
            val todayMinutes = todayData.totalMs / 60000
            
            fun formatTime(minutes: Long): String {
                val h = minutes / 60
                val m = minutes % 60
                return when {
                    h > 0 && m > 0 -> "${h}h ${m}m"
                    h > 0 -> "${h}h"
                    else -> "$m min"
                }
            }

            val comparisonTextStr = when {
                todayMinutes > yesterdayMinutes -> "${formatTime(todayMinutes - yesterdayMinutes)} more than yesterday"
                todayMinutes < yesterdayMinutes -> "${formatTime(yesterdayMinutes - todayMinutes)} less than yesterday"
                else -> "Same as yesterday"
            }

            // Sleep session disturbances
            val calendar = Calendar.getInstance()
            calendar.timeInMillis = now
            val hour = calendar.get(Calendar.HOUR_OF_DAY)

            val startTs = Calendar.getInstance().apply {
                timeInMillis = now
                if (hour < 8) add(Calendar.DAY_OF_YEAR, -1)
                set(Calendar.HOUR_OF_DAY, 20)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val endTs = startTs + 12 * 3600000L

            val sessionDisturbances = sleepGraphPoints.count { it.timestamp in startTs..endTs && it.isDisturbance }

            val gamingRisk = GamingAnalyzer.detectRisk(todayData.categoryUsage["Games"]?.div(60000) ?: 0L)
            val socialRisk = SocialMediaAnalyzer.detectRisk(
                todayData.categoryUsage["Social Media"]?.div(60000) ?: 0L,
                todayData.totalMs / 60000
            )
            val sleepRisk = SleepAnalyzer.getSleepRisk(sessionDisturbances)

            val scoreStatus = BehaviourAnalyzer.calculateScore(gamingRisk, socialRisk, sleepRisk)
            val newSafetyScore = when (scoreStatus) {
                "Healthy" -> 95
                "Moderate" -> 65
                "High Risk" -> 35
                else -> 100
            }

            // Update UI State on Main Thread (Surgically)
            withContext(Dispatchers.Main) {
                if (screenTimeToday.value != screenTimeStr) screenTimeToday.value = screenTimeStr
                if (lastUpdated.value != lastUpdatedStr) lastUpdated.value = lastUpdatedStr
                if (comparisonText.value != comparisonTextStr) comparisonText.value = comparisonTextStr
                
                val newBuckets = mainUsageDataResource.bucketUsage.toList()
                if (hourlyUsage.toList() != newBuckets) {
                    hourlyUsage.clear()
                    hourlyUsage.addAll(newBuckets)
                }

                if (analysisTotalTime.value != analysisTotalTimeStr) analysisTotalTime.value = analysisTotalTimeStr
                if (analysisTotalMs.value != analysisTotalMsVal) analysisTotalMs.value = analysisTotalMsVal
                if (analysisLastUpdated.value != analysisLastUpdatedStr) analysisLastUpdated.value = analysisLastUpdatedStr
                if (analysisComparison.value != analysisComparisonStr) analysisComparison.value = analysisComparisonStr

                // Compare analysis entries (ignoring Drawable reference if needed, but AppAnalysisEntry is a data class)
                if (analysisEntries.toList() != newAnalysisEntries) {
                    analysisEntries.clear()
                    analysisEntries.addAll(newAnalysisEntries)
                }

                if (topAppsUsage.toList() != newTopAppsUsage) {
                    topAppsUsage.clear()
                    topAppsUsage.addAll(newTopAppsUsage)
                }

                if (categoryUsageMap.value != newCategoryUsageMap) categoryUsageMap.value = newCategoryUsageMap
                
                val todayBuckets = todayData.bucketUsage.toList()
                if (sleepHourlyUsage.toList() != todayBuckets) {
                    sleepHourlyUsage.clear()
                    sleepHourlyUsage.addAll(todayBuckets)
                }
                
                if (sleepDisturbances.intValue != sessionDisturbances) sleepDisturbances.intValue = sessionDisturbances
                if (safetyStatus.value != scoreStatus) safetyStatus.value = scoreStatus
                if (safetyScore.intValue != newSafetyScore) safetyScore.intValue = newSafetyScore
                if (isHighlyAtRisk.value != (scoreStatus == "High Risk")) isHighlyAtRisk.value = scoreStatus == "High Risk"
                
                val newAlerts = if (isHighlyAtRisk.value) 2 else if (scoreStatus == "Moderate") 1 else 0
                if (behaviourAlerts.intValue != newAlerts) behaviourAlerts.intValue = newAlerts
            }

            // Sync to Firestore
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@launch
            val syncData = mapOf(
                "totalTime" to todayData.totalMs,
                "safetyScore" to newSafetyScore,
                "safetyStatus" to scoreStatus,
                "lastUpdated" to System.currentTimeMillis()
            )
            FirebaseFirestore.getInstance().collection("usage").document(uid).set(syncData)
        }
    }
}

package com.child.app.child

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

class MockDashboardViewModel : DashboardViewModel {
    override val isOffline = mutableStateOf(false)
    override val userName = mutableStateOf("Alex")
    override val avatarLetter = mutableStateOf("A")
    override val avatarColor = mutableStateOf(Color(0xFF6200EE))
    override val profileImageUrl = mutableStateOf<String?>(null)
    
    override val screenTimeToday = mutableStateOf("2 h 45 m")
    override val lastUpdated = mutableStateOf("Last updated: 10:30")
    override val comparisonText = mutableStateOf("4 h 35 m less than yesterday")
    
    override val hourlyUsage = mutableStateListOf<Float>(
        5f, 20f, 55f, 35f, 12f, 8f, 4f, 0f, 0f, 15f, 48f, 65f, 55f, 42f, 30f, 22f, 12f, 6f, 2f, 0f, 0f, 0f, 0f, 0f
    )
    override val topAppsUsage = mutableStateListOf<ChildDashboardViewModel.AppUsage>(
        ChildDashboardViewModel.AppUsage("com.google.android.youtube", 55f, null),
        ChildDashboardViewModel.AppUsage("com.google.android.apps.photos", 18f, null),
        ChildDashboardViewModel.AppUsage("com.example.k", 15f, null),
        ChildDashboardViewModel.AppUsage("com.example.my", 8f, null),
        ChildDashboardViewModel.AppUsage("com.microsoft.bing", 8f, null),
        ChildDashboardViewModel.AppUsage("com.google.android.apps.walletnfcrel", 2f, null)
    )

    override val selectedTab = mutableStateOf("DAY")

    override val sleepDisturbances = mutableStateOf(1)
    override val sleepHourlyUsage = mutableStateListOf<Float>()
    override val sleepCurrentStage = mutableStateOf("Light Sleep")
    override val isMoving = mutableStateOf(false)
    override val lightLevel = mutableStateOf(0f)
    override val sleepGraphPoints = mutableStateListOf<SleepGraphPoint>().also { list ->
        val now = System.currentTimeMillis()
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            if (get(java.util.Calendar.HOUR_OF_DAY) < 20) add(java.util.Calendar.DAY_OF_YEAR, -1)
            set(java.util.Calendar.HOUR_OF_DAY, 20)
            set(java.util.Calendar.MINUTE, 0)
        }
        val startTime = calendar.timeInMillis
        val scores = listOf(87f,72f,55f,38f,22f,12f,28f,50f,72f,88f,93f,95f,94f,93f,95f,92f,94f,91f,93f,92f,90f,91f,92f,90f,82f,75f,65f,55f,38f,22f,15f,48f,62f,58f,35f)
        scores.forEachIndexed { i, score ->
            list.add(SleepGraphPoint(startTime + i * 30 * 60_000L, score, score < 20f))
        }
    }
    override val behaviourAlerts = mutableStateOf(0)
    
    override val safetyScore = mutableStateOf(85)
    override val safetyStatus = mutableStateOf("Healthy")
    override val isHighlyAtRisk = mutableStateOf(false)

    override val analysisFilter = mutableStateOf("WEEK")
    override val categoryUsageMap = mutableStateOf<Map<String, Long>>(
        mapOf("Gaming" to 3600000L, "Social Media" to 5400000L, "Entertainment" to 2700000L)
    )
    override val analysisEntries = mutableStateListOf<AppAnalysisEntry>(
        AppAnalysisEntry("com.android.chrome", "Chrome", null, 120 * 60000L),
        AppAnalysisEntry("com.instagram.android", "Instagram", null, 90 * 60000L),
        AppAnalysisEntry("com.google.android.youtube", "YouTube", null, 60 * 60000L),
        AppAnalysisEntry("com.whatsapp", "WhatsApp", null, 30 * 60000L)
    )
    override val analysisTotalTime = mutableStateOf("5h 30m")
    override val analysisTotalMs = mutableStateOf(330 * 60000L)
    override val analysisComparison = mutableStateOf("1h 20m more than last week")
    override val analysisLastUpdated = mutableStateOf("Last updated: 10:30")
    
    override fun onTabSelected(tab: String) { selectedTab.value = tab }
    override fun onAnalysisFilterSelected(filter: String) { analysisFilter.value = filter }
    override fun updateAndSyncUsage() {}
}

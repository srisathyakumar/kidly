package com.child.app.child

import android.graphics.drawable.Drawable
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.Color

/** Lightweight data point for the sleep graph (timestamp millis + 0–100 quality score + disturbance flag). */
data class SleepGraphPoint(val timestamp: Long, val score: Float, val isDisturbance: Boolean = false)

/** Data for the App Analysis rows */
data class AppAnalysisEntry(
    val packageName: String,
    val appLabel: String,
    val icon: Drawable?,
    val totalMs: Long
)

interface DashboardViewModel {
    val isOffline: State<Boolean>
    val userName: State<String>
    val avatarLetter: State<String>
    val avatarColor: State<Color>
    val profileImageUrl: State<String?>
    
    val screenTimeToday: State<String>
    val lastUpdated: State<String>
    val comparisonText: State<String>
    
    val hourlyUsage: SnapshotStateList<Float>
    val topAppsUsage: SnapshotStateList<ChildDashboardViewModel.AppUsage>

    val selectedTab: State<String>

    val sleepDisturbances: State<Int>
    val sleepHourlyUsage: SnapshotStateList<Float>
    val sleepGraphPoints: SnapshotStateList<SleepGraphPoint>
    val sleepCurrentStage: State<String>
    val isMoving: State<Boolean>
    val lightLevel: State<Float>
    val behaviourAlerts: State<Int>
    
    val safetyScore: State<Int>
    val safetyStatus: State<String>
    val isHighlyAtRisk: State<Boolean>

    val analysisFilter: State<String>
    val categoryUsageMap: State<Map<String, Long>>
    val analysisEntries: SnapshotStateList<AppAnalysisEntry>
    val analysisTotalTime: State<String>
    val analysisTotalMs: State<Long>
    val analysisComparison: State<String>
    val analysisLastUpdated: State<String>

    fun onTabSelected(tab: String)
    fun onAnalysisFilterSelected(filter: String)
    fun updateAndSyncUsage()
}

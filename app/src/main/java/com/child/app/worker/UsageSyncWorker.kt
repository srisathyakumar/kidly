package com.child.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.child.app.child.UsageHelper
import com.child.app.child.LimitManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class UsageSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val childId = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.failure()
        
        return try {
            val todayData = UsageHelper.getTodayUsageData(applicationContext)
            val pm = applicationContext.packageManager
            
            val firestoreTopApps = todayData.appUsageMap.entries
                .sortedByDescending { it.value }
                .take(10)
                .map { entry ->
                    val appLabel = try {
                        val appInfo = pm.getApplicationInfo(entry.key, 0)
                        pm.getApplicationLabel(appInfo).toString()
                    } catch (e: Exception) { entry.key }
                    
                    mapOf(
                        "pkg" to entry.key,
                        "name" to appLabel,
                        "time" to entry.value
                    )
                }

            val syncData = mapOf(
                "totalTime" to todayData.totalMs,
                "topApps" to firestoreTopApps,
                "hourlyUsage" to todayData.bucketUsage.toList(),
                "lastUpdated" to System.currentTimeMillis(),
                "date" to SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            )

            FirebaseFirestore.getInstance().collection("usage").document(childId).set(syncData)
            
            // Check limits after sync
            LimitManager(applicationContext).checkLimits(todayData.appUsageMap)
            
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

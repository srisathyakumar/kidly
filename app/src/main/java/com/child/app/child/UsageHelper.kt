package com.child.app.child

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import java.util.*

object UsageHelper {

    data class PeriodicUsageData(
        val totalMs: Long,
        val appUsageMap: Map<String, Long>,
        val bucketUsage: FloatArray, 
        val categoryUsage: Map<String, Long>
    )

    fun getTodayUsageData(context: Context): PeriodicUsageData {
        val calendar = Calendar.getInstance()
        val now = calendar.timeInMillis
        
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfDay = calendar.timeInMillis

        return getUsageDataForRange(context, startOfDay, now, 24, 3600000L)
    }

    fun getYesterdayUsageData(context: Context): PeriodicUsageData {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -1)
        
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfYesterday = calendar.timeInMillis
        
        val endOfYesterday = startOfYesterday + 86400000L - 1

        return getUsageDataForRange(context, startOfYesterday, endOfYesterday, 24, 3600000L)
    }

    fun getWeeklyUsageData(context: Context): PeriodicUsageData {
        val calendar = Calendar.getInstance()
        val now = calendar.timeInMillis
        
        // Start from beginning of current week
        calendar.set(Calendar.DAY_OF_WEEK, calendar.firstDayOfWeek)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfWeek = calendar.timeInMillis

        return getUsageDataForRange(context, startOfWeek, now, 7, 86400000L)
    }

    fun getMonthlyUsageData(context: Context): PeriodicUsageData {
        val calendar = Calendar.getInstance()
        val now = calendar.timeInMillis
        
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val startOfMonth = calendar.timeInMillis
        
        val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)

        return getUsageDataForRange(context, startOfMonth, now, daysInMonth, 86400000L)
    }

    fun getFilteredUsage(context: Context, startTime: Long, endTime: Long): Map<String, Long> {
        return getUsageDataForRange(context, startTime, endTime, 1, (endTime - startTime).coerceAtLeast(1)).appUsageMap
    }

    fun getHourlyUsage(context: Context): FloatArray {
        return getTodayUsageData(context).bucketUsage
    }

    private val categoryCache = mutableMapOf<String, String>()

    fun getUsageDataForRange(
        context: Context, 
        startTime: Long, 
        endTime: Long, 
        bucketCount: Int, 
        bucketSize: Long
    ): PeriodicUsageData {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val usageMap = mutableMapOf<String, Long>()
        val bucketUsage = FloatArray(bucketCount)
        val appPkg = context.packageName
        
        // Use queryEvents for high precision usage calculation
        val events = try {
            usm.queryEvents(startTime, endTime)
        } catch (e: Exception) {
            null
        }

        if (events != null) {
            val event = UsageEvents.Event()
            val pkgStartTime = mutableMapOf<String, Long>()
            val activeActivities = mutableMapOf<String, MutableSet<String>>()
            var isScreenOn = true 

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName
                if (pkg.contains("launcher", ignoreCase = true)) continue
                
                val time = event.timeStamp
                val clazz = event.className ?: ""

                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        val set = activeActivities.getOrPut(pkg) { mutableSetOf() }
                        if (set.isEmpty() && isScreenOn) {
                            pkgStartTime[pkg] = time
                        }
                        set.add(clazz)
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                        activeActivities[pkg]?.let { set ->
                            set.remove(clazz)
                            if (set.isEmpty()) {
                                pkgStartTime.remove(pkg)?.let { start ->
                                    val duration = time - start
                                    if (duration > 0) {
                                        usageMap[pkg] = (usageMap[pkg] ?: 0L) + duration
                                        updateBucketOnly(bucketUsage, start, time, startTime, endTime, bucketSize)
                                    }
                                }
                            }
                        }
                    }
                    UsageEvents.Event.SCREEN_INTERACTIVE -> {
                        isScreenOn = true
                        for ((p, activities) in activeActivities) {
                            if (activities.isNotEmpty()) pkgStartTime[p] = time
                        }
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                        isScreenOn = false
                        for ((p, start) in pkgStartTime) {
                            val duration = time - start
                            if (duration > 0) {
                                usageMap[p] = (usageMap[p] ?: 0L) + duration
                                updateBucketOnly(bucketUsage, start, time, startTime, endTime, bucketSize)
                            }
                        }
                        pkgStartTime.clear()
                    }
                }
            }
            
            // Handle apps still in foreground at endTime
            val finalTime = minOf(System.currentTimeMillis(), endTime)
            for ((p, start) in pkgStartTime) {
                val duration = finalTime - start
                if (duration > 0) {
                    usageMap[p] = (usageMap[p] ?: 0L) + duration
                    updateBucketOnly(bucketUsage, start, finalTime, startTime, endTime, bucketSize)
                }
            }
        }

        // Fallback to Aggregate Stats if events were empty (sometimes happens on older devices/specific conditions)
        if (usageMap.isEmpty()) {
            val statsMap = usm.queryAndAggregateUsageStats(startTime, endTime)
            for ((pkg, stat) in statsMap) {
                if (pkg == appPkg || pkg.contains("launcher", ignoreCase = true)) continue
                if (stat.totalTimeInForeground > 0) {
                    usageMap[pkg] = stat.totalTimeInForeground
                }
            }
        }

        val filteredAppUsage = usageMap.filter { it.value > 0 }
        val categoryMap = categorizeApps(context, filteredAppUsage)

        return PeriodicUsageData(
            totalMs = filteredAppUsage.values.sum(),
            appUsageMap = filteredAppUsage,
            bucketUsage = bucketUsage,
            categoryUsage = categoryMap
        )
    }

    private fun updateBucketOnly(
        bucketUsage: FloatArray,
        start: Long,
        end: Long,
        baseTime: Long,
        maxTime: Long,
        bucketSize: Long
    ) {
        if (end <= start || bucketUsage.isEmpty()) return
        
        var current = maxOf(start, baseTime)
        val finalEnd = minOf(end, maxTime)
        
        while (current < finalEnd) {
            val currentBucket = ((current - baseTime) / bucketSize).toInt()
            if (currentBucket < 0 || currentBucket >= bucketUsage.size) break
            
            val nextBucketStart = baseTime + (currentBucket + 1) * bucketSize
            val segmentEnd = minOf(finalEnd, nextBucketStart)
            
            val durationValue = (segmentEnd - current) / 60000f
            bucketUsage[currentBucket] += durationValue
            
            current = segmentEnd
        }
    }

    private fun categorizeApps(context: Context, usageMap: Map<String, Long>): Map<String, Long> {
        val pm = context.packageManager
        val categoryMap = mutableMapOf<String, Long>()
        for ((pkg, time) in usageMap) {
            val category = categoryCache.getOrPut(pkg) {
                try {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        when (appInfo.category) {
                            ApplicationInfo.CATEGORY_GAME -> "Games"
                            ApplicationInfo.CATEGORY_SOCIAL -> "Social Media"
                            ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_AUDIO -> "Entertainment"
                            ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
                            else -> "Others"
                        }
                    } else {
                        "Others"
                    }
                } catch (e: Exception) { "Others" }
            }
            categoryMap[category] = (categoryMap[category] ?: 0L) + time
        }
        return categoryMap
    }

    fun getLauncherPackageName(context: Context): String? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolveInfo?.activityInfo?.packageName
    }
}

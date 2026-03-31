package com.child.app.child

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.child.app.R
import com.google.android.gms.location.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class LocationService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var geoFenceChecker: GeoFenceChecker
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val CHANNEL_ID = "location_service_channel"
    private val TAG = "LocationService"
    
    private val handler = Handler(Looper.getMainLooper())
    private var usageSyncRunnable: Runnable? = null

    override fun onCreate() {
        super.onCreate()
        geoFenceChecker = GeoFenceChecker(this)
        createNotificationChannel()
        Log.d(TAG, "Service Created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand called")
        val notification = createNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            startForeground(1, notification, type)
        } else {
            startForeground(1, notification)
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        setupLocationUpdates()
        startUsageSyncLoop()

        return START_STICKY
    }

    private fun setupLocationUpdates() {
        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            30000 // 30 seconds for battery efficiency
        ).setMinUpdateIntervalMillis(15000)
         .build()

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                location?.let { updateFirestoreLocation(it) }
            }

            fusedLocationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        }
    }

    private fun startUsageSyncLoop() {
        usageSyncRunnable = object : Runnable {
            override fun run() {
                syncUsageToFirestore()
                handler.postDelayed(this, 30000) // Sync usage every 30 seconds
            }
        }
        handler.post(usageSyncRunnable!!)
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (location in result.locations) {
                updateFirestoreLocation(location)
            }
        }
    }

    private fun updateFirestoreLocation(location: android.location.Location) {
        val childId = auth.currentUser?.uid ?: return
        val data = hashMapOf(
            "lat" to location.latitude,
            "lng" to location.longitude,
            "timestamp" to System.currentTimeMillis()
        )

        firestore.collection("childLocations").document(childId).set(data)
        geoFenceChecker.checkFence(location.latitude, location.longitude)
    }

    private fun syncUsageToFirestore() {
        val childId = auth.currentUser?.uid ?: return
        
        // Use UsageHelper to get the actual data
        try {
            val todayData = UsageHelper.getTodayUsageData(this)
            
            val pm = packageManager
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

            firestore.collection("usage").document(childId).set(syncData)
                .addOnSuccessListener { Log.d(TAG, "Background usage sync successful") }
        } catch (e: Exception) {
            Log.e(TAG, "Error in background usage sync", e)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Child Monitoring Active",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Smart Shield Active")
            .setContentText("Protecting your child in background")
            .setSmallIcon(R.drawable.logo)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        usageSyncRunnable?.let { handler.removeCallbacks(it) }
        if (::fusedLocationClient.isInitialized) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

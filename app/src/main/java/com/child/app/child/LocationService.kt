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
    private var commandListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var mediaPlayer: android.media.MediaPlayer? = null
    private var lastProcessedCommandTimestamp = 0L

    override fun onCreate() {
        super.onCreate()
        geoFenceChecker = GeoFenceChecker(this)
        createNotificationChannel()
        Log.d(TAG, "Service Created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand called")

        val prefs = com.child.app.utils.CryptoPrefs.get(this)
        val role = prefs.getString("user_role", null)
        val hasLocationPermission = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (role == "parent" || !hasLocationPermission) {
            Log.w(TAG, "Stopping service: Role=$role, HasPermission=$hasLocationPermission")
            stopSelf()
            return START_NOT_STICKY
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        val notification = createNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                startForeground(1, notification, type)
            } else {
                startForeground(1, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start foreground service", e)
            stopSelf()
            return START_NOT_STICKY
        }

        setupLocationUpdates()
        startUsageSyncLoop()
        listenForCommands()

        return START_NOT_STICKY
    }

    private fun listenForCommands() {
        val childId = auth.currentUser?.uid ?: return
        
        // Initialize with current time on first run to avoid processing stale commands from previous sessions
        if (lastProcessedCommandTimestamp == 0L) {
            lastProcessedCommandTimestamp = System.currentTimeMillis()
        }

        commandListener?.remove()
        commandListener = firestore.collection("deviceCommands").document(childId)
            .addSnapshotListener { snapshot, e ->
                if (e != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                
                val command = snapshot.getString("command") ?: return@addSnapshotListener
                val timestamp = snapshot.getLong("timestamp") ?: 0L
                
                // Only process newly issued commands based on strictly increasing timestamps
                // This prevents replay attacks or bypasses via system clock manipulation
                if (timestamp <= lastProcessedCommandTimestamp) return@addSnapshotListener
                lastProcessedCommandTimestamp = timestamp

                when (command) {
                    "loud_signal" -> playLoudSignal()
                    "lock" -> lockDevice(true)
                    "unlock" -> lockDevice(false)
                }
            }
    }

    private fun playLoudSignal() {
        try {
            if (mediaPlayer?.isPlaying == true) return
            
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
            // Set volume to max for alarm stream
            audioManager.setStreamVolume(
                android.media.AudioManager.STREAM_ALARM,
                audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_ALARM),
                0
            )

            mediaPlayer = android.media.MediaPlayer().apply {
                setDataSource(this@LocationService, android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI)
                setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                prepare()
                isLooping = false
                start()
            }
            
            // Stop after 10 seconds
            handler.postDelayed({
                mediaPlayer?.stop()
                mediaPlayer?.release()
                mediaPlayer = null
            }, 10000)
        } catch (e: Exception) {
            Log.e(TAG, "Error playing loud signal", e)
        }
    }

    private fun lockDevice(lock: Boolean) {
        val intent = Intent(this, PhoneLockedActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        intent.putExtra("locked", lock)
        if (lock) {
            startActivity(intent)
        } else {
            // Explicitly set package to prevent other apps from spoofing the unlock intent
            val broadcast = Intent("com.child.app.LOCK_STATUS_CHANGED")
            broadcast.putExtra("locked", false)
            broadcast.setPackage(packageName)
            sendBroadcast(broadcast)
        }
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
        
        val batteryIntent = registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level != -1 && scale != -1) (level * 100 / scale.toFloat()).toInt() else -1

        val timestamp = System.currentTimeMillis()
        val data = hashMapOf(
            "lat" to location.latitude,
            "lng" to location.longitude,
            "timestamp" to timestamp,
            "batteryLevel" to batteryPct,
            "isCharging" to (batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) == android.os.BatteryManager.BATTERY_STATUS_CHARGING)
        )

        firestore.collection("childLocations").document(childId).set(data)
        
        // Save to movement history
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(timestamp))
        val historyData = hashMapOf(
            "lat" to location.latitude,
            "lng" to location.longitude,
            "timestamp" to timestamp
        )
        firestore.collection("movementHistory")
            .document(childId)
            .collection(dateStr)
            .add(historyData)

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
                .addOnSuccessListener { 
                    Log.d(TAG, "Background usage sync successful") 
                    LimitManager(this).checkLimits(todayData.appUsageMap)
                }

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
        commandListener?.remove()
        mediaPlayer?.release()
        if (::fusedLocationClient.isInitialized) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

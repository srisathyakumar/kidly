package com.child.app.child

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.child.app.R
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.sqrt

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.util.Calendar

/**
 * SleepTrackingService
 * ─────────────────────
 * Foreground service that:
 *  1. Samples Accelerometer + Light sensor every 30 seconds
 *  2. Fuses both readings into a 0–100 sleep quality score
 *  3. Classifies into: DEEP_SLEEP / LIGHT_SLEEP / REM / AWAKE
 *  4. Broadcasts [ACTION_SLEEP_UPDATE] so the Compose dashboard recomposes
 *  5. Keeps a WakeLock so sampling fires reliably overnight
 */
class SleepTrackingService : Service(), SensorEventListener {

    companion object {
        const val CHANNEL_ID        = "sleep_tracking_channel"
        const val NOTIFICATION_ID   = 2001
        const val ACTION_SLEEP_UPDATE       = "com.child.app.SLEEP_UPDATE"
        const val EXTRA_SLEEP_SCORE         = "sleep_score"
        const val EXTRA_SLEEP_STAGE         = "sleep_stage"
        const val EXTRA_IS_DISTURBANCE      = "is_disturbance"
        const val EXTRA_TIMESTAMP           = "timestamp"

        // Stage labels
        const val STAGE_DEEP    = "Deep Sleep"
        const val STAGE_LIGHT   = "Light Sleep"
        const val STAGE_REM     = "REM"
        const val STAGE_AWAKE   = "Awake"

        private const val TAG                    = "SleepTrackingService"
        private const val SAMPLING_INTERVAL_MS   = 10_000L   // Active sampling (10s)
        private const val SLEEP_INTERVAL_MS      = 290_000L  // Power-saving sleep (4m 50s)
        private const val MOVEMENT_THRESHOLD     = 0.5f      // m/s² for disturbance flag
        private const val LIGHT_AWAKE_LUX        = 5f        // lux: above this = lights on
        private const val NOISE_AWAKE_DB         = 45.0      // dB: above this = likely talking
    }

    // ── Sensors & Audio ───────────────────────────────────────────────────────
    private lateinit var sensorManager: SensorManager
    private var accel: Sensor? = null
    private var light: Sensor? = null
    private var mediaRecorder: MediaRecorder? = null

    @Volatile private var ax = 0f
    @Volatile private var ay = 0f
    @Volatile private var az = 9.8f      // gravity baseline
    @Volatile private var lux = 0f
    @Volatile private var prevMag = 9.8f

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // ── Lifecycle ─────────────────────────────────────────────────────────────
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var wakeLock: PowerManager.WakeLock? = null

    // =========================================================================
    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        light = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        createNotificationChannel()
        acquireWakeLock()
        Log.d(TAG, "SleepTrackingService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification("Sleep monitoring active…"))
        registerSensors()
        startSamplingLoop()
        return START_STICKY
    }

    override fun onDestroy() {
        stopAudioSampling()
        sensorManager.unregisterListener(this)
        scope.cancel()
        wakeLock?.release()
        Log.d(TAG, "SleepTrackingService destroyed")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // =========================================================================
    // Sensor callbacks
    // =========================================================================
    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> { ax = event.values[0]; ay = event.values[1]; az = event.values[2] }
            Sensor.TYPE_LIGHT         -> { lux = event.values[0] }
        }
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    // =========================================================================
    // Core sampling loop
    // =========================================================================
    private fun startSamplingLoop() {
        scope.launch {
            while (isActive) {
                // 1. REGISTER SENSORS (Only during active window)
                registerSensors()
                
                // 2. PRE-CHECK USAGE STATS
                val usageNow = UsageHelper.getTodayUsageData(this@SleepTrackingService).totalMs
                
                // 3. START MIC RECORDING
                startAudioSampling()
                
                // 4. ACTIVE WINDOW (10 seconds to sample motion/noise)
                delay(SAMPLING_INTERVAL_MS)
                
                val noiseLevel = getNoiseLevelDb()
                
                // 5. STOP MIC & UNREGISTER SENSORS (Major Battery Saver)
                stopAudioSampling()
                sensorManager.unregisterListener(this@SleepTrackingService)
                
                // 6. POST-CHECK USAGE STATS
                val usageAfter = UsageHelper.getTodayUsageData(this@SleepTrackingService).totalMs
                val mobileActivityDetected = (usageAfter - usageNow) > 0

                // 7. COMPUTE & BROADCAST
                val (score, stage, disturbance) = compute(noiseLevel, mobileActivityDetected)
                
                if (disturbance) {
                    handleDisturbance()
                }

                broadcastUpdate(score, stage, disturbance)
                updateNotification(stage, score)

                // 8. POWER-SAVING SLEEP (Wait before next sample)
                delay(SLEEP_INTERVAL_MS)
            }
        }
    }

    private suspend fun handleDisturbance() {
        val childUid = auth.currentUser?.uid ?: return
        
        // Log to history for graphing regardless of Bedtime Mode
        val sleepData = mapOf(
            "timestamp" to System.currentTimeMillis(),
            "type" to "Sleep Disturbance",
            "intensity" to "Medium" // Can be refined
        )
        db.collection("sleep_data").document(childUid).collection("history").add(sleepData)

        // Check Bedtime Mode before alerting parent
        val isBedtimeMode = checkBedtimeMode(childUid)
        if (isBedtimeMode) {
            val alert = mapOf(
                "timestamp" to System.currentTimeMillis(),
                "type" to "Sleep Disturbance",
                "message" to "High movement or noise detected during bedtime hours."
            )
            db.collection("alerts").document(childUid).collection("history").add(alert)
        }
    }

    private suspend fun checkBedtimeMode(childUid: String): Boolean = suspendCancellableCoroutine { cont ->
        db.collection("bedtimeSettings").document(childUid)
            .get(Source.DEFAULT)
            .addOnSuccessListener { doc ->
                if (!doc.exists() || !(doc.getBoolean("enabled") ?: false)) {
                    cont.resume(false)
                    return@addOnSuccessListener
                }

                val startHour = doc.getLong("startHour")?.toInt() ?: 22
                val startMin = doc.getLong("startMinute")?.toInt() ?: 0
                val endHour = doc.getLong("endHour")?.toInt() ?: 7
                val endMin = doc.getLong("endMinute")?.toInt() ?: 0

                val now = Calendar.getInstance()
                val currentHour = now.get(Calendar.HOUR_OF_DAY)
                val currentMin = now.get(Calendar.MINUTE)

                val isDuringBedtime = isTimeInRange(currentHour, currentMin, startHour, startMin, endHour, endMin)
                cont.resume(isDuringBedtime)
            }
            .addOnFailureListener {
                cont.resume(false)
            }
    }

    private fun isTimeInRange(h: Int, m: Int, startH: Int, startM: Int, endH: Int, endM: Int): Boolean {
        val now = h * 60 + m
        val start = startH * 60 + startM
        val end = endH * 60 + endM

        return if (start < end) {
            now in start until end
        } else {
            // Overnights (e.g., 22:00 to 07:00)
            now >= start || now < end
        }
    }

    /**
     * Sensor-fusion algorithm:
     *   1. Movement delta from previous accelerometer magnitude
     *   2. Ambient light penalty
     *   3. Noise (audio) penalty for talking/TV
     *   4. Mobile Activity (UsageStats) integration
     *   5. Map to 0–100 quality score → classify stage
     */
    private fun compute(noiseLevelDb: Double, mobileActivityDetected: Boolean): Triple<Float, String, Boolean> {
        val mag  = sqrt(ax * ax + ay * ay + az * az)
        val delta = abs(mag - prevMag)
        prevMag   = mag

        val isMoving = delta > MOVEMENT_THRESHOLD
        val isNoisy = noiseLevelDb > NOISE_AWAKE_DB
        
        // MIC-BASED CONFIRMATION: If no movement is detected, use mic and mobile activity to confirm sleep state
        val isDisturbance = isMoving || isNoisy || mobileActivityDetected

        val movementScore = when {
            delta < 0.05f             -> 98f  // Near absolute stillness
            delta < 0.1f              -> 92f
            delta < 0.3f              -> 82f
            delta < MOVEMENT_THRESHOLD -> 62f
            delta < 1.5f              -> 35f
            else                      -> 10f
        }
        
        val lightPenalty = when {
            lux < LIGHT_AWAKE_LUX  -> 0f
            lux < 50f              -> 15f
            lux < 200f             -> 40f
            else                   -> 70f
        }

        // MIC & ACTIVITY PENALTY: Enhanced penalty if noise or mobile activity is detected while not moving
        var activityPenalty = 0f
        if (mobileActivityDetected) {
            activityPenalty = 60f // High penalty for active phone usage
        }

        val noisePenalty = if (!isMoving && noiseLevelDb > 35.0) {
            // Enhanced penalty for noise when body is still (potential awake activity)
            when {
                noiseLevelDb < NOISE_AWAKE_DB -> 25f 
                noiseLevelDb < 60.0 -> 45f
                else -> 75f
            }
        } else {
            when {
                noiseLevelDb < 30.0 -> 0f
                noiseLevelDb < NOISE_AWAKE_DB -> 10f
                noiseLevelDb < 60.0 -> 30f
                else -> 60f
            }
        }

        val score = (movementScore - lightPenalty - noisePenalty - activityPenalty).coerceIn(0f, 100f)

        val stage = when {
            score >= 82f -> STAGE_DEEP
            score >= 60f -> STAGE_LIGHT
            score >= 40f -> STAGE_REM
            else         -> STAGE_AWAKE
        }
        return Triple(score, stage, isDisturbance)
    }

    // =========================================================================
    // Audio Sampling Helpers
    // =========================================================================
    private fun startAudioSampling() {
        if (ActivityCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        try {
            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                setOutputFile("/dev/null")
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.e(TAG, "MediaRecorder failed", e)
        }
    }

    private fun getNoiseLevelDb(): Double {
        val amplitude = mediaRecorder?.maxAmplitude ?: 0
        if (amplitude <= 0) return 0.0
        // Convert amplitude to dB: 20 * log10(amplitude / reference)
        return 20 * Math.log10(amplitude.toDouble() / 2700.0) + 30.0 // Adjusted for typical phone mic
    }

    private fun stopAudioSampling() {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            // ignore
        }
        mediaRecorder = null
    }

    // =========================================================================
    // Broadcast → Dashboard
    // =========================================================================
    private fun broadcastUpdate(score: Float, stage: String, disturbance: Boolean) {
        val intent = Intent(ACTION_SLEEP_UPDATE).apply {
            putExtra(EXTRA_SLEEP_SCORE, score)
            putExtra(EXTRA_SLEEP_STAGE, stage)
            putExtra(EXTRA_IS_DISTURBANCE, disturbance)
            putExtra(EXTRA_TIMESTAMP, System.currentTimeMillis())
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    // =========================================================================
    // Notification helpers
    // =========================================================================
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val chan = NotificationChannel(
                CHANNEL_ID, "Sleep Tracking", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Monitors child sleep quality in real-time" }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(chan)
        }
    }

    private fun buildNotification(text: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, ChildDashboardActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ChildControl – Sleep Monitor")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_lightning)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun updateNotification(stage: String, score: Float) {
        getSystemService(NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildNotification("$stage  •  Quality: ${score.toInt()}%"))
    }

    private fun registerSensors() {
        accel?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        light?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ChildControl::SleepMonitor")
            .apply { acquire(12 * 60 * 60 * 1000L) }  // up to 12h
    }
}

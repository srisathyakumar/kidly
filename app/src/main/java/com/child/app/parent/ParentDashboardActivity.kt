package com.child.app.parent

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.child.app.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

import androidx.activity.viewModels
import com.child.app.viewmodel.ParentDashboardViewModel
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ParentDashboardActivity : AppCompatActivity() {

    private val viewModel: ParentDashboardViewModel by viewModels()
    private val TAG = "ParentDashboard"
    private var miniMap: GoogleMap? = null
    private var alertsListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_parent_dashboard)

        val user = FirebaseAuth.getInstance().currentUser ?: run {
            goToLogin()
            return
        }

        findViewById<View>(R.id.main).let { mainView ->
            ViewCompat.setOnApplyWindowInsetsListener(mainView) { v, insets ->
                val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                v.updatePadding(
                    left = systemBars.left,
                    top = systemBars.top,
                    right = systemBars.right,
                    bottom = systemBars.bottom
                )
                insets
            }
        }

        setupProfileHeader(user.uid)
        setupNavigation()
        setupDashboardActions()
        setupMiniMap()
        checkNotificationPermission()
        
        observeViewModel()
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.uiState.collectLatest { state ->
                state.selectedChild?.let { child ->
                    findViewById<TextView>(R.id.txtChildHeaderName)?.text = child.name
                    findViewById<TextView>(R.id.txtAvatarLetter)?.text = child.avatarLetter
                    
                    // Start alert listener if not already started for this child
                    listenToAlerts(child.uid)
                }
                
                findViewById<TextView>(R.id.screenTimeText)?.text = state.screenTimeText
                
                findViewById<TextView>(R.id.txtLocationStatus)?.text = state.location.status
                val batteryText = if (state.location.batteryLevel != -1) {
                    "${state.location.batteryLevel}% • ${if (state.location.isCharging) "Charging" else "Online"}"
                } else {
                    "Online"
                }
                findViewById<TextView>(R.id.txtBattery)?.text = batteryText
                
                findViewById<MaterialSwitch>(R.id.btnLockDeviceSwitch)?.isChecked = state.isDeviceLocked

                state.location.latLng?.let { updateMiniMap(it, state.geofence) }
            }
        }
    }

    private fun checkNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }

    private fun setupMiniMap() {
        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as? SupportMapFragment
        mapFragment?.getMapAsync { googleMap ->
            miniMap = googleMap
            miniMap?.uiSettings?.apply {
                isMyLocationButtonEnabled = false
                isMapToolbarEnabled = false
            }
            applyMapStyle()
        }
    }

    private fun applyMapStyle() {
        val isDarkMode = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        if (isDarkMode) {
            try {
                miniMap?.setMapStyle(MapStyleOptions.loadRawResourceStyle(this, R.raw.map_style_dark))
            } catch (e: Exception) {
                Log.e(TAG, "Can't find style. Error: ", e)
            }
        } else {
            miniMap?.setMapStyle(null)
        }
    }


    private fun listenToAlerts(childId: String) {
        alertsListener?.remove()
        
        // Listen for sleep disturbances specifically for the risk card
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 20) // Since 8 PM today
        val tonightStart = calendar.timeInMillis

        FirebaseFirestore.getInstance()
            .collection("sleep_data")
            .document(childId)
            .collection("history")
            .whereGreaterThan("timestamp", tonightStart)
            .addSnapshotListener { snapshot, _ ->
                val count = snapshot?.size() ?: 0
                val riskCard = findViewById<View>(R.id.cardSleepRisk)
                val riskText = findViewById<TextView>(R.id.txtSleepRiskMessage)
                
                if (count > 0) {
                    riskCard?.visibility = View.VISIBLE
                    riskText?.text = "Detected $count disturbances tonight"
                } else {
                    riskCard?.visibility = View.GONE
                }
            }

        // Use a more reliable listener for the alerts history to catch everything
        alertsListener = FirebaseFirestore.getInstance()
            .collection("alerts")
            .document(childId)
            .collection("history")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(1)
            .addSnapshotListener { snapshot, e ->
                if (e != null || snapshot == null || snapshot.isEmpty) return@addSnapshotListener
                
                val doc = snapshot.documents[0]
                val timestamp = doc.getLong("timestamp") ?: 0L
                val type = doc.getString("type") ?: "Alert"
                val message = doc.getString("message") ?: ""
                
                // If it's a new alert (within the last 30 seconds)
                if (System.currentTimeMillis() - timestamp < 30000) {
                    showLocalNotification(type, message)
                }
            }
    }

    private fun showLocalNotification(title: String, message: String) {
        val channelId = "parent_alerts"
        val notificationId = System.currentTimeMillis().toInt()

        val notificationManager = getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                channelId,
                "Child Activity Alerts",
                android.app.NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for blocked content and sleep disturbances"
                enableLights(true)
                lightColor = android.graphics.Color.RED
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(this, ParentDashboardActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = android.app.PendingIntent.getActivity(
            this, 0, intent,
            android.app.PendingIntent.FLAG_IMMUTABLE
        )

        val notification = androidx.core.app.NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.notifications_none)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            .build()

        notificationManager.notify(notificationId, notification)
    }


    private fun updateMiniMap(latLng: LatLng, geofence: com.child.app.viewmodel.GeofenceData?) {
        miniMap?.let { map ->
            map.clear()
            map.addMarker(MarkerOptions().position(latLng))
            
            geofence?.let { data ->
                map.addCircle(
                    CircleOptions()
                    .center(data.center)
                    .radius(data.radius)
                    .strokeColor(Color.argb(100, 33, 150, 243))
                    .fillColor(Color.argb(50, 33, 150, 243))
                    .strokeWidth(2f))
            }

            map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f))
        }
    }


    private fun setupDashboardActions() {
        findViewById<View>(R.id.usageBtn)?.setOnClickListener {
            val intent = Intent(this, ParentUsageActivity::class.java)
            intent.putExtra("childUid", viewModel.uiState.value.selectedChild?.uid)
            startActivity(intent)
        }

        findViewById<View>(R.id.locationCard)?.setOnClickListener {
            val intent = Intent(this, ParentMapActivity::class.java)
            intent.putExtra("childUid", viewModel.uiState.value.selectedChild?.uid)
            startActivity(intent)
        }

        findViewById<MaterialSwitch>(R.id.btnLockDeviceSwitch)?.setOnClickListener {
            val isChecked = (it as MaterialSwitch).isChecked
            viewModel.toggleDeviceLock(isChecked)
        }

        findViewById<View>(R.id.btnLimits)?.setOnClickListener {
            openControls()
        }

        findViewById<View>(R.id.btnSleepAnalysis)?.setOnClickListener {
            val childUid = viewModel.uiState.value.selectedChild?.uid
            if (childUid != null) {
                val intent = Intent(this, SleepAnalysisActivity::class.java)
                intent.putExtra("childUid", childUid)
                startActivity(intent)
            }
        }

        findViewById<View>(R.id.cardSleepRisk)?.setOnClickListener {
            val childUid = viewModel.uiState.value.selectedChild?.uid
            if (childUid != null) {
                val intent = Intent(this, SleepAnalysisActivity::class.java)
                intent.putExtra("childUid", childUid)
                startActivity(intent)
            }
        }
        
        findViewById<View>(R.id.childSelector)?.setOnClickListener {
            startActivity(Intent(this, PairedChildrenActivity::class.java))
        }
    }

    private fun openControls() {
        val childUid = viewModel.uiState.value.selectedChild?.uid
        if (childUid == null) {
            Toast.makeText(this, "No child selected", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(this, ChildControlActivity::class.java)
        intent.putExtra("childUid", childUid)
        startActivity(intent)
    }

    private fun setupProfileHeader(uid: String) {
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val parentName = doc.getString("name") ?: doc.getString("email")?.split("@")?.get(0) ?: "Parent"
            }

        val avatar = findViewById<View>(R.id.avatarContainer)
        avatar?.setOnClickListener { showProfileMenu(it) }
    }

    private fun showProfileMenu(view: View) {
        val popup = PopupMenu(this, view)
        popup.menuInflater.inflate(R.menu.profile_menu, popup.menu)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.nav_profile -> {
                    startActivity(Intent(this, AccountSettingsActivity::class.java))
                    true
                }
                R.id.nav_logout -> {
                    logout()
                    true
                }
                R.id.nav_app_settings -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun logout() {
        FirebaseAuth.getInstance().signOut()
        
        // Clear cached user info for fast redirect
        com.child.app.utils.CryptoPrefs.get(this).edit().clear().apply()

        goToLogin()
    }

    private fun goToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun setupNavigation() {
        findViewById<BottomNavigationView>(R.id.bottomNav)?.setOnItemSelectedListener {
            val childUid = viewModel.uiState.value.selectedChild?.uid
            when (it.itemId) {
                R.id.nav_home -> true
                R.id.nav_controls -> {
                    openControls()
                    true
                }
                R.id.nav_location -> {
                    val intent = Intent(this, ParentMapActivity::class.java)
                    intent.putExtra("childUid", childUid)
                    startActivity(intent)
                    true
                }
                R.id.nav_stats -> {
                    val intent = Intent(this, ParentUsageActivity::class.java)
                    intent.putExtra("childUid", childUid)
                    startActivity(intent)
                    true
                }
                else -> false
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        alertsListener?.remove()
    }
}

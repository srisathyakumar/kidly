package com.child.app.parent

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.text.format.DateUtils
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.child.app.R
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import androidx.lifecycle.lifecycleScope
import com.child.app.utils.NetworkMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.config.Configuration as OsmConfiguration
import androidx.preference.PreferenceManager
import java.text.SimpleDateFormat
import java.util.*

class ParentMapActivity : AppCompatActivity() {

    private val firestore = FirebaseFirestore.getInstance()
    private var googleMap: GoogleMap? = null
    private var offlineMap: org.osmdroid.views.MapView? = null
    private var networkMonitor: NetworkMonitor? = null
    private var childLatLng: LatLng? = null
    private var geofenceData: Pair<LatLng, Double>? = null
    private var childUid: String? = null
    private var selectedDate = Calendar.getInstance()
    private var historyPoints = mutableListOf<LatLng>()
    private var isPlayingHistory = false
    private val TAG = "ParentMapActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize OSMDroid configuration
        OsmConfiguration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this))
        OsmConfiguration.getInstance().userAgentValue = packageName

        setContentView(R.layout.activity_parent_map)

        childUid = intent.getStringExtra("childUid") ?: run {
            Log.e(TAG, "No childUid provided in intent")
            finish()
            return
        }

        setupToolbar()
        fetchChildInfo(childUid!!)

        networkMonitor = NetworkMonitor(this)
        offlineMap = findViewById(R.id.offlineMap)
        setupOfflineMap()

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as SupportMapFragment

        mapFragment.getMapAsync { map ->
            Log.d(TAG, "Map is ready")
            googleMap = map
            googleMap?.uiSettings?.apply {
                isMyLocationButtonEnabled = false
                isZoomControlsEnabled = true
            }
            try {
                googleMap?.isMyLocationEnabled = false
            } catch (e: SecurityException) {
                Log.e(TAG, "SecurityException: ${e.message}")
            }
            
            applyMapStyle()
            childLatLng?.let { updateMap(it) }
        }
        
        listenToChildLocation(childUid!!)
        listenToGeofence(childUid!!)
        observeNetwork()
        
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<View>(R.id.btnRefresh).setOnClickListener {
            childLatLng?.let { 
                updateMap(it)
                Toast.makeText(this, "Refreshing location...", Toast.LENGTH_SHORT).show()
            } ?: run {
                Toast.makeText(this, "No location data yet", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<MaterialButton>(R.id.btnHistoryDate).setOnClickListener {
            showDatePicker()
        }

        findViewById<MaterialButton>(R.id.btnPlayHistory).setOnClickListener {
            if (isPlayingHistory) {
                isPlayingHistory = false
                (it as MaterialButton).text = "Play"
                it.setIconResource(android.R.drawable.ic_media_play)
            } else {
                startHistoryPlayback()
            }
        }
    }

    private fun showDatePicker() {
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Select date")
            .setSelection(selectedDate.timeInMillis)
            .build()
        
        picker.addOnPositiveButtonClickListener { selection: Long ->
            selectedDate.timeInMillis = selection
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val dateStr = sdf.format(selectedDate.time)
            findViewById<MaterialButton>(R.id.btnHistoryDate).text = if (DateUtils.isToday(selection)) "Today" else dateStr
            loadHistoryData(dateStr)
        }
        picker.show(supportFragmentManager, "date_picker")
    }

    private fun loadHistoryData(dateStr: String) {
        val uid = childUid ?: return
        firestore.collection("movementHistory")
            .document(uid)
            .collection(dateStr)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .get()
            .addOnSuccessListener { result ->
                historyPoints.clear()
                for (doc in result.documents) {
                    val lat = doc.getDouble("lat") ?: continue
                    val lng = doc.getDouble("lng") ?: continue
                    historyPoints.add(LatLng(lat, lng))
                }
                if (historyPoints.isEmpty()) {
                    Toast.makeText(this, "No history found for $dateStr", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Loaded ${historyPoints.size} points", Toast.LENGTH_SHORT).show()
                    drawHistoryPath()
                }
            }
    }

    private fun drawHistoryPath() {
        googleMap?.apply {
            clear()
            if (historyPoints.isNotEmpty()) {
                addPolyline(PolylineOptions().addAll(historyPoints).color(Color.BLUE).width(5f))
                addMarker(MarkerOptions().position(historyPoints.first()).title("Start"))
                addMarker(MarkerOptions().position(historyPoints.last()).title("End"))
                animateCamera(CameraUpdateFactory.newLatLngZoom(historyPoints.last(), 14f))
            }
        }
    }

    private fun startHistoryPlayback() {
        if (historyPoints.isEmpty()) {
            Toast.makeText(this, "No history to play", Toast.LENGTH_SHORT).show()
            return
        }
        isPlayingHistory = true
        val btn = findViewById<MaterialButton>(R.id.btnPlayHistory)
        btn.text = "Stop"
        btn.setIconResource(android.R.drawable.ic_media_pause)

        lifecycleScope.launch {
            googleMap?.clear()
            val polyline = googleMap?.addPolyline(PolylineOptions().color(Color.BLUE).width(5f))
            val currentPath = mutableListOf<LatLng>()
            var marker: com.google.android.gms.maps.model.Marker? = null

            for (point in historyPoints) {
                if (!isPlayingHistory) break
                currentPath.add(point)
                polyline?.points = currentPath
                marker?.remove()
                marker = googleMap?.addMarker(MarkerOptions().position(point).title("Playback"))
                googleMap?.animateCamera(CameraUpdateFactory.newLatLng(point))
                delay(500)
            }
            
            isPlayingHistory = false
            btn.text = "Play"
            btn.setIconResource(android.R.drawable.ic_media_play)
        }
    }

    private fun setupToolbar() {
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }
    }

    private fun fetchChildInfo(childUid: String) {
        firestore.collection("pairings")
            .whereEqualTo("childId", childUid)
            .limit(1)
            .get()
            .addOnSuccessListener { result ->
                val doc = result.documents.firstOrNull()
                val name = doc?.getString("childName") ?: "Child"
                findViewById<TextView>(R.id.txtChildName).text = name
                findViewById<TextView>(R.id.txtAvatarLetter).text = name.take(1).uppercase()
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Error fetching child info", e)
            }
    }

    private fun listenToChildLocation(childUid: String) {
        Log.d(TAG, "Listening to location for: $childUid")
        firestore.collection("childLocations")
            .document(childUid)
            .addSnapshotListener { doc, e ->
                if (e != null) {
                    Log.e(TAG, "Listen failed", e)
                    return@addSnapshotListener
                }

                if (doc == null || !doc.exists()) {
                    Log.w(TAG, "No location document found for $childUid")
                    return@addSnapshotListener
                }

                val lat = doc.getDouble("lat") ?: 0.0
                val lng = doc.getDouble("lng") ?: 0.0
                val timestamp = doc.getLong("timestamp") ?: 0L
                val address = doc.getString("address") ?: "Unknown address"
                
                Log.d(TAG, "Received location update: $lat, $lng")

                if (lat == 0.0 && lng == 0.0) return@addSnapshotListener

                val pos = LatLng(lat, lng)
                childLatLng = pos
                updateMap(pos)
                
                val timeAgo = DateUtils.getRelativeTimeSpanString(
                    timestamp,
                    System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS
                )
                findViewById<TextView>(R.id.txtLastUpdated).text = "updated $timeAgo"
                findViewById<TextView>(R.id.txtAddress).text = address
            }
    }

    private fun listenToGeofence(childUid: String) {
        firestore.collection("geofences")
            .document(childUid)
            .addSnapshotListener { doc, e ->
                if (e != null) return@addSnapshotListener
                if (doc != null && doc.exists()) {
                    val lat = doc.getDouble("latitude") ?: return@addSnapshotListener
                    val lng = doc.getDouble("longitude") ?: return@addSnapshotListener
                    val radius = doc.getDouble("radius") ?: 0.0
                    geofenceData = LatLng(lat, lng) to radius
                } else {
                    geofenceData = null
                }
                childLatLng?.let { updateMap(it) }
            }
    }

    private fun setupOfflineMap() {
        applyOfflineMapTileSource()
        offlineMap?.setMultiTouchControls(true)
        offlineMap?.controller?.setZoom(15.0)
    }

    /** Returns true when the system is in Night/Dark mode. */
    private fun isNightMode(): Boolean {
        val nightMask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightMask == Configuration.UI_MODE_NIGHT_YES
    }

    /**
     * Switches the OSMDroid offline tile source between:
     *  - Dark mode  → CartoDB Dark Matter (dark navy tiles)
     *  - Light mode → OSM MAPNIK (default white tiles)
     */
    private fun applyOfflineMapTileSource() {
        if (isNightMode()) {
            offlineMap?.setTileSource(CARTO_DARK_TILE_SOURCE)
        } else {
            offlineMap?.setTileSource(TileSourceFactory.MAPNIK)
        }
        offlineMap?.invalidate()
    }

    private fun applyMapStyle() {
        if (isNightMode()) {
            try {
                googleMap?.setMapStyle(
                    MapStyleOptions.loadRawResourceStyle(this, R.raw.map_style_dark)
                )
            } catch (e: Exception) {
                Log.e(TAG, "Can't find style. Error: ", e)
            }
        } else {
            googleMap?.setMapStyle(null)  // null = default white Google Maps
        }
    }

    /** Re-applies map theme when user toggles dark/light mode while viewing the map. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyMapStyle()
        applyOfflineMapTileSource()
    }

    private fun observeNetwork() {
        lifecycleScope.launch {
            networkMonitor?.isOnline?.collectLatest { isOnline ->
                // Toggle visible map
                findViewById<View>(R.id.map).visibility = if (isOnline) View.VISIBLE else View.GONE
                offlineMap?.visibility = if (isOnline) View.GONE else View.VISIBLE
                
                if (!isOnline && childLatLng != null) {
                    updateOfflineMap(childLatLng!!)
                }
            }
        }
    }

    private fun updateMap(pos: LatLng) {
        // Update Google Map
        googleMap?.apply {
            clear()
            addMarker(MarkerOptions().position(pos).title("Child Location"))
            
            geofenceData?.let { (center, radius) ->
                addCircle(CircleOptions()
                    .center(center)
                    .radius(radius)
                    .strokeColor(Color.argb(100, 33, 150, 243))
                    .fillColor(Color.argb(50, 33, 150, 243))
                    .strokeWidth(2f))
            }

            animateCamera(CameraUpdateFactory.newLatLngZoom(pos, 16f))
        }
        // Update Offline Map (always keep it ready)
        updateOfflineMap(pos)
    }

    private fun updateOfflineMap(latLng: LatLng) {
        val geoPoint = GeoPoint(latLng.latitude, latLng.longitude)
        offlineMap?.overlays?.clear()

        geofenceData?.let { (center, radius) ->
            val circle = Polygon()
            circle.points = Polygon.pointsAsCircle(GeoPoint(center.latitude, center.longitude), radius)
            circle.fillPaint.color = Color.argb(50, 33, 150, 243)
            circle.outlinePaint.color = Color.argb(100, 33, 150, 243)
            circle.outlinePaint.strokeWidth = 2f
            offlineMap?.overlays?.add(circle)
        }

        val marker = Marker(offlineMap)
        marker.position = geoPoint
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        marker.title = "Child Location (Offline)"
        offlineMap?.overlays?.add(marker)
        offlineMap?.controller?.animateTo(geoPoint)
        offlineMap?.invalidate()
    }

    companion object {
        /**
         * CartoDB Dark Matter tile source for OSMDroid offline maps.
         * Dark navy background with light-on-dark labels — matches system dark theme.
         */
        val CARTO_DARK_TILE_SOURCE: OnlineTileSourceBase = XYTileSource(
            "CartoDB.DarkMatter",
            0, 19, 256, ".png",
            arrayOf(
                "https://a.basemaps.cartocdn.com/dark_all/",
                "https://b.basemaps.cartocdn.com/dark_all/",
                "https://c.basemaps.cartocdn.com/dark_all/",
                "https://d.basemaps.cartocdn.com/dark_all/"
            ),
            "© OpenStreetMap contributors © CartoDB"
        )
    }
}

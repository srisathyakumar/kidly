package com.child.app.child

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.location.Geocoder
import android.location.LocationManager
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import com.google.android.material.color.MaterialColors
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.child.app.R
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.MapStyleOptions
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.config.Configuration as OsmConfiguration
import androidx.preference.PreferenceManager
import com.child.app.utils.NetworkMonitor
import kotlinx.coroutines.flow.collectLatest
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.*

class ChildLocationActivity : AppCompatActivity(), OnMapReadyCallback {

    private var mMap: GoogleMap? = null
    private var offlineMap: org.osmdroid.views.MapView? = null
    private var networkMonitor: NetworkMonitor? = null
    
    private val viewModel: ChildLocationViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        
        // Initialize OSMDroid configuration
        OsmConfiguration.getInstance().load(this, PreferenceManager.getDefaultSharedPreferences(this))
        OsmConfiguration.getInstance().userAgentValue = packageName

        setContentView(R.layout.location)

        networkMonitor = NetworkMonitor(this)
        offlineMap = findViewById(R.id.offlineMap)
        setupOfflineMap()

        handleWindowInsets()

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as? SupportMapFragment
        mapFragment?.getMapAsync(this)

        findViewById<View>(R.id.btnBack).setOnClickListener {
            finish()
        }

        findViewById<View>(R.id.btnRefresh).setOnClickListener {
            handleRefreshClick()
        }
        
        observeViewModel()
        observeNetwork()
    }

    private fun setupOfflineMap() {
        applyOfflineMapTileSource()
        offlineMap?.setMultiTouchControls(true)
        offlineMap?.controller?.setZoom(15.0)
    }

    /** Returns true when the current system UI is in Night/Dark mode. */
    private fun isNightMode(): Boolean {
        val nightMask = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightMask == Configuration.UI_MODE_NIGHT_YES
    }

    /**
     * Switches the OSMDroid offline tile source between:
     *  - Dark mode  → CartoDB Dark Matter
     *  - Light mode → OSM MAPNIK (default white)
     */
    private fun applyOfflineMapTileSource() {
        if (isNightMode()) {
            offlineMap?.setTileSource(CARTO_DARK_TILE_SOURCE)
        } else {
            offlineMap?.setTileSource(TileSourceFactory.MAPNIK)
        }
        offlineMap?.invalidate()
    }

    /** Applies Google Maps dark/light JSON style based on current theme. */
    private fun applyMapStyle() {
        if (isNightMode()) {
            try {
                val success = mMap?.setMapStyle(
                    MapStyleOptions.loadRawResourceStyle(this, R.raw.map_style_dark)
                ) ?: false
                if (!success) Log.e("MapDebug", "Style parsing failed.")
            } catch (e: Exception) {
                Log.e("MapDebug", "Can't find style. Error: ", e)
            }
        } else {
            mMap?.setMapStyle(null)  // null = default white Google Maps
        }
    }

    /** Called when the user switches dark/light mode while the activity is visible. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyMapStyle()
        applyOfflineMapTileSource()
    }

    private fun observeNetwork() {
        lifecycleScope.launch {
            networkMonitor?.isOnline?.collectLatest { isOnline ->
                Log.d("MapDebug", "Network Status: ${if (isOnline) "Online" else "Offline"}")
                // Toggle visible map
                findViewById<View>(R.id.map).visibility = if (isOnline) View.VISIBLE else View.GONE
                offlineMap?.visibility = if (isOnline) View.GONE else View.VISIBLE
                
                if (!isOnline) {
                    Toast.makeText(this@ChildLocationActivity, "Offline Mode: Showing OSM Map", Toast.LENGTH_SHORT).show()
                    viewModel.locationState.value?.let {
                        updateOfflineUI(it)
                    }
                }
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.locationState.collectLatest { latLng ->
                latLng?.let { updateUI(it) }
            }
        }
        lifecycleScope.launch {
            viewModel.geofenceState.collectLatest { 
                viewModel.locationState.value?.let { latLng -> updateUI(latLng) }
            }
        }
        lifecycleScope.launch {
            viewModel.childName.collectLatest { name ->
                findViewById<TextView>(R.id.txtAvatarLetter)?.text = name.take(1).uppercase()
            }
        }
    }

    private fun updateOfflineUI(latLng: LatLng) {
        val geoPoint = GeoPoint(latLng.latitude, latLng.longitude)
        offlineMap?.overlays?.clear()

        viewModel.geofenceState.value?.let { (center, radius) ->
            val circle = Polygon()
            circle.points = Polygon.pointsAsCircle(GeoPoint(center.latitude, center.longitude), radius)
            
            val fillColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary, Color.BLUE)
            circle.fillPaint.color = Color.argb(50, Color.red(fillColor), Color.green(fillColor), Color.blue(fillColor))
            circle.outlinePaint.color = Color.argb(100, Color.red(fillColor), Color.green(fillColor), Color.blue(fillColor))
            circle.outlinePaint.strokeWidth = 2f
            offlineMap?.overlays?.add(circle)
        }

        val marker = Marker(offlineMap)
        marker.position = geoPoint
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        marker.title = "Current Location (Offline)"
        offlineMap?.overlays?.add(marker)
        offlineMap?.controller?.animateTo(geoPoint)
        offlineMap?.invalidate()
    }

    private fun handleWindowInsets() {
        val mainView = findViewById<View>(R.id.main)
        val headerLayout = findViewById<View>(R.id.headerLayout)
        val bottomCard = findViewById<View>(R.id.bottomCard)

        ViewCompat.setOnApplyWindowInsetsListener(mainView) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            
            // Match the padding/positioning of the stats page profile pill
            headerLayout.updatePadding(top = systemBars.top + 16.dpToPx())

            // Position bottom card with margin from bottom including navigation bar
            bottomCard.updateLayoutParams<android.view.ViewGroup.MarginLayoutParams> {
                bottomMargin = systemBars.bottom + 23.dpToPx()
            }

            insets
        }
    }

    private fun Int.dpToPx(): Int = (this * resources.displayMetrics.density).toInt()

    private fun handleRefreshClick() {
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val isGpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val isNetworkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

        if (!isGpsEnabled && !isNetworkEnabled) {
            showEnableLocationDialog()
        } else {
            fetchDeviceLocation()
        }
    }

    private fun showEnableLocationDialog() {
        AlertDialog.Builder(this)
            .setTitle("Location Services Disabled")
            .setMessage("Please enable location services to refresh and view accurate location data.")
            .setPositiveButton("Settings") { _, _ ->
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun fetchDeviceLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED && 
            ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            location?.let {
                val latLng = LatLng(it.latitude, it.longitude)
                updateUI(latLng)
            }
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        Log.d("MapDebug", "Google Map is READY")
        mMap = googleMap
        mMap?.uiSettings?.isZoomControlsEnabled = false
        mMap?.uiSettings?.isMyLocationButtonEnabled = false

        applyMapStyle()

        viewModel.locationState.value?.let {
            Log.d("MapDebug", "Updating UI with last known LatLng: $it")
            updateUI(it)
        }
    }

    private fun updateUI(latLng: LatLng) {
        mMap?.apply {
            clear()
            addMarker(MarkerOptions().position(latLng).title("Current Location"))

            viewModel.geofenceState.value?.let { (center, radius) ->
                val primaryColor = MaterialColors.getColor(this@ChildLocationActivity, com.google.android.material.R.attr.colorPrimary, Color.BLUE)
                addCircle(CircleOptions()
                    .center(center)
                    .radius(radius)
                    .strokeColor(Color.argb(100, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)))
                    .fillColor(Color.argb(50, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor)))
                    .strokeWidth(2f))
            }

            animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(this@ChildLocationActivity, Locale.getDefault())
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1)
                
                withContext(Dispatchers.Main) {
                    if (addresses?.isNotEmpty() == true) {
                        val addressLine = addresses[0].getAddressLine(0)
                        findViewById<TextView>(R.id.txtAddress)?.text = addressLine
                    } else {
                        findViewById<TextView>(R.id.txtAddress)?.text = "Address not found"
                    }
                    findViewById<TextView>(R.id.txtLastUpdated)?.text = "updated just now"
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    findViewById<TextView>(R.id.txtAddress)?.text = "${latLng.latitude}, ${latLng.longitude}"
                }
            }
        }
    }

    companion object {
        /**
         * CartoDB Dark Matter tile source for OSMDroid.
         * Used as the offline map layer in dark mode.
         * Tiles: dark navy background, light-on-dark labels — matches system dark theme.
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

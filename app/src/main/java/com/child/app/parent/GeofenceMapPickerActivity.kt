package com.child.app.parent

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.child.app.R
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.maps.android.compose.*

class GeofenceMapPickerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val childUid = intent.getStringExtra("childUid") ?: ""
        
        setContent {
            MaterialTheme {
                MapPickerScreen(
                    childUid = childUid,
                    onBack = { finish() },
                    onSaved = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapPickerScreen(
    childUid: String,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val defaultPos = LatLng(12.9716, 77.5946) // Bangalore default
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultPos, 15f)
    }

    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    
    var radius by remember { mutableFloatStateOf(200f) }
    var isSaving by remember { mutableStateOf(false) }

    val mapProperties = remember(isDark) {
        MapProperties(
            mapStyleOptions = if (isDark) {
                MapStyleOptions.loadRawResourceStyle(context, R.raw.map_style_dark)
            } else null
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Set Geo-Fence", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (childUid.isEmpty()) return@FloatingActionButton
                    isSaving = true
                    val target = cameraPositionState.position.target
                    val data = hashMapOf(
                        "latitude" to target.latitude,
                        "longitude" to target.longitude,
                        "radius" to radius.toInt(),
                        "type" to "static",
                        "createdAt" to System.currentTimeMillis()
                    )
                    
                    FirebaseFirestore.getInstance().collection("geofences")
                        .document(childUid)
                        .set(data)
                        .addOnSuccessListener {
                            onSaved()
                        }
                        .addOnFailureListener {
                            isSaving = false
                        }
                },
                containerColor = Color(0xFF6C63FF),
                contentColor = Color.White
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Default.Check, contentDescription = "Save")
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                properties = mapProperties,
                uiSettings = MapUiSettings(zoomControlsEnabled = false)
            ) {
                Circle(
                    center = cameraPositionState.position.target,
                    radius = radius.toDouble(),
                    fillColor = Color(0x336C63FF),
                    strokeColor = Color(0xFF6C63FF),
                    strokeWidth = 2f
                )
            }

            // Center Marker Overlay (Crosshair)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = Color.Red,
                    modifier = Modifier.size(12.dp, 2.dp)
                ) {}
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = Color.Red,
                    modifier = Modifier.size(2.dp, 12.dp)
                ) {}
            }

            // Radius Slider Card
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp, start = 16.dp, end = 16.dp)
                    .fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Radius", fontWeight = FontWeight.Medium)
                        Text("${radius.toInt()} meters", color = Color(0xFF6C63FF), fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = radius,
                        onValueChange = { radius = it },
                        valueRange = 50f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF6C63FF),
                            activeTrackColor = Color(0xFF6C63FF)
                        )
                    )
                }
            }
        }
    }
}

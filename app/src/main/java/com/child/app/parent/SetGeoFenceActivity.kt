package com.child.app.parent

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.child.app.ui.theme.ChildControlTheme
import com.child.app.viewmodel.GeofenceViewModel
import com.google.android.gms.maps.model.CameraPosition
import com.google.maps.android.compose.*

class SetGeoFenceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val childUid = intent.getStringExtra("childUid") ?: ""
        
        setContent {
            ChildControlTheme {
                GeofenceSettingsScreen(
                    childUid = childUid,
                    onBack = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeofenceSettingsScreen(
    childUid: String,
    onBack: () -> Unit,
    viewModel: GeofenceViewModel = viewModel()
) {
    val uiState = viewModel.uiState
    val context = LocalContext.current

    LaunchedEffect(childUid) {
        viewModel.initChild(childUid)
    }

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            Toast.makeText(context, "Geofence saved successfully", Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Geofence Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { viewModel.saveGeofence() },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Default.Check, contentDescription = "Save")
                }
            }
        }
    ) { padding ->
        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Map Preview Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .padding(16.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    val cameraPositionState = rememberCameraPositionState {
                        position = CameraPosition.fromLatLngZoom(uiState.center, 15f)
                    }
                    
                    // Sync camera with state if state changes from load
                    LaunchedEffect(uiState.center) {
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(uiState.center, 15f)
                    }

                    GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState,
                        onMapClick = { viewModel.updateCenter(it) }
                    ) {
                        Marker(state = MarkerState(position = uiState.center))
                        Circle(
                            center = uiState.center,
                            radius = uiState.radius.toDouble(),
                            fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            strokeColor = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2f
                        )
                    }
                }

                // Controls
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("Fence Radius", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Slider(
                                value = uiState.radius,
                                onValueChange = { viewModel.updateRadius(it) },
                                valueRange = 50f..1000f,
                                modifier = Modifier.weight(1f)
                            )
                            Text("${uiState.radius.toInt()}m", modifier = Modifier.padding(start = 8.dp))
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text("Fence Type", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Row(modifier = Modifier.padding(top = 8.dp)) {
                            FilterChip(
                                selected = uiState.type == "static",
                                onClick = { viewModel.updateType("static") },
                                label = { Text("Always On") }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            FilterChip(
                                selected = uiState.type == "temporary",
                                onClick = { viewModel.updateType("temporary") },
                                label = { Text("Temporary") }
                            )
                        }

                        if (uiState.type == "temporary") {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Duration (Minutes)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            OutlinedTextField(
                                value = uiState.durationMinutes.toString(),
                                onValueChange = { viewModel.updateDuration(it.toIntOrNull() ?: 0) },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(100.dp))
            }
        }
    }
}

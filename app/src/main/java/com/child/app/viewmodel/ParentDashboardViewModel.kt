package com.child.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChildInfo(
    val uid: String = "",
    val name: String = "",
    val avatarLetter: String = ""
)

data class ChildLocation(
    val latLng: LatLng? = null,
    val batteryLevel: Int = -1,
    val isCharging: Boolean = false,
    val status: String = "Waiting for location..."
)

data class GeofenceData(
    val center: LatLng = LatLng(0.0, 0.0),
    val radius: Double = 0.0
)

data class ParentDashboardUiState(
    val selectedChild: ChildInfo? = null,
    val screenTimeText: String = "0 min",
    val location: ChildLocation = ChildLocation(),
    val geofence: GeofenceData? = null,
    val isDeviceLocked: Boolean = false,
    val childDeviceName: String = "Unknown Device",
    val isLoading: Boolean = true
)

class ParentDashboardViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ParentDashboardUiState())
    val uiState: StateFlow<ParentDashboardUiState> = _uiState.asStateFlow()

    private var locationListener: ListenerRegistration? = null
    private var geofenceListener: ListenerRegistration? = null
    private var usageListener: ListenerRegistration? = null
    private var deviceStatusListener: ListenerRegistration? = null

    init {
        fetchFirstChild()
    }

    private fun fetchFirstChild() {
        val parentId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        
        FirebaseFirestore.getInstance().collection("pairings")
            .whereEqualTo("parentId", parentId)
            .limit(1)
            .get()
            .addOnSuccessListener { result ->
                val doc = result.documents.firstOrNull()
                if (doc != null) {
                    val childId = doc.getString("childId") ?: ""
                    val childName = doc.getString("childName") ?: "Child"
                    val childInfo = ChildInfo(childId, childName, childName.take(1).uppercase())
                    
                    _uiState.update { it.copy(selectedChild = childInfo, isLoading = false) }
                    
                    listenToChildData(childId)
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
    }

    private fun listenToChildData(childId: String) {
        listenToChildUsage(childId)
        listenToChildLocation(childId)
        listenToGeofence(childId)
        listenToDeviceStatus(childId)
    }

    private fun listenToChildUsage(childId: String) {
        usageListener?.remove()
        usageListener = FirebaseFirestore.getInstance().collection("usage").document(childId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    val totalTimeMs = snapshot.getLong("totalTime") ?: 0L
                    val minutes = totalTimeMs / 60000
                    val h = minutes / 60
                    val m = minutes % 60
                    val text = if (h > 0) "${h}h ${m}m" else "${m} min"
                    _uiState.update { it.copy(screenTimeText = text) }
                }
            }
    }

    private fun listenToChildLocation(childId: String) {
        locationListener?.remove()
        locationListener = FirebaseFirestore.getInstance().collection("childLocations").document(childId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    val lat = snapshot.getDouble("lat") ?: return@addSnapshotListener
                    val lng = snapshot.getDouble("lng") ?: return@addSnapshotListener
                    val battery = snapshot.getLong("batteryLevel")?.toInt() ?: -1
                    val isCharging = snapshot.getBoolean("isCharging") ?: false
                    
                    _uiState.update { 
                        it.copy(
                            location = ChildLocation(
                                latLng = LatLng(lat, lng),
                                batteryLevel = battery,
                                isCharging = isCharging,
                                status = "Live Location Updated"
                            )
                        )
                    }
                }
            }
    }

    private fun listenToGeofence(childId: String) {
        geofenceListener?.remove()
        geofenceListener = FirebaseFirestore.getInstance().collection("geofences").document(childId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    val lat = snapshot.getDouble("latitude") ?: return@addSnapshotListener
                    val lng = snapshot.getDouble("longitude") ?: return@addSnapshotListener
                    val radius = snapshot.getDouble("radius") ?: 0.0
                    _uiState.update { it.copy(geofence = GeofenceData(LatLng(lat, lng), radius)) }
                }
            }
    }

    private fun listenToDeviceStatus(childId: String) {
        deviceStatusListener?.remove()
        deviceStatusListener = FirebaseFirestore.getInstance().collection("deviceCommands").document(childId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    val command = snapshot.getString("command")
                    _uiState.update { it.copy(isDeviceLocked = command == "lock") }
                }
            }
    }

    fun toggleDeviceLock(locked: Boolean) {
        val childId = _uiState.value.selectedChild?.uid ?: return
        val command = if (locked) "lock" else "unlock"
        
        FirebaseFirestore.getInstance().collection("deviceCommands").document(childId)
            .set(mapOf("command" to command))
    }

    override fun onCleared() {
        super.onCleared()
        locationListener?.remove()
        geofenceListener?.remove()
        usageListener?.remove()
        deviceStatusListener?.remove()
    }
}

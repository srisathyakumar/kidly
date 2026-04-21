package com.child.app.child

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ChildLocationViewModel : ViewModel() {

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val childId = auth.currentUser?.uid ?: ""

    private val _locationState = MutableStateFlow<LatLng?>(null)
    val locationState: StateFlow<LatLng?> = _locationState.asStateFlow()

    private val _geofenceState = MutableStateFlow<Pair<LatLng, Double>?>(null)
    val geofenceState: StateFlow<Pair<LatLng, Double>?> = _geofenceState.asStateFlow()

    private val _childName = MutableStateFlow("")
    val childName: StateFlow<String> = _childName.asStateFlow()

    init {
        if (childId.isNotEmpty()) {
            listenToLocationUpdates()
            listenToGeofence()
            loadChildName()
        }
    }

    private fun listenToLocationUpdates() {
        firestore.collection("childLocations").document(childId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    val lat = snapshot.getDouble("lat") ?: 0.0
                    val lng = snapshot.getDouble("lng") ?: 0.0
                    _locationState.value = LatLng(lat, lng)
                }
            }
    }

    private fun listenToGeofence() {
        firestore.collection("geofences").document(childId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    val lat = snapshot.getDouble("latitude") ?: return@addSnapshotListener
                    val lng = snapshot.getDouble("longitude") ?: return@addSnapshotListener
                    val radius = snapshot.getDouble("radius") ?: 0.0
                    _geofenceState.value = LatLng(lat, lng) to radius
                }
            }
    }

    private fun loadChildName() {
        firestore.collection("users").document(childId).get()
            .addOnSuccessListener { doc ->
                _childName.value = doc.getString("name") ?: "User"
            }
    }
}

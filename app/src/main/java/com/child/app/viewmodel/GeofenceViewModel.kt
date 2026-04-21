package com.child.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class GeofenceUiState(
    val childUid: String = "",
    val center: LatLng = LatLng(12.9716, 77.5946), // Default Bangalore
    val radius: Float = 200f,
    val type: String = "static",
    val durationMinutes: Int = 0,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isSuccess: Boolean = false,
    val errorMessage: String? = null
)

class GeofenceViewModel : ViewModel() {
    var uiState by mutableStateOf(GeofenceUiState())
        private set

    private val firestore = FirebaseFirestore.getInstance()

    fun initChild(uid: String) {
        uiState = uiState.copy(childUid = uid)
        loadExistingGeofence()
    }

    private fun loadExistingGeofence() {
        if (uiState.childUid.isEmpty()) return
        
        uiState = uiState.copy(isLoading = true)
        viewModelScope.launch {
            try {
                val doc = firestore.collection("geofences").document(uiState.childUid).get().await()
                if (doc.exists()) {
                    val lat = doc.getDouble("latitude") ?: 12.9716
                    val lng = doc.getDouble("longitude") ?: 77.5946
                    uiState = uiState.copy(
                        center = LatLng(lat, lng),
                        radius = (doc.getLong("radius") ?: 200L).toFloat(),
                        type = doc.getString("type") ?: "static",
                        durationMinutes = (doc.getLong("duration") ?: 0L).toInt(),
                        isLoading = false
                    )
                } else {
                    uiState = uiState.copy(isLoading = false)
                }
            } catch (e: Exception) {
                uiState = uiState.copy(isLoading = false, errorMessage = "Failed to load geofence")
            }
        }
    }

    fun updateCenter(newCenter: LatLng) {
        uiState = uiState.copy(center = newCenter)
    }

    fun updateRadius(newRadius: Float) {
        uiState = uiState.copy(radius = newRadius)
    }

    fun updateType(newType: String) {
        uiState = uiState.copy(type = newType)
    }

    fun updateDuration(newDuration: Int) {
        uiState = uiState.copy(durationMinutes = newDuration)
    }

    fun saveGeofence() {
        if (uiState.childUid.isEmpty()) return
        
        uiState = uiState.copy(isSaving = true, errorMessage = null)
        
        val data = hashMapOf(
            "latitude" to uiState.center.latitude,
            "longitude" to uiState.center.longitude,
            "radius" to uiState.radius.toInt(),
            "type" to uiState.type,
            "duration" to uiState.durationMinutes,
            "updatedAt" to System.currentTimeMillis()
        )

        viewModelScope.launch {
            try {
                firestore.collection("geofences").document(uiState.childUid).set(data).await()
                uiState = uiState.copy(isSaving = false, isSuccess = true)
            } catch (e: Exception) {
                uiState = uiState.copy(isSaving = false, errorMessage = "Failed to save geofence")
            }
        }
    }

    fun clearSuccess() { uiState = uiState.copy(isSuccess = false) }
    fun clearError() { uiState = uiState.copy(errorMessage = null) }
}

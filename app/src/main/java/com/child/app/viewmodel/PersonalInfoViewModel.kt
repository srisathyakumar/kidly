package com.child.app.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class PersonalInfoUiState(
    val name: String = "",
    val email: String = "",
    val gender: String = "",
    val phone: String = "",
    val birthday: String = "",
    val language: String = "",
    val homeAddress: String = "",
    val workAddress: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isSuccess: Boolean = false
)

class PersonalInfoViewModel : ViewModel() {
    var uiState by mutableStateOf(PersonalInfoUiState())
        private set

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    init {
        loadUserData()
    }

    private fun loadUserData() {
        val uid = auth.currentUser?.uid ?: return
        uiState = uiState.copy(isLoading = true)
        
        viewModelScope.launch {
            try {
                val doc = firestore.collection("users").document(uid).get().await()
                if (doc.exists()) {
                    uiState = uiState.copy(
                        name = doc.getString("name") ?: "",
                        email = doc.getString("email") ?: "",
                        gender = doc.getString("gender") ?: "Not specified",
                        phone = doc.getString("phone") ?: "",
                        birthday = doc.getString("birthday") ?: "Not specified",
                        language = doc.getString("language") ?: "English",
                        homeAddress = doc.getString("homeAddress") ?: "",
                        workAddress = doc.getString("workAddress") ?: "",
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                uiState = uiState.copy(isLoading = false, errorMessage = "Failed to load data")
            }
        }
    }

    fun updateName(newName: String) { uiState = uiState.copy(name = newName) }
    fun updatePhone(newPhone: String) { uiState = uiState.copy(phone = newPhone) }
    fun updateHomeAddress(newAddress: String) { uiState = uiState.copy(homeAddress = newAddress) }
    fun updateWorkAddress(newAddress: String) { uiState = uiState.copy(workAddress = newAddress) }

    fun saveChanges() {
        val uid = auth.currentUser?.uid ?: return
        if (uiState.name.isBlank()) {
            uiState = uiState.copy(errorMessage = "Name cannot be empty")
            return
        }

        uiState = uiState.copy(isSaving = true, errorMessage = null)
        
        val updates = mapOf(
            "name" to uiState.name,
            "phone" to uiState.phone,
            "homeAddress" to uiState.homeAddress,
            "workAddress" to uiState.workAddress
        )

        viewModelScope.launch {
            try {
                firestore.collection("users").document(uid).update(updates).await()
                uiState = uiState.copy(isSaving = false, isSuccess = true)
            } catch (e: Exception) {
                uiState = uiState.copy(isSaving = false, errorMessage = "Failed to save changes")
            }
        }
    }
    
    fun clearSuccess() { uiState = uiState.copy(isSuccess = false) }
    fun clearError() { uiState = uiState.copy(errorMessage = null) }
}

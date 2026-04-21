package com.child.app.parent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AppUsageInfo(
    val packageName: String,
    val timeUsedMs: Long
)

class ChildAppsViewModel : ViewModel() {
    private val _appsList = MutableStateFlow<List<AppUsageInfo>>(emptyList())
    val appsList: StateFlow<List<AppUsageInfo>> = _appsList

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val firestore = FirebaseFirestore.getInstance()

    fun loadApps(childId: String) {
        if (childId.isEmpty()) return
        
        _isLoading.value = true
        firestore.collection("usage")
            .document(childId)
            .get()
            .addOnSuccessListener { doc ->
                val list = mutableListOf<AppUsageInfo>()
                @Suppress("UNCHECKED_CAST")
                val topApps = doc.get("topApps") as? List<Map<String, Any>>

                if (topApps != null) {
                    for (app in topApps) {
                        val pkg = app["pkg"] as? String ?: continue
                        val time = (app["time"] as? Number)?.toLong() ?: 0L

                        if (isSystemApp(pkg)) continue
                        list.add(AppUsageInfo(pkg, time))
                    }
                }
                list.sortByDescending { it.timeUsedMs }
                _appsList.value = list
                _isLoading.value = false
            }
            .addOnFailureListener {
                _isLoading.value = false
            }
    }

    private fun isSystemApp(packageName: String): Boolean {
        return packageName.contains("launcher") ||
                packageName.contains("systemui") ||
                packageName.contains("settings") ||
                packageName.contains("telecom") ||
                packageName.contains("permissioncontroller") ||
                packageName.contains("packageinstaller") ||
                packageName.startsWith("com.android.system") ||
                packageName.startsWith("android") ||
                packageName == "com.child.app" ||
                packageName == "com.guardian.safety.connect"
    }
}

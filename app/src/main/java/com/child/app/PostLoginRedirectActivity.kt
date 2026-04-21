package com.child.app

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.child.app.child.ChildDashboardActivity
import com.child.app.child.EnterPairCodeActivity
import com.child.app.parent.GeneratePairCodeActivity
import com.child.app.parent.ParentDashboardActivity
import com.child.app.ui.theme.ChildControlTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class PostLoginRedirectActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private val TAG = "Redirect"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            ChildControlTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Syncing profile...",
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        val user = auth.currentUser
        if (user == null) {
            Log.e(TAG, "No authenticated user found")
            goToLogin()
            return
        }

        Log.d(TAG, "Fetching user document for UID: ${user.uid}")

        firestore.collection("users")
            .document(user.uid)
            .get()
            .addOnSuccessListener { doc ->
                if (isFinishing) return@addOnSuccessListener

                if (!doc.exists()) {
                    Log.e(TAG, "User document does not exist for UID: ${user.uid}")
                    showErrorAndLogout("User profile not found in database. Please register a new account.")
                    return@addOnSuccessListener
                }

                val roleField = doc.getString("role")
                if (roleField == null) {
                    Log.e(TAG, "Role field is missing for UID: ${user.uid}")
                    showErrorAndLogout("User role is missing in your profile. Please register again.")
                    return@addOnSuccessListener
                }

                val role = roleField.trim().lowercase()
                Log.d(TAG, "User role found: $role")

                saveUserRoleLocally(role)
                checkPairingAndRedirect(user.uid, role)
            }
            .addOnFailureListener { e ->
                if (isFinishing) return@addOnFailureListener
                Log.e(TAG, "Firestore fetch failed", e)
                Toast.makeText(this, "Connection Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                window.decorView.postDelayed({
                    if (!isFinishing) goToLogin()
                }, 3000)
            }
    }

    private fun saveUserRoleLocally(role: String) {
        val prefs = com.child.app.utils.CryptoPrefs.get(this)
        prefs.edit().putString("user_role", role).apply()
        Log.d(TAG, "Role '$role' saved to SharedPreferences")
    }

    private fun savePairingStatusLocally(isPaired: Boolean) {
        val prefs = com.child.app.utils.CryptoPrefs.get(this)
        prefs.edit().putBoolean("is_paired", isPaired).apply()
        Log.d(TAG, "Pairing status '$isPaired' saved to SharedPreferences")
    }

    private fun checkPairingAndRedirect(uid: String, role: String) {
        val pairingQuery = if (role == "parent") {
            firestore.collection("pairings").whereEqualTo("parentId", uid)
        } else {
            firestore.collection("pairings").whereEqualTo("childId", uid)
        }

        pairingQuery.limit(1).get()
            .addOnSuccessListener { querySnapshot ->
                if (isFinishing) return@addOnSuccessListener

                val isPaired = !querySnapshot.isEmpty
                Log.d(TAG, "Role: $role, isPaired: $isPaired")

                savePairingStatusLocally(isPaired)

                if (isPaired && role == "child") {
                    val pairDoc = querySnapshot.documents[0]
                    val parentId = pairDoc.getString("parentId")
                    val childId = pairDoc.getString("childId")
                    if (pairDoc != null && pairDoc.exists()) {
                        val prefs = com.child.app.utils.CryptoPrefs.get(this)
                        prefs.edit()
                            .putString("parentUid", parentId)
                            .putString("childUid", childId)
                            .apply()
                    }
                }

                val intent = when (role) {
                    "parent" -> {
                        if (isPaired) Intent(this, ParentDashboardActivity::class.java)
                        else Intent(this, GeneratePairCodeActivity::class.java)
                    }
                    "child" -> {
                        if (isPaired) Intent(this, ChildDashboardActivity::class.java)
                        else Intent(this, EnterPairCodeActivity::class.java)
                    }
                    else -> null
                }

                if (intent != null) {
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    finish()
                } else {
                    showErrorAndLogout("Invalid role assigned ($role). Please contact support.")
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Pairing check failed", e)
                // Fallback to dashboards if pairing check fails? 
                // Better to show error to avoid inconsistent state
                Toast.makeText(this, "Error checking pairing status", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showErrorAndLogout(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        auth.signOut()
        window.decorView.postDelayed({
            if (!isFinishing) goToLogin()
        }, 3500)
    }

    private fun goToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}

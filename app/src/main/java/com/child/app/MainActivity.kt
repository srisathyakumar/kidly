package com.child.app

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import com.child.app.utils.CryptoPrefs
import android.util.Log
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.child.app.child.ChildDashboardActivity
import com.child.app.child.EnterPairCodeActivity
import com.child.app.parent.GeneratePairCodeActivity
import com.child.app.parent.ParentDashboardActivity
import com.google.firebase.auth.FirebaseAuth
import java.security.MessageDigest

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()

        // Check if user is already logged in
        if (auth.currentUser != null) {
            if (tryFastRedirect()) {
                return
            }
            startActivity(Intent(this, PostLoginRedirectActivity::class.java))
            finish()
            return
        }

        // Show Welcome Page if not logged in
        setContentView(R.layout.activity_main)

        findViewById<View>(R.id.main).let { mainView ->
            ViewCompat.setOnApplyWindowInsetsListener(mainView) { v, insets ->
                val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                v.updatePadding(
                    left = systemBars.left,
                    top = systemBars.top,
                    right = systemBars.right,
                    bottom = systemBars.bottom
                )
                insets
            }
        }

        findViewById<View>(R.id.btnLogin).setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
        }

        findViewById<View>(R.id.btnCreateAccount).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun tryFastRedirect(): Boolean {
        val prefs = CryptoPrefs.get(this)
        val role = prefs.getString("user_role", null)
        val isPaired = prefs.getBoolean("is_paired", false)
        val hasPairingData = prefs.contains("parentUid") || prefs.contains("childUid")

        if (role == null) return false

        val intent = when (role.lowercase()) {
            "parent" -> {
                // For parents, we check if they have at least one child paired
                if (isPaired) Intent(this, ParentDashboardActivity::class.java)
                else Intent(this, GeneratePairCodeActivity::class.java)
            }
            "child" -> {
                // For children, if we have pairing IDs stored, they are paired.
                if (isPaired || hasPairingData) Intent(this, ChildDashboardActivity::class.java)
                else Intent(this, EnterPairCodeActivity::class.java)
            }
            else -> null
        }

        return if (intent != null) {
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
            true
        } else {
            false
        }
    }
}

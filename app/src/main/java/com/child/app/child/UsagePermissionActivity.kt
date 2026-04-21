package com.child.app.child

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.child.app.R
import com.google.android.material.button.MaterialButton

class UsagePermissionActivity : AppCompatActivity() {

    private lateinit var txtStepDescription: TextView
    private lateinit var btnGrant: MaterialButton

    private val requestForegroundLocationLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            updateUI()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_usage_permission)

        txtStepDescription = findViewById(R.id.txtStepDescription)
        btnGrant = findViewById(R.id.btnGrantPermission)

        btnGrant.setOnClickListener {
            handleGrantButtonClick()
        }
    }

    override fun onResume() {
        super.onResume()
        updateUI()
    }

    private fun updateUI() {
        when {
            !hasUsagePermission() -> {
                txtStepDescription.text = "Grant Usage Access\n(Enable 'ChildControl' in settings)"
                btnGrant.text = "Grant Usage Access"
            }
            !hasForegroundLocationPermission() -> {
                txtStepDescription.text = "Grant Location Access\n(Select 'While using the app')"
                btnGrant.text = "Grant Location"
            }
            !hasBackgroundLocationPermission() -> {
                txtStepDescription.text = "Grant Background Location\n(Select 'Allow all the time')"
                btnGrant.text = "Set to 'Allow all the time'"
            }
            !hasBrowserRole() -> {
                txtStepDescription.text = "Set as Default Browser\n(Required for Safe Link Protection)"
                btnGrant.text = "Set as Default Browser"
            }
            else -> {
                finish()
            }
        }
    }

    private fun handleGrantButtonClick() {
        when {
            !hasUsagePermission() -> {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            !hasForegroundLocationPermission() -> {
                requestForegroundLocationLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
            !hasBackgroundLocationPermission() -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", packageName, null)
                        }
                        startActivity(intent)
                    } catch (e: Exception) {
                        startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }
                }
            }
            !hasBrowserRole() -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val roleManager = getSystemService(Context.ROLE_SERVICE) as android.app.role.RoleManager
                    if (roleManager.isRoleAvailable(android.app.role.RoleManager.ROLE_BROWSER)) {
                        val intent = roleManager.createRequestRoleIntent(android.app.role.RoleManager.ROLE_BROWSER)
                        startActivity(intent)
                    }
                }
            }
        }
    }

    private fun hasUsagePermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun hasForegroundLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasBackgroundLocationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun hasBrowserRole(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(Context.ROLE_SERVICE) as android.app.role.RoleManager
            return roleManager.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER)
        }
        return true
    }
}

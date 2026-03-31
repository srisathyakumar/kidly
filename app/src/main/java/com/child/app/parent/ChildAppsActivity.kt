package com.child.app.parent

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.child.app.R
import com.child.app.child.AppStatAdapter
import com.google.firebase.firestore.FirebaseFirestore

class ChildAppsActivity : AppCompatActivity() {

    private lateinit var recycler: RecyclerView

    // packageName + timeUsed
    private val appsList =
        mutableListOf<Pair<String, Long>>()

    private val firestore =
        FirebaseFirestore.getInstance()

    private lateinit var childId: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_child_apps)

        // ✅ RECEIVE CORRECT KEY
        childId =
            intent.getStringExtra("childUid") ?: ""

        // ✅ Safety check
        if (childId.isEmpty()) {
            Toast.makeText(
                this,
                "Child ID missing",
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }

        recycler =
            findViewById(R.id.recyclerApps)

        recycler.layoutManager =
            LinearLayoutManager(this)

        loadApps()
    }

    // 🔥 Load usage apps from Firebase
    private fun loadApps() {

        firestore.collection("usage")
            .document(childId)
            .get()
            .addOnSuccessListener { doc ->

                appsList.clear()
                val totalTime = doc.getLong("totalTime") ?: 0L

                @Suppress("UNCHECKED_CAST")
                val topApps = doc.get("topApps") as? List<Map<String, Any>>

                
                if (topApps != null) {
                    for (app in topApps) {
                        val pkg = app["pkg"] as? String ?: continue
                        val time = (app["time"] as? Number)?.toLong() ?: 0L

                        if (isSystemApp(pkg)) continue
                        appsList.add(Pair(pkg, time))
                    }
                }

                appsList.sortByDescending { it.second }
                
                val appStatItems = appsList.map { AppStatAdapter.AppStatItem.Usage(it.first, it.second) }
                recycler.adapter = AppStatAdapter(appStatItems, AppStatAdapter.AdapterType.USAGE_STATS) { pkg ->
                    openSetLimit(pkg)
                }

                if (appsList.isEmpty()) {
                    Toast.makeText(
                        this,
                        "No usage data found",
                        Toast.LENGTH_SHORT
                    ).show()
                }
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
                packageName == "com.child.app" || // hide own app
                packageName == "com.guardian.safety.connect"
    }

    // 🔒 Open limit screen
    private fun openSetLimit(
        packageName: String
    ) {

        val intent = Intent(
            this,
            SetScreenLimitActivity::class.java
        )

        intent.putExtra("childUid", childId)
        intent.putExtra("packageName", packageName)

        startActivity(intent)
    }
}

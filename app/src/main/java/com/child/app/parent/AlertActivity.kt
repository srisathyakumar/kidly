package com.child.app.parent

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.child.app.R
import com.google.android.material.appbar.MaterialToolbar
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class AlertActivity : AppCompatActivity() {

    private lateinit var rvAlerts: RecyclerView
    private lateinit var tvNoAlerts: TextView
    private val firestore = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_alert)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        rvAlerts = findViewById(R.id.rvAlerts)
        tvNoAlerts = findViewById(R.id.tvNoAlerts)
        rvAlerts.layoutManager = LinearLayoutManager(this)

        val childUid = intent.getStringExtra("childUid") ?: return

        listenToAlerts(childUid)
    }

    private fun listenToAlerts(childUid: String) {
        firestore.collection("alerts")
            .document(childUid)
            .collection("history")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    Log.e("AlertActivity", "Listen failed.", error)
                    return@addSnapshotListener
                }

                if (snapshots == null || snapshots.isEmpty) {
                    tvNoAlerts.visibility = View.VISIBLE
                    rvAlerts.visibility = View.GONE
                    return@addSnapshotListener
                }

                val alerts = snapshots.map { doc ->
                    AlertAdapter.AlertItem(
                        type = doc.getString("type") ?: "Unknown",
                        message = doc.getString("message") ?: "No message provided",
                        timestamp = doc.getLong("timestamp") ?: 0L,
                        severity = doc.getString("severity") ?: "Low"
                    )
                }

                tvNoAlerts.visibility = View.GONE
                rvAlerts.visibility = View.VISIBLE
                rvAlerts.adapter = AlertAdapter(alerts)
            }
    }
}

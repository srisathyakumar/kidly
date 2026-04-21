package com.child.app.parent

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.child.app.R
import com.google.firebase.firestore.FirebaseFirestore

class ChildControlActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_child_control)

        val childUid = intent.getStringExtra("childUid") ?: run {
            finish()
            return
        }

        findViewById<View>(R.id.btnUsage).setOnClickListener {
            val intent = Intent(this, ParentUsageActivity::class.java)
            intent.putExtra("childUid", childUid)
            startActivity(intent)
        }

        findViewById<View>(R.id.btnGeoFence).setOnClickListener {
            val intent = Intent(this, SetGeoFenceActivity::class.java)
            intent.putExtra("childUid", childUid)
            startActivity(intent)
        }

        findViewById<View>(R.id.btnMap).setOnClickListener {
            val intent = Intent(this, ParentMapActivity::class.java)
            intent.putExtra("childUid", childUid)
            startActivity(intent)
        }

        findViewById<View>(R.id.btnAlerts).setOnClickListener {
            val intent = Intent(this, SleepAnalysisActivity::class.java)
            intent.putExtra("childUid", childUid)
            startActivity(intent)
        }

        findViewById<View>(R.id.btnBedtime).setOnClickListener {
            val intent = Intent(this, SetBedtimeActivity::class.java)
            intent.putExtra("childUid", childUid)
            startActivity(intent)
        }

        findViewById<View>(R.id.btnLoudSignal).setOnClickListener {
            FirebaseFirestore.getInstance().collection("deviceCommands").document(childUid)
                .set(mapOf("command" to "loud_signal", "timestamp" to System.currentTimeMillis()))
                .addOnSuccessListener {
                    android.widget.Toast.makeText(this, "Loud signal command sent", android.widget.Toast.LENGTH_SHORT).show()
                }
        }
        
        findViewById<View>(R.id.toolbar).setOnClickListener {
            // Optional: handled by navigationIcon usually
        }
    }
}

package com.child.app.parent

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.child.app.R
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.google.firebase.firestore.FirebaseFirestore

import java.util.Locale

class SetBedtimeActivity : AppCompatActivity() {

    private lateinit var childUid: String
    private lateinit var bedtimeSwitch: MaterialSwitch
    private lateinit var txtStartTime: TextView
    private lateinit var txtEndTime: TextView
    
    private var startHour = 22
    private var startMinute = 0
    private var endHour = 7
    private var endMinute = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_set_bedtime)

        childUid = intent.getStringExtra("childUid") ?: run {
            finish()
            return
        }

        bedtimeSwitch = findViewById(R.id.bedtimeSwitch)
        txtStartTime = findViewById(R.id.txtStartTime)
        txtEndTime = findViewById(R.id.txtEndTime)

        findViewById<View>(R.id.toolbar).setOnClickListener { finish() }
        
        findViewById<View>(R.id.startTimeContainer).setOnClickListener {
            showTimePicker(startHour, startMinute) { h, m ->
                startHour = h
                startMinute = m
                txtStartTime.text = String.format(Locale.getDefault(), "%02d:%02d", h, m)
            }
        }

        findViewById<View>(R.id.endTimeContainer).setOnClickListener {
            showTimePicker(endHour, endMinute) { h, m ->
                endHour = h
                endMinute = m
                txtEndTime.text = String.format(Locale.getDefault(), "%02d:%02d", h, m)
            }
        }

        findViewById<View>(R.id.btnSave).setOnClickListener {
            saveBedtimeSettings()
        }

        loadCurrentSettings()
    }

    private fun showTimePicker(hour: Int, minute: Int, onTimeSelected: (Int, Int) -> Unit) {
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(hour)
            .setMinute(minute)
            .setTitleText("Select Time")
            .build()

        picker.addOnPositiveButtonClickListener {
            onTimeSelected(picker.hour, picker.minute)
        }
        picker.show(supportFragmentManager, "time_picker")
    }

    private fun loadCurrentSettings() {
        FirebaseFirestore.getInstance().collection("bedtimeSettings").document(childUid)
            .get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    val enabled = doc.getBoolean("enabled") ?: false
                    bedtimeSwitch.isChecked = enabled
                    
                    startHour = doc.getLong("startHour")?.toInt() ?: 22
                    startMinute = doc.getLong("startMinute")?.toInt() ?: 0
                    endHour = doc.getLong("endHour")?.toInt() ?: 7
                    endMinute = doc.getLong("endMinute")?.toInt() ?: 0
                    
                    txtStartTime.text = String.format(Locale.getDefault(), "%02d:%02d", startHour, startMinute)
                    txtEndTime.text = String.format(Locale.getDefault(), "%02d:%02d", endHour, endMinute)
                }
            }
    }

    private fun saveBedtimeSettings() {
        if (bedtimeSwitch.isChecked) {
            val startTotalMinutes = startHour * 60 + startMinute
            val endTotalMinutes = endHour * 60 + endMinute
            
            val durationMinutes = if (endTotalMinutes <= startTotalMinutes) {
                (1440 - startTotalMinutes) + endTotalMinutes
            } else {
                endTotalMinutes - startTotalMinutes
            }

            if (durationMinutes < 480) { // 8 hours * 60 minutes
                Toast.makeText(this, "Bedtime schedule must be at least 8 hours", Toast.LENGTH_LONG).show()
                return
            }
        }

        val settings = mapOf(
            "enabled" to bedtimeSwitch.isChecked,
            "startHour" to startHour,
            "startMinute" to startMinute,
            "endHour" to endHour,
            "endMinute" to endMinute,
            "updatedAt" to System.currentTimeMillis()
        )

        FirebaseFirestore.getInstance().collection("bedtimeSettings").document(childUid)
            .set(settings)
            .addOnSuccessListener {
                Toast.makeText(this, "Bedtime settings saved", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to save settings", Toast.LENGTH_SHORT).show()
            }
    }
}

package com.child.app.parent

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import com.child.app.R
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.*

class SleepAnalysisActivity : AppCompatActivity() {

    private lateinit var childUid: String
    private lateinit var sleepChart: BarChart
    private lateinit var recyclerView: RecyclerView
    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sleep_analysis)

        childUid = intent.getStringExtra("childUid") ?: run {
            finish()
            return
        }

        findViewById<View>(R.id.toolbar).setOnClickListener { finish() }
        sleepChart = findViewById(R.id.sleepChart)
        recyclerView = findViewById(R.id.recyclerSleepHistory)

        setupChart()
        loadSleepData()
    }

    private fun setupChart() {
        sleepChart.apply {
            description.isEnabled = false
            setDrawGridBackground(false)
            setDrawBarShadow(false)
            legend.isEnabled = false
            
            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                textColor = Color.GRAY
                granularity = 1f
            }
            
            axisLeft.apply {
                setDrawGridLines(true)
                gridColor = Color.LTGRAY
                textColor = Color.GRAY
                axisMinimum = 0f
                setDrawAxisLine(false)
            }
            axisRight.isEnabled = false
        }
    }

    private fun loadSleepData() {
        val twentyFourHoursAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000L)
        
        db.collection("sleep_data").document(childUid).collection("history")
            .whereGreaterThan("timestamp", twentyFourHoursAgo)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                val items = snapshot.documents.map { doc ->
                    val ts = doc.getLong("timestamp") ?: 0L
                    val intensity = doc.getString("intensity") ?: "Medium"
                    SleepHistoryItem(ts, intensity)
                }
                
                updateUI(items)
            }
    }

    private fun updateUI(items: List<SleepHistoryItem>) {
        // Update Chart
        val hourlyCounts = IntArray(24)
        val cal = Calendar.getInstance()
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)

        for (item in items) {
            cal.timeInMillis = item.timestamp
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            hourlyCounts[hour]++
        }

        val entries = ArrayList<BarEntry>()
        val labels = ArrayList<String>()
        
        // Show last 8 hours on chart
        for (i in 0 until 8) {
            val h = (currentHour - 7 + i + 24) % 24
            entries.add(BarEntry(i.toFloat(), hourlyCounts[h].toFloat()))
            labels.add(String.format("%02d:00", h))
        }

        val dataSet = BarDataSet(entries, "Disturbances")
        dataSet.color = Color.parseColor("#81C784")
        dataSet.setDrawValues(false)

        sleepChart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
        sleepChart.data = BarData(dataSet)
        sleepChart.invalidate()

        // Update List
        recyclerView.adapter = SleepHistoryAdapter(items)
    }

    data class SleepHistoryItem(val timestamp: Long, val intensity: String)

    private class SleepHistoryAdapter(private val items: List<SleepHistoryItem>) : 
        RecyclerView.Adapter<SleepHistoryAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val txtTime: TextView = view.findViewById(R.id.txtTime)
            val txtDetail: TextView = view.findViewById(R.id.txtDetail)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_sleep_disturbance, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            val sdf = SimpleDateFormat("HH:mm, MMM dd", Locale.getDefault())
            holder.txtTime.text = sdf.format(Date(item.timestamp))
            holder.txtDetail.text = "Disturbance detected (${item.intensity} intensity)"
        }

        override fun getItemCount() = items.size
    }
}

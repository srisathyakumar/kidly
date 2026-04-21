package com.child.app.child

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.util.TypedValue
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.child.app.R
import java.text.SimpleDateFormat
import java.util.*

class AnalysisActivity : AppCompatActivity() {

    private lateinit var txtTotalTime: TextView
    private lateinit var txtCurrentDate: TextView
    private lateinit var weeklyChart: WeeklyBarChartView
    private lateinit var recyclerUsage: RecyclerView
    private lateinit var btnPrevDate: View
    private lateinit var btnNextDate: ImageView

    private var selectedDayStart: Long = UsageDetailActivity.todayMidnight()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.statusBarColor = Color.parseColor("#F2F4F7")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        setContentView(R.layout.analysis)
        initViews()
        loadData()

        btnPrevDate.setOnClickListener { shiftDay(-1) }
        btnNextDate.setOnClickListener {
            if (!isToday()) shiftDay(+1)
        }
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        weeklyChart.onBarSelected = { barIndex ->
            val sundayOfWeek = UsageDetailActivity.sundayMidnightOf(selectedDayStart)
            val tappedDay    = sundayOfWeek + barIndex * UsageDetailActivity.DAY_MS
            selectedDayStart = minOf(tappedDay, UsageDetailActivity.todayMidnight())
            loadData()
        }
    }

    private fun initViews() {
        txtTotalTime   = findViewById(R.id.txtTotalTime)
        txtCurrentDate = findViewById(R.id.txtCurrentDate)
        weeklyChart    = findViewById(R.id.usageChart)
        recyclerUsage  = findViewById(R.id.recyclerUsage)
        btnPrevDate    = findViewById(R.id.btnPrevDate)
        btnNextDate    = findViewById(R.id.btnNextDate)
        recyclerUsage.layoutManager = LinearLayoutManager(this)
    }

    private fun isToday() = selectedDayStart >= UsageDetailActivity.todayMidnight()

    private fun shiftDay(delta: Int) {
        selectedDayStart += delta * UsageDetailActivity.DAY_MS
        if (selectedDayStart > UsageDetailActivity.todayMidnight()) selectedDayStart = UsageDetailActivity.todayMidnight()
        loadData()
    }

    private fun loadData() {
        updateDateText()
        updateForwardArrow()

        val sundayOfWeek = UsageDetailActivity.sundayMidnightOf(selectedDayStart)
        val selectedIdx  = dayOfWeekIdx(selectedDayStart)
        val today        = UsageDetailActivity.todayMidnight()

        val weeklyHours = FloatArray(7)
        var maxObserved = 0f
        for (i in 0 until 7) {
            val dayStart = sundayOfWeek + i * UsageDetailActivity.DAY_MS
            if (dayStart > today) {
                weeklyHours[i] = 0f
                continue
            }
            val dayEnd  = dayStart + UsageDetailActivity.DAY_MS
            val queryTo = minOf(dayEnd, System.currentTimeMillis())
            val data    = UsageHelper.getUsageDataForRange(
                this, dayStart, queryTo, 1, UsageDetailActivity.DAY_MS
            )
            val hours = (data.totalMs / 3_600_000f)
            weeklyHours[i] = hours
            if (hours > maxObserved) maxObserved = hours
        }

        var dynamicMax = Math.ceil(maxObserved.toDouble()).toInt()
        if (dynamicMax < 2) dynamicMax = 2 
        val axisMax = dynamicMax.toFloat()

        val selEnd  = selectedDayStart + UsageDetailActivity.DAY_MS
        val queryTo = minOf(selEnd, System.currentTimeMillis())
        val selData = UsageHelper.getUsageDataForRange(
            this, selectedDayStart, queryTo, 1, UsageDetailActivity.DAY_MS
        )
        val totalMs = selData.totalMs

        updateTotalTimeText(totalMs)

        val items = selData.appUsageMap.toList()
            .filter { it.second >= 1000L }
            .sortedByDescending { it.second }
            .map { AppStatAdapter.AppStatItem.Usage(it.first, it.second) }
        recyclerUsage.adapter = AppStatAdapter(items, AppStatAdapter.AdapterType.USAGE_STATS, null)

        val sundayOfSelected = sundayOfWeek
        val sundayOfToday    = UsageDetailActivity.sundayMidnightOf(today)

        val todayIdxInWeek = if (sundayOfSelected < sundayOfToday) {
            7
        } else if (sundayOfSelected > sundayOfToday) {
            -1
        } else {
            dayOfWeekIdx(today)
        }

        weeklyChart.setData(weeklyHours, axisMax, selectedIdx, todayIdxInWeek)
    }

    private fun dayOfWeekIdx(dayMidnight: Long): Int {
        val c = Calendar.getInstance(); c.timeInMillis = dayMidnight
        return c.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    private fun updateForwardArrow() {
        val isToday = isToday()
        btnNextDate.alpha      = if (isToday) 0.30f else 1.0f
        btnNextDate.isClickable = !isToday
    }

    private fun updateDateText() {
        val today = UsageDetailActivity.todayMidnight()
        val yesterday = today - UsageDetailActivity.DAY_MS
        
        txtCurrentDate.text = when (selectedDayStart) {
            today -> "Today"
            yesterday -> "Yesterday"
            else -> {
                val c = Calendar.getInstance(); c.timeInMillis = selectedDayStart
                val sdf = SimpleDateFormat("EEE dd MMM", Locale.getDefault())
                sdf.format(c.time)
            }
        }
    }

    private fun updateTotalTimeText(totalMs: Long) {
        val h   = totalMs / 3_600_000L
        val min = (totalMs % 3_600_000L) / 60_000L
        
        val rawText = when {
            h == 0L -> "$min mins"
            h == 1L && min == 0L -> "1 hour"
            h == 1L && min > 0L -> "1 hr, $min mins"
            h > 1L && min == 0L -> "$h hours"
            else -> "$h hrs, $min mins"
        }
        
        txtTotalTime.text = formatSpannableTime(rawText, 44f, 30f)
    }

    private fun formatSpannableTime(rawText: String, numberSp: Float, textSp: Float): SpannableString {
        val spannable = SpannableString(rawText)
        val numberPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, numberSp, resources.displayMetrics).toInt()
        val textPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSp, resources.displayMetrics).toInt()
        
        var i = 0
        while (i < rawText.length) {
            val start = i
            if (rawText[i].isDigit()) {
                while (i < rawText.length && rawText[i].isDigit()) i++
                spannable.setSpan(AbsoluteSizeSpan(numberPx), start, i, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else {
                while (i < rawText.length && !rawText[i].isDigit()) i++
                spannable.setSpan(AbsoluteSizeSpan(textPx), start, i, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return spannable
    }
}

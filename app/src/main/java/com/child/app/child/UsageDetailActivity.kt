package com.child.app.child

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.child.app.R
import java.text.SimpleDateFormat
import java.util.*

class UsageDetailActivity : AppCompatActivity() {

    private lateinit var txtTotalTime: TextView
    private lateinit var txtCurrentDate: TextView
    private lateinit var weeklyChart: WeeklyBarChartView
    private lateinit var recyclerUsage: RecyclerView
    private lateinit var btnPrevDate: View
    private lateinit var btnNextDate: ImageView

    // The currently-selected day. Always represents midnight (start of day).
    // We store it as a Long (epoch ms) for precision and to avoid Calendar clone bugs.
    private var selectedDayStart: Long = todayMidnight()

    private val DEFAULT_MAX_HOURS = 6f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.usage)
        initViews()
        loadData()

        btnPrevDate.setOnClickListener { shiftDay(-1) }
        btnNextDate.setOnClickListener {
            if (!isToday()) shiftDay(+1)
        }
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        // Bar tap: barIndex 0=Sun…6=Sat within the SAME week as selectedDayStart.
        // We compute the absolute Sunday midnight of that week, then add barIndex days.
        weeklyChart.onBarSelected = { barIndex ->
            val sundayOfWeek = sundayMidnightOf(selectedDayStart)
            val tappedDay    = sundayOfWeek + barIndex * DAY_MS
            // Never jump to a future day — clamp to today if needed
            selectedDayStart = minOf(tappedDay, todayMidnight())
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

    // ── Date helpers ─────────────────────────────────────────────────────────

    companion object {
        const val DAY_MS = 86_400_000L

        /** Midnight (00:00:00.000) of today in the device's local timezone. */
        fun todayMidnight(): Long {
            val c = Calendar.getInstance()
            c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
            c.set(Calendar.SECOND, 0);      c.set(Calendar.MILLISECOND, 0)
            return c.timeInMillis
        }

        /**
         * Given any epoch ms, returns the midnight of Sunday of the SAME week
         * in a locale-independent way (Sunday as first day).
         */
        fun sundayMidnightOf(epochMs: Long): Long {
            val c = Calendar.getInstance()
            c.timeInMillis = epochMs
            // Calculate offset to Sunday (Sunday is 1 in Calendar)
            val currentDayOfWeek = c.get(Calendar.DAY_OF_WEEK)
            val diff = currentDayOfWeek - Calendar.SUNDAY
            c.add(Calendar.DAY_OF_YEAR, -diff)
            
            c.set(Calendar.HOUR_OF_DAY, 0)
            c.set(Calendar.MINUTE, 0)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            return c.timeInMillis
        }
    }

    /** 0=Sun…6=Sat for a given day-start midnight. */
    private fun dayOfWeekIdx(dayMidnight: Long): Int {
        val c = Calendar.getInstance(); c.timeInMillis = dayMidnight
        return c.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0..6
    }

    private fun isToday() = selectedDayStart >= todayMidnight()

    private fun shiftDay(delta: Int) {
        selectedDayStart += delta * DAY_MS
        // Never go into the future
        if (selectedDayStart > todayMidnight()) selectedDayStart = todayMidnight()
        loadData()
    }

    // ── Load & display ────────────────────────────────────────────────────────

    private fun loadData() {
        updateDateText()
        updateForwardArrow()

        val sundayOfWeek = sundayMidnightOf(selectedDayStart)
        val selectedIdx  = dayOfWeekIdx(selectedDayStart)   // 0..6
        val today        = todayMidnight()

        // Fetch usage for every day of the current week (Sun–Sat).
        // Future days get 0; days beyond today also get 0.
        val weeklyHours = FloatArray(7)
        var maxObserved = 0f
        for (i in 0 until 7) {
            val dayStart = sundayOfWeek + i * DAY_MS
            if (dayStart > today) {
                weeklyHours[i] = 0f          // future → no bar
                continue
            }
            val dayEnd  = dayStart + DAY_MS
            val queryTo = minOf(dayEnd, System.currentTimeMillis())
            val data    = UsageHelper.getUsageDataForRange(
                this, dayStart, queryTo, 1, DAY_MS
            )
            val hours = (data.totalMs / 3_600_000f)
            weeklyHours[i] = hours
            if (hours > maxObserved) maxObserved = hours
        }

        // Determine dynamic max for the axis labels (e.g. 7.5h -> 8h, 6.2h -> 7h)
        var dynamicMax = Math.ceil(maxObserved.toDouble()).toInt()
        if (dynamicMax < 2) dynamicMax = 2 
        val axisMax = dynamicMax.toFloat()

        // Selected day detail
        val selEnd  = selectedDayStart + DAY_MS
        val queryTo = minOf(selEnd, System.currentTimeMillis())
        val selData = UsageHelper.getUsageDataForRange(
            this, selectedDayStart, queryTo, 1, DAY_MS
        )
        val totalMs = selData.totalMs

        updateTotalTimeText(totalMs)

        val items = selData.appUsageMap.toList()
            .filter { it.second >= 1000L } // Only show apps used for at least 1 second
            .sortedByDescending { it.second }
            .map { AppStatAdapter.AppStatItem.Usage(it.first, it.second) }
        recyclerUsage.adapter = AppStatAdapter(items, AppStatAdapter.AdapterType.USAGE_STATS, null)

        // Determine today's index relative to the week being displayed
        val sundayOfSelected = sundayOfWeek
        val sundayOfToday    = sundayMidnightOf(today)

        val todayIdxInWeek = if (sundayOfSelected < sundayOfToday) {
            7 // Entire week is in the past
        } else if (sundayOfSelected > sundayOfToday) {
            -1 // Entire week is in the future
        } else {
            dayOfWeekIdx(today) // Current week
        }

        // Push data + today index to chart
        weeklyChart.setData(weeklyHours, axisMax, selectedIdx, todayIdxInWeek)
    }

    private fun updateForwardArrow() {
        val isToday = isToday()
        btnNextDate.alpha      = if (isToday) 0.30f else 1.0f
        btnNextDate.isClickable = !isToday
    }

    private fun updateDateText() {
        val today = todayMidnight()
        val yesterday = today - DAY_MS
        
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

// ─────────────────────────────────────────────────────────────────────────────
//  WeeklyBarChartView
//  Exact visual match to image 1:
//   • Wide pill-shaped bars (gray background track, green fill from bottom)
//   • Y-axis labels on the right: "6 h", "3 h", "0 min"
//   • Horizontal dashed guide lines at 0 / 3 h / 6 h
//   • Day labels S M T W T F S below bars
//   • Tapped / selected bar uses a brighter green
//   • Future bars (after today) stay pure gray
//   • Touch: tap any bar → onBarSelected(barIndex 0..6)
// ─────────────────────────────────────────────────────────────────────────────
class WeeklyBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onBarSelected: ((Int) -> Unit)? = null

    private var weeklyHours = FloatArray(7)
    private var maxHours    = 6f
    private var selectedIdx = -1     // which bar is highlighted (selected day)
    private var todayIdx    = -1     // which bar is "today" (future bars after this = gray)

    private val dayLabels = arrayOf("S", "M", "T", "W", "T", "F", "S")

    // Paints ──────────────────────────────────────────────────────────────────

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E4E4E4")
        style = Paint.Style.FILL
    }

    // Normal blue fill (unselected days with data)
    private val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00C853.toInt()
        style = Paint.Style.FILL
        alpha = 180
    }

    // Selected bar blue (darker)
    private val blueSelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00C853.toInt()
        style = Paint.Style.FILL
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color     = Color.parseColor("#938F99")
    }

    private val yLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        color     = Color.parseColor("#938F99")
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color       = Color.parseColor("#E0E0E0")
        strokeWidth = 1.5f
        style       = Paint.Style.STROKE
        pathEffect  = android.graphics.DashPathEffect(floatArrayOf(8f, 6f), 0f)
    }

    private val barRect = RectF()
    private val barCenters = FloatArray(7)  // center X of each bar for touch detection
    private var barHalfWidth = 0f
    private val typedValue = TypedValue()

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * @param hours        array [7] of usage hours per day (Sun=0 … Sat=6). Past only.
     * @param max          axis maximum (e.g. 6f)
     * @param selectedBar  which bar index is currently selected (highlighted)
     * @param todayBar     index of today; bars after this index are future → pure gray
     */
    fun setData(hours: FloatArray, max: Float, selectedBar: Int, todayBar: Int) {
        weeklyHours = hours
        maxHours    = if (max <= 0f) 6f else max
        selectedIdx = selectedBar
        todayIdx    = todayBar
        invalidate()
    }

    // ── Touch ─────────────────────────────────────────────────────────────────

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val x   = event.x
            val hit = (0 until 7).minByOrNull { Math.abs(barCenters[it] - x) } ?: return true
            
            // Logic check: todayIdx represents where "today" is in THIS chart's week.
            // If todayIdx is 7, all bars are clickable. If -1, none.
            val isClickable = if (todayIdx >= 7) true 
                             else if (todayIdx < 0) false
                             else hit <= todayIdx

            if (isClickable) {
                selectedIdx = hit
                invalidate()
                onBarSelected?.invoke(hit)
            }
        }
        return true
    }

    // ── Draw ──────────────────────────────────────────────────────────────────

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val vw = width.toFloat()
        val vh = height.toFloat()

        // Sync with Theme
        context.theme.resolveAttribute(com.google.android.material.R.attr.colorOutlineVariant, typedValue, true)
        gridPaint.color = typedValue.data
        context.theme.resolveAttribute(com.google.android.material.R.attr.colorOnSurfaceVariant, typedValue, true)
        labelPaint.color = typedValue.data
        yLabelPaint.color = typedValue.data
        context.theme.resolveAttribute(android.R.attr.colorBackground, typedValue, true)
        bgPaint.color = typedValue.data

        // Dimensions (calibrated to look like image 1)
        val yLabelWidth = dp(40f)    // increased to create more space between bars and labels
        val bottomPad   = dp(24f)    // X-label row height
        val topPad      = dp(45f)    // increased top pad to reduce bar height

        val chartW = vw - yLabelWidth
        val chartH = vh - bottomPad - topPad

        val barCount   = 7
        // Match image: bars are wide with small gaps between them
        val gap        = dp(18f)
        val totalGap   = gap * (barCount + 1)
        val barWidth   = (chartW - totalGap) / barCount

        barHalfWidth = barWidth / 2f
        val radius = dp(5f)   // reduced corner radius

        labelPaint.textSize  = sp(12f)
        yLabelPaint.textSize = sp(11f)
        yLabelPaint.textAlign = Paint.Align.RIGHT

        // ── Guide lines + Y labels ──────────────────────────────f─────────────
        //   Lines at 0 min, half, and dynamic max
        //   Note: maxHours is now at 80% of chart height so bars can go slightly above it if needed
        val hMid = (maxHours / 2).toInt()
        val hTop = maxHours.toInt()

        val yLevels = listOf(
            0f             to "0h",
            maxHours / 2f  to "${hMid}h",
            maxHours       to "${hTop}h"
        )

        // Adjust how we map values to Y so hTop is exactly at the top line
        val chartMaxCapacity = maxHours

        for ((value, label) in yLevels) {
            val ratio = value / chartMaxCapacity
            val y     = topPad + chartH * (1f - ratio)

            // horizontal dashed line
            canvas.drawLine(gap, y, chartW - dp(12f), y, gridPaint)

            // Y label to the right of the chart area, symmetric with left gap
            val fm     = yLabelPaint.fontMetrics
            val textY  = y - (fm.ascent + fm.descent) / 2f
            canvas.drawText(label, vw - gap, textY, yLabelPaint)
        }

        // ── Bars ─────────────────────────────────────────────────────────────
        for (i in 0 until barCount) {
            val centerX = gap + barWidth / 2f + i * (barWidth + gap)
            val left    = centerX - barWidth / 2f
            val right   = centerX + barWidth / 2f
            barCenters[i] = centerX

            val barBottom = topPad + chartH

            // 2. Fill (only for past/today bars with usage > 0)
            val isFuture = todayIdx >= 0 && i > todayIdx
            if (!isFuture) {
                val hours = weeklyHours.getOrElse(i) { 0f }
                if (hours > 0f) {
                    val ratio      = (hours / chartMaxCapacity).coerceIn(0f, 1f)
                    // Minimum visual height so tiny usage is still visible
                    val minRatio   = 0.06f
                    val fillRatio  = maxOf(ratio, minRatio)
                    val fillHeight = fillRatio * chartH
                    val fillTop    = barBottom - fillHeight

                    barRect.set(left, fillTop, right, barBottom)
                    val paint = if (i == selectedIdx) blueSelPaint else bluePaint
                    canvas.drawRoundRect(barRect, radius, radius, paint)
                }
            }

            // 3. X-axis label
            val fm     = labelPaint.fontMetrics
            val labelY = barBottom + dp(6f) - fm.ascent
            canvas.drawText(dayLabels[i], centerX, labelY, labelPaint)
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun dp(v: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    private fun sp(v: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)
}

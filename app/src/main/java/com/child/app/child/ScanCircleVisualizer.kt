package com.child.app.child

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator

class ScanCircleVisualizer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var waveColor = Color.parseColor("#64B5F6")
    private var progress = 0
    private var isScanning = false
    
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private var animator: ValueAnimator? = null
    private var phase = 0f

    fun setWaveColor(color: Int) {
        this.waveColor = color
        paint.color = color
        invalidate()
    }

    fun setProgress(progress: Int) {
        this.progress = progress
        invalidate()
    }

    fun startScan() {
        isScanning = true
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2000
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun stopScan() {
        isScanning = false
        animator?.cancel()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val centerX = width / 2f
        val centerY = height / 2f
        val maxRadius = minOf(centerX, centerY) * 0.9f

        paint.color = waveColor
        
        if (isScanning) {
            // Draw multiple expanding rings
            for (i in 0..2) {
                val ringProgress = (phase + i / 3.0f) % 1.0f
                val radius = maxRadius * ringProgress
                paint.alpha = ((1.0f - ringProgress) * 255).toInt()
                canvas.drawCircle(centerX, centerY, radius, paint)
            }
        } else {
            // Static state or different visualization
            paint.alpha = 255
            canvas.drawCircle(centerX, centerY, maxRadius * 0.8f, paint)
        }
    }
}

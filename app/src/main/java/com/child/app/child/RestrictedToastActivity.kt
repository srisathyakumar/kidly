package com.child.app.child

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class RestrictedToastActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val shape = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 40f // Add corner radius
            setColor(0xCC000000.toInt())
        }

        val textView = TextView(this).apply {
            text = "Content restricted"
            background = shape
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(48, 24, 48, 24)
            gravity = android.view.Gravity.CENTER
            textSize = 16f
        }
        
        setContentView(textView)
        
        // Auto-close after 2 seconds
        Handler(Looper.getMainLooper()).postDelayed({
            finish()
        }, 2000)
    }
}

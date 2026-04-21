package com.child.app.child

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.child.app.R
import com.google.android.material.button.MaterialButton

class HarmfulSiteActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Use a dialog theme or set window attributes to look like a dialog
        supportRequestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        setContentView(R.layout.activity_harmful_site)
        
        window.setBackgroundDrawableResource(android.R.color.transparent)
        window.setLayout(
            (resources.displayMetrics.widthPixels * 0.85).toInt(),
            android.view.WindowManager.LayoutParams.WRAP_CONTENT
        )

        val url = intent.getStringExtra("blocked_url") ?: "Unknown URL"
        
        findViewById<TextView>(R.id.txtUrl).text = url

        findViewById<MaterialButton>(R.id.btnClose).setOnClickListener {
            // Close the warning and return to whatever the child was doing
            finish()
        }
    }
}

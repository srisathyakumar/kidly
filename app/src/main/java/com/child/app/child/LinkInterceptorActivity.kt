package com.child.app.child

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.child.app.R
import com.child.app.utils.LinkAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LinkInterceptorActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Ensure we look like a dialog/translucent overlay
        supportRequestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        setContentView(R.layout.activity_link_interceptor)
        
        window.setBackgroundDrawableResource(android.R.color.transparent)
        window.setLayout(
            (resources.displayMetrics.widthPixels * 0.85).toInt(),
            android.view.WindowManager.LayoutParams.WRAP_CONTENT
        )

        val intentUrl = intent.dataString

        if (intentUrl == null) {
            finish()
            return
        }

        analyzeAndRoute(intentUrl)
    }

    private fun analyzeAndRoute(url: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val isSafe = LinkAnalyzer.isSafe(url)

            withContext(Dispatchers.Main) {
                if (isSafe) {
                    openSafeUrl(url)
                } else {
                    blockHarmfulUrl(url)
                }
                finish()
            }
        }
    }

    private fun openSafeUrl(url: String) {
        val targetIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        
        // Find all apps that can handle this URL
        val resolveInfoList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                targetIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(targetIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }

        // We must exclude our own app (this interceptor) to prevent an infinite loop
        val realBrowser = resolveInfoList.firstOrNull { it.activityInfo.packageName != packageName }

        if (realBrowser != null) {
            // Explicitly route to the actual browser (e.g., Chrome, Firefox)
            targetIntent.setPackage(realBrowser.activityInfo.packageName)
            try {
                startActivity(targetIntent)
            } catch (e: Exception) {
                Log.e("LinkInterceptor", "Failed to launch safe URL via real browser", e)
            }
        } else {
            Log.e("LinkInterceptor", "No other browser found to handle the URL!")
            // If no other browser is found, we might just have to fail gracefully,
            // otherwise we risk an infinite loop if we start an implicit intent while we are default.
        }
    }

    private fun blockHarmfulUrl(url: String) {
        val blockIntent = Intent(this, HarmfulSiteActivity::class.java)
        blockIntent.putExtra("blocked_url", url)
        // Ensure it opens as a new task to stay on top
        blockIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(blockIntent)
    }
}

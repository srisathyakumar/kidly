package com.child.app.utils

import kotlinx.coroutines.delay
import java.util.Locale

object LinkAnalyzer {
    
    // Simple heuristic blacklist for demonstration/prototype purposes.
    // In a production environment, this would call the Google Safe Browsing API 
    // or a specialized backend service.
    private val blockedKeywords = listOf(
        "malware",
        "phishing",
        "hack",
        "virus",
        "steal",
        "free-robux",
        "adult",
        "xxx",
        "pornhub",
        "betting",
        "casino"
    )

    /**
     * Analyzes the given URL to determine if it is safe for the child to open.
     */
    suspend fun isSafe(url: String): Boolean {
        // Simulate an API request/analysis delay of 1.5s to ensure child can't bypass
        delay(1500)
        
        val lowerUrl = url.lowercase(Locale.getDefault())
        
        // Use regex for more precise matching to avoid false positives (e.g., "hackathon")
        for (kw in blockedKeywords) {
            val regex = when (kw) {
                "hack" -> Regex("hack(?!athon|s|ed|er|ing)", RegexOption.IGNORE_CASE)
                "xxx" -> Regex("xxx", RegexOption.IGNORE_CASE)
                else -> Regex(Regex.escape(kw), RegexOption.IGNORE_CASE)
            }
            
            if (regex.containsMatchIn(lowerUrl)) {
                return false
            }
        }
        
        return true
    }
}

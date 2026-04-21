package com.child.app.utils

object ContentFilter {
    val blockedKeywords = listOf(
        "porn", "bet", "casino", "illegal", "nudity", "blood", "drugs", "alcohol", 
        "gambling", "adult", "violence", "weapons", "sex", "xxx", "betting",
        "malware", "phishing", "hack", "virus", "steal", "free-robux"
    )

    fun isBlocked(text: String?): Boolean {
        return findBlockedKeyword(text) != null
    }

    fun findBlockedKeyword(text: String?): String? {
        if (text.isNullOrEmpty()) return null
        if (text.length < 3 && !text.lowercase().contains("xxx")) return null
        
        val lowerText = text.lowercase()
        
        // Ignore common browser utility words or false positives if needed
        if (lowerText == "history" || lowerText == "bookmarks" || lowerText == "new tab" || lowerText == "google") return null

        for (kw in blockedKeywords) {
            val regex = when (kw) {
                // "bet": match "bet", "betting", "bet365" but ignore "better", "between", "beta", "alphabet"
                "bet" -> Regex("\\bbet(?!ter|ween|a)\\w*", RegexOption.IGNORE_CASE)
                "sex" -> Regex("\\bsex(?!tant|ual|ualize)\\w*", RegexOption.IGNORE_CASE)
                "xxx" -> Regex("xxx", RegexOption.IGNORE_CASE)
                else -> Regex("\\b$kw\\w*", RegexOption.IGNORE_CASE)
            }
            
            if (regex.containsMatchIn(lowerText)) {
                return kw
            }
        }
        return null
    }
}

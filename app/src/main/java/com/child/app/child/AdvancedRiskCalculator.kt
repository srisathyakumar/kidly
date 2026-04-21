package com.child.app.child

object AdvancedRiskCalculator {

    data class Result(
        val extraRisk: Int,
        val reasons: List<String>
    )

    private val HIGH_RISK_PERMISSIONS = setOf(
        "android.permission.BIND_ACCESSIBILITY_SERVICE",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.WRITE_SECURE_SETTINGS"
    )

    private val PRIVACY_SENSITIVE_PERMISSIONS = setOf(
        "android.permission.READ_SMS",
        "android.permission.SEND_SMS",
        "android.permission.READ_CONTACTS",
        "android.permission.RECORD_AUDIO",
        "android.permission.CAMERA",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.READ_CALL_LOG"
    )

    private val SUSPICIOUS_KEYWORDS = listOf(
        "spy", "tracker", "monitor", "casino", "bet", "gamble", "loan", "cash", "credit"
    )

    fun analyze(permissions: Array<String>?, installer: String?, packageName: String?): Result {
        var risk = 0
        val reasons = mutableListOf<String>()

        if (permissions == null) return Result(0, emptyList())

        val permsSet = permissions.toSet()
        val hasInternet = permsSet.any { it.contains("INTERNET") }

        // 1. Critical Permission Analysis
        for (perm in permsSet) {
            if (HIGH_RISK_PERMISSIONS.contains(perm)) {
                risk += 25
                reasons.add("Highly sensitive permission: ${perm.substringAfterLast(".")}")
            }
        }

        // 2. Data Exfiltration Combinations
        if (hasInternet) {
            if (permsSet.any { it.contains("READ_CONTACTS") }) {
                risk += 15
                reasons.add("Data exfiltration risk: Internet + Contacts")
            }
            if (permsSet.any { it.contains("READ_SMS") }) {
                risk += 20
                reasons.add("Data exfiltration risk: Internet + SMS access")
            }
            if (permsSet.any { it.contains("STORAGE") }) {
                risk += 10
                reasons.add("Can access and transmit local files")
            }
        }

        // 3. Privacy Accumulation
        val privacyCount = permsSet.count { PRIVACY_SENSITIVE_PERMISSIONS.contains(it) }
        if (privacyCount >= 4) {
            risk += 15
            reasons.add("Extensive privacy-invasive permissions ($privacyCount)")
        }

        // 4. Source & Installation Analysis
        val isPlayStore = installer == "com.android.vending"
        if (!isPlayStore) {
            val isKnownAltStore = packageName?.let { pkg ->
                listOf("fdroid", "aptoide", "apkpure", "uptodown").any { pkg.contains(it, true) }
            } ?: false
            
            if (isKnownAltStore) {
                risk += 10
                reasons.add("Installed from alternative store")
            } else {
                risk += 20
                reasons.add("Sideloaded (Unknown source)")
            }
        }

        // 5. Package Name Heuristics
        packageName?.lowercase()?.let { pkg ->
            for (keyword in SUSPICIOUS_KEYWORDS) {
                if (pkg.contains(keyword)) {
                    risk += 15
                    reasons.add("Suspicious keyword in package: $keyword")
                    break
                }
            }
        }

        return Result(risk.coerceAtMost(100), reasons)
    }
}

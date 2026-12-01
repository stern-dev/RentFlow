package com.example.data.security

/**
 * Utilities for masking PII (National IDs, phone numbers, account suffixes) and
 * redacting sensitive M-Pesa balance/phone details from snippets and release logs.
 */
object PrivacyRedaction {

    private val balanceClauseRegex = Regex(
        """(?i)(?:new\s+m-?pesa\s+balance\s+is|balance\s+is)\s+(?:ksh|kes)\.?\s*[0-9,]+(?:\.[0-9]{1,2})?\.?"""
    )
    private val txCostClauseRegex = Regex(
        """(?i)(?:transaction\s+cost,?\s*)(?:ksh|kes)\.?\s*[0-9,]+(?:\.[0-9]{1,2})?\.?"""
    )
    private val kenyanPhoneRegex = Regex("""(\+?254|0)([17]\d{2})\d{3}(\d{3})""")
    private val emailRegex = Regex("""[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val bearerOrTokenRegex = Regex("""(?i)(bearer\s+|token["':=\s]+)[A-Za-z0-9\-._~+/]+=*""")

    fun maskIdNumber(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        if (clean.length <= 4) return "••••"
        val visibleTail = clean.takeLast(4)
        val maskCount = (clean.length - 4).coerceIn(3, 6)
        return "${"•".repeat(maskCount)}$visibleTail"
    }

    fun maskPhoneNumber(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        val digitsOnly = clean.filter { it.isDigit() || it == '+' }
        if (digitsOnly.length <= 6) return "••••${digitsOnly.takeLast(2)}"
        val prefixLen = if (digitsOnly.startsWith("+")) 5 else 4
        val prefix = digitsOnly.take(prefixLen)
        val suffix = digitsOnly.takeLast(3)
        return "$prefix•••$suffix"
    }

    fun maskAccountSuffix(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        if (clean.length <= 4) return "••••"
        return "${"•".repeat((clean.length - 4).coerceIn(3, 6))}${clean.takeLast(4)}"
    }

    fun sanitizeMpesaSnippet(raw: String): String {
        val collapsed = raw.trim().replace(Regex("""\s+"""), " ")
        if (collapsed.isBlank()) return ""
        val withoutBalance = balanceClauseRegex.replace(collapsed, "New balance: [Redacted].")
        val withoutCost = txCostClauseRegex.replace(withoutBalance, "")
        val maskedPhones = kenyanPhoneRegex.replace(withoutCost) { match ->
            "${match.groupValues[1]}${match.groupValues[2]}•••${match.groupValues[3]}"
        }
        return maskedPhones
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(220)
    }

    fun redactLogText(raw: String?): String {
        val text = raw?.trim().orEmpty()
        if (text.isBlank()) return ""
        val noEmails = emailRegex.replace(text, "[redacted-email]")
        val noPhones = kenyanPhoneRegex.replace(noEmails, "[redacted-phone]")
        return bearerOrTokenRegex.replace(noPhones) { match ->
            "${match.groupValues[1]}[redacted-token]"
        }
    }
}

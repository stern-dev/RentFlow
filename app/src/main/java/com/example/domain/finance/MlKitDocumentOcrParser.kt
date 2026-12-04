package com.example.domain.finance

import com.example.data.ai.DocumentOcrExtraction
import com.example.domain.model.DocumentType
import com.example.domain.security.IdentityVerificationHelper
import kotlin.math.roundToLong

data class IdOcrMatchResult(
    val matched: Boolean,
    val normalizedEntered: String,
    val matchedCandidate: String?,
    val candidates: List<String>,
    val summaryReason: String
)

object MlKitDocumentOcrParser {

    private val mpesaCodeRegex = Regex(
        """(?i)(?:m-?pesa|ref(?:erence)?|code|txn|receipt(?:\s*no\.?)?|confirmed)[:\s#-]*([A-Z0-9]{8,14})\b"""
    )
    private val standaloneMpesaCodeRegex = Regex("""\b([A-Z]{2,3}[A-Z0-9]{7,8})\b""")
    private val structuredRefRegex = Regex("""(?i)\b((?:LSE|INV|RCP|EXP|PAY)-[A-Z0-9-]{3,24})\b""")

    private val kesAmountRegex = Regex(
        """(?i)(?:KES|KSH|KSHS|K\.?SH\.?)\s*[:.]?\s*([0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\.([0-9]{1,2}))?"""
    )
    private val labeledAmountRegex = Regex(
        """(?i)(?:total|amount|rent|paid|balance|deposit)[:\s]*(?:KES|KSH)?\s*([0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\.([0-9]{1,2}))?"""
    )

    private val isoDateRegex = Regex("""\b(20[0-9]{2}[-/](?:0?[1-9]|1[0-2])[-/](?:0?[1-9]|[12][0-9]|3[01]))\b""")
    private val slashDateRegex = Regex("""\b((?:0?[1-9]|[12][0-9]|3[01])[/-](?:0?[1-9]|1[0-2])[/-]20[0-9]{2})\b""")
    private val namedDateRegex = Regex(
        """(?i)\b((?:0?[1-9]|[12][0-9]|3[01])\s+(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)\s+20[0-9]{2})\b"""
    )

    fun parse(
        rawText: String,
        hintType: DocumentType? = null
    ): DocumentOcrExtraction {
        val cleaned = rawText
            .replace("\r\n", "\n")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")

        if (cleaned.isBlank()) {
            val fallbackType = hintType ?: DocumentType.OTHER
            return DocumentOcrExtraction(
                title = fallbackType.label,
                documentType = fallbackType,
                referenceCode = null,
                amountCents = null,
                documentDate = null,
                summary = "Scanned document ready — no printed text detected on page.",
                source = com.example.domain.model.DocumentOcrSource.ML_KIT
            )
        }

        val detectedType = classifyDocumentType(cleaned, hintType)
        val referenceCode = extractReference(cleaned)
        val amountCents = extractAmountCents(cleaned)
        val dateText = extractDate(cleaned)
        val suggestedTitle = buildSuggestedTitle(
            cleaned = cleaned,
            detectedType = detectedType,
            referenceCode = referenceCode,
            dateText = dateText
        )
        val summary = buildSummary(
            cleaned = cleaned,
            detectedType = detectedType,
            referenceCode = referenceCode,
            amountCents = amountCents,
            dateText = dateText
        )

        return DocumentOcrExtraction(
            title = suggestedTitle.take(120),
            documentType = detectedType,
            referenceCode = referenceCode?.take(60),
            amountCents = amountCents,
            documentDate = dateText?.take(40),
            summary = summary.take(450),
            source = com.example.domain.model.DocumentOcrSource.ML_KIT
        )
    }

    internal fun classifyDocumentType(text: String, hintType: DocumentType?): DocumentType {
        val lower = text.lowercase()
        val leaseSignals = listOf(
            "tenancy agreement",
            "lease agreement",
            "rental agreement",
            "landlord",
            "lessee",
            "lessor",
            "monthly rent",
            "security deposit",
            "notice period",
            "premises"
        ).count { it in lower }

        val paymentSignals = listOf(
            "m-pesa",
            "mpesa",
            "paybill",
            "till number",
            "rent receipt",
            "payment receipt",
            "confirmed",
            "paid to",
            "bank slip",
            "deposit slip",
            "received with thanks"
        ).count { it in lower }

        val expenseSignals = listOf(
            "tax invoice",
            "hardware",
            "plumbing",
            "electrical",
            "repair",
            "maintenance",
            "invoice #",
            "vendor",
            "vat",
            "subtotal"
        ).count { it in lower }

        val kycSignals = listOf(
            "republic of kenya",
            "identity card",
            "national id",
            "passport",
            "id number",
            "date of birth"
        ).count { it in lower }

        return when {
            leaseSignals >= 2 -> DocumentType.LEASE_AGREEMENT
            kycSignals >= 2 -> DocumentType.TENANT_ID_KYC
            paymentSignals >= 2 && paymentSignals >= expenseSignals -> DocumentType.PAYMENT_RECEIPT
            expenseSignals >= 2 -> DocumentType.EXPENSE_RECEIPT
            leaseSignals == 1 && "lease" in lower -> DocumentType.LEASE_AGREEMENT
            paymentSignals == 1 -> DocumentType.PAYMENT_RECEIPT
            expenseSignals == 1 -> DocumentType.EXPENSE_RECEIPT
            hintType != null -> hintType
            else -> DocumentType.OTHER
        }
    }

    internal fun extractReference(text: String): String? {
        structuredRefRegex.find(text)?.groupValues?.getOrNull(1)?.let { return it.uppercase() }
        mpesaCodeRegex.find(text)?.groupValues?.getOrNull(1)?.let { candidate ->
            if (candidate.any { it.isDigit() }) return candidate.uppercase()
        }
        standaloneMpesaCodeRegex.findAll(text).forEach { match ->
            val token = match.groupValues.getOrNull(1).orEmpty()
            if (token.length in 9..11 && token.any { it.isDigit() } && token.any { it.isLetter() }) {
                return token.uppercase()
            }
        }
        return null
    }

    internal fun extractAmountCents(text: String): Long? {
        val candidates = mutableListOf<Long>()
        kesAmountRegex.findAll(text).forEach { match ->
            parseMatchedAmountToCents(
                wholePart = match.groupValues.getOrNull(1),
                decimalPart = match.groupValues.getOrNull(2)
            )?.let { candidates.add(it) }
        }
        if (candidates.isEmpty()) {
            labeledAmountRegex.findAll(text).forEach { match ->
                parseMatchedAmountToCents(
                    wholePart = match.groupValues.getOrNull(1),
                    decimalPart = match.groupValues.getOrNull(2)
                )?.let { candidates.add(it) }
            }
        }
        return candidates
            .filter { it in 100L..100_000_000_000L }
            .maxOrNull()
    }

    private fun parseMatchedAmountToCents(wholePart: String?, decimalPart: String?): Long? {
        val whole = wholePart?.replace(",", "")?.trim().orEmpty()
        if (whole.isEmpty()) return null
        val normalized = if (decimalPart.isNullOrBlank()) whole else "$whole.$decimalPart"
        val value = normalized.toDoubleOrNull() ?: return null
        return (value * 100.0).roundToLong().takeIf { it > 0L }
    }

    internal fun extractDate(text: String): String? {
        isoDateRegex.find(text)?.groupValues?.getOrNull(1)?.let { return it }
        namedDateRegex.find(text)?.groupValues?.getOrNull(1)?.let { return it }
        slashDateRegex.find(text)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    private fun buildSuggestedTitle(
        cleaned: String,
        detectedType: DocumentType,
        referenceCode: String?,
        dateText: String?
    ): String {
        val headerLine = cleaned.lines()
            .firstOrNull { line -> line.length in 5..72 && line.any { it.isLetter() } }

        return when (detectedType) {
            DocumentType.LEASE_AGREEMENT -> {
                if (!dateText.isNullOrBlank()) "Lease Agreement ($dateText)"
                else headerLine ?: "Scanned Lease Agreement"
            }
            DocumentType.PAYMENT_RECEIPT -> buildString {
                append("Payment Receipt")
                if (!referenceCode.isNullOrBlank()) append(" • $referenceCode")
            }
            DocumentType.EXPENSE_RECEIPT -> buildString {
                append(headerLine?.take(48) ?: "Expense Receipt")
                if (!referenceCode.isNullOrBlank() && !contains(referenceCode)) append(" • $referenceCode")
            }
            DocumentType.TENANT_ID_KYC -> "Resident ID Document"
            DocumentType.OTHER -> headerLine ?: "Scanned Document"
        }
    }

    private fun buildSummary(
        cleaned: String,
        detectedType: DocumentType,
        referenceCode: String?,
        amountCents: Long?,
        dateText: String?
    ): String {
        val parts = mutableListOf<String>()
        parts += detectedType.label
        if (amountCents != null && amountCents > 0L) {
            parts += CurrencyUtils.formatKes(amountCents, true)
        }
        if (!referenceCode.isNullOrBlank()) {
            parts += "Ref $referenceCode"
        }
        if (!dateText.isNullOrBlank()) {
            parts += dateText
        }
        val snippet = cleaned.lines().take(2).joinToString(" • ").take(160)
        return if (parts.size > 1) {
            "${parts.joinToString(" • ")} — $snippet"
        } else {
            snippet
        }
    }

    private val idTokenRegex = Regex("""\b([A-Z0-9][A-Z0-9\s\-]{4,13}[A-Z0-9])\b""")
    private val digitRunRegex = Regex("""\b([0-9][0-9\s\-]{4,11}[0-9])\b""")

    fun extractIdCandidates(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        val upper = rawText.uppercase()
        val candidates = linkedSetOf<String>()

        idTokenRegex.findAll(upper).forEach { match ->
            val cleaned = IdentityVerificationHelper.normalizeIdNumber(match.groupValues[1])
            if (cleaned.length in 6..12 && cleaned.any { it.isDigit() }) {
                candidates += cleaned
            }
        }
        digitRunRegex.findAll(upper).forEach { match ->
            val cleaned = IdentityVerificationHelper.normalizeIdNumber(match.groupValues[1])
            if (cleaned.length in 6..12) {
                candidates += cleaned
            }
        }
        upper.lines().forEach { line ->
            val collapsed = IdentityVerificationHelper.normalizeIdNumber(line)
            if (collapsed.length in 6..12 && collapsed.any { it.isDigit() }) {
                candidates += collapsed
            }
            val tokenParts = line.split(Regex("""[\s:/,;]+"""))
            for (part in tokenParts) {
                val cleaned = IdentityVerificationHelper.normalizeIdNumber(part)
                if (cleaned.length in 6..12 && cleaned.any { it.isDigit() }) {
                    candidates += cleaned
                }
            }
        }
        return candidates.toList()
    }

    fun matchIdentityNumber(rawText: String, enteredId: String): IdOcrMatchResult {
        val normalizedEntered = IdentityVerificationHelper.normalizeIdNumber(enteredId)
        if (!IdentityVerificationHelper.isValidNationalIdOrPassport(normalizedEntered)) {
            return IdOcrMatchResult(
                matched = false,
                normalizedEntered = normalizedEntered,
                matchedCandidate = null,
                candidates = emptyList(),
                summaryReason = "Enter a valid National ID (6–9 digits) or Passport (6–12 alphanumeric characters) before matching."
            )
        }
        if (rawText.isBlank()) {
            return IdOcrMatchResult(
                matched = false,
                normalizedEntered = normalizedEntered,
                matchedCandidate = null,
                candidates = emptyList(),
                summaryReason = "No readable text was detected on the scanned ID. Try brighter lighting or keep the entire card flat inside the frame."
            )
        }

        val candidates = extractIdCandidates(rawText)
        val exact = candidates.firstOrNull { it == normalizedEntered }
        if (exact != null) {
            return IdOcrMatchResult(
                matched = true,
                normalizedEntered = normalizedEntered,
                matchedCandidate = exact,
                candidates = candidates,
                summaryReason = "On-device ML Kit OCR matched ID $exact automatically."
            )
        }

        // Check line-level collapsed text (e.g., spaced digits on Kenyan ID cards)
        val lineContains = rawText.uppercase().lines().any { line ->
            IdentityVerificationHelper.normalizeIdNumber(line).contains(normalizedEntered)
        }
        if (lineContains) {
            return IdOcrMatchResult(
                matched = true,
                normalizedEntered = normalizedEntered,
                matchedCandidate = normalizedEntered,
                candidates = (listOf(normalizedEntered) + candidates).distinct(),
                summaryReason = "On-device ML Kit OCR matched your ID number on the scanned card."
            )
        }

        // Handle common OCR digit confusions ('O'->'0', 'I'/'L'->'1') only for purely numeric IDs of exact length
        if (normalizedEntered.all { it.isDigit() }) {
            val ocrNormalizedMatch = candidates.firstOrNull { candidate ->
                if (candidate.length != normalizedEntered.length) return@firstOrNull false
                val fixed = candidate
                    .replace('O', '0')
                    .replace('Q', '0')
                    .replace('I', '1')
                    .replace('L', '1')
                fixed == normalizedEntered
            }
            if (ocrNormalizedMatch != null) {
                return IdOcrMatchResult(
                    matched = true,
                    normalizedEntered = normalizedEntered,
                    matchedCandidate = ocrNormalizedMatch,
                    candidates = candidates,
                    summaryReason = "On-device ML Kit OCR verified ID $normalizedEntered."
                )
            }
        }

        return IdOcrMatchResult(
            matched = false,
            normalizedEntered = normalizedEntered,
            matchedCandidate = null,
            candidates = candidates,
            summaryReason = if (candidates.isEmpty()) {
                "ML Kit could not locate an ID/Passport number on the scan. Capture a sharper photo of the front of your ID or submit for Admin KYC review."
            } else {
                "Scanned ID text did not match the entered number. Verify there are no typos, re-scan clearly, or submit for Admin KYC review."
            }
        )
    }
}

package com.example.domain.security

import com.example.domain.model.KycStatus
import com.example.domain.model.Organization
import com.example.domain.model.UserProfile
import java.security.MessageDigest

data class ProfileCompletenessStatus(
    val hasValidPhone: Boolean,
    val hasEmergencyContact: Boolean,
    val hasValidIdNumber: Boolean,
    val hasVerifiedIdScan: Boolean,
    val kycStatus: KycStatus,
    val missingRequirements: List<String>
) {
    val isComplete: Boolean
        get() = hasValidPhone && hasEmergencyContact && hasValidIdNumber && hasVerifiedIdScan

    val completedStepsCount: Int
        get() = listOf(hasValidPhone, hasEmergencyContact, hasValidIdNumber, hasVerifiedIdScan).count { it }

    val totalStepsCount: Int = 4
}

object IdentityVerificationHelper {

    private val kenyanPhoneRegex = Regex("""^(\+254|254|0)[17][0-9]{8}$""")
    private val kenyanNationalIdRegex = Regex("""^[0-9]{6,9}$""")
    private val passportRegex = Regex("""^[A-Z0-9]{6,12}$""")
    private val mpesaShortcodeRegex = Regex("""^[1-9][0-9]{4,6}$""")

    fun normalizePhone(raw: String?): String =
        raw.orEmpty().replace(Regex("""[\s\-()]"""), "").trim()

    fun isValidKenyanPhone(raw: String?): Boolean {
        val cleaned = normalizePhone(raw)
        return cleaned.isNotEmpty() && kenyanPhoneRegex.matches(cleaned)
    }

    fun formatCanonicalKenyanPhone(raw: String?): String {
        val cleaned = normalizePhone(raw)
        return when {
            cleaned.startsWith("+254") -> cleaned
            cleaned.startsWith("254") && cleaned.length == 12 -> "+$cleaned"
            cleaned.startsWith("0") && cleaned.length == 10 -> "+254${cleaned.drop(1)}"
            else -> cleaned
        }
    }

    fun normalizeIdNumber(raw: String?): String =
        raw.orEmpty()
            .uppercase()
            .replace(Regex("""[\s\-_.]"""), "")
            .trim()

    fun isValidNationalIdOrPassport(raw: String?): Boolean {
        val cleaned = normalizeIdNumber(raw)
        if (cleaned.length !in 6..12) return false
        return kenyanNationalIdRegex.matches(cleaned) ||
            (passportRegex.matches(cleaned) && cleaned.any { it.isLetter() } && cleaned.any { it.isDigit() })
    }

    fun maskIdNumber(raw: String?): String {
        val cleaned = normalizeIdNumber(raw)
        if (cleaned.isEmpty()) return "Not provided"
        if (cleaned.length <= 4) return "•".repeat(cleaned.length)
        return "${"•".repeat((cleaned.length - 4).coerceAtLeast(2))}${cleaned.takeLast(4)}"
    }

    fun isValidMpesaShortcode(raw: String?): Boolean {
        val cleaned = raw.orEmpty().trim()
        return cleaned.isNotEmpty() && mpesaShortcodeRegex.matches(cleaned)
    }

    fun isValidShortcodePair(paybill: String?, till: String?): Boolean {
        val cleanPaybill = paybill?.trim().orEmpty()
        val cleanTill = till?.trim().orEmpty()
        val hasAtLeastOne = cleanPaybill.isNotEmpty() || cleanTill.isNotEmpty()
        val paybillOk = cleanPaybill.isEmpty() || isValidMpesaShortcode(cleanPaybill)
        val tillOk = cleanTill.isEmpty() || isValidMpesaShortcode(cleanTill)
        return hasAtLeastOne && paybillOk && tillOk
    }

    fun hashIdDigest(uid: String, rawIdNumber: String): String {
        val canonical = "${uid.trim()}|${normalizeIdNumber(rawIdNumber)}"
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun evaluateProfileCompleteness(profile: UserProfile?): ProfileCompletenessStatus {
        if (profile == null) {
            return ProfileCompletenessStatus(
                hasValidPhone = false,
                hasEmergencyContact = false,
                hasValidIdNumber = false,
                hasVerifiedIdScan = false,
                kycStatus = KycStatus.UNVERIFIED,
                missingRequirements = listOf(
                    "Kenyan phone number",
                    "Emergency contact details",
                    "National ID or Passport number",
                    "Verified ID document scan"
                )
            )
        }
        val phoneOk = isValidKenyanPhone(profile.phoneNumber)
        val emergencyOk = profile.emergencyContactName?.trim()?.length in 2..100 &&
            isValidKenyanPhone(profile.emergencyContactPhone)
        val idOk = isValidNationalIdOrPassport(profile.idNumber)
        val status = profile.kycStatusEnum()
        val scanOk = (status == KycStatus.OCR_VERIFIED || status == KycStatus.ADMIN_APPROVED) &&
            !profile.idScanDocId.isNullOrBlank()

        val missing = buildList {
            if (!phoneOk) add("Valid Kenyan phone (+254 or 07/01)")
            if (!emergencyOk) add("Emergency contact name & Kenyan phone")
            if (!idOk) add("Valid National ID or Passport number")
            if (!scanOk) {
                when (status) {
                    KycStatus.PENDING_ADMIN_REVIEW -> add("ID scan under admin review (or re-scan with clearer OCR match)")
                    KycStatus.REJECTED -> add("Re-scan National ID / Passport (previous KYC rejected)")
                    else -> add("ML Kit scan of National ID / Passport matching your ID number")
                }
            }
        }
        return ProfileCompletenessStatus(
            hasValidPhone = phoneOk,
            hasEmergencyContact = emergencyOk,
            hasValidIdNumber = idOk,
            hasVerifiedIdScan = scanOk,
            kycStatus = status,
            missingRequirements = missing
        )
    }

    fun organizationHasValidShortcode(org: Organization?): Boolean =
        org != null && isValidShortcodePair(org.mpesaPaybill, org.mpesaTill)
}

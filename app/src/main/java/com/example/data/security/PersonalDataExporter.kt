package com.example.data.security

import android.content.Context
import android.net.Uri
import com.example.domain.model.Lease
import com.example.domain.model.MpesaReceipt
import com.example.domain.model.Organization
import com.example.domain.model.SavedPaymentMethod
import com.example.domain.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Generates a portable, privacy-masked JSON export of the signed-in user's personal records.
 */
object PersonalDataExporter {

    fun suggestedExportFileName(nowMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return "rentflow_personal_data_${fmt.format(Date(nowMs))}.json"
    }

    fun buildPersonalDataExportJson(
        profile: UserProfile,
        organizations: List<Organization> = emptyList(),
        paymentMethods: List<SavedPaymentMethod> = emptyList(),
        mpesaReceipts: List<MpesaReceipt> = emptyList(),
        leases: List<Lease> = emptyList(),
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val isoFormatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        val accountJson = JSONObject().apply {
            put("userId", profile.userId)
            put("fullName", profile.fullName)
            put("email", profile.email)
            put("phoneNumber", profile.phoneNumber ?: JSONObject.NULL)
            put(
                "idNumberMasked",
                profile.idNumber?.takeIf { it.isNotBlank() }?.let { PrivacyRedaction.maskIdNumber(it) }
                    ?: JSONObject.NULL
            )
            put("emergencyContactName", profile.emergencyContactName ?: JSONObject.NULL)
            put(
                "emergencyContactPhoneMasked",
                profile.emergencyContactPhone?.takeIf { it.isNotBlank() }?.let { PrivacyRedaction.maskPhoneNumber(it) }
                    ?: JSONObject.NULL
            )
            put("roles", JSONArray(profile.roles))
            put("activeRole", profile.activeRole)
            put(
                "notificationPreferences",
                JSONObject().apply {
                    put("notifyRentDue", profile.notifyRentDue)
                    put("notifyMaintenance", profile.notifyMaintenance)
                    put("notifyAnnouncements", profile.notifyAnnouncements)
                }
            )
        }

        val orgsArray = JSONArray().apply {
            organizations.forEach { org ->
                put(
                    JSONObject().apply {
                        put("id", org.id)
                        put("name", org.name)
                        put("country", org.country)
                        put("currency", org.currency)
                        put("memberCount", org.memberUids.size)
                    }
                )
            }
        }

        val methodsArray = JSONArray().apply {
            paymentMethods.forEach { method ->
                val rawIdentifier = method.bankAccountNumber
                    ?: method.accountReference
                    ?: method.phoneNumber
                    ?: method.paybillNumber
                    ?: method.tillNumber
                put(
                    JSONObject().apply {
                        put("id", method.id)
                        put("label", method.label)
                        put("channelType", method.channelType)
                        put("roleScope", method.roleScope)
                        put("defaultMethod", method.defaultMethod)
                        put("accountSuffixMasked", PrivacyRedaction.maskAccountSuffix(rawIdentifier))
                    }
                )
            }
        }

        val receiptsArray = JSONArray().apply {
            mpesaReceipts.forEach { receipt ->
                put(
                    JSONObject().apply {
                        put("transactionCode", receipt.transactionCode)
                        put("amountCents", receipt.amountCents)
                        put("direction", receipt.direction)
                        put("status", receipt.status)
                        put("captureSource", receipt.captureSource)
                        put("sanitizedSnippet", PrivacyRedaction.sanitizeMpesaSnippet(receipt.rawSnippet))
                        put("transactionTimestampMs", receipt.transactionTimestampMs)
                    }
                )
            }
        }

        val leasesArray = JSONArray().apply {
            leases.forEach { lease ->
                put(
                    JSONObject().apply {
                        put("id", lease.id)
                        put("propertyName", lease.propertyName)
                        put("unitNumber", lease.unitNumber)
                        put("status", lease.status)
                        put("rentCents", lease.rentCents)
                        put("startDateEpochMs", lease.startDateEpochMs)
                        put("endDateEpochMs", lease.endDateEpochMs)
                    }
                )
            }
        }

        return JSONObject().apply {
            put("schemaVersion", 1)
            put("exportedAtUtc", isoFormatter.format(Date(exportedAtEpochMs)))
            put("account", accountJson)
            put("organizations", orgsArray)
            put("savedPaymentMethods", methodsArray)
            put("mpesaReceipts", receiptsArray)
            put("leasesSummary", leasesArray)
        }.toString(2)
    }

    suspend fun writeExportJsonToUri(
        context: Context,
        targetUri: Uri,
        jsonContent: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(targetUri)
                ?: throw IllegalStateException("Could not open export destination.")
            out.use { stream ->
                stream.write(jsonContent.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
        }
    }
}

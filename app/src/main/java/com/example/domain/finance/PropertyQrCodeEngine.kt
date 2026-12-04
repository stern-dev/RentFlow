package com.example.domain.finance

import com.example.domain.model.Invoice
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.Lease
import com.example.domain.model.LeaseStatus
import com.example.domain.model.MaintenanceCategory
import com.example.domain.model.MaintenancePriority
import com.example.domain.model.Property
import com.example.domain.model.RentalUnit
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class PropertyQrIntent(
    val label: String,
    val description: String,
    val uriHost: String
) {
    PROPERTY_HUB(
        label = "Dual-Action Property Hub",
        description = "Lets tenants choose Maintenance Request or Payment Portal",
        uriHost = "hub"
    ),
    MAINTENANCE(
        label = "Instant Maintenance",
        description = "Opens the maintenance form pre-filled with property details",
        uriHost = "maintenance"
    ),
    PAYMENT(
        label = "Rent Payment Portal",
        description = "Opens M-Pesa payment submission pre-filled for this unit",
        uriHost = "pay"
    )
}

enum class PropertyQrSourceFormat(val label: String) {
    RENTFLOW_HUB_URI("RentFlow Property Hub QR"),
    RENTFLOW_MAINTENANCE_URI("RentFlow Maintenance QR"),
    RENTFLOW_PAY_URI("RentFlow Payment QR"),
    MPESA_URI("M-Pesa QR"),
    RENTFLOW_JSON("RentFlow Property Notice"),
    POSTER_TEXT("Property QR Notice")
}

data class PropertyQrPayload(
    val intent: PropertyQrIntent,
    val propertyId: String? = null,
    val propertyName: String? = null,
    val unitId: String? = null,
    val unitNumber: String? = null,
    val maintenanceCategory: MaintenanceCategory? = null,
    val maintenancePriority: MaintenancePriority? = null,
    val areaHint: String? = null,
    val issueTitlePrefix: String? = null,
    val paymentNotice: ParsedRentQrNotice? = null,
    val sourceFormat: PropertyQrSourceFormat,
    val rawPayload: String
) {
    val displayTitle: String
        get() = listOfNotNull(
            propertyName?.takeIf { it.isNotBlank() },
            unitNumber?.takeIf { it.isNotBlank() }?.let { "Unit $it" }
        ).joinToString(" • ").ifBlank {
            paymentNotice?.propertyHint
                ?: paymentNotice?.unitHint?.let { "Unit $it" }
                ?: intent.label
        }
}

data class MaintenanceScanPrefill(
    val targetUnitId: String? = null,
    val propertyId: String? = null,
    val propertyName: String? = null,
    val unitNumber: String? = null,
    val category: MaintenanceCategory? = null,
    val priority: MaintenancePriority? = null,
    val titlePrefill: String = "",
    val areaNotePrefill: String = "",
    val qrBadgeLabel: String = "Scanned from Property QR"
)

data class ScannedPropertyQrResolution(
    val payload: PropertyQrPayload,
    val matchedLease: Lease?,
    val matchedUnit: RentalUnit?,
    val targetInvoice: Invoice?,
    val resolvedPaymentNotice: ParsedRentQrNotice?,
    val maintenancePrefill: MaintenanceScanPrefill,
    val isLinkedPropertyMatch: Boolean,
    val mismatchReason: String? = null
)

/**
 * Unified parser, tenant lease resolver, and canonical URI builder for RentFlow
 * building/unit maintenance QRs, M-Pesa payment QRs, and dual-action Property Hub QRs.
 */
object PropertyQrCodeParser {

    private val jsonPairRegex = Regex(
        "\"([A-Za-z0-9_\\-]+)\"\\s*:\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|([0-9]+(?:\\.[0-9]+)?))"
    )
    private val propertyIdLabelRegex = Regex(
        "(?:property\\s*id|prop\\s*id)\\s*[:#-]\\s*([A-Za-z0-9_\\-]{2,64})",
        RegexOption.IGNORE_CASE
    )
    private val unitIdLabelRegex = Regex(
        "(?:unit\\s*id)\\s*[:#-]\\s*([A-Za-z0-9_\\-]{2,64})",
        RegexOption.IGNORE_CASE
    )
    private val propertyLabelRegex = Regex(
        "(?:property|building|apartments?|estate)\\s*[:#-]\\s*([^\\n|;,]{2,60})",
        RegexOption.IGNORE_CASE
    )
    private val unitLabelRegex = Regex(
        "\\b(?:unit|house|apt|apartment|room)\\s*(?:no\\.?|number|#|:)?\\s*([A-Za-z0-9\\-]{1,16})",
        RegexOption.IGNORE_CASE
    )
    private val areaLabelRegex = Regex(
        "(?:area|location|zone|spot)\\s*[:#-]\\s*([^\\n|;,]{2,48})",
        RegexOption.IGNORE_CASE
    )
    private val categoryLabelRegex = Regex(
        "(?:category|issue\\s*type|trade)\\s*[:#-]\\s*([^\\n|;,]{2,40})",
        RegexOption.IGNORE_CASE
    )
    private val priorityLabelRegex = Regex(
        "(?:priority|urgency)\\s*[:#-]\\s*([^\\n|;,]{2,24})",
        RegexOption.IGNORE_CASE
    )
    private val rentFlowHubKeywordRegex = Regex(
        "\\b(?:rentflow\\s*(?:hub|property|portal)|property\\s*hub|maintenance\\s*(?:&|and)\\s*rent)\\b",
        RegexOption.IGNORE_CASE
    )
    private val rentFlowMaintenanceKeywordRegex = Regex(
        "\\b(?:rentflow\\s*(?:maintenance|repair|repairs|ticket)|report\\s*(?:maintenance|repair|issue)|instant\\s*maintenance)\\b",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawPayload: String?): PropertyQrPayload? {
        val trimmed = rawPayload?.trim().orEmpty()
        if (trimmed.isBlank()) return null

        parseUriPayload(trimmed)?.let { return it }
        parseJsonPayload(trimmed)?.let { return it }
        parsePosterTextPayload(trimmed)?.let { return it }

        val legacyPayment = RentQrCodeParser.parse(trimmed) ?: return null
        return PropertyQrPayload(
            intent = PropertyQrIntent.PAYMENT,
            propertyName = legacyPayment.propertyHint,
            unitNumber = legacyPayment.unitHint,
            paymentNotice = legacyPayment,
            sourceFormat = when (legacyPayment.sourceFormat) {
                RentQrSourceFormat.MPESA_URI -> PropertyQrSourceFormat.MPESA_URI
                RentQrSourceFormat.RENTFLOW_NOTICE -> PropertyQrSourceFormat.RENTFLOW_PAY_URI
                RentQrSourceFormat.POSTER_TEXT -> PropertyQrSourceFormat.POSTER_TEXT
            },
            rawPayload = trimmed
        )
    }

    private fun parseUriPayload(raw: String): PropertyQrPayload? {
        if (!raw.contains("://") && !raw.startsWith("mpesa:", ignoreCase = true)) {
            return null
        }
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty()
        val params = parseQueryParams(uri.rawQuery)

        val isMpesaScheme = scheme == "mpesa"
        val isRentFlowScheme = scheme == "rentflow"
        val isRentFlowWeb = (scheme == "https" || scheme == "http") && host.contains("rentflow")

        if (!isMpesaScheme && !isRentFlowScheme && !isRentFlowWeb) {
            // Check if a generic HTTPS link still parses as a legacy payment notice
            val legacy = RentQrCodeParser.parse(raw) ?: return null
            return PropertyQrPayload(
                intent = PropertyQrIntent.PAYMENT,
                propertyId = cleanValue(params["propertyid"] ?: params["property_id"] ?: params["pid"], 64),
                propertyName = legacy.propertyHint,
                unitId = cleanValue(params["unitid"] ?: params["unit_id"] ?: params["uid"], 64),
                unitNumber = legacy.unitHint,
                paymentNotice = legacy,
                sourceFormat = PropertyQrSourceFormat.RENTFLOW_PAY_URI,
                rawPayload = raw
            )
        }

        val actionHint = (params["intent"] ?: params["action"] ?: params["mode"] ?: params["flow"])
            .orEmpty()
            .lowercase()

        val embeddedPayment = RentQrCodeParser.parse(raw)

        val isMaintenanceTarget =
            host in setOf("maintenance", "repair", "repairs", "ticket") ||
                path.contains("maintenance") ||
                path.contains("repair") ||
                actionHint in setOf("maintenance", "repair", "repairs", "ticket")

        val isHubTarget =
            host in setOf("hub", "property", "portal") ||
                path.contains("/hub") ||
                path.contains("/property") ||
                actionHint in setOf("hub", "property_hub", "property", "dual", "both")

        val isPayTarget =
            isMpesaScheme ||
                host in setOf("pay", "paybill", "till", "payment") ||
                path.contains("/pay") ||
                actionHint in setOf("pay", "payment")

        val intent = when {
            isHubTarget -> PropertyQrIntent.PROPERTY_HUB
            isMaintenanceTarget -> PropertyQrIntent.MAINTENANCE
            isPayTarget -> PropertyQrIntent.PAYMENT
            else -> return null
        }

        val propertyId = cleanValue(params["propertyid"] ?: params["property_id"] ?: params["pid"], 64)
        val propertyName = cleanValue(
            params["property"] ?: params["propertyname"] ?: params["property_name"] ?: params["building"] ?: params["estate"],
            64
        ) ?: embeddedPayment?.propertyHint
        val unitId = cleanValue(params["unitid"] ?: params["unit_id"] ?: params["uid"], 64)
        val unitNumber = cleanValue(
            params["unit"] ?: params["unitnumber"] ?: params["unit_number"] ?: params["house"],
            24
        ) ?: embeddedPayment?.unitHint

        val category = parseCategory(params["category"] ?: params["cat"] ?: params["trade"])
        val priority = parsePriority(params["priority"] ?: params["urgency"])
        val areaHint = cleanValue(params["area"] ?: params["location"] ?: params["zone"], 48)
        val titlePrefix = cleanValue(params["title"] ?: params["issue"], 80)

        // Ensure maintenance or hub QR actually identifies a property/unit or payment shortcode
        val hasTargetIdentity = !propertyId.isNullOrBlank() ||
            !propertyName.isNullOrBlank() ||
            !unitId.isNullOrBlank() ||
            !unitNumber.isNullOrBlank() ||
            embeddedPayment != null
        if (!hasTargetIdentity) return null
        if (intent == PropertyQrIntent.PAYMENT && embeddedPayment == null) return null

        val sourceFormat = when {
            isMpesaScheme -> PropertyQrSourceFormat.MPESA_URI
            intent == PropertyQrIntent.PROPERTY_HUB -> PropertyQrSourceFormat.RENTFLOW_HUB_URI
            intent == PropertyQrIntent.MAINTENANCE -> PropertyQrSourceFormat.RENTFLOW_MAINTENANCE_URI
            else -> PropertyQrSourceFormat.RENTFLOW_PAY_URI
        }

        return PropertyQrPayload(
            intent = intent,
            propertyId = propertyId,
            propertyName = propertyName,
            unitId = unitId,
            unitNumber = unitNumber,
            maintenanceCategory = category,
            maintenancePriority = priority,
            areaHint = areaHint,
            issueTitlePrefix = titlePrefix,
            paymentNotice = embeddedPayment,
            sourceFormat = sourceFormat,
            rawPayload = raw
        )
    }

    private fun parseJsonPayload(raw: String): PropertyQrPayload? {
        if (!raw.startsWith("{") || !raw.endsWith("}")) return null
        val fields = mutableMapOf<String, String>()
        jsonPairRegex.findAll(raw).forEach { m ->
            val key = m.groupValues[1].trim().lowercase()
            val strVal = m.groupValues[2].replace("\\\"", "\"").replace("\\\\", "\\")
            val numVal = m.groupValues[3]
            val value = strVal.ifBlank { numVal }.trim()
            if (key.isNotEmpty() && value.isNotEmpty()) {
                fields[key] = value
            }
        }
        if (fields.isEmpty()) return null

        val embeddedPayment = RentQrCodeParser.parse(raw)
        val rawIntent = (fields["intent"] ?: fields["action"] ?: fields["mode"] ?: fields["flow"])
            .orEmpty()
            .lowercase()

        val intent = when {
            rawIntent in setOf("hub", "property_hub", "property", "dual", "both") -> PropertyQrIntent.PROPERTY_HUB
            rawIntent in setOf("maintenance", "repair", "repairs", "ticket") -> PropertyQrIntent.MAINTENANCE
            rawIntent in setOf("pay", "payment") -> PropertyQrIntent.PAYMENT
            embeddedPayment != null -> PropertyQrIntent.PAYMENT
            else -> return null
        }

        val propertyId = cleanValue(fields["propertyid"] ?: fields["property_id"], 64)
        val propertyName = cleanValue(fields["property"] ?: fields["propertyname"] ?: fields["building"], 64)
            ?: embeddedPayment?.propertyHint
        val unitId = cleanValue(fields["unitid"] ?: fields["unit_id"], 64)
        val unitNumber = cleanValue(fields["unit"] ?: fields["unitnumber"] ?: fields["unit_number"], 24)
            ?: embeddedPayment?.unitHint
        val category = parseCategory(fields["category"] ?: fields["trade"])
        val priority = parsePriority(fields["priority"] ?: fields["urgency"])
        val areaHint = cleanValue(fields["area"] ?: fields["location"] ?: fields["zone"], 48)
        val titlePrefix = cleanValue(fields["title"] ?: fields["issue"], 80)

        val hasTargetIdentity = !propertyId.isNullOrBlank() ||
            !propertyName.isNullOrBlank() ||
            !unitId.isNullOrBlank() ||
            !unitNumber.isNullOrBlank() ||
            embeddedPayment != null
        if (!hasTargetIdentity) return null
        if (intent == PropertyQrIntent.PAYMENT && embeddedPayment == null) return null

        return PropertyQrPayload(
            intent = intent,
            propertyId = propertyId,
            propertyName = propertyName,
            unitId = unitId,
            unitNumber = unitNumber,
            maintenanceCategory = category,
            maintenancePriority = priority,
            areaHint = areaHint,
            issueTitlePrefix = titlePrefix,
            paymentNotice = embeddedPayment,
            sourceFormat = PropertyQrSourceFormat.RENTFLOW_JSON,
            rawPayload = raw
        )
    }

    private fun parsePosterTextPayload(raw: String): PropertyQrPayload? {
        val isHub = rentFlowHubKeywordRegex.containsMatchIn(raw)
        val isMaintenance = rentFlowMaintenanceKeywordRegex.containsMatchIn(raw)
        if (!isHub && !isMaintenance) return null

        val propertyId = propertyIdLabelRegex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        val unitId = unitIdLabelRegex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        val propertyName = propertyLabelRegex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        val unitNumber = unitLabelRegex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        val areaHint = areaLabelRegex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        val category = parseCategory(categoryLabelRegex.find(raw)?.groupValues?.getOrNull(1))
        val priority = parsePriority(priorityLabelRegex.find(raw)?.groupValues?.getOrNull(1))
        val embeddedPayment = RentQrCodeParser.parse(raw)

        if (propertyId == null && propertyName == null && unitId == null && unitNumber == null && embeddedPayment == null) {
            return null
        }

        val intent = if (isHub) PropertyQrIntent.PROPERTY_HUB else PropertyQrIntent.MAINTENANCE
        return PropertyQrPayload(
            intent = intent,
            propertyId = propertyId,
            propertyName = propertyName ?: embeddedPayment?.propertyHint,
            unitId = unitId,
            unitNumber = unitNumber ?: embeddedPayment?.unitHint,
            maintenanceCategory = category,
            maintenancePriority = priority,
            areaHint = areaHint,
            paymentNotice = embeddedPayment,
            sourceFormat = PropertyQrSourceFormat.POSTER_TEXT,
            rawPayload = raw
        )
    }

    fun resolveForTenant(
        payload: PropertyQrPayload,
        leases: List<Lease>,
        unitsById: Map<String, RentalUnit>,
        invoices: List<Invoice>
    ): ScannedPropertyQrResolution {
        val activeLeases = leases.filter {
            it.statusEnum() == LeaseStatus.ACTIVE || it.statusEnum() == LeaseStatus.RENEWED
        }.ifEmpty { leases }

        val hasExplicitPropertyOrUnit = !payload.propertyId.isNullOrBlank() ||
            !payload.unitId.isNullOrBlank() ||
            !payload.unitNumber.isNullOrBlank() ||
            !payload.propertyName.isNullOrBlank()

        var bestLease: Lease? = null
        var bestScore = 0
        var hasExplicitConflict = false

        for (lease in activeLeases) {
            val unit = unitsById[lease.unitId]
            var score = 0
            var conflicts = false

            if (!payload.unitId.isNullOrBlank()) {
                if (lease.unitId.equals(payload.unitId, ignoreCase = true)) {
                    score += 120
                } else {
                    conflicts = true
                }
            }
            if (!payload.propertyId.isNullOrBlank()) {
                if (lease.propertyId.equals(payload.propertyId, ignoreCase = true)) {
                    score += 70
                } else {
                    conflicts = true
                }
            }
            if (!payload.unitNumber.isNullOrBlank()) {
                val cleanTarget = PaymentFormattingUtils.sanitizeAccountToken(payload.unitNumber)
                val cleanLeaseUnit = PaymentFormattingUtils.sanitizeAccountToken(lease.unitNumber)
                if (cleanTarget.isNotBlank() && cleanTarget.equals(cleanLeaseUnit, ignoreCase = true)) {
                    score += 50
                } else if (!payload.unitId.isNullOrBlank() || !payload.propertyId.isNullOrBlank()) {
                    conflicts = true
                }
            }
            if (!payload.propertyName.isNullOrBlank()) {
                val matchesName = lease.propertyName.contains(payload.propertyName, ignoreCase = true) ||
                    payload.propertyName.contains(lease.propertyName, ignoreCase = true)
                if (matchesName) {
                    score += 35
                } else {
                    conflicts = true
                }
            }

            payload.paymentNotice?.let { notice ->
                val configuredShortcode = when (notice.channel) {
                    MpesaInstructionChannel.PAYBILL -> PaymentFormattingUtils.normalizeShortcode(unit?.mpesaPaybill)
                    MpesaInstructionChannel.TILL -> PaymentFormattingUtils.normalizeShortcode(unit?.mpesaTill)
                }
                if (configuredShortcode.isNotBlank() && configuredShortcode == notice.shortcode) {
                    score += 25
                }
                val expectedRef = PaymentFormattingUtils.formatAccountReference(
                    prefix = unit?.mpesaAccountPrefix,
                    unitNumber = lease.unitNumber
                )
                if (!notice.accountReference.isNullOrBlank() && notice.accountReference.equals(expectedRef, ignoreCase = true)) {
                    score += 40
                }
            }

            if (score > 0 && lease.statusEnum() == LeaseStatus.ACTIVE) {
                score += 5
            }

            if (score > bestScore && (!conflicts || payload.unitId.isNullOrBlank())) {
                bestScore = score
                bestLease = lease
            } else if (conflicts && bestScore == 0) {
                hasExplicitConflict = true
            }
        }

        // Verify strict match when explicit IDs were supplied in QR
        if (bestLease != null && !payload.propertyId.isNullOrBlank() &&
            !bestLease.propertyId.equals(payload.propertyId, ignoreCase = true)
        ) {
            bestLease = null
            bestScore = 0
            hasExplicitConflict = true
        }
        if (bestLease != null && !payload.unitId.isNullOrBlank() &&
            !bestLease.unitId.equals(payload.unitId, ignoreCase = true)
        ) {
            bestLease = null
            bestScore = 0
            hasExplicitConflict = true
        }

        val isLinkedPropertyMatch: Boolean
        val mismatchReason: String?
        when {
            activeLeases.isEmpty() -> {
                isLinkedPropertyMatch = false
                mismatchReason = "No active tenancy is linked to this account yet. Link your lease before submitting unit maintenance or payments."
            }
            bestScore > 0 && bestLease != null -> {
                isLinkedPropertyMatch = true
                mismatchReason = null
            }
            hasExplicitPropertyOrUnit || hasExplicitConflict -> {
                isLinkedPropertyMatch = false
                val targetDesc = payload.displayTitle
                mismatchReason = "This QR belongs to $targetDesc, which does not match your linked rental units."
            }
            else -> {
                // Generic M-Pesa QR with no property/unit identifiers -> match primary active lease cleanly
                bestLease = activeLeases.firstOrNull()
                isLinkedPropertyMatch = bestLease != null
                mismatchReason = null
            }
        }

        val resolvedLease = if (isLinkedPropertyMatch) bestLease else null
        val resolvedUnit = resolvedLease?.let { unitsById[it.unitId] }
        val targetInvoice = resolvedLease?.let { lease ->
            invoices
                .filter {
                    it.leaseId == lease.id &&
                        it.outstandingCents > 0L &&
                        it.statusEnum() != InvoiceStatus.DRAFT &&
                        it.statusEnum() != InvoiceStatus.CANCELLED
                }
                .sortedWith(
                    compareBy<Invoice>(
                        { if (it.statusEnum() == InvoiceStatus.OVERDUE) 0 else 1 },
                        { it.dueDateEpochMs }
                    )
                )
                .firstOrNull()
        }

        // Synthesize payment notice from embedded notice OR from matched unit's M-Pesa settings
        val resolvedPaymentNotice = payload.paymentNotice ?: resolvedUnit?.let { unit ->
            val lease = resolvedLease ?: return@let null
            val paybill = PaymentFormattingUtils.normalizeShortcode(unit.mpesaPaybill)
            val till = PaymentFormattingUtils.normalizeShortcode(unit.mpesaTill)
            val dueCents = targetInvoice?.outstandingCents?.takeIf { it > 0L }
                ?: lease.rentCents.takeIf { it > 0L }
            when {
                PaymentFormattingUtils.isValidMpesaShortcode(paybill) -> ParsedRentQrNotice(
                    channel = MpesaInstructionChannel.PAYBILL,
                    shortcode = paybill,
                    accountReference = PaymentFormattingUtils.formatAccountReference(
                        prefix = unit.mpesaAccountPrefix,
                        unitNumber = lease.unitNumber
                    ),
                    amountCents = dueCents,
                    propertyHint = lease.propertyName,
                    unitHint = lease.unitNumber,
                    sourceFormat = RentQrSourceFormat.RENTFLOW_NOTICE,
                    rawPayload = payload.rawPayload
                )
                PaymentFormattingUtils.isValidMpesaShortcode(till) -> ParsedRentQrNotice(
                    channel = MpesaInstructionChannel.TILL,
                    shortcode = till,
                    accountReference = null,
                    amountCents = dueCents,
                    propertyHint = lease.propertyName,
                    unitHint = lease.unitNumber,
                    sourceFormat = RentQrSourceFormat.RENTFLOW_NOTICE,
                    rawPayload = payload.rawPayload
                )
                else -> null
            }
        }

        val resolvedPropLabel = resolvedLease?.propertyName ?: payload.propertyName
        val resolvedUnitLabel = resolvedLease?.unitNumber ?: payload.unitNumber
        val badgeParts = buildList {
            add("Scanned from Property QR")
            resolvedPropLabel?.takeIf { it.isNotBlank() }?.let(::add)
            resolvedUnitLabel?.takeIf { it.isNotBlank() }?.let { add("Unit $it") }
            payload.areaHint?.takeIf { it.isNotBlank() }?.let(::add)
        }
        val titlePrefill = when {
            !payload.issueTitlePrefix.isNullOrBlank() -> payload.issueTitlePrefix
            !payload.areaHint.isNullOrBlank() -> "${payload.areaHint} — "
            else -> ""
        }
        val areaNote = buildList {
            payload.areaHint?.takeIf { it.isNotBlank() }?.let { add("Location / Area: $it") }
            if (!payload.propertyName.isNullOrBlank() && payload.unitNumber.isNullOrBlank()) {
                add("Building QR: ${payload.propertyName}")
            }
        }.joinToString("\n")

        val maintenancePrefill = MaintenanceScanPrefill(
            targetUnitId = resolvedLease?.unitId,
            propertyId = resolvedLease?.propertyId ?: payload.propertyId,
            propertyName = resolvedPropLabel,
            unitNumber = resolvedUnitLabel,
            category = payload.maintenanceCategory,
            priority = payload.maintenancePriority,
            titlePrefill = titlePrefill,
            areaNotePrefill = areaNote,
            qrBadgeLabel = badgeParts.joinToString(" • ")
        )

        return ScannedPropertyQrResolution(
            payload = payload,
            matchedLease = resolvedLease,
            matchedUnit = resolvedUnit,
            targetInvoice = targetInvoice,
            resolvedPaymentNotice = resolvedPaymentNotice,
            maintenancePrefill = maintenancePrefill,
            isLinkedPropertyMatch = isLinkedPropertyMatch,
            mismatchReason = mismatchReason
        )
    }

    fun buildPropertyQrUri(
        intent: PropertyQrIntent,
        property: Property,
        unit: RentalUnit? = null,
        category: MaintenanceCategory? = null,
        priority: MaintenancePriority? = null,
        areaHint: String? = null,
        mpesaPaybill: String? = unit?.mpesaPaybill ?: property.mpesaPaybill,
        mpesaTill: String? = unit?.mpesaTill ?: property.mpesaTill,
        accountPrefix: String? = unit?.mpesaAccountPrefix ?: property.mpesaAccountPrefix,
        amountCents: Long? = unit?.rentCents?.takeIf { it > 0L }
    ): String {
        val params = mutableListOf<Pair<String, String>>()
        if (property.id.isNotBlank()) params += "propertyId" to property.id.trim()
        if (property.name.isNotBlank()) params += "property" to property.name.trim()
        if (unit != null) {
            if (unit.id.isNotBlank()) params += "unitId" to unit.id.trim()
            if (unit.unitNumber.isNotBlank()) params += "unit" to unit.unitNumber.trim()
        }

        if (intent == PropertyQrIntent.MAINTENANCE || intent == PropertyQrIntent.PROPERTY_HUB) {
            category?.let { params += "category" to it.name }
            priority?.let { params += "priority" to it.name }
            areaHint?.trim()?.takeIf { it.isNotBlank() }?.let { params += "area" to it.take(48) }
        }

        if (intent == PropertyQrIntent.PAYMENT || intent == PropertyQrIntent.PROPERTY_HUB) {
            val cleanPaybill = PaymentFormattingUtils.normalizeShortcode(mpesaPaybill)
            val cleanTill = PaymentFormattingUtils.normalizeShortcode(mpesaTill)
            when {
                PaymentFormattingUtils.isValidMpesaShortcode(cleanPaybill) -> {
                    params += "paybill" to cleanPaybill
                    val accRef = if (unit != null) {
                        PaymentFormattingUtils.formatAccountReference(accountPrefix, unit.unitNumber)
                    } else {
                        PaymentFormattingUtils.sanitizeAccountToken(accountPrefix ?: "")
                            .ifBlank { "RENT" }
                    }
                    params += "account" to accRef
                }
                PaymentFormattingUtils.isValidMpesaShortcode(cleanTill) -> {
                    params += "till" to cleanTill
                }
            }
            if (amountCents != null && amountCents > 0L) {
                params += "amount" to CurrencyUtils.centsToInputString(amountCents)
            }
        }

        val query = params.joinToString("&") { (k, v) ->
            "${encodeQueryComponent(k)}=${encodeQueryComponent(v)}"
        }
        return "rentflow://${intent.uriHost}?$query"
    }

    private fun parseCategory(raw: String?): MaintenanceCategory? {
        val token = raw?.trim().orEmpty()
        if (token.isBlank()) return null
        val normalized = token.uppercase().replace(' ', '_').replace('&', '_').replace('-', '_')
        return MaintenanceCategory.entries.firstOrNull {
            it.name.equals(token, ignoreCase = true) ||
                it.name == normalized ||
                it.label.equals(token, ignoreCase = true) ||
                it.label.contains(token, ignoreCase = true)
        }
    }

    private fun parsePriority(raw: String?): MaintenancePriority? {
        val token = raw?.trim().orEmpty()
        if (token.isBlank()) return null
        return MaintenancePriority.entries.firstOrNull {
            it.name.equals(token, ignoreCase = true) || it.label.equals(token, ignoreCase = true)
        }
    }

    private fun cleanValue(raw: String?, maxLen: Int): String? =
        raw?.trim()?.take(maxLen)?.takeIf { it.isNotBlank() }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = mutableMapOf<String, String>()
        rawQuery.split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val idx = pair.indexOf('=')
            val rawKey = if (idx >= 0) pair.substring(0, idx) else pair
            val rawValue = if (idx >= 0) pair.substring(idx + 1) else ""
            val key = decodeQueryComponent(rawKey).trim().lowercase()
            val value = decodeQueryComponent(rawValue).trim()
            if (key.isNotEmpty() && value.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }

    private fun decodeQueryComponent(value: String): String =
        runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)

    private fun encodeQueryComponent(value: String): String =
        runCatching { URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20") }
            .getOrDefault(value)
}

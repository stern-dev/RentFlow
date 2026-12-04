package com.example.domain.maintenance

import com.example.domain.model.MaintenanceCategory
import com.example.domain.model.MaintenancePriority
import com.example.domain.model.MaintenanceRequest
import com.example.domain.model.MaintenanceStatus
import com.example.domain.model.UnitMaintenanceLog

enum class UnitMaintenanceStatusFilter(val label: String) {
    ALL("All"),
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    REJECTED("Rejected");

    fun matches(status: MaintenanceStatus): Boolean = when (this) {
        ALL -> true
        OPEN -> status == MaintenanceStatus.SUBMITTED ||
            status == MaintenanceStatus.UNDER_REVIEW ||
            status == MaintenanceStatus.ASSIGNED
        IN_PROGRESS -> status == MaintenanceStatus.IN_PROGRESS
        COMPLETED -> status == MaintenanceStatus.COMPLETED
        REJECTED -> status == MaintenanceStatus.REJECTED
    }
}

enum class UnitMaintenanceOrigin(val badgeLabel: String) {
    CURRENT_TENANT("Your Ticket"),
    PRIOR_TENANCY("Prior Tenancy • Anonymized"),
    MANAGEMENT_VIEW("Unit Repair Record")
}

data class UnitMaintenanceHistoryItem(
    val id: String,
    val unitId: String,
    val unitNumber: String,
    val propertyId: String,
    val propertyName: String,
    val title: String,
    val summary: String,
    val category: MaintenanceCategory,
    val priority: MaintenancePriority,
    val status: MaintenanceStatus,
    val resolutionNote: String?,
    val reportedAtEpochMs: Long,
    val completedAtEpochMs: Long?,
    val updatedAtEpochMs: Long,
    val origin: UnitMaintenanceOrigin,
    val submitterDisplayLabel: String,
    val assignedStaffName: String? = null,
    val repairCostCents: Long = 0L,
    val imageRefs: List<String> = emptyList()
)

data class UnitMaintenanceHistorySummary(
    val totalCount: Int = 0,
    val openCount: Int = 0,
    val inProgressCount: Int = 0,
    val completedCount: Int = 0,
    val rejectedCount: Int = 0,
    val hasAnonymizedPriorLogs: Boolean = false,
    val latestEntryTitle: String? = null,
    val latestResolutionNote: String? = null,
    val latestCompletedAtEpochMs: Long? = null
)

object UnitMaintenanceHistoryEngine {

    private val tenantFollowUpPrefixRegex = Regex(
        pattern = "Tenant follow-up \\([^)]*\\):",
        option = RegexOption.IGNORE_CASE
    )
    private val loggedByRegex = Regex(
        pattern = "(?i)(?:logged|submitted|reported)\\s+by\\s+[^•\\n]+"
    )

    fun sanitizeSummary(rawDescription: String, tenantName: String? = null): String {
        val base = rawDescription
            .substringBefore("\n\n[Follow-up]:")
            .trim()
            .ifBlank { rawDescription.trim() }
        return scrubTenantName(base, tenantName).take(1000)
    }

    fun sanitizeResolutionNote(rawNote: String?, tenantName: String? = null): String? {
        val trimmed = rawNote?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val withoutFollowUpActor = tenantFollowUpPrefixRegex.replace(trimmed, "Resident follow-up:")
        return scrubTenantName(withoutFollowUpActor, tenantName).take(500)
    }

    fun resolveCompletedAtEpochMs(
        request: MaintenanceRequest,
        fallbackUpdatedEpochMs: Long = request.updatedAt?.toDate()?.time ?: 0L
    ): Long? {
        val status = request.statusEnum()
        if (status != MaintenanceStatus.COMPLETED) return null
        return request.completedAtEpochMs?.takeIf { it > 0L }
            ?: fallbackUpdatedEpochMs.takeIf { it > 0L }
    }

    fun toSanitizedUnitLog(
        request: MaintenanceRequest,
        requestIdOverride: String = request.id,
        nowEpochMs: Long = System.currentTimeMillis()
    ): UnitMaintenanceLog {
        val resolvedReqId = requestIdOverride.ifBlank { request.id }
        val reportedMs = request.createdAt?.toDate()?.time?.takeIf { it > 0L } ?: nowEpochMs
        val updatedMs = request.updatedAt?.toDate()?.time?.takeIf { it > 0L } ?: nowEpochMs
        val completedMs = resolveCompletedAtEpochMs(request, updatedMs)

        return UnitMaintenanceLog(
            id = resolvedReqId,
            requestId = resolvedReqId,
            orgId = request.orgId,
            propertyId = request.propertyId,
            propertyName = request.propertyName,
            unitId = request.unitId,
            unitNumber = request.unitNumber,
            title = request.title.trim().take(140),
            category = request.categoryEnum().name,
            priority = request.priorityEnum().name,
            status = request.statusEnum().name,
            sanitizedSummary = sanitizeSummary(request.description, request.tenantName)
                .ifBlank { request.title.trim() }
                .take(1000),
            resolutionNote = sanitizeResolutionNote(request.latestUpdateNote, request.tenantName),
            reportedAtEpochMs = reportedMs,
            completedAtEpochMs = completedMs,
            updatedAtEpochMs = updatedMs
        )
    }

    fun buildTenantUnitHistory(
        unitId: String,
        currentTenantUid: String,
        ownRequests: List<MaintenanceRequest>,
        sanitizedUnitLogs: List<UnitMaintenanceLog>
    ): List<UnitMaintenanceHistoryItem> {
        val cleanUnitId = unitId.trim()
        if (cleanUnitId.isBlank()) return emptyList()
        val cleanUid = currentTenantUid.trim()

        val itemsById = linkedMapOf<String, UnitMaintenanceHistoryItem>()

        ownRequests
            .asSequence()
            .filter { it.unitId == cleanUnitId && it.id.isNotBlank() }
            .forEach { req ->
                val isCurrentTenant = cleanUid.isNotBlank() && req.tenantUid == cleanUid
                val reportedMs = req.createdAt?.toDate()?.time?.takeIf { it > 0L } ?: 0L
                val updatedMs = req.updatedAt?.toDate()?.time?.takeIf { it > 0L } ?: reportedMs
                val completedMs = resolveCompletedAtEpochMs(req, updatedMs)
                itemsById[req.id] = UnitMaintenanceHistoryItem(
                    id = req.id,
                    unitId = req.unitId,
                    unitNumber = req.unitNumber,
                    propertyId = req.propertyId,
                    propertyName = req.propertyName,
                    title = req.title,
                    summary = if (isCurrentTenant) {
                        req.description
                    } else {
                        sanitizeSummary(req.description, req.tenantName)
                    },
                    category = req.categoryEnum(),
                    priority = req.priorityEnum(),
                    status = req.statusEnum(),
                    resolutionNote = if (isCurrentTenant) {
                        req.latestUpdateNote?.trim()?.takeIf { it.isNotBlank() }
                    } else {
                        sanitizeResolutionNote(req.latestUpdateNote, req.tenantName)
                    },
                    reportedAtEpochMs = reportedMs,
                    completedAtEpochMs = completedMs,
                    updatedAtEpochMs = updatedMs,
                    origin = if (isCurrentTenant) UnitMaintenanceOrigin.CURRENT_TENANT else UnitMaintenanceOrigin.PRIOR_TENANCY,
                    submitterDisplayLabel = if (isCurrentTenant) "Your Ticket" else "Prior Tenancy (Anonymized)",
                    assignedStaffName = if (isCurrentTenant) req.assignedStaffName else null,
                    repairCostCents = 0L,
                    imageRefs = if (isCurrentTenant) req.imageRefs else emptyList()
                )
            }

        sanitizedUnitLogs
            .asSequence()
            .filter { it.unitId == cleanUnitId }
            .forEach { log ->
                val key = log.requestId.ifBlank { log.id }
                if (key.isBlank() || itemsById.containsKey(key)) return@forEach
                val status = log.statusEnum()
                val reportedMs = log.reportedAtEpochMs.takeIf { it > 0L }
                    ?: log.createdAt?.toDate()?.time?.takeIf { it > 0L }
                    ?: 0L
                val updatedMs = log.updatedAtEpochMs.takeIf { it > 0L }
                    ?: log.updatedAt?.toDate()?.time?.takeIf { it > 0L }
                    ?: reportedMs
                val completedMs = if (status == MaintenanceStatus.COMPLETED) {
                    log.completedAtEpochMs?.takeIf { it > 0L } ?: updatedMs.takeIf { it > 0L }
                } else {
                    null
                }
                itemsById[key] = UnitMaintenanceHistoryItem(
                    id = key,
                    unitId = log.unitId,
                    unitNumber = log.unitNumber,
                    propertyId = log.propertyId,
                    propertyName = log.propertyName,
                    title = log.title,
                    summary = scrubFallbackMarkers(log.sanitizedSummary),
                    category = log.categoryEnum(),
                    priority = log.priorityEnum(),
                    status = status,
                    resolutionNote = log.resolutionNote?.let(::scrubFallbackMarkers),
                    reportedAtEpochMs = reportedMs,
                    completedAtEpochMs = completedMs,
                    updatedAtEpochMs = updatedMs,
                    origin = UnitMaintenanceOrigin.PRIOR_TENANCY,
                    submitterDisplayLabel = "Prior Tenancy (Anonymized)",
                    assignedStaffName = null,
                    repairCostCents = 0L,
                    imageRefs = emptyList()
                )
            }

        return sortHistory(itemsById.values.toList())
    }

    fun buildLandlordUnitHistory(
        unitId: String,
        allRequests: List<MaintenanceRequest>,
        unitLogs: List<UnitMaintenanceLog> = emptyList()
    ): List<UnitMaintenanceHistoryItem> {
        val cleanUnitId = unitId.trim()
        if (cleanUnitId.isBlank()) return emptyList()

        val itemsById = linkedMapOf<String, UnitMaintenanceHistoryItem>()

        allRequests
            .asSequence()
            .filter { it.unitId == cleanUnitId && it.id.isNotBlank() }
            .forEach { req ->
                val reportedMs = req.createdAt?.toDate()?.time?.takeIf { it > 0L } ?: 0L
                val updatedMs = req.updatedAt?.toDate()?.time?.takeIf { it > 0L } ?: reportedMs
                val completedMs = resolveCompletedAtEpochMs(req, updatedMs)
                val who = req.tenantName.trim().ifBlank { "Unit Resident" }
                itemsById[req.id] = UnitMaintenanceHistoryItem(
                    id = req.id,
                    unitId = req.unitId,
                    unitNumber = req.unitNumber,
                    propertyId = req.propertyId,
                    propertyName = req.propertyName,
                    title = req.title,
                    summary = req.description,
                    category = req.categoryEnum(),
                    priority = req.priorityEnum(),
                    status = req.statusEnum(),
                    resolutionNote = req.latestUpdateNote?.trim()?.takeIf { it.isNotBlank() },
                    reportedAtEpochMs = reportedMs,
                    completedAtEpochMs = completedMs,
                    updatedAtEpochMs = updatedMs,
                    origin = UnitMaintenanceOrigin.MANAGEMENT_VIEW,
                    submitterDisplayLabel = "Logged by $who",
                    assignedStaffName = req.assignedStaffName?.takeIf { it.isNotBlank() },
                    repairCostCents = req.repairCostCents,
                    imageRefs = req.imageRefs
                )
            }

        unitLogs
            .asSequence()
            .filter { it.unitId == cleanUnitId }
            .forEach { log ->
                val key = log.requestId.ifBlank { log.id }
                if (key.isBlank() || itemsById.containsKey(key)) return@forEach
                val status = log.statusEnum()
                val reportedMs = log.reportedAtEpochMs.takeIf { it > 0L }
                    ?: log.createdAt?.toDate()?.time?.takeIf { it > 0L }
                    ?: 0L
                val updatedMs = log.updatedAtEpochMs.takeIf { it > 0L }
                    ?: log.updatedAt?.toDate()?.time?.takeIf { it > 0L }
                    ?: reportedMs
                val completedMs = if (status == MaintenanceStatus.COMPLETED) {
                    log.completedAtEpochMs?.takeIf { it > 0L } ?: updatedMs.takeIf { it > 0L }
                } else {
                    null
                }
                itemsById[key] = UnitMaintenanceHistoryItem(
                    id = key,
                    unitId = log.unitId,
                    unitNumber = log.unitNumber,
                    propertyId = log.propertyId,
                    propertyName = log.propertyName,
                    title = log.title,
                    summary = log.sanitizedSummary,
                    category = log.categoryEnum(),
                    priority = log.priorityEnum(),
                    status = status,
                    resolutionNote = log.resolutionNote?.trim()?.takeIf { it.isNotBlank() },
                    reportedAtEpochMs = reportedMs,
                    completedAtEpochMs = completedMs,
                    updatedAtEpochMs = updatedMs,
                    origin = UnitMaintenanceOrigin.MANAGEMENT_VIEW,
                    submitterDisplayLabel = "Unit Repair Record",
                    assignedStaffName = null,
                    repairCostCents = 0L,
                    imageRefs = emptyList()
                )
            }

        return sortHistory(itemsById.values.toList())
    }

    fun filterItems(
        items: List<UnitMaintenanceHistoryItem>,
        filter: UnitMaintenanceStatusFilter
    ): List<UnitMaintenanceHistoryItem> = items.filter { filter.matches(it.status) }

    fun summarize(items: List<UnitMaintenanceHistoryItem>): UnitMaintenanceHistorySummary {
        var openCount = 0
        var inProgressCount = 0
        var completedCount = 0
        var rejectedCount = 0
        var hasPrior = false

        items.forEach { item ->
            if (item.origin == UnitMaintenanceOrigin.PRIOR_TENANCY) {
                hasPrior = true
            }
            when {
                UnitMaintenanceStatusFilter.OPEN.matches(item.status) -> openCount++
                UnitMaintenanceStatusFilter.IN_PROGRESS.matches(item.status) -> inProgressCount++
                item.status == MaintenanceStatus.COMPLETED -> completedCount++
                item.status == MaintenanceStatus.REJECTED -> rejectedCount++
            }
        }

        val latest = items.firstOrNull()
        val latestCompleted = items
            .filter { it.status == MaintenanceStatus.COMPLETED }
            .maxByOrNull { it.completedAtEpochMs ?: it.updatedAtEpochMs }

        return UnitMaintenanceHistorySummary(
            totalCount = items.size,
            openCount = openCount,
            inProgressCount = inProgressCount,
            completedCount = completedCount,
            rejectedCount = rejectedCount,
            hasAnonymizedPriorLogs = hasPrior,
            latestEntryTitle = latest?.title,
            latestResolutionNote = latestCompleted?.resolutionNote ?: latest?.resolutionNote,
            latestCompletedAtEpochMs = latestCompleted?.completedAtEpochMs ?: latestCompleted?.updatedAtEpochMs
        )
    }

    private fun sortHistory(items: List<UnitMaintenanceHistoryItem>): List<UnitMaintenanceHistoryItem> =
        items.sortedWith(
            compareByDescending<UnitMaintenanceHistoryItem> {
                maxOf(it.completedAtEpochMs ?: 0L, it.updatedAtEpochMs, it.reportedAtEpochMs)
            }.thenByDescending { it.reportedAtEpochMs }
        )

    private fun scrubTenantName(text: String, tenantName: String?): String {
        var out = text
        val cleanName = tenantName?.trim().orEmpty()
        if (cleanName.length >= 2) {
            out = out.replace(cleanName, "Resident", ignoreCase = true)
            cleanName.split(Regex("\\s+"))
                .filter { it.length >= 3 }
                .forEach { token ->
                    out = out.replace(Regex("\\b${Regex.escape(token)}\\b", RegexOption.IGNORE_CASE), "Resident")
                }
        }
        return scrubFallbackMarkers(out)
    }

    private fun scrubFallbackMarkers(text: String): String =
        loggedByRegex.replace(text, "Logged during tenancy").trim()
}

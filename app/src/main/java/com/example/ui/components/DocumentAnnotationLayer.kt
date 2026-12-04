package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PanToolAlt
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.repository.AnnotationPositionUpdate
import com.example.domain.model.AnnotationColor
import com.example.domain.model.AnnotationType
import com.example.domain.model.AnnotationVisibility
import com.example.domain.model.DocumentAnnotation
import com.example.domain.model.DocumentType
import com.example.domain.model.InvoiceStatus
import com.example.domain.model.UserRole
import com.example.ui.theme.CobaltLight
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MpesaEmerald
import com.example.ui.theme.MpesaEmeraldLight
import com.example.ui.theme.MutedCobalt
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusErrorBgDark
import com.example.ui.theme.StatusErrorLight
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusInfoBgDark
import com.example.ui.theme.StatusInfoLight
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusSuccessBgDark
import com.example.ui.theme.StatusSuccessLight
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.StatusWarningBgDark
import com.example.ui.theme.StatusWarningLight
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class PreviewAnnotationTool {
    VIEW,
    SELECT,
    HIGHLIGHT,
    STICKY_NOTE
}

internal data class NormalizedRect(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double
) {
    fun intersects(other: NormalizedRect): Boolean =
        left <= other.right && right >= other.left && top <= other.bottom && bottom >= other.top
}

internal fun DocumentAnnotation.normalizedBounds(): NormalizedRect =
    if (typeEnum() == AnnotationType.HIGHLIGHT) {
        val x = normalizedX.coerceIn(0.0, 0.96)
        val y = normalizedY.coerceIn(0.0, 0.98)
        val w = normalizedWidth.coerceIn(0.04, 1.0 - x)
        val h = normalizedHeight.coerceIn(0.02, 1.0 - y)
        NormalizedRect(left = x, top = y, right = x + w, bottom = y + h)
    } else {
        val cx = normalizedX.coerceIn(0.05, 0.95)
        val cy = normalizedY.coerceIn(0.05, 0.95)
        val halfW = 0.055
        val halfH = 0.04
        NormalizedRect(
            left = (cx - halfW).coerceAtLeast(0.0),
            top = (cy - halfH).coerceAtLeast(0.0),
            right = (cx + halfW).coerceAtMost(1.0),
            bottom = (cy + halfH).coerceAtMost(1.0)
        )
    }

internal fun DocumentAnnotation.hitContainsNormalized(nx: Double, ny: Double): Boolean {
    val b = normalizedBounds()
    val pad = 0.015
    return nx >= (b.left - pad) && nx <= (b.right + pad) && ny >= (b.top - pad) && ny <= (b.bottom + pad)
}

internal fun computeClampedGroupMove(
    selectedOnPage: List<DocumentAnnotation>,
    rawDeltaX: Double,
    rawDeltaY: Double
): Pair<Double, Double> {
    if (selectedOnPage.isEmpty()) return 0.0 to 0.0
    var minAllowedDx = -1.0
    var maxAllowedDx = 1.0
    var minAllowedDy = -1.0
    var maxAllowedDy = 1.0
    selectedOnPage.forEach { ann ->
        if (ann.typeEnum() == AnnotationType.HIGHLIGHT) {
            val x = ann.normalizedX.coerceIn(0.0, 0.96)
            val y = ann.normalizedY.coerceIn(0.0, 0.98)
            val w = ann.normalizedWidth.coerceIn(0.04, 1.0 - x)
            val h = ann.normalizedHeight.coerceIn(0.02, 1.0 - y)
            minAllowedDx = max(minAllowedDx, -x)
            maxAllowedDx = min(maxAllowedDx, (1.0 - w) - x)
            minAllowedDy = max(minAllowedDy, -y)
            maxAllowedDy = min(maxAllowedDy, (1.0 - h) - y)
        } else {
            val cx = ann.normalizedX.coerceIn(0.05, 0.95)
            val cy = ann.normalizedY.coerceIn(0.05, 0.95)
            minAllowedDx = max(minAllowedDx, 0.05 - cx)
            maxAllowedDx = min(maxAllowedDx, 0.95 - cx)
            minAllowedDy = max(minAllowedDy, 0.05 - cy)
            maxAllowedDy = min(maxAllowedDy, 0.95 - cy)
        }
    }
    val safeDx = if (minAllowedDx <= maxAllowedDx) rawDeltaX.coerceIn(minAllowedDx, maxAllowedDx) else 0.0
    val safeDy = if (minAllowedDy <= maxAllowedDy) rawDeltaY.coerceIn(minAllowedDy, maxAllowedDy) else 0.0
    return safeDx to safeDy
}

internal fun buildBatchMoveUpdates(
    selectedOnPage: List<DocumentAnnotation>,
    rawDeltaX: Double,
    rawDeltaY: Double
): List<AnnotationPositionUpdate> {
    if (selectedOnPage.isEmpty()) return emptyList()
    val (dx, dy) = computeClampedGroupMove(selectedOnPage, rawDeltaX, rawDeltaY)
    if (abs(dx) < 1e-4 && abs(dy) < 1e-4) return emptyList()
    return selectedOnPage.map { ann ->
        if (ann.typeEnum() == AnnotationType.HIGHLIGHT) {
            val x = ann.normalizedX.coerceIn(0.0, 0.96)
            val y = ann.normalizedY.coerceIn(0.0, 0.98)
            val w = ann.normalizedWidth.coerceIn(0.04, 1.0 - x)
            val h = ann.normalizedHeight.coerceIn(0.02, 1.0 - y)
            AnnotationPositionUpdate(
                annotation = ann,
                normalizedX = (x + dx).coerceIn(0.0, 1.0 - w),
                normalizedY = (y + dy).coerceIn(0.0, 1.0 - h)
            )
        } else {
            val cx = ann.normalizedX.coerceIn(0.05, 0.95)
            val cy = ann.normalizedY.coerceIn(0.05, 0.95)
            AnnotationPositionUpdate(
                annotation = ann,
                normalizedX = (cx + dx).coerceIn(0.05, 0.95),
                normalizedY = (cy + dy).coerceIn(0.05, 0.95)
            )
        }
    }
}

data class DocumentAnnotationTarget(
    val documentId: String,
    val documentSource: String,
    val leaseId: String,
    val orgId: String,
    val propertyId: String,
    val unitId: String,
    val sharedParticipantUids: List<String> = emptyList(),
    val allowSharedVisibility: Boolean = true,
    val privateOnlyReasonRes: Int? = null
)

private fun cleanUidList(raw: List<String?>): List<String> =
    raw.mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }.distinct().take(DocumentAnnotation.MAX_VIEWER_UIDS)

internal fun isOwnedByCurrentUser(annotation: DocumentAnnotation, currentUserId: String): Boolean {
    val cleanUser = currentUserId.trim()
    val cleanAuthor = annotation.authorUid.trim()
    return if (cleanUser.isNotBlank()) cleanAuthor == cleanUser else cleanAuthor.isBlank()
}

internal fun UserRole.shortBadgeLabel(): String = when (this) {
    UserRole.LANDLORD -> "Landlord"
    UserRole.PROPERTY_MANAGER -> "Manager"
    UserRole.ADMIN -> "Admin"
    UserRole.TENANT -> "Tenant"
    UserRole.MAINTENANCE_STAFF -> "Staff"
}

internal fun UserRole.shortBadgeCode(): String = when (this) {
    UserRole.LANDLORD -> "L"
    UserRole.PROPERTY_MANAGER -> "M"
    UserRole.ADMIN -> "A"
    UserRole.TENANT -> "T"
    UserRole.MAINTENANCE_STAFF -> "S"
}

internal fun sharePartnerLabelRes(authorRole: UserRole): Int = when (authorRole) {
    UserRole.LANDLORD, UserRole.PROPERTY_MANAGER, UserRole.ADMIN -> R.string.doc_annot_share_with_tenant
    UserRole.TENANT, UserRole.MAINTENANCE_STAFF -> R.string.doc_annot_share_with_landlord
}

val TenantPreviewDocument.annotationTarget: DocumentAnnotationTarget?
    get() = when (this) {
        is TenantPreviewDocument.TenancyLease -> {
            if (lease.id.isNotBlank()) {
                DocumentAnnotationTarget(
                    documentId = lease.id,
                    documentSource = DocumentAnnotation.SOURCE_LEASE,
                    leaseId = lease.id,
                    orgId = lease.orgId,
                    propertyId = lease.propertyId,
                    unitId = lease.unitId,
                    sharedParticipantUids = cleanUidList(lease.authorizedUids + lease.tenantUid),
                    allowSharedVisibility = true
                )
            } else {
                null
            }
        }
        is TenantPreviewDocument.VaultDoc -> {
            if (document.id.isNotBlank() &&
                !document.isAccountVault() &&
                document.orgId.isNotBlank() &&
                document.propertyId.isNotBlank()
            ) {
                DocumentAnnotationTarget(
                    documentId = document.id,
                    documentSource = DocumentAnnotation.SOURCE_SCANNED_DOCUMENT,
                    leaseId = document.leaseId.orEmpty(),
                    orgId = document.orgId,
                    propertyId = document.propertyId,
                    unitId = document.unitId,
                    sharedParticipantUids = cleanUidList(document.authorizedUids + document.tenantUid),
                    allowSharedVisibility = document.tenantVisible,
                    privateOnlyReasonRes = if (document.tenantVisible) null else R.string.doc_annot_private_only_hidden_scan
                )
            } else {
                null
            }
        }
        is TenantPreviewDocument.PaymentReceipt -> {
            val sharedParticipants = cleanUidList(
                (invoice?.authorizedUids ?: emptyList()) +
                    (payment?.authorizedUids ?: emptyList()) +
                    (receipt?.authorizedUids ?: emptyList()) +
                    listOf(invoice?.tenantUid, payment?.tenantUid, receipt?.tenantUid)
            )
            val isDraftInvoice = invoice?.statusEnum() == InvoiceStatus.DRAFT
            when {
                receipt != null && receipt.invoiceId.isNotBlank() -> DocumentAnnotationTarget(
                    documentId = receipt.invoiceId,
                    documentSource = DocumentAnnotation.SOURCE_INVOICE,
                    leaseId = receipt.leaseId,
                    orgId = receipt.orgId,
                    propertyId = receipt.propertyId,
                    unitId = receipt.unitId,
                    sharedParticipantUids = sharedParticipants,
                    allowSharedVisibility = !isDraftInvoice,
                    privateOnlyReasonRes = if (isDraftInvoice) R.string.doc_annot_private_only_draft else null
                )
                payment != null && payment.id.isNotBlank() -> DocumentAnnotationTarget(
                    documentId = payment.id,
                    documentSource = DocumentAnnotation.SOURCE_PAYMENT,
                    leaseId = payment.leaseId,
                    orgId = payment.orgId,
                    propertyId = payment.propertyId,
                    unitId = payment.unitId,
                    sharedParticipantUids = sharedParticipants,
                    allowSharedVisibility = true
                )
                invoice != null && invoice.id.isNotBlank() -> DocumentAnnotationTarget(
                    documentId = invoice.id,
                    documentSource = DocumentAnnotation.SOURCE_INVOICE,
                    leaseId = invoice.leaseId,
                    orgId = invoice.orgId,
                    propertyId = invoice.propertyId,
                    unitId = invoice.unitId,
                    sharedParticipantUids = sharedParticipants,
                    allowSharedVisibility = !isDraftInvoice,
                    privateOnlyReasonRes = if (isDraftInvoice) R.string.doc_annot_private_only_draft else null
                )
                receipt != null && receipt.id.isNotBlank() -> DocumentAnnotationTarget(
                    documentId = receipt.id,
                    documentSource = DocumentAnnotation.SOURCE_PAYMENT_RECEIPT,
                    leaseId = receipt.leaseId,
                    orgId = receipt.orgId,
                    propertyId = receipt.propertyId,
                    unitId = receipt.unitId,
                    sharedParticipantUids = sharedParticipants,
                    allowSharedVisibility = true
                )
                else -> null
            }
        }
        is TenantPreviewDocument.PropertyNotice -> {
            if (announcement.id.isNotBlank()) {
                DocumentAnnotationTarget(
                    documentId = announcement.id,
                    documentSource = DocumentAnnotation.SOURCE_ANNOUNCEMENT,
                    leaseId = "",
                    orgId = announcement.orgId,
                    propertyId = announcement.propertyId,
                    unitId = "",
                    sharedParticipantUids = cleanUidList(announcement.authorizedUids + announcement.targetUids),
                    allowSharedVisibility = true
                )
            } else {
                null
            }
        }
    }

val TenantPreviewDocument.supportsAnnotations: Boolean
    get() = annotationTarget != null

internal data class AnnotationColorStyle(
    val swatch: Color,
    val highlightFill: Color,
    val highlightBorder: Color,
    val badgeBg: Color,
    val badgeFg: Color
)

@Composable
internal fun annotationColorStyle(color: AnnotationColor): AnnotationColorStyle {
    val isDark = LocalIsDarkTheme.current
    return when (color) {
        AnnotationColor.AMBER -> AnnotationColorStyle(
            swatch = StatusWarningLight,
            highlightFill = StatusWarningLight.copy(alpha = 0.34f),
            highlightBorder = StatusWarning,
            badgeBg = if (isDark) StatusWarningBgDark else StatusWarningBg,
            badgeFg = if (isDark) StatusWarningLight else StatusWarning
        )
        AnnotationColor.COBALT -> AnnotationColorStyle(
            swatch = CobaltLight,
            highlightFill = StatusInfoLight.copy(alpha = 0.32f),
            highlightBorder = MutedCobalt,
            badgeBg = if (isDark) StatusInfoBgDark else StatusInfoBg,
            badgeFg = if (isDark) StatusInfoLight else StatusInfo
        )
        AnnotationColor.EMERALD -> AnnotationColorStyle(
            swatch = MpesaEmeraldLight,
            highlightFill = StatusSuccessLight.copy(alpha = 0.30f),
            highlightBorder = MpesaEmerald,
            badgeBg = if (isDark) StatusSuccessBgDark else StatusSuccessBg,
            badgeFg = if (isDark) StatusSuccessLight else StatusSuccess
        )
        AnnotationColor.ROSE -> AnnotationColorStyle(
            swatch = StatusErrorLight,
            highlightFill = StatusErrorLight.copy(alpha = 0.28f),
            highlightBorder = StatusError,
            badgeBg = if (isDark) StatusErrorBgDark else StatusErrorBg,
            badgeFg = if (isDark) StatusErrorLight else StatusError
        )
    }
}

@Composable
internal fun FloatingBottomAnnotationToolbar(
    activeTool: PreviewAnnotationTool,
    selectedColor: AnnotationColor,
    annotationsVisible: Boolean,
    totalAnnotationsCount: Int,
    selectedCount: Int,
    canSelectPageAll: Boolean,
    canAnnotate: Boolean,
    defaultVisibility: AnnotationVisibility = AnnotationVisibility.PRIVATE,
    allowSharedVisibility: Boolean = true,
    onToggleDefaultVisibility: () -> Unit = {},
    onBatchUpdateVisibility: ((AnnotationVisibility) -> Unit)? = null,
    onSelectTool: (PreviewAnnotationTool) -> Unit,
    onSelectColor: (AnnotationColor) -> Unit,
    onBatchRecolor: (AnnotationColor) -> Unit,
    onBatchDelete: () -> Unit,
    onSelectAllOnPage: () -> Unit,
    onClearSelection: () -> Unit,
    onToggleAnnotationsVisibility: () -> Unit,
    onOpenAnnotationsList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColorStyle = annotationColorStyle(selectedColor)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .widthIn(max = 580.dp)
            .testTag("doc_preview_annotation_toolbar")
    ) {
        AnimatedVisibility(visible = !annotationsVisible) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
                tonalElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleAnnotationsVisibility)
                    .testTag("doc_preview_annotations_hidden_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.doc_annot_hidden_badge),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        AnimatedVisibility(visible = canAnnotate && selectedCount > 0) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                tonalElevation = 5.dp,
                shadowElevation = 7.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("doc_preview_batch_action_bar")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {}
                                .testTag("doc_preview_batch_count")
                        ) {
                            Text(
                                text = stringResource(R.string.doc_annot_batch_selected_count, selectedCount),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (canSelectPageAll) {
                            TextButton(
                                onClick = onSelectAllOnPage,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("doc_preview_batch_select_all")
                            ) {
                                Text(stringResource(R.string.doc_annot_batch_select_all))
                            }
                        }
                        TextButton(
                            onClick = onClearSelection,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("doc_preview_batch_clear")
                        ) {
                            Text(stringResource(R.string.doc_annot_batch_clear))
                        }
                        IconButton(
                            onClick = onBatchDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("doc_preview_batch_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete selected annotations",
                                tint = StatusError
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        AnnotationColor.entries.forEach { color ->
                            val style = annotationColorStyle(color)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { onBatchRecolor(color) }
                                    .semantics { contentDescription = "Recolor selected to ${color.label}" }
                                    .testTag("doc_preview_batch_color_${color.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(style.swatch)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                            }
                        }
                        if (onBatchUpdateVisibility != null) {
                            if (allowSharedVisibility) {
                                OutlinedButton(
                                    onClick = { onBatchUpdateVisibility(AnnotationVisibility.SHARED) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("doc_preview_batch_share_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Group,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.doc_annot_batch_share))
                                }
                            }
                            OutlinedButton(
                                onClick = { onBatchUpdateVisibility(AnnotationVisibility.PRIVATE) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("doc_preview_batch_private_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.doc_annot_visibility_private))
                            }
                        }
                    }

                    if (activeTool == PreviewAnnotationTool.SELECT) {
                        Text(
                            text = stringResource(R.string.doc_annot_hint_select_move),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .testTag("doc_preview_annot_mode_hint")
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = canAnnotate &&
                selectedCount == 0 &&
                activeTool != PreviewAnnotationTool.VIEW
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier.testTag("doc_preview_annot_color_tray")
            ) {
                if (activeTool == PreviewAnnotationTool.SELECT) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.doc_annot_hint_select),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .testTag("doc_preview_annot_mode_hint")
                        )
                        if (canSelectPageAll) {
                            TextButton(
                                onClick = onSelectAllOnPage,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("doc_preview_batch_select_all")
                            ) {
                                Text(stringResource(R.string.doc_annot_batch_select_all))
                            }
                        }
                    }
                } else {
                    val hintText = when (activeTool) {
                        PreviewAnnotationTool.HIGHLIGHT -> stringResource(R.string.doc_annot_hint_highlight)
                        PreviewAnnotationTool.STICKY_NOTE -> stringResource(R.string.doc_annot_hint_sticky)
                        PreviewAnnotationTool.VIEW, PreviewAnnotationTool.SELECT -> ""
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnnotationColor.entries.forEach { color ->
                                val style = annotationColorStyle(color)
                                val selected = selectedColor == color
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable { onSelectColor(color) }
                                        .semantics { contentDescription = "${color.label} annotation color" }
                                        .testTag("doc_preview_color_${color.name.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(style.swatch)
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.outline
                                                },
                                                shape = CircleShape
                                            )
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .testTag("doc_preview_annot_mode_hint")
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                if (canAnnotate) {
                    val viewSelected = activeTool == PreviewAnnotationTool.VIEW
                    Surface(
                        shape = CircleShape,
                        color = if (viewSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSelectTool(PreviewAnnotationTool.VIEW) }
                            .semantics { contentDescription = "View and pan document" }
                            .testTag("doc_preview_tool_view")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Filled.PanToolAlt,
                                contentDescription = null,
                                tint = if (viewSelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val selectSelected = activeTool == PreviewAnnotationTool.SELECT
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selectSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                val next = if (selectSelected) {
                                    PreviewAnnotationTool.VIEW
                                } else {
                                    PreviewAnnotationTool.SELECT
                                }
                                onSelectTool(next)
                            }
                            .testTag("doc_preview_tool_select")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SelectAll,
                                contentDescription = null,
                                tint = if (selectSelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.doc_annot_tool_select),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selectSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selectSelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }

                    val highlightSelected = activeTool == PreviewAnnotationTool.HIGHLIGHT
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (highlightSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                val next = if (highlightSelected) {
                                    PreviewAnnotationTool.VIEW
                                } else {
                                    PreviewAnnotationTool.HIGHLIGHT
                                }
                                onSelectTool(next)
                            }
                            .testTag("doc_preview_tool_highlight")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BorderColor,
                                contentDescription = null,
                                tint = if (highlightSelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.doc_annot_tool_highlight),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (highlightSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (highlightSelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(activeColorStyle.swatch)
                                    .border(0.75.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                        }
                    }

                    val stickySelected = activeTool == PreviewAnnotationTool.STICKY_NOTE
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (stickySelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                val next = if (stickySelected) {
                                    PreviewAnnotationTool.VIEW
                                } else {
                                    PreviewAnnotationTool.STICKY_NOTE
                                }
                                onSelectTool(next)
                            }
                            .testTag("doc_preview_tool_sticky_note")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                                contentDescription = null,
                                tint = if (stickySelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.doc_annot_tool_sticky),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (stickySelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (stickySelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }

                    val isSharedDefault = allowSharedVisibility && defaultVisibility == AnnotationVisibility.SHARED
                    val visibilityToggleCd = if (!allowSharedVisibility) {
                        stringResource(R.string.doc_annot_private_only_hidden_scan)
                    } else if (isSharedDefault) {
                        "Default visibility: Shared. Tap to switch to Private."
                    } else {
                        "Default visibility: Private. Tap to switch to Shared."
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = when {
                            !allowSharedVisibility -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            isSharedDefault -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSharedDefault) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            }
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = allowSharedVisibility, onClick = onToggleDefaultVisibility)
                            .semantics { contentDescription = visibilityToggleCd }
                            .testTag("doc_preview_tool_visibility_toggle")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = if (isSharedDefault) Icons.Filled.Group else Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (isSharedDefault) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(
                                    if (isSharedDefault) R.string.doc_annot_visibility_shared
                                    else R.string.doc_annot_visibility_private
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSharedDefault) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSharedDefault) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                val visibilityCd = stringResource(
                    if (annotationsVisible) R.string.doc_annot_hide_cd else R.string.doc_annot_show_cd
                )
                Surface(
                    shape = CircleShape,
                    color = if (annotationsVisible) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleAnnotationsVisibility)
                        .semantics { contentDescription = visibilityCd }
                        .testTag("doc_preview_toggle_annotations_visibility")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = if (annotationsVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = null,
                            tint = if (annotationsVisible) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (totalAnnotationsCount > 0) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (totalAnnotationsCount > 0) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                        }
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenAnnotationsList)
                        .testTag("doc_preview_annotations_list_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Notes,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.doc_annot_notes_button, totalAnnotationsCount),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DocumentAnnotationPageOverlay(
    documentKey: String,
    currentPageIndex: Int,
    pageAnnotations: List<DocumentAnnotation>,
    annotationsVisible: Boolean,
    activeTool: PreviewAnnotationTool,
    selectedColor: AnnotationColor,
    selectedAnnotationIds: Set<String>,
    canAnnotate: Boolean,
    currentUserId: String = "",
    onCreateHighlight: (normX: Double, normY: Double, normWidth: Double, normHeight: Double) -> Unit,
    onRequestStickyNoteAt: (normX: Double, normY: Double) -> Unit,
    onSelectAnnotation: (DocumentAnnotation) -> Unit,
    onToggleSelectAnnotation: (String) -> Unit,
    onSelectAnnotations: (Set<String>) -> Unit,
    onClearPageSelection: () -> Unit,
    onBatchMoveAnnotations: (List<AnnotationPositionUpdate>) -> Unit,
    modifier: Modifier = Modifier
) {
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    var dragStart by remember(documentKey, currentPageIndex, activeTool) { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember(documentKey, currentPageIndex, activeTool) { mutableStateOf<Offset?>(null) }
    var lassoStart by remember(documentKey, currentPageIndex, activeTool) { mutableStateOf<Offset?>(null) }
    var lassoCurrent by remember(documentKey, currentPageIndex, activeTool) { mutableStateOf<Offset?>(null) }
    var groupDragNormDelta by remember(documentKey, currentPageIndex, activeTool) { mutableStateOf(Offset.Zero) }

    val activeColorStyle = annotationColorStyle(selectedColor)
    val isSelectMode = canAnnotate && activeTool == PreviewAnnotationTool.SELECT
    val ownPageAnnotations = remember(pageAnnotations, currentUserId) {
        pageAnnotations.filter { isOwnedByCurrentUser(it, currentUserId) }
    }

    val gestureModifier = if (canAnnotate && activeTool == PreviewAnnotationTool.HIGHLIGHT) {
        Modifier
            .pointerInput(documentKey, currentPageIndex, activeTool, selectedColor) {
                detectTapGestures { offset ->
                    val w = overlaySize.width.coerceAtLeast(1).toFloat()
                    val h = overlaySize.height.coerceAtLeast(1).toFloat()
                    val tapX = (offset.x / w).toDouble()
                    val tapY = (offset.y / h).toDouble()
                    val boxW = DocumentAnnotation.DEFAULT_HIGHLIGHT_WIDTH
                    val boxH = DocumentAnnotation.DEFAULT_HIGHLIGHT_HEIGHT
                    val normX = (tapX - boxW / 2.0).coerceIn(0.03, 1.0 - boxW - 0.03)
                    val normY = (tapY - boxH / 2.0).coerceIn(0.02, 1.0 - boxH - 0.02)
                    onCreateHighlight(normX, normY, boxW, boxH)
                }
            }
            .pointerInput(documentKey, currentPageIndex, activeTool, selectedColor) {
                detectDragGestures(
                    onDragStart = { start ->
                        dragStart = start
                        dragCurrent = start
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragCurrent = change.position
                    },
                    onDragCancel = {
                        dragStart = null
                        dragCurrent = null
                    },
                    onDragEnd = {
                        val s = dragStart
                        val e = dragCurrent
                        dragStart = null
                        dragCurrent = null
                        if (s != null && e != null && overlaySize.width > 0 && overlaySize.height > 0) {
                            val w = overlaySize.width.toFloat()
                            val h = overlaySize.height.toFloat()
                            val minX = (min(s.x, e.x) / w).toDouble().coerceIn(0.0, 0.94)
                            val minY = (min(s.y, e.y) / h).toDouble().coerceIn(0.0, 0.96)
                            val maxX = (max(s.x, e.x) / w).toDouble().coerceIn(0.0, 1.0)
                            val maxY = (max(s.y, e.y) / h).toDouble().coerceIn(0.0, 1.0)
                            val normW = max(0.08, maxX - minX).coerceAtMost(1.0 - minX)
                            val normH = max(0.028, maxY - minY).coerceAtMost(1.0 - minY)
                            if (abs(e.x - s.x) >= 8f || abs(e.y - s.y) >= 8f) {
                                onCreateHighlight(minX, minY, normW, normH)
                            }
                        }
                    }
                )
            }
    } else if (canAnnotate && activeTool == PreviewAnnotationTool.STICKY_NOTE) {
        Modifier.pointerInput(documentKey, currentPageIndex, activeTool, selectedColor) {
            detectTapGestures { offset ->
                val w = overlaySize.width.coerceAtLeast(1).toFloat()
                val h = overlaySize.height.coerceAtLeast(1).toFloat()
                val normX = (offset.x / w).toDouble().coerceIn(0.06, 0.94)
                val normY = (offset.y / h).toDouble().coerceIn(0.06, 0.94)
                onRequestStickyNoteAt(normX, normY)
            }
        }
    } else if (isSelectMode) {
        Modifier.pointerInput(documentKey, currentPageIndex, activeTool, ownPageAnnotations, selectedAnnotationIds) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val w = overlaySize.width.coerceAtLeast(1).toFloat()
                val h = overlaySize.height.coerceAtLeast(1).toFloat()
                val normX = (down.position.x / w).toDouble()
                val normY = (down.position.y / h).toDouble()
                val orderedHitCandidates =
                    ownPageAnnotations.filter { it.typeEnum() == AnnotationType.STICKY_NOTE }.asReversed() +
                        ownPageAnnotations.filter { it.typeEnum() == AnnotationType.HIGHLIGHT }.asReversed()
                val hitAnn = orderedHitCandidates.firstOrNull { it.hitContainsNormalized(normX, normY) }
                val hitSelected = hitAnn != null && hitAnn.id in selectedAnnotationIds
                val selectedOnPage = ownPageAnnotations.filter { it.id in selectedAnnotationIds }

                var totalMoved = 0f
                var lastPos = down.position
                var cancelledByPinch = false

                while (true) {
                    val event = awaitPointerEvent()
                    if (event.changes.count { it.pressed } >= 2) {
                        cancelledByPinch = true
                        lassoStart = null
                        lassoCurrent = null
                        groupDragNormDelta = Offset.Zero
                        break
                    }
                    val tracked = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!tracked.pressed) {
                        lastPos = tracked.position
                        break
                    }
                    val step = tracked.position - lastPos
                    lastPos = tracked.position
                    totalMoved += step.getDistance()
                    if (totalMoved >= viewConfiguration.touchSlop) {
                        if (hitSelected) {
                            val rawDx = ((lastPos.x - down.position.x) / w).toDouble()
                            val rawDy = ((lastPos.y - down.position.y) / h).toDouble()
                            val (dx, dy) = computeClampedGroupMove(selectedOnPage, rawDx, rawDy)
                            groupDragNormDelta = Offset(dx.toFloat(), dy.toFloat())
                            if (tracked.positionChanged()) tracked.consume()
                        } else {
                            lassoStart = down.position
                            lassoCurrent = lastPos
                            if (tracked.positionChanged()) tracked.consume()
                        }
                    }
                }

                if (!cancelledByPinch) {
                    val didDrag = totalMoved >= viewConfiguration.touchSlop
                    if (hitSelected) {
                        if (didDrag) {
                            val rawDx = ((lastPos.x - down.position.x) / w).toDouble()
                            val rawDy = ((lastPos.y - down.position.y) / h).toDouble()
                            val moves = buildBatchMoveUpdates(selectedOnPage, rawDx, rawDy)
                            groupDragNormDelta = Offset.Zero
                            if (moves.isNotEmpty()) {
                                onBatchMoveAnnotations(moves)
                            }
                        } else {
                            groupDragNormDelta = Offset.Zero
                            hitAnn?.id?.takeIf { it.isNotBlank() }?.let(onToggleSelectAnnotation)
                        }
                    } else if (didDrag) {
                        val minX = (min(down.position.x, lastPos.x) / w).toDouble().coerceIn(0.0, 1.0)
                        val maxX = (max(down.position.x, lastPos.x) / w).toDouble().coerceIn(0.0, 1.0)
                        val minY = (min(down.position.y, lastPos.y) / h).toDouble().coerceIn(0.0, 1.0)
                        val maxY = (max(down.position.y, lastPos.y) / h).toDouble().coerceIn(0.0, 1.0)
                        lassoStart = null
                        lassoCurrent = null
                        val lassoRect = NormalizedRect(minX, minY, maxX, maxY)
                        val matched = ownPageAnnotations
                            .filter { it.id.isNotBlank() && it.normalizedBounds().intersects(lassoRect) }
                            .map { it.id }
                            .toSet()
                        if (matched.isNotEmpty()) {
                            onSelectAnnotations(matched)
                        }
                    } else {
                        lassoStart = null
                        lassoCurrent = null
                        if (hitAnn != null && hitAnn.id.isNotBlank()) {
                            onToggleSelectAnnotation(hitAnn.id)
                        } else if (selectedOnPage.isNotEmpty()) {
                            onClearPageSelection()
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { overlaySize = it }
            .then(gestureModifier)
            .testTag("doc_preview_annotation_overlay")
    ) {
        val pageWidthDp = maxWidth
        val pageHeightDp = maxHeight

        // 1. Render Highlight Rectangles (when visible)
        if (annotationsVisible) {
            pageAnnotations
                .filter { it.typeEnum() == AnnotationType.HIGHLIGHT }
                .forEach { ann ->
                    val style = annotationColorStyle(ann.colorEnum())
                    val isMine = isOwnedByCurrentUser(ann, currentUserId)
                    val isSelected = isMine && ann.id.isNotBlank() && ann.id in selectedAnnotationIds
                    val dx = if (isSelected) groupDragNormDelta.x else 0f
                    val dy = if (isSelected) groupDragNormDelta.y else 0f
                    val baseX = ann.normalizedX.toFloat().coerceIn(0f, 0.96f)
                    val baseY = ann.normalizedY.toFloat().coerceIn(0f, 0.98f)
                    val normW = ann.normalizedWidth.toFloat().coerceIn(0.04f, 1f - baseX)
                    val normH = ann.normalizedHeight.toFloat().coerceIn(0.02f, 1f - baseY)
                    val xDp = pageWidthDp * (baseX + dx).coerceIn(0f, 1f - normW)
                    val yDp = pageHeightDp * (baseY + dy).coerceIn(0f, 1f - normH)
                    val wDp = (pageWidthDp * normW).coerceAtLeast(24.dp)
                    val hDp = (pageHeightDp * normH).coerceAtLeast(16.dp)
                    val interactionModifier = if (isSelectMode) {
                        Modifier
                    } else {
                        Modifier.clickable { onSelectAnnotation(ann) }
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = xDp, y = yDp)
                            .size(width = wDp, height = hDp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isSelected) {
                                    style.highlightFill.copy(alpha = 0.48f)
                                } else {
                                    style.highlightFill
                                }
                            )
                            .border(
                                width = when {
                                    isSelected -> 2.5.dp
                                    !isMine -> 1.5.dp
                                    else -> 1.dp
                                },
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    !isMine -> MaterialTheme.colorScheme.tertiary
                                    else -> style.highlightBorder.copy(alpha = 0.8f)
                                },
                                shape = RoundedCornerShape(4.dp)
                            )
                            .then(interactionModifier)
                            .semantics {
                                val rolePrefix = if (!isMine) "${ann.authorRoleEnum().shortBadgeLabel()} shared " else ""
                                contentDescription = "${rolePrefix}Highlight on page ${ann.pageIndex + 1}: ${ann.highlightedText ?: ann.noteText}"
                            }
                            .testTag("doc_preview_highlight_${ann.id}")
                    ) {
                        if (isSelected) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(2.dp)
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .testTag("doc_preview_selected_badge_${ann.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        } else if (!isMine) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(16.dp)
                                    .testTag("doc_preview_partner_badge_${ann.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = ann.authorRoleEnum().shortBadgeCode(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else if (ann.isShared()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary)
                                    .testTag("doc_preview_shared_badge_${ann.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Group,
                                    contentDescription = "Shared",
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(9.dp)
                                )
                            }
                        } else if (ann.noteText.isNotBlank() || !ann.highlightedText.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(style.highlightBorder)
                            )
                        }
                    }
                }
        }

        // 2. Render Live Highlight Drag Box
        val startPt = dragStart
        val endPt = dragCurrent
        if (startPt != null && endPt != null && overlaySize.width > 0 && overlaySize.height > 0) {
            val w = overlaySize.width.toFloat()
            val h = overlaySize.height.toFloat()
            val minX = (min(startPt.x, endPt.x) / w).coerceIn(0f, 0.98f)
            val minY = (min(startPt.y, endPt.y) / h).coerceIn(0f, 0.98f)
            val widthNorm = ((max(startPt.x, endPt.x) - min(startPt.x, endPt.x)) / w).coerceAtLeast(0.04f)
            val heightNorm = ((max(startPt.y, endPt.y) - min(startPt.y, endPt.y)) / h).coerceAtLeast(0.025f)
            Box(
                modifier = Modifier
                    .offset(x = pageWidthDp * minX, y = pageHeightDp * minY)
                    .size(width = pageWidthDp * widthNorm, height = pageHeightDp * heightNorm)
                    .clip(RoundedCornerShape(4.dp))
                    .background(activeColorStyle.highlightFill)
                    .border(1.5.dp, activeColorStyle.highlightBorder, RoundedCornerShape(4.dp))
                    .testTag("doc_preview_highlight_draft")
            )
        }

        // 2b. Render Live Lasso Selection Marquee
        val lassoStartPt = lassoStart
        val lassoEndPt = lassoCurrent
        if (lassoStartPt != null && lassoEndPt != null && overlaySize.width > 0 && overlaySize.height > 0) {
            val w = overlaySize.width.toFloat()
            val h = overlaySize.height.toFloat()
            val minX = (min(lassoStartPt.x, lassoEndPt.x) / w).coerceIn(0f, 0.99f)
            val minY = (min(lassoStartPt.y, lassoEndPt.y) / h).coerceIn(0f, 0.99f)
            val widthNorm = ((max(lassoStartPt.x, lassoEndPt.x) - min(lassoStartPt.x, lassoEndPt.x)) / w).coerceAtLeast(0.02f)
            val heightNorm = ((max(lassoStartPt.y, lassoEndPt.y) - min(lassoStartPt.y, lassoEndPt.y)) / h).coerceAtLeast(0.02f)
            Box(
                modifier = Modifier
                    .offset(x = pageWidthDp * minX, y = pageHeightDp * minY)
                    .size(width = pageWidthDp * widthNorm, height = pageHeightDp * heightNorm)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f))
                    .border(1.5.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(4.dp))
                    .testTag("doc_preview_lasso_box")
            )
        }

        // 3. Render Sticky Note Pins (when visible; 48dp touch target centered on normalized anchor)
        if (annotationsVisible) {
            pageAnnotations
                .filter { it.typeEnum() == AnnotationType.STICKY_NOTE }
                .forEach { ann ->
                    val style = annotationColorStyle(ann.colorEnum())
                    val isMine = isOwnedByCurrentUser(ann, currentUserId)
                    val isSelected = isMine && ann.id.isNotBlank() && ann.id in selectedAnnotationIds
                    val dx = if (isSelected) groupDragNormDelta.x else 0f
                    val dy = if (isSelected) groupDragNormDelta.y else 0f
                    val normX = (ann.normalizedX.toFloat().coerceIn(0.05f, 0.95f) + dx).coerceIn(0.05f, 0.95f)
                    val normY = (ann.normalizedY.toFloat().coerceIn(0.05f, 0.95f) + dy).coerceIn(0.05f, 0.95f)
                    val centerX = pageWidthDp * normX
                    val centerY = pageHeightDp * normY
                    val pinOffsetX = (centerX - 24.dp).coerceIn(0.dp, (pageWidthDp - 48.dp).coerceAtLeast(0.dp))
                    val pinOffsetY = (centerY - 24.dp).coerceIn(0.dp, (pageHeightDp - 48.dp).coerceAtLeast(0.dp))
                    val interactionModifier = if (isSelectMode) {
                        Modifier
                    } else {
                        Modifier.clickable { onSelectAnnotation(ann) }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset(x = pinOffsetX, y = pinOffsetY)
                            .size(48.dp)
                            .clip(CircleShape)
                            .then(interactionModifier)
                            .semantics {
                                val rolePrefix = if (!isMine) "${ann.authorRoleEnum().shortBadgeLabel()} shared " else ""
                                contentDescription = "${rolePrefix}Sticky note on page ${ann.pageIndex + 1}: ${ann.noteText}"
                            }
                            .testTag("doc_preview_sticky_${ann.id}")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 2.dp),
                            color = style.badgeBg,
                            border = BorderStroke(
                                width = when {
                                    isSelected -> 2.5.dp
                                    !isMine -> 2.dp
                                    else -> 1.5.dp
                                },
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    !isMine -> MaterialTheme.colorScheme.tertiary
                                    else -> style.highlightBorder
                                }
                            ),
                            shadowElevation = if (isSelected) 6.dp else 3.dp,
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                                    contentDescription = null,
                                    tint = style.badgeFg,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (isSelected) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .testTag("doc_preview_selected_badge_${ann.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        } else if (!isMine) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(16.dp)
                                    .testTag("doc_preview_partner_badge_${ann.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = ann.authorRoleEnum().shortBadgeCode(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else if (ann.isShared()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary)
                                    .testTag("doc_preview_shared_badge_${ann.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Group,
                                    contentDescription = "Shared",
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(9.dp)
                                )
                            }
                        }
                    }
                }
        }
    }
}

@Composable
internal fun AnnotationEditorDialog(
    isHighlight: Boolean,
    isEditingExisting: Boolean,
    initialNoteText: String,
    initialHighlightedText: String,
    initialColor: AnnotationColor,
    initialVisibility: AnnotationVisibility = AnnotationVisibility.PRIVATE,
    allowSharedVisibility: Boolean = true,
    privateOnlyReason: String? = null,
    shareToggleLabel: String = stringResource(R.string.doc_annot_share_with_tenant),
    pageNumberOneBased: Int,
    onDismiss: () -> Unit,
    onSave: (noteText: String, color: AnnotationColor, highlightedText: String?, visibility: AnnotationVisibility) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    var noteText by remember(initialNoteText) { mutableStateOf(initialNoteText) }
    var excerptText by remember(initialHighlightedText) { mutableStateOf(initialHighlightedText) }
    var selectedColor by remember(initialColor) { mutableStateOf(initialColor) }
    var selectedVisibility by remember(initialVisibility, allowSharedVisibility) {
        mutableStateOf(
            if (allowSharedVisibility) initialVisibility else AnnotationVisibility.PRIVATE
        )
    }

    val titleRes = when {
        isHighlight -> R.string.doc_annot_edit_highlight_title
        isEditingExisting -> R.string.doc_annot_edit_sticky_title
        else -> R.string.doc_annot_add_sticky_title
    }
    val canSave = isHighlight || noteText.trim().isNotEmpty()

    Dialog(
        onDismissRequest = {
            focusManager.clearFocus(force = true)
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .testTag("doc_preview_annotation_editor_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.doc_annot_page_label, pageNumberOneBased),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                if (isHighlight) {
                    OutlinedTextField(
                        value = excerptText,
                        onValueChange = { if (it.length <= DocumentAnnotation.MAX_HIGHLIGHT_EXCERPT_LENGTH) excerptText = it },
                        label = { Text(stringResource(R.string.doc_annot_excerpt_label)) },
                        placeholder = { Text(stringResource(R.string.doc_annot_excerpt_placeholder)) },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doc_preview_annotation_excerpt_input")
                    )
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { if (it.length <= DocumentAnnotation.MAX_NOTE_LENGTH) noteText = it },
                    label = { Text(stringResource(R.string.doc_annot_note_label)) },
                    placeholder = { Text(stringResource(R.string.doc_annot_note_placeholder)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("doc_preview_annotation_note_input")
                )

                Text(
                    text = stringResource(R.string.doc_annot_color_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnnotationColor.entries.forEach { color ->
                        val style = annotationColorStyle(color)
                        val selected = selectedColor == color
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { selectedColor = color }
                                .semantics { contentDescription = color.label }
                                .testTag("doc_preview_dialog_color_${color.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(style.swatch)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        shape = CircleShape
                                    )
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.doc_annot_visibility_section_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = selectedVisibility == AnnotationVisibility.PRIVATE,
                        onClick = { selectedVisibility = AnnotationVisibility.PRIVATE },
                        leadingIcon = {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(R.string.doc_annot_visibility_private)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_preview_dialog_visibility_private")
                    )
                    FilterChip(
                        selected = allowSharedVisibility && selectedVisibility == AnnotationVisibility.SHARED,
                        onClick = {
                            if (allowSharedVisibility) selectedVisibility = AnnotationVisibility.SHARED
                        },
                        enabled = allowSharedVisibility,
                        leadingIcon = {
                            Icon(Icons.Filled.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(shareToggleLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .minimumInteractiveComponentSize()
                            .testTag("doc_preview_dialog_visibility_shared")
                    )
                }
                if (!allowSharedVisibility && !privateOnlyReason.isNullOrBlank()) {
                    Text(
                        text = privateOnlyReason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("doc_preview_dialog_private_only_notice")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isEditingExisting && onDelete != null) {
                        TextButton(
                            onClick = {
                                focusManager.clearFocus(force = true)
                                onDelete()
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = StatusError),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("doc_preview_delete_annotation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.doc_annot_delete))
                        }
                        Spacer(Modifier.weight(1f))
                    }
                    TextButton(
                        onClick = {
                            focusManager.clearFocus(force = true)
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("doc_preview_cancel_annotation_button")
                    ) {
                        Text(stringResource(R.string.doc_annot_cancel))
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            focusManager.clearFocus(force = true)
                            onSave(
                                noteText.trim(),
                                selectedColor,
                                excerptText.trim().takeIf { it.isNotBlank() },
                                if (allowSharedVisibility) selectedVisibility else AnnotationVisibility.PRIVATE
                            )
                        },
                        enabled = canSave,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("doc_preview_save_annotation_button")
                    ) {
                        Text(stringResource(R.string.doc_annot_save))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PartnerSharedAnnotationDialog(
    annotation: DocumentAnnotation,
    onDismiss: () -> Unit
) {
    val style = annotationColorStyle(annotation.colorEnum())
    val roleLabel = annotation.authorRoleEnum().shortBadgeLabel()
    val authorLabel = annotation.authorName.trim().ifBlank { roleLabel }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .testTag("doc_preview_partner_annotation_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = style.badgeBg,
                        border = BorderStroke(1.dp, style.highlightBorder),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = if (annotation.typeEnum() == AnnotationType.HIGHLIGHT) {
                                    Icons.Filled.BorderColor
                                } else {
                                    Icons.AutoMirrored.Filled.StickyNote2
                                },
                                contentDescription = null,
                                tint = style.badgeFg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.doc_annot_partner_dialog_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.doc_annot_page_label, annotation.pageIndex + 1),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPill(label = "$authorLabel • $roleLabel", tone = PillTone.INFO)
                    StatusPill(label = stringResource(R.string.doc_annot_visibility_shared), tone = PillTone.SUCCESS)
                    StatusPill(label = stringResource(R.string.doc_annot_read_only_badge), tone = PillTone.NEUTRAL)
                }

                annotation.highlightedText?.takeIf { it.isNotBlank() }?.let { excerpt ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = style.badgeBg.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, style.highlightBorder.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "\"$excerpt\"",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (annotation.noteText.isNotBlank()) {
                    Text(
                        text = annotation.noteText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = stringResource(R.string.doc_annot_partner_dialog_hint, authorLabel, roleLabel),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("doc_preview_partner_annotation_close")
                    ) {
                        Text(stringResource(R.string.doc_annot_close))
                    }
                }
            }
        }
    }
}

private enum class AnnotationListFilter {
    ALL,
    SHARED,
    MINE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DocumentAnnotationsListDialog(
    annotations: List<DocumentAnnotation>,
    currentPageIndex: Int,
    canAnnotate: Boolean,
    currentUserId: String = "",
    allowSharedVisibility: Boolean = true,
    selectedAnnotationIds: Set<String>,
    onToggleSelectAnnotation: (String) -> Unit,
    onSelectAllAnnotations: () -> Unit,
    onClearSelection: () -> Unit,
    onBatchRecolor: (AnnotationColor) -> Unit,
    onBatchUpdateVisibility: ((AnnotationVisibility) -> Unit)? = null,
    onBatchDelete: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onEditAnnotation: (DocumentAnnotation) -> Unit,
    onDeleteAnnotation: (DocumentAnnotation) -> Unit,
    onQuickAddStickyNote: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeFilter by remember { mutableStateOf(AnnotationListFilter.ALL) }
    val ownAnnotations = remember(annotations, currentUserId) {
        annotations.filter { isOwnedByCurrentUser(it, currentUserId) }
    }
    var listSelectMode by remember {
        mutableStateOf(selectedAnnotationIds.isNotEmpty())
    }
    val selectedInDoc by remember(ownAnnotations, selectedAnnotationIds) {
        derivedStateOf { ownAnnotations.filter { it.id.isNotBlank() && it.id in selectedAnnotationIds } }
    }
    val displayedAnnotations = remember(annotations, activeFilter, currentUserId) {
        when (activeFilter) {
            AnnotationListFilter.ALL -> annotations
            AnnotationListFilter.SHARED -> annotations.filter { it.isShared() }
            AnnotationListFilter.MINE -> annotations.filter { isOwnedByCurrentUser(it, currentUserId) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("doc_preview_annotations_list_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.doc_annot_list_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (canAnnotate && ownAnnotations.isNotEmpty()) {
                        TextButton(
                            onClick = { listSelectMode = !listSelectMode },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("doc_preview_list_select_toggle")
                        ) {
                            Text(
                                text = stringResource(
                                    if (listSelectMode) R.string.doc_annot_list_done else R.string.doc_annot_list_select
                                )
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("doc_preview_annotations_list_close")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close notes")
                    }
                }

                if (annotations.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilterChip(
                            selected = activeFilter == AnnotationListFilter.ALL,
                            onClick = { activeFilter = AnnotationListFilter.ALL },
                            label = { Text("${stringResource(R.string.doc_annot_filter_all)} (${annotations.size})") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("doc_preview_list_filter_all")
                        )
                        val sharedCount = annotations.count { it.isShared() }
                        FilterChip(
                            selected = activeFilter == AnnotationListFilter.SHARED,
                            onClick = { activeFilter = AnnotationListFilter.SHARED },
                            label = { Text("${stringResource(R.string.doc_annot_filter_shared)} ($sharedCount)") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("doc_preview_list_filter_shared")
                        )
                        FilterChip(
                            selected = activeFilter == AnnotationListFilter.MINE,
                            onClick = { activeFilter = AnnotationListFilter.MINE },
                            label = { Text("${stringResource(R.string.doc_annot_filter_mine)} (${ownAnnotations.size})") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("doc_preview_list_filter_mine")
                        )
                    }
                }

                if (canAnnotate && listSelectMode && ownAnnotations.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(
                            onClick = onSelectAllAnnotations,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("doc_preview_list_select_all")
                        ) {
                            Text(stringResource(R.string.doc_annot_list_select_all))
                        }
                        if (selectedInDoc.isNotEmpty()) {
                            TextButton(
                                onClick = onClearSelection,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("doc_preview_list_clear")
                            ) {
                                Text(stringResource(R.string.doc_annot_batch_clear))
                            }
                        }
                    }
                } else if (canAnnotate) {
                    Button(
                        onClick = {
                            onDismiss()
                            onQuickAddStickyNote()
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("doc_preview_quick_add_note_button")
                    ) {
                        Icon(Icons.Filled.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.doc_annot_quick_add_note))
                    }
                }

                if (displayedAnnotations.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doc_preview_annotations_empty_state")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.doc_annot_list_empty_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.doc_annot_list_empty_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .testTag("doc_preview_annotations_list")
                    ) {
                        items(displayedAnnotations, key = { it.id.ifBlank { "${it.pageIndex}_${it.normalizedX}_${it.normalizedY}" } }) { ann ->
                            val style = annotationColorStyle(ann.colorEnum())
                            val isHighlight = ann.typeEnum() == AnnotationType.HIGHLIGHT
                            val isMine = isOwnedByCurrentUser(ann, currentUserId)
                            val isSelected = isMine && ann.id.isNotBlank() && ann.id in selectedAnnotationIds
                            val roleLabel = ann.authorRoleEnum().shortBadgeLabel()
                            val authorDisplay = ann.authorName.trim().ifBlank { roleLabel }
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = when {
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                        ann.pageIndex == currentPageIndex -> style.badgeBg.copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        style.highlightBorder.copy(alpha = 0.45f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (listSelectMode && isMine && ann.id.isNotBlank()) {
                                            onToggleSelectAnnotation(ann.id)
                                        } else {
                                            onJumpToPage(ann.pageIndex)
                                            onDismiss()
                                        }
                                    }
                                    .testTag("doc_preview_annotation_row_${ann.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                ) {
                                    if (listSelectMode && isMine) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = {
                                                if (ann.id.isNotBlank()) onToggleSelectAnnotation(ann.id)
                                            },
                                            modifier = Modifier.testTag("doc_preview_list_checkbox_${ann.id}")
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = style.badgeBg,
                                        border = BorderStroke(1.dp, style.highlightBorder),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Icon(
                                                imageVector = if (isHighlight) {
                                                    Icons.Filled.BorderColor
                                                } else {
                                                    Icons.AutoMirrored.Filled.StickyNote2
                                                },
                                                contentDescription = null,
                                                tint = style.badgeFg,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "${ann.typeEnum().label} • ${stringResource(R.string.doc_annot_page_label, ann.pageIndex + 1)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = style.badgeFg
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (!isMine) {
                                                StatusPill(
                                                    label = "$authorDisplay • $roleLabel",
                                                    tone = PillTone.INFO,
                                                    modifier = Modifier.testTag("doc_preview_row_partner_badge_${ann.id}")
                                                )
                                                StatusPill(
                                                    label = stringResource(R.string.doc_annot_read_only_badge),
                                                    tone = PillTone.NEUTRAL
                                                )
                                            } else {
                                                StatusPill(
                                                    label = stringResource(
                                                        if (ann.isShared()) R.string.doc_annot_visibility_shared
                                                        else R.string.doc_annot_visibility_private
                                                    ),
                                                    tone = if (ann.isShared()) PillTone.SUCCESS else PillTone.NEUTRAL,
                                                    modifier = Modifier.testTag("doc_preview_row_visibility_${ann.id}")
                                                )
                                            }
                                        }
                                        ann.highlightedText?.takeIf { it.isNotBlank() }?.let { excerpt ->
                                            Text(
                                                text = "\"$excerpt\"",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (ann.noteText.isNotBlank()) {
                                            Text(
                                                text = ann.noteText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (canAnnotate && !listSelectMode && isMine) {
                                        IconButton(
                                            onClick = {
                                                onDismiss()
                                                onEditAnnotation(ann)
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("doc_preview_row_edit_${ann.id}")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit annotation")
                                        }
                                        IconButton(
                                            onClick = { onDeleteAnnotation(ann) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("doc_preview_row_delete_${ann.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete annotation",
                                                tint = StatusError
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (canAnnotate && selectedInDoc.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doc_preview_list_batch_bar")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.doc_annot_batch_selected_count, selectedInDoc.size),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("doc_preview_list_batch_count")
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    AnnotationColor.entries.forEach { color ->
                                        val style = annotationColorStyle(color)
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .clickable { onBatchRecolor(color) }
                                                .semantics { contentDescription = "Recolor selected to ${color.label}" }
                                                .testTag("doc_preview_list_batch_color_${color.name.lowercase()}")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(style.swatch)
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onBatchDelete,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("doc_preview_list_batch_delete")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete selected annotations",
                                            tint = StatusError
                                        )
                                    }
                                }
                            }
                            if (onBatchUpdateVisibility != null) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (allowSharedVisibility) {
                                        OutlinedButton(
                                            onClick = { onBatchUpdateVisibility(AnnotationVisibility.SHARED) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("doc_preview_list_batch_share")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Group,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.doc_annot_batch_share))
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onBatchUpdateVisibility(AnnotationVisibility.PRIVATE) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("doc_preview_list_batch_private")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.doc_annot_batch_make_private))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

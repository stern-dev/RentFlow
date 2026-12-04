package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.finance.MpesaQrGenerator
import com.example.domain.finance.PaymentFormattingUtils
import com.example.domain.finance.PropertyQrCodeParser
import com.example.domain.finance.PropertyQrIntent
import com.example.domain.finance.PropertyQrPosterRenderer
import com.example.domain.finance.PropertyQrPosterSpec
import com.example.domain.model.MaintenanceCategory
import com.example.domain.model.MaintenancePriority
import com.example.domain.model.Property
import com.example.domain.model.RentalUnit
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.CoolSlateBorder
import com.example.ui.theme.MidnightInk
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.MpesaEmerald
import com.example.ui.theme.MutedCobalt
import com.example.ui.theme.PaperWhite
import com.example.ui.theme.TextPrimaryLight
import com.example.ui.theme.TextSecondaryLight
import kotlinx.coroutines.delay

/**
 * In-app Landlord & Property Manager studio for generating, customizing, previewing,
 * and PNG-sharing printable building and unit QR posters via ZXing.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LandlordQrPosterStudioDialog(
    property: Property,
    propertyUnits: List<RentalUnit>,
    initialUnit: RentalUnit? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    var selectedUnit by remember(property.id, initialUnit?.id) {
        mutableStateOf(initialUnit)
    }
    var selectedIntent by remember(property.id, initialUnit?.id) {
        mutableStateOf(PropertyQrIntent.PROPERTY_HUB)
    }
    var selectedCategory by remember(property.id) {
        mutableStateOf<MaintenanceCategory?>(null)
    }
    var selectedPriority by remember(property.id) {
        mutableStateOf(MaintenancePriority.MEDIUM)
    }
    var areaHint by remember(property.id) { mutableStateOf("") }
    var copiedRecently by remember { mutableStateOf(false) }
    var shareError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(2000L)
            copiedRecently = false
        }
    }

    val qrUri = remember(
        property,
        selectedUnit,
        selectedIntent,
        selectedCategory,
        selectedPriority,
        areaHint
    ) {
        PropertyQrCodeParser.buildPropertyQrUri(
            intent = selectedIntent,
            property = property,
            unit = selectedUnit,
            category = selectedCategory,
            priority = selectedPriority.takeIf { it != MaintenancePriority.MEDIUM },
            areaHint = areaHint.trim().takeIf { it.isNotBlank() }
        )
    }
    val qrMatrix = remember(qrUri) { MpesaQrGenerator.encodeQrMatrix(qrUri) }
    val posterSpec = remember(
        property,
        selectedUnit,
        selectedIntent,
        selectedCategory,
        selectedPriority,
        areaHint,
        qrUri,
        qrMatrix
    ) {
        PropertyQrPosterSpec(
            intent = selectedIntent,
            property = property,
            unit = selectedUnit,
            category = selectedCategory,
            priority = selectedPriority,
            areaHint = areaHint.trim().takeIf { it.isNotBlank() },
            qrUri = qrUri,
            matrix = qrMatrix
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("landlord_qr_poster_studio_dialog")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                RentFlowAtmosphereBackdrop(modifier = Modifier.fillMaxSize())
                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text("Property QR Poster Studio", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = selectedUnit?.let { "${property.name} • Unit ${it.unitNumber}" } ?: property.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("close_qr_poster_studio")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close QR Poster Studio")
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = translucentCardSurfaceColor()
                            )
                        )
                    },
                    bottomBar = {
                        Surface(
                            tonalElevation = 4.dp,
                            shadowElevation = 6.dp,
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("RentFlow Property QR", qrUri))
                                        copiedRecently = true
                                        Toast.makeText(context, "Property QR link copied", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("copy_qr_poster_payload_button")
                                ) {
                                    Icon(
                                        imageVector = if (copiedRecently) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (copiedRecently) "Copied" else "Copy QR Link", maxLines = 1)
                                }
                                Button(
                                    onClick = {
                                        shareError = null
                                        PropertyQrPosterRenderer.sharePosterPng(context, posterSpec)
                                            .onFailure { err ->
                                                shareError = err.localizedMessage ?: "Unable to export QR poster image."
                                            }
                                    },
                                    enabled = qrMatrix != null,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("share_qr_poster_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share Poster", maxLines = 1)
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        if (!shareError.isNullOrBlank()) {
                            ErrorBannerCard(shareError!!)
                        }

                        // 1. Scope Selector (Whole Building vs Specific Unit)
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
                            border = BorderStroke(1.dp, translucentCardBorder()),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text("1. Poster Target Scope", style = MaterialTheme.typography.titleSmall)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    FilterChip(
                                        selected = selectedUnit == null,
                                        onClick = { selectedUnit = null },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Apartment, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text("Whole Building") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("qr_scope_building_chip")
                                    )
                                    FilterChip(
                                        selected = selectedUnit != null,
                                        onClick = {
                                            if (propertyUnits.isNotEmpty()) {
                                                selectedUnit = selectedUnit ?: propertyUnits.first()
                                            }
                                        },
                                        enabled = propertyUnits.isNotEmpty(),
                                        leadingIcon = {
                                            Icon(Icons.Filled.MeetingRoom, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text("Specific Unit") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("qr_scope_unit_chip")
                                    )
                                }
                                if (propertyUnits.isEmpty()) {
                                    Text(
                                        text = "Add units to this property to generate unit-specific door plaques.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else if (selectedUnit != null) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        propertyUnits.forEach { unit ->
                                            FilterChip(
                                                selected = selectedUnit?.id == unit.id,
                                                onClick = { selectedUnit = unit },
                                                label = { Text("Unit ${unit.unitNumber}") },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("qr_unit_chip_${unit.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Mode Selector (Dual-Action Hub / Maintenance / Payment)
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
                            border = BorderStroke(1.dp, translucentCardBorder()),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Text("2. Scan Experience", style = MaterialTheme.typography.titleSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PropertyQrIntent.entries.forEach { mode ->
                                        val icon = when (mode) {
                                            PropertyQrIntent.PROPERTY_HUB -> Icons.Filled.QrCode2
                                            PropertyQrIntent.MAINTENANCE -> Icons.Filled.Build
                                            PropertyQrIntent.PAYMENT -> Icons.Filled.Payments
                                        }
                                        FilterChip(
                                            selected = selectedIntent == mode,
                                            onClick = { selectedIntent = mode },
                                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text(mode.label) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("qr_mode_chip_${mode.uriHost}")
                                        )
                                    }
                                }
                                Text(
                                    text = selectedIntent.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (selectedIntent != PropertyQrIntent.MAINTENANCE &&
                                    posterSpec.effectivePaybill == null &&
                                    posterSpec.effectiveTill == null
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Info,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "No M-Pesa Paybill/Till configured on this property yet — tenants will still open the RentFlow payment portal.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Maintenance Defaults (shown for Hub or Maintenance)
                        if (selectedIntent != PropertyQrIntent.PAYMENT) {
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
                                border = BorderStroke(1.dp, translucentCardBorder()),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Text("3. Maintenance Pre-Fill Defaults (Optional)", style = MaterialTheme.typography.titleSmall)
                                    OutlinedTextField(
                                        value = areaHint,
                                        onValueChange = { if (it.length <= 48) areaHint = it },
                                        label = { Text("Location / Area Tag") },
                                        placeholder = { Text("e.g., Main Gate, Corridor, Kitchen Sink") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("qr_poster_area_input")
                                    )
                                    Text("Default Repair Category", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FilterChip(
                                            selected = selectedCategory == null,
                                            onClick = { selectedCategory = null },
                                            label = { Text("Any") },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                        MaintenanceCategory.entries.forEach { cat ->
                                            FilterChip(
                                                selected = selectedCategory == cat,
                                                onClick = { selectedCategory = cat },
                                                label = { Text(cat.label) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            )
                                        }
                                    }
                                    Text("Default Priority", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        MaintenancePriority.entries.forEach { prio ->
                                            FilterChip(
                                                selected = selectedPriority == prio,
                                                onClick = { selectedPriority = prio },
                                                label = { Text(prio.label) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Live Printable QR Poster Preview
                        Text("Live Printable Poster Preview", style = MaterialTheme.typography.titleSmall)
                        val accentColor = when (selectedIntent) {
                            PropertyQrIntent.PAYMENT -> MpesaEmerald
                            PropertyQrIntent.MAINTENANCE -> MutedCobalt
                            PropertyQrIntent.PROPERTY_HUB -> MidnightSlate
                        }
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = PaperWhite),
                            border = BorderStroke(1.5.dp, CoolSlateBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 460.dp)
                                .align(Alignment.CenterHorizontally)
                                .testTag("qr_poster_preview_card")
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MidnightInk)
                                        .padding(16.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "RENTFLOW PROPERTY NOTICE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrushedSilver,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Surface(
                                            color = accentColor,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = posterSpec.scopeBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PaperWhite,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = property.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = PaperWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val subLine = buildList {
                                        selectedUnit?.let { add("Unit ${it.unitNumber} (${it.unitTypeEnum().label})") }
                                        property.city.takeIf { it.isNotBlank() }?.let(::add)
                                    }.joinToString(" • ")
                                    if (subLine.isNotBlank()) {
                                        Text(
                                            text = subLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BrushedSilver
                                        )
                                    }
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp)
                                ) {
                                    Text(
                                        text = posterSpec.headline,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimaryLight,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = posterSpec.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondaryLight,
                                        textAlign = TextAlign.Center
                                    )
                                    val presetChips = buildList {
                                        selectedCategory?.let { add(it.label) }
                                        areaHint.trim().takeIf { it.isNotBlank() }?.let { add("Area: $it") }
                                    }
                                    if (presetChips.isNotEmpty() && selectedIntent != PropertyQrIntent.PAYMENT) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            presetChips.forEach { label ->
                                                StatusPill(label = label, tone = PillTone.INFO)
                                            }
                                        }
                                    }

                                    if (qrMatrix != null) {
                                        Surface(
                                            color = PaperWhite,
                                            shape = MaterialTheme.shapes.medium,
                                            border = BorderStroke(2.dp, accentColor),
                                            modifier = Modifier
                                                .size(210.dp)
                                                .testTag("qr_poster_matrix_box")
                                        ) {
                                            MpesaQrCanvas(
                                                matrix = qrMatrix,
                                                moduleColor = MidnightInk,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(14.dp)
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = CoolSlateBorder)
                                    val payFooter = when {
                                        selectedIntent == PropertyQrIntent.MAINTENANCE ->
                                            "Open RentFlow App → Scan Property QR → Confirm Issue"
                                        posterSpec.effectivePaybill != null ->
                                            "Paybill: ${PaymentFormattingUtils.formatShortcodeForDisplay(posterSpec.effectivePaybill!!)} • Account: ${posterSpec.effectiveAccountRef}"
                                        posterSpec.effectiveTill != null ->
                                            "Buy Goods Till: ${PaymentFormattingUtils.formatShortcodeForDisplay(posterSpec.effectiveTill!!)}"
                                        else -> "Open RentFlow App → Scan Property QR"
                                    }
                                    Text(
                                        text = payFooter,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimaryLight,
                                        textAlign = TextAlign.Center,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.heightIn(min = 12.dp))
                    }
                }
            }
        }
    }
}

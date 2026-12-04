package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.location.MapsApiKeyStatus
import com.example.domain.finance.CurrencyUtils
import com.example.domain.location.LandlordPortfolioMapHelper
import com.example.domain.location.LandlordPortfolioPin
import com.example.domain.location.PortfolioMapFilter
import com.example.domain.location.PortfolioPinTone
import com.example.domain.location.VacancyDensitySector
import com.example.domain.model.Property
import com.example.domain.model.RentalUnit
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltLight
import com.example.ui.theme.DarkTextPrimary
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MidnightInk
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.MutedCobalt
import com.example.ui.theme.PaperWhite
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusInfoBgDark
import com.example.ui.theme.StatusInfoLight
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusSuccessBgDark
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.StatusWarningBgDark
import com.example.ui.theme.TabularMoneyStyle
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.GroundOverlay
import com.google.maps.android.compose.GroundOverlayPosition
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val PinPointerShape = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width / 2f, size.height)
    close()
}

@Composable
private fun PortfolioPinTone.markerColors(): Pair<Color, Color> = when (this) {
    PortfolioPinTone.VACANT_AVAILABLE -> StatusSuccess to PaperWhite
    PortfolioPinTone.TURNOVER_OR_ATTENTION -> StatusWarning to PaperWhite
    PortfolioPinTone.FULL_OCCUPANCY -> MutedCobalt to PaperWhite
    PortfolioPinTone.NO_UNITS -> MidnightSlate to BrushedSilver
}

@Composable
private fun PortfolioPinTone.dotColor(): Color = when (this) {
    PortfolioPinTone.VACANT_AVAILABLE -> StatusSuccess
    PortfolioPinTone.TURNOVER_OR_ATTENTION -> StatusWarning
    PortfolioPinTone.FULL_OCCUPANCY -> MutedCobalt
    PortfolioPinTone.NO_UNITS -> BrushedSilver
}

@Composable
fun LandlordPortfolioMapView(
    properties: List<Property>,
    units: List<RentalUnit>,
    canManageProperty: (Property) -> Boolean,
    canCreateUnit: (Property) -> Boolean,
    onOpenUnitsForProperty: (Property) -> Unit,
    onConfirmLocationPin: (Property) -> Unit,
    onAddUnit: (Property) -> Unit,
    onOpenQrPoster: (Property) -> Unit,
    modifier: Modifier = Modifier
) {
    val mapsReady = remember { MapsApiKeyStatus.isConfigured() }
    val allPins = remember(properties, units) {
        LandlordPortfolioMapHelper.buildPins(properties = properties, units = units, includeArchived = false)
    }
    var activeFilter by remember { mutableStateOf(PortfolioMapFilter.ALL) }
    val filterCounts = remember(allPins) {
        LandlordPortfolioMapHelper.countByFilter(allPins)
    }
    val filteredPins = remember(allPins, activeFilter) {
        LandlordPortfolioMapHelper.filterPins(allPins, activeFilter)
    }

    var selectedPropertyId by remember(allPins) {
        mutableStateOf(allPins.firstOrNull()?.propertyId)
    }
    val selectedPin = remember(filteredPins, selectedPropertyId) {
        filteredPins.firstOrNull { it.propertyId == selectedPropertyId } ?: filteredPins.firstOrNull()
    }
    LaunchedEffect(filteredPins) {
        if (selectedPin != null && selectedPropertyId != selectedPin.propertyId) {
            selectedPropertyId = selectedPin.propertyId
        }
    }

    val vacancySectors = remember(filteredPins) {
        LandlordPortfolioMapHelper.buildVacancySectors(filteredPins)
    }
    var selectedSectorId by remember(vacancySectors) {
        mutableStateOf(vacancySectors.firstOrNull()?.sectorId)
    }
    val selectedSector = remember(vacancySectors, selectedSectorId) {
        vacancySectors.firstOrNull { it.sectorId == selectedSectorId } ?: vacancySectors.firstOrNull()
    }

    var showVacancyDensity by remember { mutableStateOf(false) }

    var cameraFocusTarget by remember { mutableStateOf<LatLng?>(null) }
    var cameraFocusZoom by remember { mutableStateOf(14.5f) }
    var cameraFocusTick by remember { mutableIntStateOf(0) }
    var fitAllTick by remember { mutableIntStateOf(0) }

    fun focusOnPin(pin: LandlordPortfolioPin) {
        selectedPropertyId = pin.propertyId
        vacancySectors.firstOrNull { pin.propertyId in it.propertyIds }?.let { matchingSector ->
            selectedSectorId = matchingSector.sectorId
        }
        cameraFocusTarget = LatLng(pin.location.latitude, pin.location.longitude)
        cameraFocusZoom = if (pin.location.isExactPin) 14.8f else 12.8f
        cameraFocusTick++
    }

    fun focusOnSector(sector: VacancyDensitySector) {
        selectedSectorId = sector.sectorId
        selectedPropertyId = sector.leadPropertyId
        cameraFocusTarget = LatLng(sector.centerLatitude, sector.centerLongitude)
        cameraFocusZoom = when {
            sector.radiusMeters >= 3000.0 -> 12.8f
            sector.radiusMeters >= 2000.0 -> 13.4f
            else -> 14.0f
        }
        cameraFocusTick++
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("landlord_portfolio_map_view")
    ) {
        // Availability & Pin Status Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val needsPinCount = filterCounts[PortfolioMapFilter.NEEDS_PIN] ?: 0
            val visibleFilters = buildList {
                add(PortfolioMapFilter.ALL)
                add(PortfolioMapFilter.HAS_VACANCIES)
                add(PortfolioMapFilter.FULL)
                if (needsPinCount > 0) add(PortfolioMapFilter.NEEDS_PIN)
            }
            items(visibleFilters, key = { it.name }) { filter ->
                val count = filterCounts[filter] ?: 0
                val labelText = when (filter) {
                    PortfolioMapFilter.ALL -> stringResource(R.string.portfolio_map_filter_all, count)
                    PortfolioMapFilter.HAS_VACANCIES -> stringResource(R.string.portfolio_map_filter_vacant, count)
                    PortfolioMapFilter.FULL -> stringResource(R.string.portfolio_map_filter_full, count)
                    PortfolioMapFilter.NEEDS_PIN -> stringResource(R.string.portfolio_map_filter_needs_pin, count)
                }
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = {
                        activeFilter = filter
                        fitAllTick++
                    },
                    label = { Text(labelText, maxLines = 1) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("portfolio_map_filter_${filter.name.lowercase()}")
                )
            }
        }

        if (filteredPins.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                EmptyStateCard(
                    title = stringResource(R.string.portfolio_map_empty_filter_title),
                    message = stringResource(R.string.portfolio_map_empty_filter_message),
                    ctaLabel = if (activeFilter != PortfolioMapFilter.ALL) {
                        stringResource(R.string.portfolio_map_show_all)
                    } else null,
                    onCtaClick = if (activeFilter != PortfolioMapFilter.ALL) {
                        {
                            activeFilter = PortfolioMapFilter.ALL
                            fitAllTick++
                        }
                    } else null,
                    art = EmptyStateArt.PORTFOLIO
                )
            }
            return@Column
        }

        // Quick-Jump Property Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredPins, key = { it.propertyId }) { pin ->
                val isSelected = selectedPin?.propertyId == pin.propertyId
                FilterChip(
                    selected = isSelected,
                    onClick = { focusOnPin(pin) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(pin.tone.dotColor())
                        )
                    },
                    label = {
                        val vacSuffix = if (pin.vacantUnits > 0) "${pin.vacantUnits} vac" else "0 vac"
                        Text(
                            text = "${pin.propertyName} • $vacSuffix",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("portfolio_map_property_chip_${pin.propertyId}")
                )
            }
        }

        // Optional Vacancy Density Sector Summary Banner (shown when overlay is toggled on)
        AnimatedVisibility(
            visible = showVacancyDensity,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            VacancySectorSummaryBanner(
                sectors = vacancySectors,
                selectedSector = selectedSector,
                onFocusSector = { sector -> focusOnSector(sector) },
                onCycleSector = {
                    if (vacancySectors.size > 1 && selectedSector != null) {
                        val currIdx = vacancySectors.indexOfFirst { it.sectorId == selectedSector.sectorId }
                        val nextSector = vacancySectors[(currIdx + 1) % vacancySectors.size]
                        focusOnSector(nextSector)
                    } else {
                        selectedSector?.let { focusOnSector(it) }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }

        // Interactive Map Card (Google Maps Compose or Interactive Portfolio Grid Fallback)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(MaterialTheme.shapes.large)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.large
                )
        ) {
            if (mapsReady) {
                val initialBounds = remember(filteredPins) {
                    LandlordPortfolioMapHelper.computeCameraBounds(filteredPins)
                }
                val initialLatLng = initialBounds?.let {
                    LatLng(it.centerLatitude, it.centerLongitude)
                } ?: LatLng(-1.2921, 36.8219)
                val cameraPositionState = rememberCameraPositionState {
                    position = CameraPosition.fromLatLngZoom(initialLatLng, 12.2f)
                }

                // Fit all visible property markers cleanly when filter changes or user taps Fit All
                LaunchedEffect(fitAllTick, activeFilter, filteredPins.size) {
                    val bounds = LandlordPortfolioMapHelper.computeCameraBounds(filteredPins) ?: return@LaunchedEffect
                    if (bounds.isSinglePoint) {
                        val singlePin = filteredPins.firstOrNull()
                        val zoom = if (singlePin?.location?.isExactPin == true) 15.2f else 12.6f
                        cameraPositionState.animate(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(bounds.centerLatitude, bounds.centerLongitude),
                                zoom
                            )
                        )
                    } else {
                        val latLngBounds = LatLngBounds.builder()
                            .include(LatLng(bounds.minLatitude, bounds.minLongitude))
                            .include(LatLng(bounds.maxLatitude, bounds.maxLongitude))
                            .build()
                        try {
                            cameraPositionState.animate(
                                CameraUpdateFactory.newLatLngBounds(latLngBounds, 110)
                            )
                        } catch (_: IllegalStateException) {
                            cameraPositionState.animate(
                                CameraUpdateFactory.newLatLngZoom(
                                    LatLng(bounds.centerLatitude, bounds.centerLongitude),
                                    11.4f
                                )
                            )
                        }
                    }
                }

                // Focus smoothly when user taps a property pin, glowing sector, or quick-jump chip
                LaunchedEffect(cameraFocusTick) {
                    val target = cameraFocusTarget ?: return@LaunchedEffect
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(target, cameraFocusZoom)
                    )
                }

                GoogleMap(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("portfolio_google_map"),
                    cameraPositionState = cameraPositionState,
                    uiSettings = MapUiSettings(
                        zoomControlsEnabled = true,
                        mapToolbarEnabled = false,
                        compassEnabled = true
                    )
                ) {
                    val glowDescriptorCache = remember {
                        mutableMapOf<Pair<Int, Boolean>, BitmapDescriptor>()
                    }
                    // Optional soft blue gradient Vacancy Density overlays beneath markers
                    if (showVacancyDensity) {
                        vacancySectors.forEach { sector ->
                            val isSectorSelected = selectedSector?.sectorId == sector.sectorId
                            val intensityBucket = (sector.intensity.coerceIn(0.25f, 1.0f) * 8f).roundToInt()
                            androidx.compose.runtime.key("density_${sector.sectorId}") {
                                val glowDescriptor = remember(intensityBucket, isSectorSelected) {
                                    glowDescriptorCache.getOrPut(intensityBucket to isSectorSelected) {
                                        createSoftBlueGlowBitmapDescriptor(
                                            intensity = intensityBucket / 8f,
                                            isSelected = isSectorSelected
                                        )
                                    }
                                }
                                val sectorBounds = remember(
                                    sector.minLatitude,
                                    sector.minLongitude,
                                    sector.maxLatitude,
                                    sector.maxLongitude
                                ) {
                                    LatLngBounds(
                                        LatLng(sector.minLatitude, sector.minLongitude),
                                        LatLng(sector.maxLatitude, sector.maxLongitude)
                                    )
                                }
                                GroundOverlay(
                                    position = GroundOverlayPosition.create(sectorBounds),
                                    image = glowDescriptor,
                                    zIndex = if (isSectorSelected) 0.4f else 0.2f,
                                    clickable = true,
                                    onClick = { focusOnSector(sector) }
                                )
                            }
                        }
                    }

                    filteredPins.forEach { pin ->
                        val isSelected = selectedPin?.propertyId == pin.propertyId
                        androidx.compose.runtime.key(pin.propertyId) {
                            val markerState = rememberUpdatedMarkerState(
                                position = LatLng(pin.location.latitude, pin.location.longitude)
                            )
                            MarkerComposable(
                                keys = arrayOf<Any>(
                                    pin.propertyId,
                                    pin.vacantUnits,
                                    pin.tone.name,
                                    pin.location.isExactPin,
                                    isSelected
                                ),
                                state = markerState,
                                zIndex = if (isSelected) 2f else 1f,
                                title = pin.propertyName,
                                snippet = "${pin.vacantUnits} vacant • ${pin.occupiedUnits}/${pin.totalUnits} occupied",
                                onClick = {
                                    focusOnPin(pin)
                                    true
                                }
                            ) {
                                PortfolioAvailabilityPinMarker(
                                    pin = pin,
                                    isSelected = isSelected
                                )
                            }
                        }
                    }
                }
            } else {
                InteractivePortfolioFallbackMapCanvas(
                    pins = filteredPins,
                    sectors = if (showVacancyDensity) vacancySectors else emptyList(),
                    selectedPropertyId = selectedPin?.propertyId,
                    selectedSectorId = if (showVacancyDensity) selectedSector?.sectorId else null,
                    onSelectPin = { pin -> focusOnPin(pin) },
                    onSelectSector = { sector -> focusOnSector(sector) }
                )
            }

            // Legend Overlay (top-start)
            PortfolioMapLegendOverlay(
                hasApproximatePins = filteredPins.any { !it.location.isExactPin },
                hasVacancyGlow = showVacancyDensity && vacancySectors.isNotEmpty(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            )

            // Floating Map Controls (top-end): Fit All + Vacancy Density Heatmap Toggle
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = { fitAllTick++ },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("portfolio_map_fit_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CenterFocusStrong,
                            contentDescription = stringResource(R.string.portfolio_map_fit_all_cd),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                val densityToggleCd = stringResource(
                    if (showVacancyDensity) R.string.portfolio_map_density_toggle_hide_cd
                    else R.string.portfolio_map_density_toggle_show_cd
                )
                Surface(
                    checked = showVacancyDensity,
                    onCheckedChange = { showVacancyDensity = it },
                    shape = RoundedCornerShape(999.dp),
                    color = if (showVacancyDensity) {
                        StatusInfo
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    },
                    contentColor = if (showVacancyDensity) {
                        PaperWhite
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    border = BorderStroke(
                        width = if (showVacancyDensity) 1.5.dp else 1.dp,
                        color = if (showVacancyDensity) {
                            PaperWhite.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        }
                    ),
                    shadowElevation = if (showVacancyDensity) 5.dp else 3.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = densityToggleCd }
                        .testTag("portfolio_map_density_toggle_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = null,
                            tint = if (showVacancyDensity) PaperWhite else StatusInfo,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.portfolio_map_density_toggle_label),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Bottom Selected Property Summary & Action Card
        selectedPin?.let { pin ->
            PortfolioSelectedPinCard(
                pin = pin,
                canManagePin = canManageProperty(pin.property),
                canCreateUnit = canCreateUnit(pin.property),
                onViewUnits = { onOpenUnitsForProperty(pin.property) },
                onEditPin = { onConfirmLocationPin(pin.property) },
                onAddUnit = { onAddUnit(pin.property) },
                onOpenQrPoster = { onOpenQrPoster(pin.property) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun PortfolioAvailabilityPinMarker(
    pin: LandlordPortfolioPin,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val (bgColor, fgColor) = pin.tone.markerColors()
    val borderColor = if (isSelected) PaperWhite else bgColor.copy(alpha = 0.92f)
    val pinDesc = "${pin.propertyName}, ${pin.vacantUnits} vacant units"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.semantics { contentDescription = pinDesc }
    ) {
        Box {
            Surface(
                color = bgColor,
                contentColor = fgColor,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(if (isSelected) 2.5.dp else 1.5.dp, borderColor),
                shadowElevation = if (isSelected) 6.dp else 3.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(
                        horizontal = if (isSelected) 10.dp else 8.dp,
                        vertical = if (isSelected) 6.dp else 4.dp
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Apartment,
                        contentDescription = null,
                        tint = fgColor,
                        modifier = Modifier.size(if (isSelected) 15.dp else 13.dp)
                    )
                    val badgeLabel = when {
                        isSelected && pin.vacantUnits > 0 -> "${pin.vacantUnits} vac"
                        isSelected && pin.vacantUnits == 0 && pin.totalUnits > 0 -> "Full"
                        else -> pin.vacantUnits.toString()
                    }
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = fgColor,
                        maxLines = 1
                    )
                }
            }
            if (!pin.location.isExactPin) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(StatusWarning)
                        .border(1.5.dp, PaperWhite, CircleShape)
                )
            }
        }
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(6.dp)
                .clip(PinPointerShape)
                .background(bgColor)
        )
    }
}

private fun createSoftBlueGlowBitmapDescriptor(
    intensity: Float,
    isSelected: Boolean
): BitmapDescriptor {
    val size = 128
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val radius = size / 2f
    val clamped = intensity.coerceIn(0.25f, 1.0f)

    val coreAlpha = ((72f + 78f * clamped) * if (isSelected) 1.15f else 1f).roundToInt().coerceIn(50, 175)
    val midAlpha = ((42f + 54f * clamped) * if (isSelected) 1.12f else 1f).roundToInt().coerceIn(28, 120)
    val outerAlpha = (14f + 22f * clamped).roundToInt().coerceIn(10, 48)

    val coreBase = StatusInfoLight.toArgb()
    val midBase = StatusInfo.toArgb()
    val outerBase = CobaltLight.toArgb()

    val coreColor = android.graphics.Color.argb(
        coreAlpha,
        android.graphics.Color.red(coreBase),
        android.graphics.Color.green(coreBase),
        android.graphics.Color.blue(coreBase)
    )
    val midColor = android.graphics.Color.argb(
        midAlpha,
        android.graphics.Color.red(midBase),
        android.graphics.Color.green(midBase),
        android.graphics.Color.blue(midBase)
    )
    val outerColor = android.graphics.Color.argb(
        outerAlpha,
        android.graphics.Color.red(outerBase),
        android.graphics.Color.green(outerBase),
        android.graphics.Color.blue(outerBase)
    )

    val gradient = RadialGradient(
        radius,
        radius,
        radius,
        intArrayOf(coreColor, midColor, outerColor, android.graphics.Color.TRANSPARENT),
        floatArrayOf(0f, 0.42f, 0.78f, 1f),
        Shader.TileMode.CLAMP
    )
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = gradient
    }
    canvas.drawCircle(radius, radius, radius, paint)

    if (isSelected) {
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = android.graphics.Color.argb(
                120,
                android.graphics.Color.red(coreBase),
                android.graphics.Color.green(coreBase),
                android.graphics.Color.blue(coreBase)
            )
        }
        canvas.drawCircle(radius, radius, radius * 0.86f, ringPaint)
    }

    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

@Composable
private fun VacancySectorSummaryBanner(
    sectors: List<VacancyDensitySector>,
    selectedSector: VacancyDensitySector?,
    onFocusSector: (VacancyDensitySector) -> Unit,
    onCycleSector: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val containerColor = if (isDark) StatusInfoBgDark else StatusInfoBg

    if (sectors.isEmpty() || selectedSector == null) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = containerColor.copy(alpha = 0.75f),
            border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.30f)),
            modifier = modifier.testTag("portfolio_map_sector_empty_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MutedCobalt.copy(alpha = 0.6f))
                )
                Text(
                    text = stringResource(R.string.portfolio_map_sector_banner_empty),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }

    val activeIndex = sectors.indexOfFirst { it.sectorId == selectedSector.sectorId }.coerceAtLeast(0)

    Surface(
        onClick = { onFocusSector(selectedSector) },
        shape = MaterialTheme.shapes.medium,
        color = containerColor.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, StatusInfo.copy(alpha = 0.45f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("portfolio_map_sector_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Soft glowing blue radial indicator
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                StatusInfoLight.copy(alpha = 0.75f),
                                StatusInfo.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(StatusInfo)
                        .border(1.5.dp, PaperWhite, CircleShape)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.portfolio_map_sector_banner_title, selectedSector.label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.portfolio_map_sector_banner_stats,
                        selectedSector.vacantUnits,
                        selectedSector.buildingCount,
                        selectedSector.totalUnits
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (sectors.size > 1) {
                Surface(
                    onClick = onCycleSector,
                    shape = RoundedCornerShape(999.dp),
                    color = StatusInfo,
                    contentColor = PaperWhite,
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag("portfolio_map_sector_cycle_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        Text(
                            text = "${activeIndex + 1}/${sectors.size}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = PaperWhite
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.portfolio_map_sector_cycle_cd),
                            tint = PaperWhite,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else {
                StatusPill(
                    label = "${selectedSector.vacantUnits} vac",
                    tone = PillTone.INFO
                )
            }
        }
    }
}

@Composable
private fun InteractivePortfolioFallbackMapCanvas(
    pins: List<LandlordPortfolioPin>,
    sectors: List<VacancyDensitySector>,
    selectedPropertyId: String?,
    selectedSectorId: String?,
    onSelectPin: (LandlordPortfolioPin) -> Unit,
    onSelectSector: (VacancyDensitySector) -> Unit
) {
    val bounds = remember(pins) { LandlordPortfolioMapHelper.computeCameraBounds(pins) }
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        MidnightInk.copy(alpha = 0.97f),
                        MidnightSlate.copy(alpha = 0.95f)
                    )
                )
            )
            .testTag("portfolio_fallback_map_canvas")
    ) {
        val canvasWidthPx = with(density) { maxWidth.toPx() }
        val canvasHeightPx = with(density) { maxHeight.toPx() }

        val padH = with(density) { 44.dp.toPx() }
        val padTop = with(density) { 88.dp.toPx() }
        val padBottom = with(density) { 52.dp.toPx() }
        val usableW = (canvasWidthPx - padH * 2f).coerceAtLeast(1f)
        val usableH = (canvasHeightPx - padTop - padBottom).coerceAtLeast(1f)

        val latSpan = if (bounds != null) (bounds.maxLatitude - bounds.minLatitude).coerceAtLeast(0.01) else 0.01
        val lngSpan = if (bounds != null) (bounds.maxLongitude - bounds.minLongitude).coerceAtLeast(0.01) else 0.01

        // Draw architectural grid + soft blue gradient Vacancy Density halos beneath markers
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridColor = BrushedSilver.copy(alpha = 0.14f)
            val stepX = size.width / 8f
            val stepY = size.height / 5f
            for (i in 1..7) {
                drawLine(
                    color = gridColor,
                    start = Offset(stepX * i, 0f),
                    end = Offset(stepX * i, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            for (j in 1..4) {
                drawLine(
                    color = gridColor,
                    start = Offset(0f, stepY * j),
                    end = Offset(size.width, stepY * j),
                    strokeWidth = 1.dp.toPx()
                )
            }

            sectors.forEach { sector ->
                val isSectorSelected = sector.sectorId == selectedSectorId
                val normX = if (bounds == null || bounds.isSinglePoint) {
                    0.5f
                } else {
                    ((sector.centerLongitude - bounds.minLongitude) / lngSpan).toFloat().coerceIn(0f, 1f)
                }
                val normY = if (bounds == null || bounds.isSinglePoint) {
                    0.5f
                } else {
                    (1.0 - (sector.centerLatitude - bounds.minLatitude) / latSpan).toFloat().coerceIn(0f, 1f)
                }
                val center = Offset(padH + normX * usableW, padTop + normY * usableH)
                val baseRadiusPx = 72.dp.toPx() + (52.dp.toPx() * sector.intensity)
                val boost = if (isSectorSelected) 1.16f else 1f
                val glowRadius = baseRadiusPx * boost

                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to StatusInfoLight.copy(alpha = (0.18f + 0.30f * sector.intensity) * boost),
                            0.44f to StatusInfo.copy(alpha = (0.10f + 0.22f * sector.intensity) * boost),
                            0.78f to CobaltLight.copy(alpha = 0.08f * sector.intensity),
                            1.0f to Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = center
                )
                if (isSectorSelected) {
                    drawCircle(
                        color = StatusInfoLight.copy(alpha = 0.48f),
                        radius = glowRadius * 0.85f,
                        center = center,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }

        // Interactive tap zones for glowing sectors (positioned behind pins so pins take priority)
        sectors.forEach { sector ->
            val normX = if (bounds == null || bounds.isSinglePoint) {
                0.5f
            } else {
                ((sector.centerLongitude - bounds.minLongitude) / lngSpan).toFloat().coerceIn(0f, 1f)
            }
            val normY = if (bounds == null || bounds.isSinglePoint) {
                0.5f
            } else {
                (1.0 - (sector.centerLatitude - bounds.minLatitude) / latSpan).toFloat().coerceIn(0f, 1f)
            }
            val centerX = padH + normX * usableW
            val centerY = padTop + normY * usableH
            val hitSizePx = with(density) { 88.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (centerX - hitSizePx / 2f).roundToInt(),
                            y = (centerY - hitSizePx / 2f).roundToInt()
                        )
                    }
                    .size(88.dp)
                    .clip(CircleShape)
                    .clickable { onSelectSector(sector) }
                    .testTag("portfolio_fallback_sector_${sector.sectorId}")
            )
        }

        // Subtle fallback mode watermark badge at bottom-start
        Surface(
            color = MidnightInk.copy(alpha = 0.78f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, CobaltContainer.copy(alpha = 0.25f)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = CobaltContainer,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(R.string.portfolio_map_preview_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = DarkTextPrimary
                )
            }
        }

        // Plot each property pin proportionally within padded safe bounds
        pins.forEachIndexed { idx, pin ->
            val isSelected = pin.propertyId == selectedPropertyId
            val normX = if (bounds == null || bounds.isSinglePoint) {
                0.5f
            } else {
                ((pin.location.longitude - bounds.minLongitude) / lngSpan).toFloat().coerceIn(0f, 1f)
            }
            val normY = if (bounds == null || bounds.isSinglePoint) {
                0.5f
            } else {
                (1.0 - (pin.location.latitude - bounds.minLatitude) / latSpan).toFloat().coerceIn(0f, 1f)
            }

            // Deterministic micro-spread if multiple properties share identical centroid coordinates
            val duplicateGroupCount = pins.count {
                kotlin.math.abs(it.location.latitude - pin.location.latitude) < 0.0004 &&
                    kotlin.math.abs(it.location.longitude - pin.location.longitude) < 0.0004
            }
            val offsetAngle = idx * (2.0 * PI / duplicateGroupCount.coerceAtLeast(1))
            val spreadRadiusPx = if (duplicateGroupCount > 1) with(density) { 30.dp.toPx() } else 0f
            val centerX = padH + normX * usableW + (cos(offsetAngle) * spreadRadiusPx).toFloat()
            val centerY = padTop + normY * usableH + (sin(offsetAngle) * spreadRadiusPx).toFloat()

            val markerHalfWidthPx = with(density) { 28.dp.toPx() }
            val markerHeightPx = with(density) { 48.dp.toPx() }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (centerX - markerHalfWidthPx).roundToInt().coerceIn(0, (canvasWidthPx - markerHalfWidthPx * 2).roundToInt().coerceAtLeast(0)),
                            y = (centerY - markerHeightPx).roundToInt().coerceIn(0, (canvasHeightPx - markerHeightPx).roundToInt().coerceAtLeast(0))
                        )
                    }
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable { onSelectPin(pin) }
                    .testTag("portfolio_fallback_pin_${pin.propertyId}")
            ) {
                PortfolioAvailabilityPinMarker(
                    pin = pin,
                    isSelected = isSelected
                )
            }
        }
    }
}

@Composable
private fun PortfolioMapLegendOverlay(
    hasApproximatePins: Boolean,
    hasVacancyGlow: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        shadowElevation = 3.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            LegendDotItem(color = StatusSuccess, label = stringResource(R.string.portfolio_map_legend_vacant))
            LegendDotItem(color = StatusWarning, label = stringResource(R.string.portfolio_map_legend_turnover))
            LegendDotItem(color = MutedCobalt, label = stringResource(R.string.portfolio_map_legend_full))
            if (hasVacancyGlow) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(StatusInfo, StatusInfoLight.copy(alpha = 0.35f), Color.Transparent)
                                ),
                                shape = CircleShape
                            )
                    )
                    Text(
                        text = stringResource(R.string.portfolio_map_legend_density),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
            if (hasApproximatePins) {
                LegendDotItem(
                    color = StatusWarning,
                    label = stringResource(R.string.portfolio_map_legend_approx),
                    outlinedRing = true
                )
            }
        }
    }
}

@Composable
private fun LegendDotItem(
    color: Color,
    label: String,
    outlinedRing: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (outlinedRing) Color.Transparent else color)
                .then(
                    if (outlinedRing) Modifier.border(1.5.dp, color, CircleShape)
                    else Modifier
                )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun PortfolioSelectedPinCard(
    pin: LandlordPortfolioPin,
    canManagePin: Boolean,
    canCreateUnit: Boolean,
    onViewUnits: () -> Unit,
    onEditPin: () -> Unit,
    onAddUnit: () -> Unit,
    onOpenQrPoster: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val exactLabel = stringResource(R.string.location_exact_pin_label)
    val approxLabel = stringResource(R.string.location_approximate_label)

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = translucentCardSurfaceColor()),
        border = BorderStroke(1.dp, translucentCardBorder()),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.testTag("portfolio_map_selected_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            // Header row: Property name, address & verification / pin status pills
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = pin.propertyName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (pin.property.landlordVerified) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = stringResource(R.string.badge_verified_landlord),
                                tint = StatusSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = listOf(pin.property.neighborhood, pin.property.city)
                            .filter { it.isNotBlank() }
                            .joinToString(", ")
                            .ifBlank { pin.location.addressSummary },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    label = if (pin.location.isExactPin) exactLabel else approxLabel,
                    tone = if (pin.location.isExactPin) PillTone.SUCCESS else PillTone.WARNING
                )
            }

            // Availability counts + KES Rent Range strip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = if (isDark) StatusSuccessBgDark else StatusSuccessBg,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${pin.vacantUnits} Vacant",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = StatusSuccess,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${pin.occupiedUnits}/${pin.totalUnits} Occ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (pin.attentionUnits > 0) {
                        Surface(
                            color = if (isDark) StatusWarningBgDark else StatusWarningBg,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${pin.attentionUnits} Hold",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusWarning,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                val rentSummary = when {
                    pin.minRentCents == null -> "No units yet"
                    pin.minRentCents == pin.maxRentCents -> "${CurrencyUtils.formatKesCompact(pin.minRentCents)}/mo"
                    else -> "${CurrencyUtils.formatKesCompact(pin.minRentCents)}–${CurrencyUtils.formatKesCompact(pin.maxRentCents!!)}"
                }
                Text(
                    text = rentSummary,
                    style = TabularMoneyStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1
                )
            }

            // 4 Quick Actions cleanly arranged in 2 balanced rows
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onViewUnits,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("portfolio_map_action_units_${pin.propertyId}")
                ) {
                    Icon(Icons.Filled.MeetingRoom, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.portfolio_map_action_view_units, pin.totalUnits),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (canManagePin) {
                    OutlinedButton(
                        onClick = onEditPin,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("portfolio_map_action_edit_pin_${pin.propertyId}")
                    ) {
                        Icon(Icons.Filled.EditLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (pin.location.isExactPin) R.string.portfolio_map_action_edit_pin
                                else R.string.portfolio_map_action_set_pin
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (canCreateUnit) {
                    OutlinedButton(
                        onClick = onAddUnit,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("portfolio_map_action_add_unit_${pin.propertyId}")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.portfolio_map_action_add_unit),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenQrPoster,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("portfolio_map_action_qr_${pin.propertyId}")
                ) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.portfolio_map_action_qr_poster),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

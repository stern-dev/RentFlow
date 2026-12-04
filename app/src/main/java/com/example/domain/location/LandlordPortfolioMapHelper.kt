package com.example.domain.location

import com.example.domain.model.Property
import com.example.domain.model.RentalUnit
import com.example.domain.model.UnitStatus

enum class PortfolioPinTone {
    VACANT_AVAILABLE,
    TURNOVER_OR_ATTENTION,
    FULL_OCCUPANCY,
    NO_UNITS
}

enum class PortfolioMapFilter {
    ALL,
    HAS_VACANCIES,
    FULL,
    NEEDS_PIN
}

data class LandlordPortfolioPin(
    val property: Property,
    val location: ResolvedBuildingLocation,
    val totalUnits: Int,
    val vacantUnits: Int,
    val occupiedUnits: Int,
    val reservedUnits: Int,
    val maintenanceUnits: Int,
    val minRentCents: Long?,
    val maxRentCents: Long?,
    val tone: PortfolioPinTone
) {
    val propertyId: String get() = property.id
    val propertyName: String get() = property.name.ifBlank { "Unnamed Property" }
    val attentionUnits: Int get() = reservedUnits + maintenanceUnits
}

data class PortfolioCameraBounds(
    val minLatitude: Double,
    val maxLatitude: Double,
    val minLongitude: Double,
    val maxLongitude: Double,
    val centerLatitude: Double,
    val centerLongitude: Double,
    val isSinglePoint: Boolean
)

object LandlordPortfolioMapHelper {

    fun classifyTone(
        totalUnits: Int,
        vacantUnits: Int,
        reservedUnits: Int,
        maintenanceUnits: Int
    ): PortfolioPinTone = when {
        totalUnits <= 0 -> PortfolioPinTone.NO_UNITS
        vacantUnits > 0 -> PortfolioPinTone.VACANT_AVAILABLE
        reservedUnits > 0 || maintenanceUnits > 0 -> PortfolioPinTone.TURNOVER_OR_ATTENTION
        else -> PortfolioPinTone.FULL_OCCUPANCY
    }

    fun buildPins(
        properties: List<Property>,
        units: List<RentalUnit>,
        includeArchived: Boolean = false
    ): List<LandlordPortfolioPin> {
        val visibleProperties = if (includeArchived) properties else properties.filter { !it.archived }
        if (visibleProperties.isEmpty()) return emptyList()

        val unitsByProperty = units.groupBy { it.propertyId }
        return visibleProperties
            .map { prop ->
                val propUnits = unitsByProperty[prop.id].orEmpty()
                val vacant = propUnits.count { it.statusEnum() == UnitStatus.AVAILABLE }
                val occupied = propUnits.count { it.statusEnum() == UnitStatus.OCCUPIED }
                val reserved = propUnits.count { it.statusEnum() == UnitStatus.RESERVED }
                val maintenance = propUnits.count { it.statusEnum() == UnitStatus.UNDER_MAINTENANCE }
                val tone = classifyTone(
                    totalUnits = propUnits.size,
                    vacantUnits = vacant,
                    reservedUnits = reserved,
                    maintenanceUnits = maintenance
                )
                val resolved = BuildingLocationResolver.resolve(prop)
                LandlordPortfolioPin(
                    property = prop,
                    location = resolved,
                    totalUnits = propUnits.size,
                    vacantUnits = vacant,
                    occupiedUnits = occupied,
                    reservedUnits = reserved,
                    maintenanceUnits = maintenance,
                    minRentCents = propUnits.minOfOrNull { it.rentCents },
                    maxRentCents = propUnits.maxOfOrNull { it.rentCents },
                    tone = tone
                )
            }
            .sortedWith(
                compareByDescending<LandlordPortfolioPin> { it.vacantUnits }
                    .thenBy { it.tone.ordinal }
                    .thenBy { it.propertyName.lowercase() }
            )
    }

    fun filterPins(
        pins: List<LandlordPortfolioPin>,
        filter: PortfolioMapFilter
    ): List<LandlordPortfolioPin> = when (filter) {
        PortfolioMapFilter.ALL -> pins
        PortfolioMapFilter.HAS_VACANCIES -> pins.filter { it.vacantUnits > 0 }
        PortfolioMapFilter.FULL -> pins.filter { it.tone == PortfolioPinTone.FULL_OCCUPANCY }
        PortfolioMapFilter.NEEDS_PIN -> pins.filter { !it.location.isExactPin }
    }

    fun countByFilter(pins: List<LandlordPortfolioPin>): Map<PortfolioMapFilter, Int> = mapOf(
        PortfolioMapFilter.ALL to pins.size,
        PortfolioMapFilter.HAS_VACANCIES to pins.count { it.vacantUnits > 0 },
        PortfolioMapFilter.FULL to pins.count { it.tone == PortfolioPinTone.FULL_OCCUPANCY },
        PortfolioMapFilter.NEEDS_PIN to pins.count { !it.location.isExactPin }
    )

    fun computeCameraBounds(pins: List<LandlordPortfolioPin>): PortfolioCameraBounds? {
        if (pins.isEmpty()) return null
        val minLat = pins.minOf { it.location.latitude }
        val maxLat = pins.maxOf { it.location.latitude }
        val minLng = pins.minOf { it.location.longitude }
        val maxLng = pins.maxOf { it.location.longitude }
        val singlePoint = pins.size == 1 || (kotlin.math.abs(maxLat - minLat) < 0.0002 && kotlin.math.abs(maxLng - minLng) < 0.0002)
        return PortfolioCameraBounds(
            minLatitude = minLat,
            maxLatitude = maxLat,
            minLongitude = minLng,
            maxLongitude = maxLng,
            centerLatitude = (minLat + maxLat) / 2.0,
            centerLongitude = (minLng + maxLng) / 2.0,
            isSinglePoint = singlePoint
        )
    }
}

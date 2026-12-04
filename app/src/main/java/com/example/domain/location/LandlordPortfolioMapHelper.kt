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

data class VacancyDensitySector(
    val sectorId: String,
    val label: String,
    val centerLatitude: Double,
    val centerLongitude: Double,
    val minLatitude: Double,
    val maxLatitude: Double,
    val minLongitude: Double,
    val maxLongitude: Double,
    val radiusMeters: Double,
    val vacantUnits: Int,
    val totalUnits: Int,
    val buildingCount: Int,
    val propertyIds: Set<String>,
    val leadPropertyId: String,
    val intensity: Float
)

object LandlordPortfolioMapHelper {

    const val DEFAULT_SECTOR_RADIUS_METERS = 2500.0
    private const val EARTH_RADIUS_METERS = 6_371_000.0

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

    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val sinDLat = kotlin.math.sin(dLat / 2.0)
        val sinDLon = kotlin.math.sin(dLon / 2.0)
        val a = sinDLat * sinDLat + kotlin.math.cos(rLat1) * kotlin.math.cos(rLat2) * sinDLon * sinDLon
        val c = 2.0 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun buildVacancySectors(
        pins: List<LandlordPortfolioPin>,
        clusterThresholdMeters: Double = DEFAULT_SECTOR_RADIUS_METERS
    ): List<VacancyDensitySector> {
        val vacantPins = pins.filter { it.vacantUnits > 0 }
        if (vacantPins.isEmpty()) return emptyList()

        val visited = BooleanArray(vacantPins.size)
        val clusters = mutableListOf<List<LandlordPortfolioPin>>()

        for (i in vacantPins.indices) {
            if (visited[i]) continue
            visited[i] = true
            val queue = ArrayDeque<Int>()
            val group = mutableListOf<LandlordPortfolioPin>()
            queue.addLast(i)
            while (queue.isNotEmpty()) {
                val currIdx = queue.removeFirst()
                val currPin = vacantPins[currIdx]
                group.add(currPin)
                for (j in vacantPins.indices) {
                    if (visited[j]) continue
                    val dist = haversineMeters(
                        currPin.location.latitude,
                        currPin.location.longitude,
                        vacantPins[j].location.latitude,
                        vacantPins[j].location.longitude
                    )
                    if (dist <= clusterThresholdMeters) {
                        visited[j] = true
                        queue.addLast(j)
                    }
                }
            }
            clusters.add(group)
        }

        val draftClusters = clusters.map { rawMembers ->
            val members = rawMembers.sortedWith(
                compareByDescending<LandlordPortfolioPin> { it.vacantUnits }
                    .thenBy { it.propertyName.lowercase() }
            )
            val vacantSum = members.sumOf { it.vacantUnits }.coerceAtLeast(1)
            val totalSum = members.sumOf { it.totalUnits }
            val centerLat = members.sumOf { it.location.latitude * it.vacantUnits } / vacantSum.toDouble()
            val centerLng = members.sumOf { it.location.longitude * it.vacantUnits } / vacantSum.toDouble()
            val maxMemberDistance = members.maxOf {
                haversineMeters(centerLat, centerLng, it.location.latitude, it.location.longitude)
            }
            val radiusMeters = (maxMemberDistance + 1200.0).coerceIn(1200.0, 4200.0)

            val latDeltaDeg = radiusMeters / 111_320.0
            val cosLat = kotlin.math.cos(Math.toRadians(centerLat)).coerceAtLeast(0.25)
            val lngDeltaDeg = radiusMeters / (111_320.0 * cosLat)

            val areaWeightMap = mutableMapOf<String, Int>()
            members.forEach { pin ->
                val area = pin.property.neighborhood.trim()
                    .ifBlank { pin.property.city.trim() }
                    .ifBlank { pin.propertyName }
                areaWeightMap[area] = (areaWeightMap[area] ?: 0) + pin.vacantUnits
            }
            val dominantArea = areaWeightMap.maxByOrNull { it.value }?.key ?: "Portfolio"
            val label = if (dominantArea.endsWith("Sector", ignoreCase = true)) {
                dominantArea
            } else {
                "$dominantArea Sector"
            }
            val sortedIds = members.map { it.propertyId }.sorted()
            val sectorId = "sector_${sortedIds.joinToString("|").hashCode().toUInt()}"

            Triple(
                sectorId,
                vacantSum,
                VacancyDensitySector(
                    sectorId = sectorId,
                    label = label,
                    centerLatitude = centerLat,
                    centerLongitude = centerLng,
                    minLatitude = (centerLat - latDeltaDeg).coerceAtLeast(-85.0),
                    maxLatitude = (centerLat + latDeltaDeg).coerceAtMost(85.0),
                    minLongitude = centerLng - lngDeltaDeg,
                    maxLongitude = centerLng + lngDeltaDeg,
                    radiusMeters = radiusMeters,
                    vacantUnits = vacantSum,
                    totalUnits = totalSum,
                    buildingCount = members.size,
                    propertyIds = members.map { it.propertyId }.toSet(),
                    leadPropertyId = members.first().propertyId,
                    intensity = 0.5f
                )
            )
        }

        val peakVacant = draftClusters.maxOf { it.second }.coerceAtLeast(1)
        return draftClusters
            .map { (_, vacantSum, sector) ->
                val relativeToPeak = vacantSum.toFloat() / peakVacant.toFloat()
                val absoluteScale = (vacantSum.toFloat() / 8f).coerceIn(0f, 1f)
                val normalized = (0.28f + 0.44f * relativeToPeak + 0.28f * absoluteScale).coerceIn(0.28f, 1.0f)
                sector.copy(intensity = normalized)
            }
            .sortedWith(
                compareByDescending<VacancyDensitySector> { it.vacantUnits }
                    .thenByDescending { it.buildingCount }
                    .thenBy { it.label.lowercase() }
            )
    }
}

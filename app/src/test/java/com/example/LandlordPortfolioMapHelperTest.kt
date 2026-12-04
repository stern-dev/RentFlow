package com.example

import com.example.domain.location.LandlordPortfolioMapHelper
import com.example.domain.location.PortfolioMapFilter
import com.example.domain.location.PortfolioPinTone
import com.example.domain.model.Property
import com.example.domain.model.RentalUnit
import com.example.domain.model.UnitStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LandlordPortfolioMapHelperTest {

    @Test
    fun `buildPins aggregates counts tones coordinates and excludes archived by default`() {
        val propVacant = Property(
            id = "prop_vacant",
            name = "Kilimani Heights",
            city = "Nairobi",
            neighborhood = "Kilimani",
            latitude = -1.2896,
            longitude = 36.7831,
            locationVerified = true
        )
        val propFull = Property(
            id = "prop_full",
            name = "Nyali Breeze",
            city = "Mombasa",
            neighborhood = "Nyali",
            latitude = -4.0273,
            longitude = 39.7087,
            locationVerified = true
        )
        val propAttentionNoPin = Property(
            id = "prop_attention",
            name = "Milimani Court",
            city = "Kisumu",
            neighborhood = "Milimani",
            latitude = null,
            longitude = null,
            locationVerified = false
        )
        val propEmpty = Property(
            id = "prop_empty",
            name = "Ruiru Flats",
            city = "Ruiru",
            archived = false
        )
        val propArchived = Property(
            id = "prop_archived",
            name = "Old Estate",
            city = "Nakuru",
            archived = true
        )

        val units = listOf(
            RentalUnit(id = "u1", propertyId = "prop_vacant", unitNumber = "A1", rentCents = 2500000L, status = UnitStatus.AVAILABLE.name),
            RentalUnit(id = "u2", propertyId = "prop_vacant", unitNumber = "A2", rentCents = 3500000L, status = UnitStatus.AVAILABLE.name),
            RentalUnit(id = "u3", propertyId = "prop_vacant", unitNumber = "A3", rentCents = 3000000L, status = UnitStatus.OCCUPIED.name),
            RentalUnit(id = "u4", propertyId = "prop_full", unitNumber = "B1", rentCents = 4200000L, status = UnitStatus.OCCUPIED.name),
            RentalUnit(id = "u5", propertyId = "prop_attention", unitNumber = "C1", rentCents = 1800000L, status = UnitStatus.RESERVED.name),
            RentalUnit(id = "u6", propertyId = "prop_attention", unitNumber = "C2", rentCents = 1900000L, status = UnitStatus.UNDER_MAINTENANCE.name),
            RentalUnit(id = "u7", propertyId = "prop_archived", unitNumber = "Z1", rentCents = 1500000L, status = UnitStatus.AVAILABLE.name)
        )

        val pins = LandlordPortfolioMapHelper.buildPins(
            properties = listOf(propFull, propArchived, propEmpty, propAttentionNoPin, propVacant),
            units = units
        )

        assertEquals(4, pins.size)
        assertFalse(pins.any { it.propertyId == "prop_archived" })

        // Vacant property should sort first
        val first = pins[0]
        assertEquals("prop_vacant", first.propertyId)
        assertEquals(PortfolioPinTone.VACANT_AVAILABLE, first.tone)
        assertEquals(2, first.vacantUnits)
        assertEquals(1, first.occupiedUnits)
        assertEquals(3, first.totalUnits)
        assertEquals(2500000L, first.minRentCents)
        assertEquals(3500000L, first.maxRentCents)
        assertTrue(first.location.isExactPin)

        val attentionPin = pins.first { it.propertyId == "prop_attention" }
        assertEquals(PortfolioPinTone.TURNOVER_OR_ATTENTION, attentionPin.tone)
        assertEquals(0, attentionPin.vacantUnits)
        assertEquals(2, attentionPin.attentionUnits)
        assertFalse(attentionPin.location.isExactPin)

        val fullPin = pins.first { it.propertyId == "prop_full" }
        assertEquals(PortfolioPinTone.FULL_OCCUPANCY, fullPin.tone)

        val emptyPin = pins.first { it.propertyId == "prop_empty" }
        assertEquals(PortfolioPinTone.NO_UNITS, emptyPin.tone)
        assertNull(emptyPin.minRentCents)

        val withArchived = LandlordPortfolioMapHelper.buildPins(
            properties = listOf(propVacant, propArchived),
            units = units,
            includeArchived = true
        )
        assertEquals(2, withArchived.size)
    }

    @Test
    fun `filterPins countByFilter and computeCameraBounds return expected subsets and bounds`() {
        val p1 = Property(id = "p1", name = "Westlands Suites", city = "Nairobi", latitude = -1.2673, longitude = 36.8111, locationVerified = true)
        val p2 = Property(id = "p2", name = "Nyali Towers", city = "Mombasa", latitude = -4.0273, longitude = 39.7087, locationVerified = true)
        val p3 = Property(id = "p3", name = "Nakuru Court", city = "Nakuru", latitude = null, longitude = null, locationVerified = false)

        val units = listOf(
            RentalUnit(id = "u1", propertyId = "p1", rentCents = 3000000L, status = UnitStatus.AVAILABLE.name),
            RentalUnit(id = "u2", propertyId = "p2", rentCents = 4000000L, status = UnitStatus.OCCUPIED.name),
            RentalUnit(id = "u3", propertyId = "p3", rentCents = 1500000L, status = UnitStatus.OCCUPIED.name)
        )

        val pins = LandlordPortfolioMapHelper.buildPins(listOf(p1, p2, p3), units)
        val counts = LandlordPortfolioMapHelper.countByFilter(pins)

        assertEquals(3, counts[PortfolioMapFilter.ALL])
        assertEquals(1, counts[PortfolioMapFilter.HAS_VACANCIES])
        assertEquals(2, counts[PortfolioMapFilter.FULL])
        assertEquals(1, counts[PortfolioMapFilter.NEEDS_PIN])

        val vacantOnly = LandlordPortfolioMapHelper.filterPins(pins, PortfolioMapFilter.HAS_VACANCIES)
        assertEquals(listOf("p1"), vacantOnly.map { it.propertyId })

        val singleBounds = LandlordPortfolioMapHelper.computeCameraBounds(vacantOnly)
        assertNotNull(singleBounds)
        assertTrue(singleBounds!!.isSinglePoint)

        val multiBounds = LandlordPortfolioMapHelper.computeCameraBounds(pins)
        assertNotNull(multiBounds)
        assertFalse(multiBounds!!.isSinglePoint)
        assertEquals(-4.0273, multiBounds.minLatitude, 0.0001)
        assertEquals(39.7087, multiBounds.maxLongitude, 0.0001)
    }

    @Test
    fun `buildVacancySectors clusters nearby vacant properties scales intensity and skips zero-vacant sites`() {
        val kilimani1 = Property(
            id = "p_kil_1",
            name = "Kilimani Ridge",
            city = "Nairobi",
            neighborhood = "Kilimani",
            latitude = -1.2896,
            longitude = 36.7831,
            locationVerified = true
        )
        // ~1.0 km north-west of Kilimani Ridge (should merge into same cluster)
        val kileleshwa2 = Property(
            id = "p_kil_2",
            name = "Kileleshwa Palms",
            city = "Nairobi",
            neighborhood = "Kileleshwa",
            latitude = -1.2810,
            longitude = 36.7798,
            locationVerified = true
        )
        // ~1.2 km from Kilimani Ridge but 0 vacant units (must NOT inflate or create glow sector)
        val kilimaniFull = Property(
            id = "p_kil_full",
            name = "Kilimani Full Court",
            city = "Nairobi",
            neighborhood = "Kilimani",
            latitude = -1.2920,
            longitude = 36.7860,
            locationVerified = true
        )
        // Mombasa (far away, separate cluster)
        val nyaliVacant = Property(
            id = "p_mba_1",
            name = "Nyali Coral Flats",
            city = "Mombasa",
            neighborhood = "Nyali",
            latitude = -4.0273,
            longitude = 39.7087,
            locationVerified = true
        )

        val units = listOf(
            RentalUnit(id = "u1", propertyId = "p_kil_1", status = UnitStatus.AVAILABLE.name, rentCents = 3000000L),
            RentalUnit(id = "u2", propertyId = "p_kil_1", status = UnitStatus.AVAILABLE.name, rentCents = 3000000L),
            RentalUnit(id = "u3", propertyId = "p_kil_1", status = UnitStatus.AVAILABLE.name, rentCents = 3000000L),
            RentalUnit(id = "u4", propertyId = "p_kil_1", status = UnitStatus.OCCUPIED.name, rentCents = 3000000L),
            RentalUnit(id = "u5", propertyId = "p_kil_2", status = UnitStatus.AVAILABLE.name, rentCents = 2800000L),
            RentalUnit(id = "u6", propertyId = "p_kil_full", status = UnitStatus.OCCUPIED.name, rentCents = 2500000L),
            RentalUnit(id = "u7", propertyId = "p_mba_1", status = UnitStatus.AVAILABLE.name, rentCents = 2200000L)
        )

        val pins = LandlordPortfolioMapHelper.buildPins(
            properties = listOf(kilimani1, kileleshwa2, kilimaniFull, nyaliVacant),
            units = units
        )
        val sectors = LandlordPortfolioMapHelper.buildVacancySectors(pins)

        assertEquals(2, sectors.size)

        val topSector = sectors[0]
        assertEquals("Kilimani Sector", topSector.label)
        assertEquals(4, topSector.vacantUnits)
        assertEquals(2, topSector.buildingCount)
        assertEquals(setOf("p_kil_1", "p_kil_2"), topSector.propertyIds)
        assertEquals("p_kil_1", topSector.leadPropertyId)
        assertFalse("p_kil_full" in topSector.propertyIds)
        assertTrue(topSector.minLatitude < topSector.centerLatitude && topSector.centerLatitude < topSector.maxLatitude)
        assertTrue(topSector.minLongitude < topSector.centerLongitude && topSector.centerLongitude < topSector.maxLongitude)

        val secondSector = sectors[1]
        assertEquals("Nyali Sector", secondSector.label)
        assertEquals(1, secondSector.vacantUnits)
        assertEquals(1, secondSector.buildingCount)
        assertTrue(topSector.intensity > secondSector.intensity)

        // All full portfolio produces zero glowing sectors
        val fullOnlyPins = LandlordPortfolioMapHelper.filterPins(pins, com.example.domain.location.PortfolioMapFilter.FULL)
        assertTrue(LandlordPortfolioMapHelper.buildVacancySectors(fullOnlyPins).isEmpty())
    }
}

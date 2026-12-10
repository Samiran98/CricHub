package com.crichub.app

import com.crichub.app.core.common.AppLocationState
import com.crichub.app.core.common.DeviceLocationInfo
import com.crichub.app.core.common.IndianAdministrativeLocations
import com.crichub.app.core.common.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationStateTest {

    @Test
    fun `user preferences start with no hardcoded demo location`() {
        val prefs = UserPreferences()
        assertEquals("", prefs.region)
        assertEquals("", prefs.localityName)
        assertEquals("", prefs.districtState)
        assertEquals(null, prefs.latitude)
        assertEquals(null, prefs.longitude)
        assertEquals(0L, prefs.locationUpdatedAtMillis)
        assertFalse(prefs.hasCachedLocation)
    }

    @Test
    fun `hasCachedLocation requires coordinates or non-blank location`() {
        assertTrue(UserPreferences(localityName = "Bandra").hasCachedLocation)
        assertTrue(UserPreferences(latitude = 19.0596, longitude = 72.8295).hasCachedLocation)
        assertFalse(UserPreferences(localityName = "", region = "", latitude = null, longitude = null).hasCachedLocation)
    }

    @Test
    fun `app location state derives headerLabel cleanly`() {
        val withLocality = AppLocationState(
            localityName = "Indiranagar",
            districtAndState = "Bengaluru Urban, Karnataka",
            regionName = "Indiranagar, Bengaluru Urban, Karnataka",
        )
        assertEquals("Indiranagar", withLocality.headerLabel)
        assertTrue(withLocality.hasLocation)

        val fallbackRegionOnly = AppLocationState(
            localityName = "",
            regionName = "Tamluk, Purba Medinipur, West Bengal",
        )
        assertEquals("Tamluk", fallbackRegionOnly.headerLabel)
        assertTrue(fallbackRegionOnly.hasLocation)

        val empty = AppLocationState()
        assertEquals("", empty.headerLabel)
        assertFalse(empty.hasLocation)
    }

    @Test
    fun `device location info builds region name without empty separators`() {
        assertEquals(
            "Dadar, Mumbai, Maharashtra",
            DeviceLocationInfo.buildRegionName("Dadar", "Mumbai, Maharashtra"),
        )
        assertEquals(
            "Dadar",
            DeviceLocationInfo.buildRegionName("Dadar", ""),
        )
        assertEquals(
            "Mumbai, Maharashtra",
            DeviceLocationInfo.buildRegionName("", "Mumbai, Maharashtra"),
        )
        assertEquals(
            "",
            DeviceLocationInfo.buildRegionName("", "   "),
        )
    }

    @Test
    fun `manual administrative locations default to West Bengal and support district and block search`() {
        val defaultState = IndianAdministrativeLocations.findState("")
        assertEquals("West Bengal", defaultState.name)
        assertTrue(defaultState.districts.size >= 20)

        val districts = IndianAdministrativeLocations.filterDistricts(defaultState, "Medinipur")
        assertTrue(districts.any { it.name == "Purba Medinipur" })
        assertTrue(districts.any { it.name == "Paschim Medinipur" })

        val purba = districts.first { it.name == "Purba Medinipur" }
        val blocks = IndianAdministrativeLocations.filterBlocks(purba, "Tamluk")
        assertTrue(blocks.any { it.name.contains("Tamluk", ignoreCase = true) })
    }
}

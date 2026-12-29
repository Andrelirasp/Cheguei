package dev.carloslira.cheguei.data.geo

import android.location.Address
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReverseGeocoderTest {

    @Test
    fun `reverseGeocode returns null immediately when Geocoder is not present`() = runTest {
        var lookupCalled = false
        val geocoder = ReverseGeocoder(
            isGeocoderPresent = { false },
            lookupAddress = { _, _ ->
                lookupCalled = true
                null
            },
        )

        val result = geocoder.reverseGeocode(-23.5505, -46.6333)

        assertNull(result)
        assertEquals(false, lookupCalled)
    }

    @Test
    fun `reverseGeocode returns formatted address on success`() = runTest {
        val address = mockk<Address> {
            every { thoroughfare } returns "Av. Paulista"
            every { subThoroughfare } returns "1000"
            every { subLocality } returns "Bela Vista"
            every { getAddressLine(0) } returns "Av. Paulista, 1000 - Bela Vista, São Paulo - SP"
        }
        val geocoder = ReverseGeocoder(
            isGeocoderPresent = { true },
            lookupAddress = { _, _ -> address },
        )

        val result = geocoder.reverseGeocode(-23.5614, -46.6559)

        assertEquals("Av. Paulista, 1000 — Bela Vista", result)
    }

    @Test
    fun `reverseGeocode returns null when lookup throws exception`() = runTest {
        val geocoder = ReverseGeocoder(
            isGeocoderPresent = { true },
            lookupAddress = { _, _ -> throw IllegalStateException("Network unavailable") },
        )

        val result = geocoder.reverseGeocode(-23.5505, -46.6333)

        assertNull(result)
    }

    @Test
    fun `reverseGeocode returns null when lookup exceeds 4s timeout`() = runTest {
        val address = mockk<Address> {
            every { thoroughfare } returns "Av. Paulista"
            every { subThoroughfare } returns "1000"
            every { subLocality } returns "Bela Vista"
            every { getAddressLine(0) } returns "Fallback"
        }
        val geocoder = ReverseGeocoder(
            isGeocoderPresent = { true },
            lookupAddress = { _, _ ->
                delay(5_000L)
                address
            },
        )

        val result = geocoder.reverseGeocode(-23.5505, -46.6333)

        assertNull(result)
    }

    @Test
    fun `formatAddress omits missing subThoroughfare and subLocality`() {
        val geocoder = ReverseGeocoder(
            isGeocoderPresent = { true },
            lookupAddress = { _, _ -> null },
        )
        val address = mockk<Address> {
            every { thoroughfare } returns "Rua Augusta"
            every { subThoroughfare } returns null
            every { subLocality } returns "Consolação"
            every { getAddressLine(0) } returns null
        }

        assertEquals("Rua Augusta — Consolação", geocoder.formatAddress(address))
    }

    @Test
    fun `formatAddress falls back to addressLine 0 when thoroughfare is null`() {
        val geocoder = ReverseGeocoder(
            isGeocoderPresent = { true },
            lookupAddress = { _, _ -> null },
        )
        val address = mockk<Address> {
            every { thoroughfare } returns null
            every { subThoroughfare } returns null
            every { subLocality } returns null
            every { getAddressLine(0) } returns "  Praça da Sé, Centro, São Paulo  "
        }

        assertEquals("Praça da Sé, Centro, São Paulo", geocoder.formatAddress(address))
    }

    @Test
    fun `formatAddress caps output at 140 characters`() {
        val geocoder = ReverseGeocoder(
            isGeocoderPresent = { true },
            lookupAddress = { _, _ -> null },
        )
        val longStreet = "A".repeat(160)
        val address = mockk<Address> {
            every { thoroughfare } returns longStreet
            every { subThoroughfare } returns "123"
            every { subLocality } returns "Centro"
            every { getAddressLine(0) } returns longStreet
        }

        val formatted = geocoder.formatAddress(address)
        assertTrue(formatted != null && formatted.length <= 140)
    }

    @Test
    fun `searchAddresses filters entries without coordinates and formats results`() = runTest {
        val valid = mockk<Address> {
            every { hasLatitude() } returns true
            every { hasLongitude() } returns true
            every { latitude } returns -23.5505
            every { longitude } returns -46.6333
            every { thoroughfare } returns "Praça da Sé"
            every { subThoroughfare } returns null
            every { subLocality } returns "Sé"
            every { getAddressLine(0) } returns null
        }
        val withoutCoords = mockk<Address> {
            every { hasLatitude() } returns false
            every { hasLongitude() } returns false
        }
        val geocoder = ReverseGeocoder(
            isGeocoderPresent = { true },
            lookupAddress = { _, _ -> null },
            lookupByName = { _, _ -> listOf(withoutCoords, valid) },
        )

        val results = geocoder.searchAddresses("Estação Sé")

        assertEquals(1, results.size)
        assertEquals("Praça da Sé — Sé", results.first().displayAddress)
        assertEquals(-23.5505, results.first().latitude, 0.0001)
    }
}

package dev.carloslira.cheguei.data.geo

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.carloslira.cheguei.domain.model.AlarmConstraints
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class AddressSearchResult(
    val displayAddress: String,
    val latitude: Double,
    val longitude: Double,
)

@Singleton
class ReverseGeocoder internal constructor(
    private val isGeocoderPresent: () -> Boolean,
    private val lookupAddress: suspend (Double, Double) -> Address?,
    private val lookupByName: suspend (String, Int) -> List<Address> = { _, _ -> emptyList() },
) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(
        isGeocoderPresent = { Geocoder.isPresent() },
        lookupAddress = { lat, lng -> platformLookup(context, lat, lng) },
        lookupByName = { query, maxResults -> platformSearch(context, query, maxResults) },
    )

    suspend fun reverseGeocode(lat: Double, lng: Double): String? {
        if (!isGeocoderPresent()) return null

        val address = withTimeoutOrNull(GEOCODE_TIMEOUT_MS) {
            try {
                lookupAddress(lat, lng)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } ?: return null

        return formatAddress(address)
    }

    suspend fun searchAddresses(query: String, maxResults: Int = 5): List<AddressSearchResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || !isGeocoderPresent()) return emptyList()

        val addresses = withTimeoutOrNull(GEOCODE_TIMEOUT_MS) {
            try {
                lookupByName(trimmed, maxResults)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        } ?: return emptyList()

        return addresses.mapNotNull { address ->
            if (!address.hasLatitude() || !address.hasLongitude()) return@mapNotNull null
            val formatted = formatAddress(address) ?: return@mapNotNull null
            AddressSearchResult(
                displayAddress = formatted,
                latitude = address.latitude,
                longitude = address.longitude,
            )
        }
    }

    internal fun formatAddress(address: Address): String? {
        val street = address.thoroughfare?.trim()?.takeIf { it.isNotEmpty() }
        val number = address.subThoroughfare?.trim()?.takeIf { it.isNotEmpty() }
        val neighborhood = address.subLocality?.trim()?.takeIf { it.isNotEmpty() }

        val formatted = if (street != null) {
            val streetPart = if (number != null) "$street, $number" else street
            if (neighborhood != null) "$streetPart — $neighborhood" else streetPart
        } else {
            address.getAddressLine(0)?.trim()?.takeIf { it.isNotEmpty() }
        }

        return formatted?.take(AlarmConstraints.MAX_ADDRESS_LENGTH)
    }

    companion object {
        const val GEOCODE_TIMEOUT_MS: Long = 4_000L

        private suspend fun platformLookup(
            context: Context,
            lat: Double,
            lng: Double,
        ): Address? {
            val geocoder = Geocoder(context, Locale.getDefault())
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(
                        lat,
                        lng,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        },
                    )
                }
            } else {
                withContext(Dispatchers.IO) {
                    try {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }

        private suspend fun platformSearch(
            context: Context,
            query: String,
            maxResults: Int,
        ): List<Address> {
            val geocoder = Geocoder(context, Locale.getDefault())
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocationName(
                        query,
                        maxResults,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.toList())
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(emptyList())
                            }
                        },
                    )
                }
            } else {
                withContext(Dispatchers.IO) {
                    try {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocationName(query, maxResults).orEmpty()
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
            }
        }
    }
}

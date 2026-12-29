package dev.carloslira.cheguei.domain.location

import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TriggerValidatorTest {

    private var nowNanos = 100_000_000_000L
    private val validator = TriggerValidator { nowNanos }

    private val enterAlarm = LocationAlarm(
        id = 1L,
        label = "Estação Sé",
        address = "Praça da Sé",
        latitude = -23.5505,
        longitude = -46.6333,
        radiusMeters = 200,
        triggerMode = TriggerMode.ENTER,
    )

    private val exitAlarm = LocationAlarm(
        id = 2L,
        label = "Casa",
        address = "Rua B",
        latitude = -23.5505,
        longitude = -46.6333,
        radiusMeters = 200,
        triggerMode = TriggerMode.EXIT,
    )

    private fun fixAt(
        lat: Double,
        lng: Double,
        accuracy: Float = 15f,
        hasAccuracy: Boolean = true,
        elapsedNanos: Long = nowNanos - 1_000_000_000L,
    ) = LocationFix(
        latitude = lat,
        longitude = lng,
        accuracyMeters = accuracy,
        hasAccuracy = hasAccuracy,
        elapsedRealtimeNanos = elapsedNanos,
    )

    @Test
    fun `rejects stale fix older than 15s without resetting existing hit count`() {
        // First valid hit inside ENTER perimeter
        val first = validator.evaluate(fixAt(enterAlarm.latitude, enterAlarm.longitude), listOf(enterAlarm))
        assertEquals(ValidationResult.Valid(emptyList()), first)

        // Stale fix (16s old)
        val stale = validator.evaluate(
            fixAt(
                lat = -23.5700,
                lng = -46.6333,
                elapsedNanos = nowNanos - 16_000_000_000L,
            ),
            listOf(enterAlarm),
        )
        assertEquals(ValidationResult.Rejected, stale)

        // Second valid hit should still confirm trigger (hit count was preserved)
        nowNanos += 2_000_000_000L
        val second = validator.evaluate(fixAt(enterAlarm.latitude, enterAlarm.longitude), listOf(enterAlarm))
        assertEquals(ValidationResult.Valid(listOf(enterAlarm)), second)
    }

    @Test
    fun `rejects future-timestamped fix`() {
        val futureFix = fixAt(
            lat = enterAlarm.latitude,
            lng = enterAlarm.longitude,
            elapsedNanos = nowNanos + 1_000_000_000L,
        )
        assertEquals(ValidationResult.Rejected, validator.evaluate(futureFix, listOf(enterAlarm)))
    }

    @Test
    fun `rejects missing, non-positive, or over-100m accuracy`() {
        assertEquals(
            ValidationResult.Rejected,
            validator.evaluate(fixAt(enterAlarm.latitude, enterAlarm.longitude, hasAccuracy = false), listOf(enterAlarm)),
        )
        assertEquals(
            ValidationResult.Rejected,
            validator.evaluate(fixAt(enterAlarm.latitude, enterAlarm.longitude, accuracy = 0f), listOf(enterAlarm)),
        )
        assertEquals(
            ValidationResult.Rejected,
            validator.evaluate(fixAt(enterAlarm.latitude, enterAlarm.longitude, accuracy = 100.1f), listOf(enterAlarm)),
        )
    }

    @Test
    fun `ignores fix for alarm when accuracy exceeds half of alarm radius`() {
        val tightAlarm = enterAlarm.copy(id = 10L, radiusMeters = 100)
        // accuracy = 60f <= 100f (global), but > 100/2 = 50f (per-alarm)
        val result1 = validator.evaluate(
            fixAt(tightAlarm.latitude, tightAlarm.longitude, accuracy = 60f),
            listOf(tightAlarm),
        )
        assertEquals(ValidationResult.Valid(emptyList()), result1)

        nowNanos += 2_000_000_000L
        val result2 = validator.evaluate(
            fixAt(tightAlarm.latitude, tightAlarm.longitude, accuracy = 60f),
            listOf(tightAlarm),
        )
        assertEquals(ValidationResult.Valid(emptyList()), result2)
    }

    @Test
    fun `rejects impossible speed greater than 50 meters per second`() {
        val first = validator.evaluate(fixAt(-23.5600, -46.6333), listOf(enterAlarm))
        assertEquals(ValidationResult.Valid(emptyList()), first)

        // Advance 2 seconds and jump ~1.1 km (> 500 m/s)
        nowNanos += 2_000_000_000L
        val teleport = validator.evaluate(
            fixAt(enterAlarm.latitude, enterAlarm.longitude),
            listOf(enterAlarm),
        )
        assertEquals(ValidationResult.Rejected, teleport)
    }

    @Test
    fun `requires 2 consecutive valid hits for ENTER and resets on outside fix`() {
        // 1st hit inside
        val hit1 = validator.evaluate(fixAt(enterAlarm.latitude, enterAlarm.longitude), listOf(enterAlarm))
        assertEquals(ValidationResult.Valid(emptyList()), hit1)

        // Outside fix (15s later, ~500m away -> ~33 m/s <= 50 m/s) resets hit counter
        nowNanos += 15_000_000_000L
        val outside = validator.evaluate(fixAt(-23.5550, -46.6333), listOf(enterAlarm))
        assertEquals(ValidationResult.Valid(emptyList()), outside)

        // Next hit inside should only be hit 1 again, NOT confirmed
        nowNanos += 15_000_000_000L
        val hitAfterReset = validator.evaluate(fixAt(enterAlarm.latitude, enterAlarm.longitude), listOf(enterAlarm))
        assertEquals(ValidationResult.Valid(emptyList()), hitAfterReset)

        // 2nd consecutive hit inside confirms trigger
        nowNanos += 2_000_000_000L
        val hit2 = validator.evaluate(fixAt(enterAlarm.latitude, enterAlarm.longitude), listOf(enterAlarm))
        assertEquals(ValidationResult.Valid(listOf(enterAlarm)), hit2)
    }

    @Test
    fun `requires 2 consecutive valid hits for EXIT mode`() {
        // Outside 200m radius (~500m away)
        val hit1 = validator.evaluate(fixAt(-23.5550, -46.6333), listOf(exitAlarm))
        assertEquals(ValidationResult.Valid(emptyList()), hit1)

        nowNanos += 2_000_000_000L
        val hit2 = validator.evaluate(fixAt(-23.5550, -46.6333), listOf(exitAlarm))
        assertEquals(ValidationResult.Valid(listOf(exitAlarm)), hit2)
    }

    @Test
    fun `maintains independent hit counters per alarm and clears on reset`() {
        val otherAlarm = enterAlarm.copy(id = 99L, latitude = -23.5800)

        // Hit 1 on enterAlarm
        validator.evaluate(fixAt(enterAlarm.latitude, enterAlarm.longitude), listOf(enterAlarm, otherAlarm))
        validator.reset()

        // After reset, next hit on enterAlarm is hit 1 again
        nowNanos += 2_000_000_000L
        val afterReset = validator.evaluate(fixAt(enterAlarm.latitude, enterAlarm.longitude), listOf(enterAlarm, otherAlarm))
        assertTrue((afterReset as ValidationResult.Valid).triggeredAlarms.isEmpty())
    }
}

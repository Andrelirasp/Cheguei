package dev.carloslira.cheguei.service

import android.app.NotificationManager
import android.content.Context
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

class MonitoringNotificationHelperTest {

    private val context = mockk<Context>(relaxed = true).apply {
        every { getSystemService(NotificationManager::class.java) } returns null
    }
    private val helper = MonitoringNotificationHelper(context)

    @Test
    fun `formatMonitoringText shows distance in kilometers when available`() {
        val text = helper.formatMonitoringText(
            label = "Estação Sé",
            remainingMeters = 2400f,
            isWeakSignal = false,
        )

        assertEquals("Faltam 2.4 km para Estação Sé", text)
    }

    @Test
    fun `formatMonitoringText shows distance in meters below 1 km`() {
        val text = helper.formatMonitoringText(
            label = "Casa",
            remainingMeters = 450f,
            isWeakSignal = false,
        )

        assertEquals("Faltam 450 m para Casa", text)
    }

    @Test
    fun `formatMonitoringText omits distance before first fix`() {
        val text = helper.formatMonitoringText(
            label = "Trabalho",
            remainingMeters = null,
            isWeakSignal = false,
        )

        assertEquals("Trabalho", text)
    }

    @Test
    fun `formatMonitoringText shows weak signal copy when signal is weak`() {
        val text = helper.formatMonitoringText(
            label = "Estação Sé",
            remainingMeters = 1200f,
            isWeakSignal = true,
        )

        assertEquals("Sinal de GPS fraco • Estação Sé", text)
    }

    @Test
    fun `formatMonitoringText shows lost GPS copy during dead-reckoning and falls back to weak signal`() {
        val drText = helper.formatMonitoringText(
            label = "Estação Sé",
            remainingMeters = 900f,
            isWeakSignal = false,
            isDeadReckoning = true,
        )
        assertEquals("Sinal de GPS perdido • Estação Sé", drText)

        val fallbackText = helper.formatMonitoringText(
            label = "Estação Sé",
            remainingMeters = 900f,
            isWeakSignal = true,
            isDeadReckoning = false,
        )
        assertEquals("Sinal de GPS fraco • Estação Sé", fallbackText)
    }
}

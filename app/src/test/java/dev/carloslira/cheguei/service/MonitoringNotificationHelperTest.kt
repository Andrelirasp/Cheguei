package dev.carloslira.cheguei.service

import android.content.Context
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

class MonitoringNotificationHelperTest {

    private val helper = MonitoringNotificationHelper(mockk<Context>(relaxed = true))

    @Test
    fun `formatMonitoringText shows distance in kilometers when available`() {
        val text = helper.formatMonitoringText(
            label = "Estação Sé",
            remainingMeters = 2400f,
            isWeakSignal = false,
        )

        assertEquals("Monitorando • Faltam 2.4 km para Estação Sé", text)
    }

    @Test
    fun `formatMonitoringText shows distance in meters below 1 km`() {
        val text = helper.formatMonitoringText(
            label = "Casa",
            remainingMeters = 450f,
            isWeakSignal = false,
        )

        assertEquals("Monitorando • Faltam 450 m para Casa", text)
    }

    @Test
    fun `formatMonitoringText omits distance before first fix`() {
        val text = helper.formatMonitoringText(
            label = "Trabalho",
            remainingMeters = null,
            isWeakSignal = false,
        )

        assertEquals("Monitorando • Trabalho", text)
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
}

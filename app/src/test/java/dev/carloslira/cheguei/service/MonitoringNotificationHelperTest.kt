package dev.carloslira.cheguei.service

import android.app.NotificationManager
import android.content.Context
import dev.carloslira.cheguei.domain.model.TriggerMode
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MonitoringNotificationHelperTest {

    private val context = mockk<Context>(relaxed = true).apply {
        every { getSystemService(NotificationManager::class.java) } returns null
    }
    private val helper = MonitoringNotificationHelper(context)

    @Test
    fun `arrival alarm channel constant uses silent arrival_alarm_channel distinct from legacy channel`() {
        assertEquals("arrival_alarm_channel", MonitoringNotificationHelper.CHANNEL_ID_ARRIVAL_ALARM)
        assertEquals("arrival_channel", MonitoringNotificationHelper.LEGACY_CHANNEL_ID_ARRIVAL)
        assertNotEquals(
            MonitoringNotificationHelper.LEGACY_CHANNEL_ID_ARRIVAL,
            MonitoringNotificationHelper.CHANNEL_ID_ARRIVAL_ALARM,
        )
    }

    @Test
    fun `showArrivalAlarmNotification and cancelArrivalNotification handle missing manager gracefully`() {
        helper.showArrivalAlarmNotification(
            alarmId = 42L,
            label = "Estação Sé",
            triggerMode = TriggerMode.ENTER,
        )
        helper.showArrivalAlarmNotification(
            alarmId = 43L,
            label = "Trabalho",
            triggerMode = TriggerMode.EXIT,
        )
        helper.cancelArrivalNotification(42L)
        helper.cancelArrivalNotification(43L)
    }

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
}

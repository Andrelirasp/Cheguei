package dev.carloslira.cheguei.service

import app.cash.turbine.test
import dev.carloslira.cheguei.domain.model.MonitorState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class MonitorStateHolderTest {
    private lateinit var holder: MonitorStateHolder

    @Before
    fun setUp() {
        holder = MonitorStateHolder()
    }

    @Test
    fun `initial state is Idle`() = runTest {
        holder.state.test {
            assertEquals(MonitorState.Idle, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `update emits Monitoring and Triggered states then reset returns to Idle`() = runTest {
        val monitoring = MonitorState.Monitoring(
            nearestAlarmId = 3L,
            nearestAlarmLabel = "Estação Vila Madalena",
            activeAlarmsCount = 2,
            remainingMeters = 740f,
            isWeakSignal = true,
        )
        val triggered = MonitorState.Triggered(
            alarmId = 3L,
            label = "Estação Vila Madalena",
        )

        holder.state.test {
            assertEquals(MonitorState.Idle, awaitItem())

            holder.update(monitoring)
            val emittedMonitoring = awaitItem() as MonitorState.Monitoring
            assertEquals(3L, emittedMonitoring.nearestAlarmId)
            assertEquals("Estação Vila Madalena", emittedMonitoring.nearestAlarmLabel)
            assertEquals(2, emittedMonitoring.activeAlarmsCount)
            assertEquals(740f, emittedMonitoring.remainingMeters)
            assertEquals(true, emittedMonitoring.isWeakSignal)

            holder.update(triggered)
            assertEquals(triggered, awaitItem())

            holder.reset()
            assertEquals(MonitorState.Idle, awaitItem())

            cancelAndIgnoreRemainingEvents()
        }
    }
}

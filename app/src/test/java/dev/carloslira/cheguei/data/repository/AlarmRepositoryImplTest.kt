package dev.carloslira.cheguei.data.repository

import dev.carloslira.cheguei.data.local.AlarmDao
import dev.carloslira.cheguei.data.local.AlarmEntity
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class AlarmRepositoryImplTest {
    private lateinit var alarmDao: AlarmDao
    private lateinit var repository: AlarmRepositoryImpl

    @Before
    fun setUp() {
        alarmDao = mockk(relaxed = true)
        repository = AlarmRepositoryImpl(alarmDao)
    }

    @Test
    fun `observeAlarms maps entities to domain models preserving fields and order`() = runTest {
        val first = AlarmEntity(
            id = 1L,
            label = "Estação Sé",
            address = "Praça da Sé, São Paulo",
            latitude = -23.5505,
            longitude = -46.6333,
            radiusMeters = 500,
            triggerMode = TriggerMode.ENTER,
            isEnabled = true,
            gradualVolume = true,
            vibrationEnabled = false,
            createdAt = 1000L,
        )
        val second = AlarmEntity(
            id = 2L,
            label = "Terminal Barra Funda",
            address = "Av. Auro Soares de Moura Andrade",
            latitude = -23.5255,
            longitude = -46.6675,
            radiusMeters = 800,
            triggerMode = TriggerMode.EXIT,
            isEnabled = false,
            gradualVolume = false,
            vibrationEnabled = true,
            createdAt = 900L,
        )
        every { alarmDao.observeAllAlarms() } returns flowOf(listOf(first, second))

        val alarms = repository.observeAlarms().first()

        assertEquals(2, alarms.size)
        assertEquals(
            LocationAlarm(
                id = 1L,
                label = "Estação Sé",
                address = "Praça da Sé, São Paulo",
                latitude = -23.5505,
                longitude = -46.6333,
                radiusMeters = 500,
                triggerMode = TriggerMode.ENTER,
                isEnabled = true,
                gradualVolume = true,
                vibrationEnabled = false,
                createdAt = 1000L,
            ),
            alarms[0],
        )
        assertEquals(2L, alarms[1].id)
        assertEquals(TriggerMode.EXIT, alarms[1].triggerMode)
    }

    @Test
    fun `getById returns mapped alarm or null when absent`() = runTest {
        val entity = AlarmEntity(
            id = 42L,
            label = "Pinheiros",
            address = "Rua Capri",
            latitude = -23.5665,
            longitude = -46.7030,
            radiusMeters = 400,
        )
        coEvery { alarmDao.getById(42L) } returns entity
        coEvery { alarmDao.getById(99L) } returns null

        assertEquals("Pinheiros", repository.getById(42L)?.label)
        assertNull(repository.getById(99L))
    }

    @Test
    fun `upsert trims and bounds label to 60 chars and address to 140 chars`() = runTest {
        val entitySlot = slot<AlarmEntity>()
        coEvery { alarmDao.upsert(capture(entitySlot)) } returns 10L
        val longLabel = "   " + "A".repeat(75) + "   "
        val longAddress = "  " + "B".repeat(250) + "  "

        val id = repository.upsert(
            LocationAlarm(
                label = longLabel,
                address = longAddress,
                latitude = -23.55,
                longitude = -46.63,
                radiusMeters = 500,
            ),
        )

        assertEquals(10L, id)
        assertEquals("A".repeat(60), entitySlot.captured.label)
        assertEquals(60, entitySlot.captured.label.length)
        assertEquals("B".repeat(140), entitySlot.captured.address)
        assertEquals(140, entitySlot.captured.address.length)
    }

    @Test
    fun `upsert allows empty address after trim`() = runTest {
        val entitySlot = slot<AlarmEntity>()
        coEvery { alarmDao.upsert(capture(entitySlot)) } returns 5L

        repository.upsert(
            LocationAlarm(
                label = "  Casa  ",
                address = "   ",
                latitude = -23.55,
                longitude = -46.63,
                radiusMeters = 300,
            ),
        )

        assertEquals("Casa", entitySlot.captured.label)
        assertEquals("", entitySlot.captured.address)
    }

    @Test
    fun `upsert rejects blank label and does not call dao`() = runTest {
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking {
                repository.upsert(
                    LocationAlarm(
                        label = "   \t\n  ",
                        address = "Av. Paulista",
                        latitude = -23.56,
                        longitude = -46.65,
                        radiusMeters = 500,
                    ),
                )
            }
        }
        coVerify(exactly = 0) { alarmDao.upsert(any()) }
    }

    @Test
    fun `observeAlarms and upsert map headphoneOnly and schedule fields round-trip`() = runTest {
        val entitySlot = slot<AlarmEntity>()
        coEvery { alarmDao.upsert(capture(entitySlot)) } returns 7L

        val domainAlarm = LocationAlarm(
            id = 7L,
            label = "Metro Consolação",
            address = "Av. Paulista",
            latitude = -23.558,
            longitude = -46.660,
            radiusMeters = 400,
            headphoneOnly = true,
            scheduleEnabled = true,
            scheduleDaysMask = 0b0111110,
            scheduleStartMinutes = 480,
            scheduleEndMinutes = 1080,
            armedBySchedule = true,
            createdAt = 2000L,
        )

        repository.upsert(domainAlarm)

        assertEquals(true, entitySlot.captured.headphoneOnly)
        assertEquals(true, entitySlot.captured.scheduleEnabled)
        assertEquals(0b0111110, entitySlot.captured.scheduleDaysMask)
        assertEquals(480, entitySlot.captured.scheduleStartMinutes)
        assertEquals(1080, entitySlot.captured.scheduleEndMinutes)
        assertEquals(true, entitySlot.captured.armedBySchedule)

        every { alarmDao.observeAllAlarms() } returns flowOf(listOf(entitySlot.captured))
        val mapped = repository.observeAlarms().first().single()
        assertEquals(domainAlarm, mapped)
    }

    @Test
    fun `armBySchedule disarmIfArmedBySchedule and getScheduledAlarms delegate to dao`() = runTest {
        val scheduledEntity = AlarmEntity(
            id = 11L,
            label = "Trabalho",
            address = "Av. Paulista",
            latitude = -23.56,
            longitude = -46.65,
            radiusMeters = 500,
            scheduleEnabled = true,
            scheduleDaysMask = 31,
            scheduleStartMinutes = 420,
            scheduleEndMinutes = 540,
            armedBySchedule = true,
        )
        coEvery { alarmDao.getScheduledAlarms() } returns listOf(scheduledEntity)

        repository.armBySchedule(11L)
        repository.disarmIfArmedBySchedule(11L)
        repository.setEnabled(11L, false)
        repository.disableAll()
        val scheduled = repository.getScheduledAlarms()

        coVerify { alarmDao.armBySchedule(11L) }
        coVerify { alarmDao.disarmIfArmedBySchedule(11L) }
        coVerify { alarmDao.setEnabled(11L, false) }
        coVerify { alarmDao.disableAll() }
        assertEquals(1, scheduled.size)
        assertEquals(11L, scheduled.single().id)
        assertEquals(true, scheduled.single().armedBySchedule)
    }
}

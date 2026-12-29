package dev.carloslira.cheguei.data.local

import androidx.room.TypeConverter
import dev.carloslira.cheguei.domain.model.TriggerMode

class Converters {
    @TypeConverter
    fun fromTriggerMode(mode: TriggerMode): String = mode.name

    @TypeConverter
    fun toTriggerMode(value: String): TriggerMode = TriggerMode.valueOf(value)
}

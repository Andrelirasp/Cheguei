package dev.carloslira.cheguei.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.carloslira.cheguei.data.local.AlarmDao
import dev.carloslira.cheguei.data.local.ChegueiDatabase
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideChegueiDatabase(
        @ApplicationContext context: Context,
    ): ChegueiDatabase = Room.databaseBuilder(
        context,
        ChegueiDatabase::class.java,
        "cheguei.db",
    ).addMigrations(ChegueiDatabase.MIGRATION_1_2).build()

    @Provides
    @Singleton
    fun provideAlarmDao(database: ChegueiDatabase): AlarmDao = database.alarmDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("cheguei_preferences") },
    )
}

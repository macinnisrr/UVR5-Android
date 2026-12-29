package com.example

import android.app.Application
import androidx.room.Room
import com.example.audio.MultiStemPlayer
import com.example.audio.StemSeparatorEngine
import com.example.data.SettingsRepository
import com.example.data.UvrDatabase
import com.example.data.UvrRepository

class AppContainer(application: Application) {
    private val database: UvrDatabase by lazy {
        Room.databaseBuilder(
            application,
            UvrDatabase::class.java,
            "uvr_mobile.db"
        ).fallbackToDestructiveMigration(dropAllTables = true).build()
    }

    val repository: UvrRepository by lazy {
        UvrRepository(application, database.uvrDao())
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(application)
    }

    val separatorEngine: StemSeparatorEngine by lazy {
        StemSeparatorEngine()
    }

    val stemPlayer: MultiStemPlayer by lazy {
        MultiStemPlayer()
    }
}

class UvrApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

package com.techbridge.materna.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        AppSettings::class,
        JornadaLocalProgress::class,
        AgendamentoCicloConcluido::class
    ],
    version = 7,
    exportSchema = false
)
abstract class MaternaDatabase : RoomDatabase() {
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun jornadaLocalProgressDao(): JornadaLocalProgressDao
}

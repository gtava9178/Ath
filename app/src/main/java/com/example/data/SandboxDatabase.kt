package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.model.ClonedAppEntity
import com.example.model.LogSeverity
import com.example.model.RootPermissionStatus
import com.example.model.SandboxAppStatus
import com.example.model.SandboxLogEntity

class Converters {
    @TypeConverter
    fun fromRootStatus(value: RootPermissionStatus): String = value.name

    @TypeConverter
    fun toRootStatus(value: String): RootPermissionStatus =
        runCatching { RootPermissionStatus.valueOf(value) }.getOrDefault(RootPermissionStatus.PROMPT)

    @TypeConverter
    fun fromSandboxAppStatus(value: SandboxAppStatus): String = value.name

    @TypeConverter
    fun toSandboxAppStatus(value: String): SandboxAppStatus =
        runCatching { SandboxAppStatus.valueOf(value) }.getOrDefault(SandboxAppStatus.READY)

    @TypeConverter
    fun fromLogSeverity(value: LogSeverity): String = value.name

    @TypeConverter
    fun toLogSeverity(value: String): LogSeverity =
        runCatching { LogSeverity.valueOf(value) }.getOrDefault(LogSeverity.INFO)
}

@Database(
    entities = [ClonedAppEntity::class, SandboxLogEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class SandboxDatabase : RoomDatabase() {
    abstract fun clonedAppDao(): ClonedAppDao
    abstract fun sandboxLogDao(): SandboxLogDao

    companion object {
        @Volatile
        private var INSTANCE: SandboxDatabase? = null

        fun getInstance(context: Context): SandboxDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SandboxDatabase::class.java,
                    "rootbox_sandbox.db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}

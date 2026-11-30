package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.model.ClonedAppEntity
import com.example.model.RootPermissionStatus
import com.example.model.SandboxAppStatus
import com.example.model.SandboxLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ClonedAppDao {
    @Query("SELECT * FROM cloned_apps ORDER BY cloneTimestamp DESC")
    fun getAllClonedApps(): Flow<List<ClonedAppEntity>>

    @Query("SELECT * FROM cloned_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getClonedAppByPackage(packageName: String): ClonedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(app: ClonedAppEntity): Long

    @Update
    suspend fun update(app: ClonedAppEntity)

    @Delete
    suspend fun delete(app: ClonedAppEntity)

    @Query("UPDATE cloned_apps SET rootStatus = :status WHERE packageName = :packageName")
    suspend fun updateRootStatus(packageName: String, status: RootPermissionStatus)

    @Query("UPDATE cloned_apps SET appStatus = :status, launchCount = launchCount + 1, lastLaunchedTimestamp = :timestamp WHERE packageName = :packageName")
    suspend fun updateLaunchState(packageName: String, status: SandboxAppStatus, timestamp: Long)

    @Query("UPDATE cloned_apps SET appStatus = :status WHERE packageName = :packageName")
    suspend fun updateAppStatus(packageName: String, status: SandboxAppStatus)

    @Query("SELECT COUNT(*) FROM cloned_apps")
    fun getClonedCount(): Flow<Int>
}

@Dao
interface SandboxLogDao {
    @Query("SELECT * FROM sandbox_logs ORDER BY id DESC LIMIT :limit")
    fun getRecentLogs(limit: Int = 100): Flow<List<SandboxLogEntity>>

    @Insert
    suspend fun insertLog(log: SandboxLogEntity)

    @Query("DELETE FROM sandbox_logs")
    suspend fun clearLogs()
}

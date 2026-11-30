package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Information regarding an application installed on the host device.
 */
data class AppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val sourceDir: String,
    val dataDir: String,
    val minSdkVersion: Int,
    val targetSdkVersion: Int,
    val isSystemApp: Boolean,
    val appSizeBytes: Long,
    val appSizeFormatted: String,
    val is64Bit: Boolean,
    val primaryAbi: String?,
    val isAlreadyCloned: Boolean = false
)

/**
 * Root permission status policy inside the virtual sandbox.
 */
enum class RootPermissionStatus {
    PROMPT,   // Shows dialog when 'su' is invoked
    GRANTED,  // Automatically spoof UID 0 and allow execution
    DENIED    // Block 'su' and return error code
}

/**
 * Virtual sandbox execution lifecycle status.
 */
enum class SandboxAppStatus {
    READY,
    RUNNING,
    STOPPED
}

/**
 * Room Entity storing applications cloned/imported into RootBox.
 */
@Entity(tableName = "cloned_apps")
data class ClonedAppEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val clonedApkPath: String,
    val virtualDataDir: String,
    val virtualLibDir: String,
    val appSizeBytes: Long,
    val is64Bit: Boolean,
    val cloneTimestamp: Long,
    val rootStatus: RootPermissionStatus = RootPermissionStatus.PROMPT,
    val appStatus: SandboxAppStatus = SandboxAppStatus.READY,
    val launchCount: Int = 0,
    val lastLaunchedTimestamp: Long = 0
)

/**
 * Log severity levels for sandbox diagnostic output.
 */
enum class LogSeverity {
    INFO,
    SUCCESS,
    WARN,
    ERROR
}

/**
 * Room Entity storing events, system calls, and root access audits.
 */
@Entity(tableName = "sandbox_logs")
data class SandboxLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val tag: String,
    val message: String,
    val severity: LogSeverity = LogSeverity.INFO,
    val targetPackage: String? = null
)

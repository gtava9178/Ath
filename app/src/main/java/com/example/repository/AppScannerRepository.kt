package com.example.repository

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.data.ClonedAppDao
import com.example.data.SandboxLogDao
import com.example.model.AppInfo
import com.example.model.ClonedAppEntity
import com.example.model.LogSeverity
import com.example.model.RootPermissionStatus
import com.example.model.SandboxAppStatus
import com.example.model.SandboxLogEntity
import com.example.sandbox.VirtualStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DecimalFormat

class AppScannerRepository(
    private val context: Context,
    private val clonedAppDao: ClonedAppDao,
    private val sandboxLogDao: SandboxLogDao,
    private val storageManager: VirtualStorageManager
) {
    private val packageManager: PackageManager = context.packageManager

    val clonedApps: Flow<List<ClonedAppEntity>> = clonedAppDao.getAllClonedApps()
    val sandboxLogs: Flow<List<SandboxLogEntity>> = sandboxLogDao.getRecentLogs(150)
    val clonedCount: Flow<Int> = clonedAppDao.getClonedCount()

    /**
     * Scans the host system for installed applications.
     */
    suspend fun getInstalledApps(
        includeSystemApps: Boolean = false,
        searchQuery: String = ""
    ): List<AppInfo> = withContext(Dispatchers.IO) {
        val alreadyClonedSet = clonedAppDao.getAllClonedApps().first().map { it.packageName }.toSet()
        val packages = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_META_DATA.toLong()))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstalledPackages(PackageManager.GET_META_DATA)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get installed packages", e)
            emptyList()
        }

        val ownPackageName = context.packageName

        packages.asSequence()
            .filter { it.packageName != ownPackageName }
            .mapNotNull { packageInfo ->
                parseAppInfo(packageInfo, alreadyClonedSet)
            }
            .filter { app ->
                (includeSystemApps || !app.isSystemApp) &&
                        (searchQuery.isBlank() ||
                                app.appName.contains(searchQuery, ignoreCase = true) ||
                                app.packageName.contains(searchQuery, ignoreCase = true))
            }
            .sortedWith(
                compareBy<AppInfo> { it.isAlreadyCloned }
                    .thenBy { !it.isSystemApp }
                    .thenBy { it.appName.lowercase() }
            )
            .toList()
    }

    private fun parseAppInfo(packageInfo: PackageInfo, clonedSet: Set<String>): AppInfo? {
        val appInfo = packageInfo.applicationInfo ?: return null
        val sourceDir = appInfo.sourceDir ?: return null
        val apkFile = File(sourceDir)
        if (!apkFile.exists()) return null

        val appName = try {
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            packageInfo.packageName
        }

        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

        val sizeBytes = apkFile.length()
        val sizeFormatted = formatFileSize(sizeBytes)

        val is64Bit = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val abi = try {
                val field = ApplicationInfo::class.java.getField("primaryCpuAbi")
                field.get(appInfo) as? String
            } catch (e: Exception) {
                null
            }
            abi?.contains("64") ?: android.os.Process.is64Bit()
        } else {
            false
        }

        val primaryAbi = try {
            val field = ApplicationInfo::class.java.getField("primaryCpuAbi")
            field.get(appInfo) as? String ?: if (android.os.Process.is64Bit()) "arm64-v8a" else "armeabi-v7a"
        } catch (e: Exception) {
            "default"
        }

        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }

        return AppInfo(
            packageName = packageInfo.packageName,
            appName = appName,
            versionName = packageInfo.versionName ?: "1.0",
            versionCode = versionCode,
            sourceDir = sourceDir,
            dataDir = appInfo.dataDir ?: "",
            minSdkVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo.minSdkVersion else 21,
            targetSdkVersion = appInfo.targetSdkVersion,
            isSystemApp = isSystem,
            appSizeBytes = sizeBytes,
            appSizeFormatted = sizeFormatted,
            is64Bit = is64Bit,
            primaryAbi = primaryAbi,
            isAlreadyCloned = clonedSet.contains(packageInfo.packageName)
        )
    }

    /**
     * Clones/imports an installed app into the virtual sandbox with live progress callbacks.
     */
    suspend fun cloneAppToSandbox(
        appInfo: AppInfo,
        onProgress: (Float, String) -> Unit
    ): Result<ClonedAppEntity> = withContext(Dispatchers.IO) {
        try {
            sandboxLogDao.insertLog(
                SandboxLogEntity(
                    tag = "IMPORT_START",
                    message = "بدء استيراد التطبيق: ${appInfo.appName} (${appInfo.packageName})",
                    severity = LogSeverity.INFO,
                    targetPackage = appInfo.packageName
                )
            )

            val clonedApk = storageManager.copyApkToVirtualSpace(
                sourceApkPath = appInfo.sourceDir,
                targetPackageName = appInfo.packageName,
                onProgress = onProgress
            )

            val virtualData = storageManager.getVirtualDataDir(appInfo.packageName)
            val virtualLib = storageManager.getVirtualLibDir(appInfo.packageName)

            val entity = ClonedAppEntity(
                packageName = appInfo.packageName,
                appName = appInfo.appName,
                versionName = appInfo.versionName,
                versionCode = appInfo.versionCode,
                clonedApkPath = clonedApk.absolutePath,
                virtualDataDir = virtualData.absolutePath,
                virtualLibDir = virtualLib.absolutePath,
                appSizeBytes = appInfo.appSizeBytes,
                is64Bit = appInfo.is64Bit,
                cloneTimestamp = System.currentTimeMillis(),
                rootStatus = RootPermissionStatus.PROMPT,
                appStatus = SandboxAppStatus.READY
            )

            val newId = clonedAppDao.insert(entity)

            sandboxLogDao.insertLog(
                SandboxLogEntity(
                    tag = "VFS_INITIALIZE",
                    message = "تم تخصيص مسار البيانات المعزول: ${virtualData.absolutePath}",
                    severity = LogSeverity.SUCCESS,
                    targetPackage = appInfo.packageName
                )
            )

            sandboxLogDao.insertLog(
                SandboxLogEntity(
                    tag = "IMPORT_COMPLETE",
                    message = "تم استيراد ${appInfo.appName} بنجاح إلى بيئة RootBox بنظام UID افتراضي",
                    severity = LogSeverity.SUCCESS,
                    targetPackage = appInfo.packageName
                )
            )

            Result.success(entity.copy(id = newId))
        } catch (e: Exception) {
            Log.e(TAG, "Error cloning app: ${appInfo.packageName}", e)
            sandboxLogDao.insertLog(
                SandboxLogEntity(
                    tag = "IMPORT_FAILED",
                    message = "فشل استيراد ${appInfo.appName}: ${e.localizedMessage}",
                    severity = LogSeverity.ERROR,
                    targetPackage = appInfo.packageName
                )
            )
            Result.failure(e)
        }
    }

    /**
     * Uninstalls and deletes all virtual assets of a cloned app.
     */
    suspend fun removeClonedApp(clonedApp: ClonedAppEntity): Boolean = withContext(Dispatchers.IO) {
        val deletedFromDisk = storageManager.deleteVirtualApp(clonedApp.packageName)
        clonedAppDao.delete(clonedApp)

        sandboxLogDao.insertLog(
            SandboxLogEntity(
                tag = "APP_PURGED",
                message = "تم حذف التطبيق والبيانات المعزولة: ${clonedApp.appName}",
                severity = LogSeverity.WARN,
                targetPackage = clonedApp.packageName
            )
        )
        deletedFromDisk
    }

    /**
     * Updates the root policy for a specific cloned application.
     */
    suspend fun updateRootPolicy(packageName: String, status: RootPermissionStatus) = withContext(Dispatchers.IO) {
        clonedAppDao.updateRootStatus(packageName, status)
        sandboxLogDao.insertLog(
            SandboxLogEntity(
                tag = "ROOT_POLICY",
                message = "تحديث سياسة الروت لـ $packageName إلى: ${status.name}",
                severity = LogSeverity.INFO,
                targetPackage = packageName
            )
        )
    }

    /**
     * Clears all system logs.
     */
    suspend fun clearLogs() = withContext(Dispatchers.IO) {
        sandboxLogDao.clearLogs()
    }

    /**
     * Inserts an event log into the database.
     */
    suspend fun recordLog(tag: String, message: String, severity: LogSeverity, packageName: String? = null) {
        withContext(Dispatchers.IO) {
            sandboxLogDao.insertLog(
                SandboxLogEntity(
                    tag = tag,
                    message = message,
                    severity = severity,
                    targetPackage = packageName
                )
            )
        }
    }

    fun getTotalVirtualStorageFormatted(): String {
        val bytes = storageManager.calculateTotalVirtualSpaceBytes()
        return formatFileSize(bytes)
    }

    private fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
        return DecimalFormat("#,##0.#").format(bytes / Math.pow(1024.0, digitGroups.toDouble())) + " " + units[digitGroups]
    }

    companion object {
        private const val TAG = "AppScannerRepository"
    }
}

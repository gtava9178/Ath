package com.example.sandbox

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Manages the isolated virtual file system structure within the host application's storage.
 * All guest apps have their isolated directories rooted at:
 * [context.filesDir]/virtual_space/
 */
class VirtualStorageManager(private val context: Context) {

    private val rootSpaceDir: File get() = File(context.filesDir, "virtual_space")
    private val appsBaseDir: File get() = File(rootSpaceDir, "apps")
    private val dataBaseDir: File get() = File(rootSpaceDir, "data")
    private val systemBinDir: File get() = File(rootSpaceDir, "system/bin")

    init {
        initVirtualDirectories()
    }

    /**
     * Initializes the root virtual sandbox filesystem and creates system directories.
     */
    fun initVirtualDirectories() {
        if (!appsBaseDir.exists()) appsBaseDir.mkdirs()
        if (!dataBaseDir.exists()) dataBaseDir.mkdirs()
        if (!systemBinDir.exists()) systemBinDir.mkdirs()

        // Deploy the bundled virtual fake su shell binary/script
        deployVirtualSuBinary()
    }

    /**
     * Installs the isolated fake `su` script into the virtual `/system/bin/su` path.
     */
    private fun deployVirtualSuBinary() {
        try {
            val suFile = File(systemBinDir, "su")
            if (!suFile.exists()) {
                val suScriptContent = """
                    #!/system/bin/sh
                    # RootBox Virtual Superuser Wrapper
                    # Intercepts SU calls from guest sandbox applications
                    export PATH=/system/bin:/system/xbin:${'$'}PATH
                    echo "RootBox Virtual SU: Authorized for UID 0 (Spoofed Superuser)" >&2
                    if [ -z "${'$'}1" ]; then
                        exec /system/bin/sh
                    else
                        exec /system/bin/sh -c "${'$'}@"
                    fi
                """.trimIndent()
                suFile.writeText(suScriptContent)
                suFile.setExecutable(true, false)
                suFile.setReadable(true, false)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to deploy virtual su binary", e)
        }
    }

    fun getAppDir(packageName: String): File {
        return File(appsBaseDir, packageName).also { if (!it.exists()) it.mkdirs() }
    }

    fun getVirtualDataDir(packageName: String): File {
        val appData = File(dataBaseDir, packageName)
        File(appData, "files").mkdirs()
        File(appData, "shared_prefs").mkdirs()
        File(appData, "databases").mkdirs()
        File(appData, "cache").mkdirs()
        return appData
    }

    fun getVirtualLibDir(packageName: String): File {
        return File(getAppDir(packageName), "lib").also { if (!it.exists()) it.mkdirs() }
    }

    fun getVirtualApkPath(packageName: String): File {
        return File(getAppDir(packageName), "base.apk")
    }

    fun getVirtualSuPath(): String {
        return File(systemBinDir, "su").absolutePath
    }

    /**
     * Copies APK from the host's source directory into the virtual space with progress reporting.
     */
    fun copyApkToVirtualSpace(
        sourceApkPath: String,
        targetPackageName: String,
        onProgress: (Float, String) -> Unit
    ): File {
        val sourceFile = File(sourceApkPath)
        require(sourceFile.exists()) { "Source APK not found at $sourceApkPath" }

        val targetApk = getVirtualApkPath(targetPackageName)
        val totalBytes = sourceFile.length().toFloat().coerceAtLeast(1f)
        var copiedBytes = 0L

        onProgress(0.1f, "إنشاء مسارات البيئة المعزولة…")
        getVirtualDataDir(targetPackageName)
        val libDir = getVirtualLibDir(targetPackageName)

        onProgress(0.25f, "نسخ حزمة APK إلى مساحة التخزين الافتراضية…")
        FileInputStream(sourceFile).use { input ->
            FileOutputStream(targetApk).use { output ->
                val buffer = ByteArray(64 * 1024)
                var bytesRead: Int
                while (input.read(buffer).also { bytesRead = it } != -1) {
                    output.write(buffer, 0, bytesRead)
                    copiedBytes += bytesRead
                    val progress = 0.25f + ((copiedBytes / totalBytes) * 0.5f)
                    onProgress(progress.coerceAtMost(0.75f), "جارٍ نسخ الحزمة: ${(copiedBytes / 1024 / 1024)}MB / ${(totalBytes / 1024 / 1024).toLong()}MB")
                }
            }
        }

        onProgress(0.8f, "استخراج المكتبات البرمجية الأصلية (Native .so Libraries)…")
        extractNativeLibs(targetApk, libDir)

        onProgress(1.0f, "اكتمل استيراد الحزمة بنجاح!")
        return targetApk
    }

    /**
     * Extracts architecture-matching `.so` files from the APK into the virtual lib directory.
     */
    private fun extractNativeLibs(apkFile: File, libDir: File) {
        try {
            ZipFile(apkFile).use { zip ->
                val entries = zip.entries()
                val is64BitDevice = android.os.Process.is64Bit()
                val targetAbiPrefix = if (is64BitDevice) "lib/arm64-v8a/" else "lib/armeabi-v7a/"

                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.name.startsWith(targetAbiPrefix) && entry.name.endsWith(".so")) {
                        val fileName = entry.name.substringAfterLast("/")
                        val outputFile = File(libDir, fileName)
                        zip.getInputStream(entry).use { inStream ->
                            FileOutputStream(outputFile).use { outStream ->
                                inStream.copyTo(outStream)
                            }
                        }
                        outputFile.setReadable(true, false)
                        outputFile.setExecutable(true, false)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Notice: could not extract native libs or app has no native libs: ${e.message}")
        }
    }

    /**
     * Deletes all virtual storage data associated with a cloned package.
     */
    fun deleteVirtualApp(packageName: String): Boolean {
        var success = true
        val appDir = File(appsBaseDir, packageName)
        if (appDir.exists()) {
            success = success && appDir.deleteRecursively()
        }
        val dataDir = File(dataBaseDir, packageName)
        if (dataDir.exists()) {
            success = success && dataDir.deleteRecursively()
        }
        return success
    }

    /**
     * Calculates the total size in bytes occupied by the virtual space.
     */
    fun calculateTotalVirtualSpaceBytes(): Long {
        return getFolderSizeBytes(rootSpaceDir)
    }

    private fun getFolderSizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { file ->
            total += if (file.isDirectory) getFolderSizeBytes(file) else file.length()
        }
        return total
    }

    companion object {
        private const val TAG = "VirtualStorageManager"
    }
}

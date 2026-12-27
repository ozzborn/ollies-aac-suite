package com.ozzcorp.aac.kid.ota

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.ozzcorp.aac.kid.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.net.URL
import java.security.MessageDigest

@Serializable
data class OtaManifest(
    val versionCode: Int,
    val versionName: String,
    val apkFile: String,
    val sha256: String
)

object OtaUpdater {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkAndInstall(
        context: Context,
        onStatus: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            onStatus("Checking for updates...")
            val manifestText = URL("${BuildConfig.OTA_BASE_URL}version.json?t=${System.currentTimeMillis()}").readText()
            val manifest = json.decodeFromString<OtaManifest>(manifestText)

            if (manifest.versionCode <= BuildConfig.VERSION_CODE) {
                onStatus("Up to date (v${BuildConfig.VERSION_NAME})")
                return@withContext
            }

            onStatus("Downloading v${manifest.versionName}...")
            val apkFile = File(context.cacheDir, "ota_update.apk")
            val digest = MessageDigest.getInstance("SHA-256")

            URL("${BuildConfig.OTA_BASE_URL}${manifest.apkFile}").openStream().use { input ->
                apkFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }

            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualHash.equals(manifest.sha256, ignoreCase = true)) {
                apkFile.delete()
                onStatus("Update failed: SHA-256 mismatch")
                return@withContext
            }

            onStatus("Installing v${manifest.versionName}...")
            installApk(context, apkFile)
        } catch (e: Exception) {
            onStatus("OTA Error: ${e.message}")
        }
    }

    private fun installApk(context: Context, apkFile: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)

        FileInputStream(apkFile).use { input ->
            session.openWrite("ollie_ota", 0, apkFile.length()).use { output ->
                input.copyTo(output)
                session.fsync(output)
            }
        }

        val intent = Intent(context, OtaInstallReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            sessionId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        session.commit(pendingIntent.intentSender)
        session.close()
    }
}

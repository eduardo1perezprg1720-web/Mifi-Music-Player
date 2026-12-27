package com.example.mifi

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val currentVersion: String,
    val newVersion: String?,
    val downloadUrl: String?,
    val changelog: String?,
    val isUpdateAvailable: Boolean,
)

object UpdateChecker {

    suspend fun getUpdateDetails(
        context: Context,
        currentVersion: String,
    ): UpdateInfo {
        val releasesUrl = Uri.Builder()
            .scheme("https")
            .authority("api.github.com")
            .appendEncodedPath("repos/eduardo1perezprg1720-web/Mifi-Music-Player/releases")
            .build()
            .toString()

        return withContext(Dispatchers.IO) {
            runCatching {
                val url = URL(releasesUrl)
                val connection = url.openConnection() as HttpURLConnection
                connection.setRequestProperty("User-Agent", "MiFi-App (${context.packageName})")
                connection.connectTimeout = 5000
                connection.readTimeout = 5000

                if (connection.responseCode == 200) {
                    val jsonStr = connection.inputStream.bufferedReader().use { it.readText() }
                    val jsonArray = org.json.JSONArray(jsonStr)

                    data class ReleaseItem(
                        val version: String,
                        val downloadUrl: String,
                        val body: String,
                    )
                    val newerReleases = mutableListOf<ReleaseItem>()

                    for (i in 0 until jsonArray.length()) {
                        val releaseObj = jsonArray.getJSONObject(i)
                        val tagName = releaseObj.getString("tag_name").removePrefix("v").trim()
                        val body = releaseObj.optString("body", "Detalles y mejoras de esta versión.")

                        if (isVersionNewer(currentVersion, tagName)) {
                            var apkUrl: String? = null
                            val assets = releaseObj.optJSONArray("assets")
                            if (assets != null) {
                                for (j in 0 until assets.length()) {
                                    val asset = assets.getJSONObject(j)
                                    val name = asset.getString("name")
                                    if (name.endsWith(".apk", ignoreCase = true)) {
                                        apkUrl = asset.getString("browser_download_url")
                                        break
                                    }
                                }
                            }
                            val downloadTarget = apkUrl ?: releaseObj.getString("html_url")
                            newerReleases.add(ReleaseItem(tagName, downloadTarget, body))
                        }
                    }

                    newerReleases.sortWith { item1, item2 -> compareVersions(item1.version, item2.version) }
                    val nextRelease = newerReleases.lastOrNull()

                    if (nextRelease != null) {
                        UpdateInfo(
                            currentVersion = currentVersion,
                            newVersion = nextRelease.version,
                            downloadUrl = nextRelease.downloadUrl,
                            changelog = nextRelease.body,
                            isUpdateAvailable = true,
                        )
                    } else {
                        UpdateInfo(
                            currentVersion = currentVersion,
                            newVersion = null,
                            downloadUrl = null,
                            changelog = null,
                            isUpdateAvailable = false,
                        )
                    }
                } else {
                    UpdateInfo(currentVersion, null, null, null, isUpdateAvailable = false)
                }
            }.getOrElse {
                UpdateInfo(currentVersion, null, null, null, isUpdateAvailable = false)
            }
        }
    }

    suspend fun checkForUpdate(
        context: Context,
        currentVersion: String,
        onNewVersionAvailable: (String, String) -> Unit,
    ) {
        val updateInfo = getUpdateDetails(context, currentVersion)
        val newVersion = updateInfo.newVersion
        val downloadUrl = updateInfo.downloadUrl
        if (updateInfo.isUpdateAvailable && (newVersion != null) && (downloadUrl != null)) {
            withContext(Dispatchers.Main) {
                onNewVersionAvailable(newVersion, downloadUrl)
            }
        }
    }

    private fun compareVersions(v1: String, v2: String): Int {
        val parts1 = v1.split(".").mapNotNull { it.toIntOrNull() }
        val parts2 = v2.split(".").mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(parts1.size, parts2.size)) {
            val c1 = parts1.getOrElse(i) { 0 }
            val c2 = parts2.getOrElse(i) { 0 }
            if (c1 != c2) return c1.compareTo(c2)
        }
        return 0
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    fun downloadAndInstall(context: Context, urlOrApk: String) {
        if (!urlOrApk.endsWith(".apk", ignoreCase = true)) {
            openReleaseUrl(context, urlOrApk)
            return
        }

        if (!context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri(),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            return
        }

        val appContext = context.applicationContext
        val fileName = "mifi_update.apk"
        val file = File(appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName)
        if (file.exists()) file.delete()

        val request = DownloadManager.Request(urlOrApk.toUri()).apply {
            setTitle("Actualizando MiFi")
            setDescription("Descargando nueva versión...")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationUri(Uri.fromFile(file))
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
        }

        val downloadManager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val downloadId = downloadManager.enqueue(request)

        val onComplete = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
                if (id == downloadId) {
                    try {
                        appContext.unregisterReceiver(this)
                    } catch (_: Exception) {}
                    installApk(appContext, file)
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(
                onComplete,
                IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                Context.RECEIVER_EXPORTED,
            )
        } else {
            appContext.registerReceiver(
                onComplete,
                IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            )
        }
    }

    private fun installApk(context: Context, file: File) {
        if (!file.exists()) return
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri(),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(settingsIntent)
            return
        }
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun isVersionNewer(current: String, remote: String): Boolean {
        val currentParts = current.split(".").mapNotNull { it.toIntOrNull() }
        val remoteParts = remote.split(".").mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(currentParts.size, remoteParts.size)) {
            val c = currentParts.getOrElse(i) { 0 }
            val r = remoteParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    private fun openReleaseUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

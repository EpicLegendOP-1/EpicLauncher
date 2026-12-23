package com.epicstudios.epicclient

import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import net.kdt.pojavlaunch.BuildConfig
import java.io.File

/** Updates come from the same GitHub releases as Epic Client on PC. */
object EpicUpdates {
    private const val LATEST = "https://api.github.com/repos/EpicLegendOP-1/EpicLauncher/releases/latest"

    data class Update(val version: String, val url: String, val sha256: String?)

    private val _available = MutableStateFlow<Update?>(null)
    val available = _available.asStateFlow()

    /** Looks for a newer version. Returns false when there was no connection. */
    suspend fun check(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val release = EpicNet.json(LATEST)
            val version = release.getString("tag_name").removePrefix("v")
            // A release without an .apk is nothing to update to
            val file = release.getJSONArray("assets").objects().firstOrNull { it.getString("name").endsWith(".apk") }
            _available.value = if (file != null && EpicMods.compareVersions(version, BuildConfig.VERSION_NAME) > 0)
                Update(version, file.getString("browser_download_url"), file.optString("digest").removePrefix("sha256:").ifEmpty { null }) else null
        }.isSuccess
    }

    /** Downloads the update and lets Android install it. Android only accepts it with the same signature as this app. */
    suspend fun install(activity: EpicActivity, update: Update) = withContext(Dispatchers.IO) {
        val file = File(activity.cacheDir, "update/Epic-Client-${update.version}.apk")
        file.parentFile?.deleteRecursively()
        EpicNet.file(update.url, file, update.sha256?.let { "SHA-256" }, update.sha256) { done, total ->
            EpicWork.status("${done shr 20} of ${total shr 20} MB", if (total > 0) done.toFloat() / total else null)
        }
        val uri: Uri = FileProvider.getUriForFile(activity, activity.packageName + ".updates", file)
        withContext(Dispatchers.Main) {
            activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

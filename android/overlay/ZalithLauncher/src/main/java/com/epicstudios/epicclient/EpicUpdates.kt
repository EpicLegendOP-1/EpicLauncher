/*
 * Epic Client for Android
 * Copyright (C) 2026 Epic Studios
 * Part of an unofficial modified version of Zalith Launcher 2 (Copyright (C) 2025-2026 MovTery and contributors).
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. It comes WITHOUT ANY WARRANTY.
 * See <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.epicstudios.epicclient

import com.movtery.zalithlauncher.path.GLOBAL_CLIENT
import com.movtery.zalithlauncher.upgrade.RemoteData
import com.movtery.zalithlauncher.utils.network.safeBodyAsJson
import io.ktor.client.request.get
import kotlinx.serialization.Serializable

/** Updates come from the same GitHub releases as Epic Client on PC. */
object EpicUpdates {
    private const val LATEST = "https://api.github.com/repos/EpicLegendOP-1/EpicLauncher/releases/latest"

    @Serializable
    internal data class Asset(val name: String, val browser_download_url: String, val size: Long)

    @Serializable
    internal data class Release(val tag_name: String, val published_at: String, val body: String? = null, val assets: List<Asset>)

    /** "v1.4.1" to 1004001, the same number build.gradle.kts gives the app. */
    internal fun versionCode(tag: String): Int {
        val parts = tag.removePrefix("v").split('.').map { it.toIntOrNull() ?: return 0 }
        return if (parts.size == 3) parts[0] * 1_000_000 + parts[1] * 1_000 + parts[2] else 0
    }

    suspend fun latest(): RemoteData = toRemoteData(GLOBAL_CLIENT.get(LATEST).safeBodyAsJson<Release>())

    internal fun toRemoteData(release: Release): RemoteData {
        val files = release.assets.filter { it.name.endsWith(".apk") }.map {
            RemoteData.RemoteFile(
                fileName = it.name,
                uri = it.browser_download_url,
                arch = when {
                    "x86_64" in it.name -> RemoteData.RemoteFile.Arch.X86_64
                    "armeabi" in it.name -> RemoteData.RemoteFile.Arch.ARM
                    "arm64" in it.name -> RemoteData.RemoteFile.Arch.ARM64
                    else -> RemoteData.RemoteFile.Arch.ALL
                },
                size = it.size
            )
        }
        val body = RemoteData.RemoteBody("en", release.body.orEmpty())
        return RemoteData(
            // A release without an .apk is nothing to update to
            code = if (files.isEmpty()) 0 else versionCode(release.tag_name),
            version = release.tag_name.removePrefix("v"),
            createdAt = release.published_at,
            files = files,
            defaultBody = body,
            bodies = listOf(body)
        )
    }
}

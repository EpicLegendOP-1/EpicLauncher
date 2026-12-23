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

import android.content.Context
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.components.jre.Jre
import com.movtery.zalithlauncher.context.GlobalContext
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.game.download.engine.Fetcher
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.multirt.RuntimesManager
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.path.GLOBAL_JSON
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.GameSettings
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.utils.device.Architecture
import com.movtery.zalithlauncher.utils.file.readString
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException
import java.security.MessageDigest

private const val TAG = "EpicRuntimes"

/**
 * Java is not packed into the .apk: the four versions Minecraft can need take 100 MB to download and
 * several hundred MB once unpacked. Each one is downloaded the first time a Minecraft version needs it
 * and checked against the SHA-256 list in assets/epic/runtimes.json.
 */
object EpicRuntimes {
    @Serializable
    private data class PackFile(val size: Long, val sha256: String)

    @Serializable
    private data class Pack(val version: String, val files: Map<String, PackFile>)

    @Serializable
    private data class Index(val source: String, val mirror: String, val runtimes: Map<String, Pack>)

    private val mutex = Mutex()

    private fun index(context: Context): Index =
        GLOBAL_JSON.decodeFromString(Index.serializer(), context.assets.open("epic/runtimes.json").readString())

    /** The Java that a Minecraft version asking for [major] runs on. */
    fun forMajor(major: Int): Jre = Jre.entries.firstOrNull { it.majorVersion >= major } ?: Jre.JRE_25

    fun isInstalled(jre: Jre): Boolean = RuntimesManager.loadInternalRuntimeVersion(jre.jreName) != null

    /** Makes sure the Java that [version] will start with is here. Mirrors GameLauncher.getRuntime(). */
    suspend fun ensureFor(version: Version, major: Int, online: Boolean, task: Task, context: Context = GlobalContext) {
        if (RuntimesManager.isRuntimeExists(version.getJavaRuntime())) return // chosen by hand for this instance
        val target = if (version.getVersionInfo()?.primaryLoader?.loader == ModLoader.BABRIC) 17 else major
        val default = GameSettings.javaRuntime.getValue()
        val jre = if (RuntimesManager.isRuntimeExists(default)) {
            val enough = !GameSettings.autoPickJavaRuntime.getValue() || RuntimesManager.forceReload(default).javaVersion >= target
            if (enough) return
            forMajor(target)
        } else {
            if (GameSettings.autoPickJavaRuntime.getValue()) forMajor(target) else Jre.JRE_8
        }
        if (!online) {
            if (isInstalled(jre)) return
            throw IOException(context.getString(R.string.epic_java_offline, jre.majorVersion))
        }
        ensure(jre, task, context)
    }

    /** Downloads and unpacks [jre] if this phone doesn't have it, or has an older build of it. */
    suspend fun ensure(jre: Jre, task: Task? = null, context: Context = GlobalContext) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val index = index(context)
            val pack = index.runtimes.getValue(jre.majorVersion.toString())
            val installed = RuntimesManager.loadInternalRuntimeVersion(jre.jreName)
            if (installed == pack.version) return@withContext

            val arch = Architecture.archAsString(Architecture.getDeviceArchitecture())
            val names = listOf("universal.tar.xz", "bin-$arch.tar.xz")
            if (names.any { it !in pack.files }) {
                throw IOException("Java ${jre.majorVersion} is not available for this phone's processor ($arch).")
            }

            val dir = File(PathManager.DIR_CACHE, "epic-runtimes").apply { mkdirs() }
            val total = names.sumOf { pack.files.getValue(it).size }
            var done = 0L
            try {
                val files = names.map { name ->
                    val info = pack.files.getValue(name)
                    val target = File(dir, "jre-${jre.majorVersion}-$name")
                    Fetcher.downloadFile(
                        urls = listOf(
                            "${index.mirror}/jre-${jre.majorVersion}-$name",
                            "${index.source}/jre-${jre.majorVersion}/$name",
                        ),
                        targetFile = target,
                        onBytes = { delta ->
                            done += delta
                            task?.updateProgress(done.toFloat() / total)
                            task?.updateMessage(
                                androidText(R.string.epic_java_downloading, jre.majorVersion, done / 1048576, total / 1048576)
                            )
                        }
                    )
                    if (sha256(target) != info.sha256) {
                        target.delete()
                        throw IOException("The Java ${jre.majorVersion} download was damaged. Please try again.")
                    }
                    target
                }
                task?.updateProgress(-1f)
                task?.updateMessage(androidText(R.string.epic_java_unpacking, jre.majorVersion))
                RuntimesManager.installRuntimeBinPack(
                    universalFileInputStream = files[0].inputStream().buffered(),
                    platformBinsInputStream = files[1].inputStream().buffered(),
                    name = jre.jreName,
                    binPackVersion = pack.version,
                )
                RuntimesManager.postPrepare(jre.jreName)
                files.forEach { it.delete() }
                Logger.info(TAG, "Installed Java ${pack.version}")
            } catch (e: IOException) {
                // An older build that already works is better than not starting at all
                if (installed != null && isInstalled(jre)) {
                    Logger.warning(TAG, "Could not update Java ${jre.majorVersion}, keeping $installed", e)
                } else {
                    throw e
                }
            }
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(65536)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

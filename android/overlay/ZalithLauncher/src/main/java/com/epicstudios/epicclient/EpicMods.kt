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
import com.movtery.zalithlauncher.context.GlobalContext
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.download.engine.Fetcher
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionFolders
import com.movtery.zalithlauncher.path.GLOBAL_CLIENT
import com.movtery.zalithlauncher.path.GLOBAL_JSON
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.network.safeBodyAsJson
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

private const val TAG = "EpicMods"

/**
 * Epic Client's in-game mod and the performance mods, the same as src/main/ingame.js and
 * src/main/client.js do on PC. The jars come from src/main/mod-jars and are packed into assets/epic/mods.
 */
object EpicMods {
    const val FILE = "epiclauncher-mod.jar"
    private const val DISABLED = ".disabled"
    private const val JARS = "epic/mods"
    private const val FABRIC_API = "fabric-api"

    private class Jar(val asset: String, val range: String, val needsFabricApi: Boolean, val hasClient: Boolean)

    /** Modrinth slug to the id inside the mod's fabric.mod.json. */
    private val PERFORMANCE = listOf(
        "sodium" to "sodium",
        "lithium" to "lithium",
        "ferrite-core" to "ferritecore",
        "immediatelyfast" to "immediatelyfast",
        "entityculling" to "entityculling",
    )

    @Serializable
    private data class State(val performance: Set<String> = emptySet())

    @Serializable
    private data class ModrinthFile(val url: String, val filename: String, val primary: Boolean = false, val hashes: Map<String, String>)

    @Serializable
    private data class ModrinthVersion(val version_type: String, val files: List<ModrinthFile>)

    /** Epic Client's settings live here, so every instance shares them. The mod gets the path through EPIC_BRIDGE_FILE. */
    val bridgeFile: File
        get() = File(File(PathManager.DIR_FILES_EXTERNAL, "epic-client").apply { mkdirs() }, "bridge.json")

    @Volatile
    private var jars: List<Jar>? = null

    @Synchronized
    private fun jars(context: Context): List<Jar> = jars ?: run {
        context.assets.list(JARS).orEmpty().filter { it.endsWith(".jar") }.mapNotNull { name ->
            runCatching {
                var json: JsonObject? = null
                var client = false
                ZipInputStream(context.assets.open("$JARS/$name").buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        when (entry.name) {
                            "fabric.mod.json" -> json = GLOBAL_JSON.decodeFromString(JsonObject.serializer(), zip.readBytes().decodeToString())
                            "epicclient.mixins.json" -> client = true
                        }
                    }
                }
                val depends = json!!["depends"]!!.jsonObject
                Jar("$JARS/$name", (depends["minecraft"] as JsonPrimitive).content, FABRIC_API in depends, client)
            }.onFailure { Logger.warning(TAG, "Unreadable in-game mod $name", it) }.getOrNull()
        }.also { jars = it }
    }

    internal fun compareVersions(a: String, b: String): Int {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val c = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

    /** Does a fabric.mod.json range like ">=1.16 <1.17" or "1.21.11" include this Minecraft version? */
    internal fun inRange(range: String, version: String): Boolean {
        if (!version.matches(Regex("""\d+(\.\d+)*"""))) return false // snapshots and pre-releases aren't covered
        return range.trim().split(Regex("""\s+""")).all { part ->
            val op = part.takeWhile { it in "<>=" }
            val c = compareVersions(version, part.removePrefix(op))
            when (op) {
                ">=" -> c >= 0
                "<=" -> c <= 0
                ">" -> c > 0
                "<" -> c < 0
                else -> c == 0
            }
        }
    }

    private fun jarFor(version: Version, context: Context): Jar? {
        val info = version.getVersionInfo() ?: return null
        if (listOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.LEGACY_FABRIC).none { info.hasLoader(it) }) return null
        return jars(context).find { inRange(it.range, info.minecraftVersion) }
    }

    /** Does the full Epic Client (mods menu, HUD, Epic Rewind) exist for this Minecraft version? */
    fun isRecommended(minecraft: String, context: Context = GlobalContext): Boolean =
        jars(context).any { it.hasClient && it.asset.endsWith("+mc$minecraft.jar") }

    fun modsDir(version: Version): File = VersionFolders.MOD.getDir(version.getGameDir())

    /** Is the Epic Client mods menu (Right Shift on PC) running in this instance? */
    fun hasModsMenu(version: Version, context: Context = GlobalContext): Boolean =
        jarFor(version, context)?.hasClient == true && File(modsDir(version), FILE).isFile

    private fun modId(file: File): String? = runCatching {
        ZipFile(file).use { zip ->
            val entry = zip.getEntry("fabric.mod.json") ?: return@use null
            // Some mods have raw line breaks inside their description, which isn't valid json
            val text = zip.getInputStream(entry).readBytes().decodeToString().replace(Regex("[\u0000-\u001f]+"), " ")
            GLOBAL_JSON.decodeFromString(JsonObject.serializer(), text)["id"]?.jsonPrimitive?.contentOrNull
        }
    }.getOrNull()

    private fun modIds(dir: File, enabledOnly: Boolean = false): Set<String> =
        dir.listFiles().orEmpty()
            .filter { it.name.endsWith(".jar") || (!enabledOnly && it.name.endsWith(".jar$DISABLED")) }
            .mapNotNullTo(HashSet()) { modId(it) }

    /** Downloads the newest build of a Modrinth mod for this instance. False if it has none for this version. */
    private suspend fun install(slug: String, minecraft: String, dir: File): Boolean {
        val versions = GLOBAL_CLIENT.get("https://api.modrinth.com/v2/project/$slug/version") {
            parameter("loaders", """["fabric"]""")
            parameter("game_versions", """["$minecraft"]""")
        }.safeBodyAsJson<List<ModrinthVersion>>()
        val pick = versions.firstOrNull { it.version_type == "release" } ?: versions.firstOrNull() ?: return false
        val file = pick.files.firstOrNull { it.primary } ?: pick.files.first()
        Fetcher.downloadFile(listOf(file.url), File(dir, File(file.filename).name), sha1 = file.hashes["sha1"])
        return true
    }

    /**
     * Puts the right in-game mod, Fabric API and the performance mods into an instance before it starts.
     * The game still starts without them if anything here fails.
     */
    suspend fun prepare(version: Version, online: Boolean, task: Task, context: Context = GlobalContext) = withContext(Dispatchers.IO) {
        val minecraft = version.getVersionInfo()?.minecraftVersion ?: return@withContext
        val dir = modsDir(version)
        val target = File(dir, FILE)
        val jar = jarFor(version, context)
        if (jar == null) {
            target.delete()
            return@withContext
        }
        dir.mkdirs()
        task.updateMessage(androidText(R.string.epic_mods_preparing))

        val legacy = version.getVersionInfo()!!.hasLoader(ModLoader.LEGACY_FABRIC)
        if (!File(dir, FILE + DISABLED).exists()) { // turned off in the mods list: leave it off
            attempt("in-game mod") {
                val ready = !jar.needsFabricApi || legacy || FABRIC_API in modIds(dir, enabledOnly = true) ||
                        (online && install(FABRIC_API, minecraft, dir))
                if (ready) {
                    val data = context.assets.open(jar.asset).use { it.readBytes() }
                    if (!target.isFile || !target.readBytes().contentEquals(data)) target.writeBytes(data)
                } else {
                    // Fabric refuses to start a mod whose dependency is missing
                    target.delete()
                }
            }
        }
        if (!legacy && online) performance(version, minecraft, dir, task)
    }

    /** Each performance mod is added once per instance: one the player removes stays removed. */
    private suspend fun performance(version: Version, minecraft: String, dir: File, task: Task) {
        val stateFile = File(version.getZalithVersionPath(), "epic.json")
        val state = runCatching { GLOBAL_JSON.decodeFromString(State.serializer(), stateFile.readText()) }.getOrDefault(State())
        val done = state.performance.toMutableSet()
        val todo = PERFORMANCE.filter { it.first !in done }
        if (todo.isEmpty()) return
        val have = modIds(dir)
        for ((slug, id) in todo) {
            if (id !in have) {
                task.updateMessage(androidText(R.string.epic_mods_adding, slug))
                var added = false
                val ok = attempt(slug) { added = install(slug, minecraft, dir) }
                if (!ok) break // most likely a bad connection: don't hold up the game
                if (!added) continue // may come out later for this version
            }
            done += slug
            attempt("state") {
                stateFile.parentFile?.mkdirs()
                stateFile.writeText(GLOBAL_JSON.encodeToString(State.serializer(), State(done)))
            }
        }
    }

    private suspend fun attempt(what: String, block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Logger.warning(TAG, "Could not set up $what", e)
        false
    }
}

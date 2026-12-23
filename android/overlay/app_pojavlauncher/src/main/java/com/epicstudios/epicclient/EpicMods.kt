package com.epicstudios.epicclient

import android.content.Context
import android.util.Log
import net.kdt.pojavlaunch.Tools
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

private const val TAG = "EpicMods"

/**
 * Epic Client's in-game mod and the performance mods, the same as src/main/ingame.js and
 * src/main/client.js do on PC. The jars come from src/main/mod-jars and are packed into assets/epic/mods.
 */
object EpicMods {
    const val FILE = "epiclauncher-mod.jar"
    const val DISABLED = ".disabled"
    private const val JARS = "epic/mods"
    private const val FABRIC_API = "fabric-api"

    private class Jar(val asset: String, val range: String, val needsFabricApi: Boolean, val hasClient: Boolean)

    /** An installed mod file. */
    data class Mod(val file: File, val id: String?, val name: String, val version: String?) {
        val enabled get() = !file.name.endsWith(DISABLED)
        val key get() = file.name.removeSuffix(DISABLED)
    }

    /**
     * Modrinth slug to the id inside the mod's fabric.mod.json. Sodium isn't here: its renderer
     * doesn't work with this app's graphics layers.
     */
    private val PERFORMANCE = listOf(
        "lithium" to "lithium",
        "ferrite-core" to "ferritecore",
        "immediatelyfast" to "immediatelyfast",
        "entityculling" to "entityculling",
    )

    /** Epic Client's settings live here, so every instance shares them. The mod gets the path through EPIC_BRIDGE_FILE. */
    @JvmStatic
    val bridgeFile: File
        get() = File(File(Tools.DIR_GAME_HOME, "epic-client").apply { mkdirs() }, "bridge.json")

    @Volatile
    private var jars: List<Jar>? = null

    @Synchronized
    private fun jars(context: Context): List<Jar> = jars ?: run {
        context.assets.list(JARS).orEmpty().filter { it.endsWith(".jar") }.mapNotNull { name ->
            runCatching {
                var json: JSONObject? = null
                var client = false
                ZipInputStream(context.assets.open("$JARS/$name").buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        when (entry.name) {
                            "fabric.mod.json" -> json = JSONObject(zip.readBytes().decodeToString())
                            "epicclient.mixins.json" -> client = true
                        }
                    }
                }
                val depends = json!!.getJSONObject("depends")
                Jar("$JARS/$name", depends.getString("minecraft"), depends.has(FABRIC_API), client)
            }.onFailure { Log.w(TAG, "Unreadable in-game mod $name", it) }.getOrNull()
        }.also { jars = it }
    }

    fun compareVersions(a: String, b: String): Int {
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

    private fun jarFor(instance: EpicInstance, context: Context): Jar? =
        if (instance.loader.runsFabricMods) jars(context).find { inRange(it.range, instance.minecraft) } else null

    /** The Minecraft versions with the full Epic Client (mods menu, HUD, Epic Rewind), newest first. */
    fun recommendedVersions(context: Context): List<String> = jars(context).filter { it.hasClient }
        .map { it.asset.substringAfterLast("+mc").removeSuffix(".jar") }
        .sortedWith { a, b -> compareVersions(b, a) }

    fun isRecommended(minecraft: String, context: Context): Boolean = minecraft in recommendedVersions(context)

    fun modsDir(instance: EpicInstance): File = File(instance.dir, "mods")

    /** Is the Epic Client mods menu (Right Shift on PC) running in this instance? */
    fun hasModsMenu(instance: EpicInstance, context: Context): Boolean =
        jarFor(instance, context)?.hasClient == true && File(modsDir(instance), FILE).isFile

    private fun read(file: File): Mod {
        val fallback = file.name.removeSuffix(DISABLED).removeSuffix(".jar")
        return runCatching {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("fabric.mod.json") ?: return@use null
                // Some mods have raw line breaks inside their description, which isn't valid json
                val json = JSONObject(zip.getInputStream(entry).readBytes().decodeToString().replace(Regex("[\u0000-\u001f]+"), " "))
                val name = if (file.name.startsWith(FILE)) "Epic Client" else json.optString("name").ifEmpty { fallback }
                Mod(file, json.optString("id"), name, json.optString("version").ifEmpty { null })
            }
        }.getOrNull() ?: Mod(file, null, fallback, null)
    }

    fun list(instance: EpicInstance): List<Mod> = modsDir(instance).listFiles().orEmpty()
        .filter { it.name.endsWith(".jar") || it.name.endsWith(".jar$DISABLED") }
        .map(::read).sortedBy { it.name.lowercase() }

    /** Turns a mod on or off by its file name, like the PC app. */
    fun setEnabled(mod: Mod, on: Boolean): Mod? {
        val target = File(mod.file.parentFile, if (on) mod.key else mod.key + DISABLED)
        return if (mod.file == target || mod.file.renameTo(target)) mod.copy(file = target) else null
    }

    /** The newest file of a Modrinth project for this Minecraft version, or null when there is none. */
    internal fun modrinthFile(project: String, minecraft: String?, loaders: List<String>?): JSONObject? {
        val query = listOfNotNull(
            minecraft?.let { "game_versions=" + URLEncoder.encode(JSONArray(listOf(it)).toString(), "UTF-8") },
            loaders?.let { "loaders=" + URLEncoder.encode(JSONArray(it).toString(), "UTF-8") }
        ).joinToString("&")
        val versions = EpicNet.array("https://api.modrinth.com/v2/project/$project/version?$query").objects()
        return versions.firstOrNull { it.optString("version_type") == "release" } ?: versions.firstOrNull()
    }

    internal fun downloadModrinth(version: JSONObject, dir: File, progress: (Long, Long) -> Unit = { _, _ -> }): File {
        val files = version.getJSONArray("files").objects()
        val file = files.firstOrNull { it.optBoolean("primary") } ?: files.first()
        val target = File(dir, File(file.getString("filename")).name)
        EpicNet.file(file.getString("url"), target, "SHA-1", file.getJSONObject("hashes").getString("sha1"), progress)
        return target
    }

    private fun install(slug: String, minecraft: String, dir: File): Boolean {
        val version = modrinthFile(slug, minecraft, listOf("fabric")) ?: return false
        downloadModrinth(version, dir)
        return true
    }

    /**
     * Puts the right in-game mod, Fabric API and the performance mods into an instance before it starts.
     * The game still starts without them if anything here fails.
     */
    fun prepare(instance: EpicInstance, online: Boolean, context: Context, status: (String) -> Unit) {
        val dir = modsDir(instance)
        val target = File(dir, FILE)
        val jar = jarFor(instance, context)
        if (jar == null) {
            target.delete()
            return
        }
        dir.mkdirs()
        status("Setting up the Epic Client mods")

        val legacy = instance.loader == EpicLoader.LegacyFabric
        if (!File(dir, FILE + DISABLED).exists()) { // turned off in the mods list: leave it off
            attempt("in-game mod") {
                val ready = !jar.needsFabricApi || legacy || hasFabricApi(instance) ||
                        (online && install(FABRIC_API, instance.minecraft, dir))
                if (ready) {
                    val data = context.assets.open(jar.asset).use { it.readBytes() }
                    if (!target.isFile || !target.readBytes().contentEquals(data)) target.writeBytes(data)
                } else {
                    // Fabric refuses to start a mod whose dependency is missing
                    target.delete()
                }
            }
        }
        if (!legacy && online) performance(instance, dir, status)
    }

    // Fabric API was called just "fabric" for a long time
    private fun hasFabricApi(instance: EpicInstance) = list(instance).any { it.enabled && (it.id == FABRIC_API || it.id == "fabric") }

    private fun needsFabricApi(mod: File): Boolean = ZipFile(mod).use { zip ->
        val json = JSONObject(zip.getInputStream(zip.getEntry("fabric.mod.json")).readBytes().decodeToString().replace(Regex("[\u0000-\u001f]+"), " "))
        json.optJSONObject("depends")?.let { it.has(FABRIC_API) || it.has("fabric") } == true
    }

    /** Each performance mod is added once per instance: one the player removes stays removed. */
    private fun performance(instance: EpicInstance, dir: File, status: (String) -> Unit) {
        val stateFile = File(instance.dir, "epic.json")
        val done = runCatching { JSONObject(stateFile.readText()).getJSONArray("performance").strings() }.getOrDefault(emptyList()).toMutableSet()
        val todo = PERFORMANCE.filter { it.first !in done }
        if (todo.isEmpty()) return
        val have = list(instance).mapNotNull { it.id }
        for ((slug, id) in todo) {
            if (id !in have) {
                status("Adding $slug for better FPS")
                var added = false
                val ok = attempt(slug) {
                    val version = modrinthFile(slug, instance.minecraft, listOf("fabric"))
                    if (version != null) {
                        val file = downloadModrinth(version, dir)
                        added = !needsFabricApi(file) || hasFabricApi(instance) || install(FABRIC_API, instance.minecraft, dir)
                        // Fabric refuses to start a mod whose dependency is missing
                        if (!added) file.delete()
                    }
                }
                if (!ok) break // most likely a bad connection: don't hold up the game
                if (!added) continue // may come out later for this version
            }
            done += slug
            attempt("state") { stateFile.writeText(JSONObject().put("performance", JSONArray(done)).toString()) }
        }
    }

    private fun attempt(what: String, block: () -> Unit): Boolean = try {
        block()
        true
    } catch (e: Exception) {
        Log.w(TAG, "Could not set up $what", e)
        false
    }
}

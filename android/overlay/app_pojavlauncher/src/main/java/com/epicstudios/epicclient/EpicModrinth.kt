package com.epicstudios.epicclient

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.kdt.pojavlaunch.Tools
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

/** Mods, modpacks and resource packs from Modrinth. */
object EpicModrinth {
    enum class Kind(val title: String, val type: String, val folder: String?) {
        Mods("Mods", "mod", "mods"),
        Modpacks("Modpacks", "modpack", null),
        ResourcePacks("Resource packs", "resourcepack", "resourcepacks"),
    }

    data class Project(val id: String, val slug: String, val title: String, val text: String, val icon: String?, val downloads: Long, val author: String)

    fun search(text: String, kind: Kind, instance: EpicInstance?, offset: Int): List<Project> {
        val facets = JSONArray().put(JSONArray().put("project_type:${kind.type}"))
        if (instance != null && kind != Kind.Modpacks) {
            facets.put(JSONArray().put("versions:${instance.minecraft}"))
            if (kind == Kind.Mods) facets.put(JSONArray(loaders(instance.loader).map { "categories:$it" }))
        }
        val query = "query=${encode(text)}&index=${if (text.isBlank()) "downloads" else "relevance"}&limit=30&offset=$offset&facets=${encode(facets.toString())}"
        return EpicNet.json("https://api.modrinth.com/v2/search?$query").getJSONArray("hits").objects().map {
            Project(it.getString("project_id"), it.optString("slug"), it.getString("title"), warning(it.optString("slug")) + it.optString("description"), it.optString("icon_url").ifEmpty { null }, it.optLong("downloads"), it.optString("author"))
        }
    }

    // The graphics layers on phones don't support them
    private fun warning(slug: String) = if (slug == "iris" || "sodium" in slug || slug == "embeddium") "Can crash on phones. " else ""

    private fun encode(text: String) = URLEncoder.encode(text, "UTF-8")

    fun loaders(loader: EpicLoader): List<String> = when (loader) {
        EpicLoader.Fabric -> listOf("fabric")
        EpicLoader.LegacyFabric -> listOf("legacy-fabric")
        EpicLoader.Quilt -> listOf("quilt", "fabric")
        EpicLoader.Forge -> listOf("forge")
        EpicLoader.NeoForge -> listOf("neoforge")
        else -> listOf("fabric", "forge", "neoforge", "quilt")
    }

    /** What an instance already has: Modrinth project ids, and the ids of mods Modrinth doesn't know. */
    data class Have(val projects: Set<String> = emptySet(), val names: Set<String> = emptySet()) {
        operator fun contains(project: Project) = project.id in projects || plain(project.slug) in names
    }

    private fun plain(name: String) = name.lowercase().filter { it != '-' && it != '_' && it != ' ' }

    private val hashes = ConcurrentHashMap<String, String>() // path, time and size of a file to its sha1
    private val known = ConcurrentHashMap<String, String>() // sha1 to project id, empty when Modrinth doesn't know the file

    private fun sha1(file: File): String = hashes.getOrPut("${file.path}:${file.lastModified()}:${file.length()}") {
        val digest = MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Looks at the files themselves, so it also finds what a modpack or the player put there. */
    fun installed(instance: EpicInstance, kind: Kind): Have {
        val folder = File(instance.dir, kind.folder ?: return Have())
        val files = folder.listFiles().orEmpty().filter { it.isFile && it.name.removeSuffix(EpicMods.DISABLED).substringAfterLast('.') in setOf("jar", "zip") }
        val byFile = files.mapNotNull { file -> runCatching { file.path to sha1(file) }.getOrNull() }.toMap()
        val ask = byFile.values.distinct().filter { !known.containsKey(it) }
        if (ask.isNotEmpty()) runCatching {
            val answer = EpicNet.post("https://api.modrinth.com/v2/version_files", JSONObject().put("hashes", JSONArray(ask)).put("algorithm", "sha1"))
            for (hash in ask) known[hash] = answer.optJSONObject(hash)?.optString("project_id").orEmpty()
        }
        val names = if (kind != Kind.Mods) emptySet() else EpicMods.list(instance)
            .filter { known[byFile[it.file.path].orEmpty()].isNullOrEmpty() }.mapNotNull { it.id }.map(::plain).toSet()
        return Have(byFile.values.mapNotNull { known[it]?.ifEmpty { null } }.toSet(), names)
    }

    /** Adds a mod with everything it needs, or a pack. */
    fun install(project: Project, kind: Kind, instance: EpicInstance) {
        val folder = File(instance.dir, kind.folder!!)
        val done = HashSet<String>()
        val ids = if (kind == Kind.Mods) EpicMods.list(instance).mapNotNull { it.id }.toSet() else emptySet()
        val have = installed(instance, kind).projects
        fun add(id: String, title: String, needed: Boolean) {
            if (!done.add(id)) return
            val version = EpicMods.modrinthFile(id, instance.minecraft, if (kind == Kind.Mods) loaders(instance.loader) else null)
                ?: if (needed) throw IOException("$title has no file for ${instance.summary}") else return
            if (!done.add(version.getString("project_id")) && version.getString("project_id") != id) return
            EpicMods.downloadModrinth(version, folder) { now, total -> EpicWork.status("Downloading $title", if (total > 0) now.toFloat() / total else null) }
            for (other in version.optJSONArray("dependencies")?.objects().orEmpty()) {
                val otherId = other.optString("project_id")
                // Fabric API is in most instances already
                val there = otherId in have || (otherId == FABRIC_API && "fabric-api" in ids)
                if (other.optString("dependency_type") == "required" && otherId.isNotEmpty() && !there) add(otherId, "what $title needs", false)
            }
        }
        folder.mkdirs()
        add(project.id, project.title, true)
    }

    private const val FABRIC_API = "P7dR8mSH"

    /** Makes a new instance from a modpack. */
    suspend fun installPack(activity: EpicActivity, project: Project) = withContext(Dispatchers.IO) {
        EpicWork.status("Downloading ${project.title}")
        val version = EpicMods.modrinthFile(project.id, null, null) ?: throw IOException("${project.title} has no files")
        val file = EpicMods.downloadModrinth(version, File(Tools.DIR_CACHE, "packs")) { now, total -> EpicWork.status("Downloading ${project.title}", if (total > 0) now.toFloat() / total else null) }
        try {
            ZipFile(file).use { zip -> unpack(activity, project.title, zip) }
        } finally {
            file.delete()
        }
    }

    private suspend fun unpack(activity: EpicActivity, title: String, zip: ZipFile) {
        val entry = zip.getEntry("modrinth.index.json") ?: throw IOException("This isn't a Modrinth modpack")
        val index = JSONObject(zip.getInputStream(entry).readBytes().decodeToString())
        val needs = index.getJSONObject("dependencies")
        val (key, loader) = listOf(
            "fabric-loader" to EpicLoader.Fabric, "quilt-loader" to EpicLoader.Quilt, "neoforge" to EpicLoader.NeoForge, "forge" to EpicLoader.Forge
        ).firstOrNull { needs.has(it.first) } ?: ("" to EpicLoader.Vanilla)
        val instance = EpicGame.create(activity, title, needs.getString("minecraft"), loader, needs.optString(key).ifEmpty { null })
        try {
            fun target(path: String): File = File(instance.dir, path).canonicalFile.also {
                if (!it.path.startsWith(instance.dir.canonicalPath + File.separator)) throw IOException("The modpack has a file outside its folder")
            }
            val files = index.getJSONArray("files").objects().filter { it.optJSONObject("env")?.optString("client") != "unsupported" }
            files.forEachIndexed { number, item ->
                EpicWork.status("Downloading file ${number + 1} of ${files.size}", number.toFloat() / files.size)
                kotlinx.coroutines.currentCoroutineContext().let { if (it[kotlinx.coroutines.Job]?.isActive == false) throw kotlinx.coroutines.CancellationException() }
                EpicNet.file(item.getJSONArray("downloads").getString(0), target(item.getString("path")), "SHA-1", item.getJSONObject("hashes").getString("sha1"))
            }
            EpicWork.status("Copying the settings")
            for (prefix in listOf("overrides/", "client-overrides/")) for (item in zip.entries()) {
                if (item.isDirectory || !item.name.startsWith(prefix)) continue
                val out = target(item.name.removePrefix(prefix))
                out.parentFile?.mkdirs()
                zip.getInputStream(item).use { input -> out.outputStream().use { input.copyTo(it) } }
            }
        } catch (e: Exception) {
            EpicGame.delete(instance)
            throw e
        }
    }
}

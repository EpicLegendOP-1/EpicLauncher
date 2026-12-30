package com.epicstudios.epicclient

import android.app.Activity
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import com.kdt.mcgui.ProgressLayout
import net.kdt.pojavlaunch.JMinecraftVersionList
import net.kdt.pojavlaunch.PojavProfile
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.authenticator.microsoft.MicrosoftBackgroundLogin
import net.kdt.pojavlaunch.authenticator.microsoft.PresentedException
import net.kdt.pojavlaunch.extra.ExtraConstants
import net.kdt.pojavlaunch.extra.ExtraCore
import net.kdt.pojavlaunch.fragments.NeoForgeInstallFragment
import net.kdt.pojavlaunch.lifecycle.ContextAwareDoneListener
import net.kdt.pojavlaunch.modloaders.ForgeUtils
import net.kdt.pojavlaunch.modloaders.modpacks.api.ModLoader
import net.kdt.pojavlaunch.prefs.LauncherPreferences
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper
import net.kdt.pojavlaunch.progresskeeper.ProgressListener
import net.kdt.pojavlaunch.tasks.AsyncAssetManager
import net.kdt.pojavlaunch.tasks.AsyncMinecraftDownloader
import net.kdt.pojavlaunch.tasks.AsyncVersionList
import net.kdt.pojavlaunch.tasks.MinecraftDownloader
import net.kdt.pojavlaunch.value.MinecraftAccount
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID

private const val TAG = "EpicGame"

enum class EpicLoader(val title: String, val meta: String?, val runsFabricMods: Boolean) {
    Vanilla("Vanilla", null, false),
    Fabric("Fabric", "https://meta.fabricmc.net/v2", true),
    LegacyFabric("Legacy Fabric", "https://meta.legacyfabric.net/v2", true),
    Quilt("Quilt", "https://meta.quiltmc.org/v3", true),
    Forge("Forge", null, false),
    NeoForge("NeoForge", null, false),
    Other("Modded", null, false);

    companion object {
        /** The Fabric that exists for a Minecraft version, or null before 1.7.10. */
        fun fabricFor(minecraft: String): EpicLoader? = when {
            !minecraft.matches(Regex("""\d+(\.\d+)*""")) -> Fabric // snapshots
            EpicMods.compareVersions(minecraft, "1.14") >= 0 -> Fabric
            EpicMods.compareVersions(minecraft, "1.13.2") <= 0 && EpicMods.compareVersions(minecraft, "1.7.10") >= 0 -> LegacyFabric
            else -> null
        }

        /** The loaders that exist for a Minecraft version, the best one for Epic Client first. */
        fun choices(minecraft: String): List<EpicLoader> {
            val release = minecraft.matches(Regex("""\d+(\.\d+)*"""))
            return listOfNotNull(
                fabricFor(minecraft), Vanilla,
                Forge.takeIf { release },
                NeoForge.takeIf { release && EpicMods.compareVersions(minecraft, "1.20.2") >= 0 },
                Quilt.takeIf { !release || EpicMods.compareVersions(minecraft, "1.14") >= 0 },
            )
        }
    }
}

/** One instance: an entry of launcher_profiles.json with its own game folder. */
data class EpicInstance(val key: String, val name: String, val versionId: String, val minecraft: String, val loader: EpicLoader, val dir: File) {
    val summary get() = if (loader == EpicLoader.Vanilla) "Minecraft $minecraft" else "Minecraft $minecraft · ${loader.title}"
}

data class EpicVersion(val id: String, val release: Boolean, val time: String)

object EpicGame {
    private val _instances = MutableStateFlow<List<EpicInstance>>(emptyList())
    val instances = _instances.asStateFlow()
    private val _current = MutableStateFlow<EpicInstance?>(null)
    val current = _current.asStateFlow()

    private fun versionJson(id: String): JSONObject? =
        runCatching { JSONObject(File(Tools.DIR_HOME_VERSION, "$id/$id.json").readText()) }.getOrNull()

    private fun toInstance(key: String, profile: MinecraftProfile): EpicInstance? {
        val id = profile.lastVersionId ?: return null
        val json = versionJson(id)
        val parent = json?.optString("inheritsFrom").orEmpty().ifEmpty {
            // the first Android version of Epic Client wrote loaders and Minecraft into one file
            json?.optJSONArray("libraries")?.objects()?.map { it.optString("name") }?.find { ":intermediary:" in it }?.substringAfterLast(':').orEmpty()
        }
        val loader = when {
            id.startsWith("fabric-loader") || "net.fabricmc" in json?.optString("mainClass").orEmpty() ->
                if ("legacyfabric" in json?.toString().orEmpty()) EpicLoader.LegacyFabric else EpicLoader.Fabric
            id.startsWith("quilt-loader") -> EpicLoader.Quilt
            id.startsWith("neoforge") -> EpicLoader.NeoForge
            "forge" in id.lowercase() -> EpicLoader.Forge
            parent.isNotEmpty() -> EpicLoader.Other
            else -> EpicLoader.Vanilla
        }
        return EpicInstance(key, profile.name?.ifEmpty { null } ?: id, id, parent.ifEmpty { id }, loader, Tools.getGameDirPath(profile))
    }

    /** Reads the instances again, newest played first. */
    @Synchronized
    fun refresh() {
        LauncherProfiles.load()
        val selected = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, "")
        // the file that comes with the app holds an empty example entry
        val list = LauncherProfiles.mainProfileJson.profiles.entries
            .filter { it.value.type == TYPE }
            .sortedByDescending { it.value.lastUsed ?: it.value.created ?: "" }
            .mapNotNull { (key, profile) -> toInstance(key, profile) }
        _instances.value = list
        _current.value = list.find { it.key == selected } ?: list.firstOrNull()
    }

    private const val TYPE = "epic"

    /** Up to version 1.4.3 the Android app was built on another launcher. Its instances and local accounts move over once. */
    fun importOld(context: Context) {
        val old = context.getDatabasePath("launcher_data.db")
        val done = "epic_imported"
        if (LauncherPreferences.DEFAULT_PREF.getBoolean(done, false)) return
        LauncherPreferences.DEFAULT_PREF.edit().putBoolean(done, true).commit()
        if (!old.isFile) return
        runCatching {
            SQLiteDatabase.openDatabase(old.path, null, SQLiteDatabase.OPEN_READONLY).use { database ->
                database.rawQuery("SELECT username, accountType FROM accounts", null).use {
                    while (it.moveToNext()) if (it.getString(1).equals("local", ignoreCase = true) && isNameValid(it.getString(0))) addLocal(context, it.getString(0))
                }
            }
        }.onFailure { Log.w(TAG, "Could not read the old accounts", it) }
        runCatching {
            val ids = File(Tools.DIR_HOME_VERSION).list().orEmpty().filter { versionJson(it) != null }
            val parents = ids.mapNotNull { versionJson(it)?.optString("inheritsFrom") }.toSet()
            for (id in ids - parents) {
                val own = File(Tools.DIR_HOME_VERSION, id)
                val isolated = listOf("saves", "mods", "options.txt", "EpicClient").any { File(own, it).exists() }
                val key = LauncherProfiles.getFreeProfileKey()
                LauncherProfiles.mainProfileJson.profiles[key] = MinecraftProfile().apply {
                    name = id
                    type = TYPE
                    lastVersionId = id
                    gameDir = if (isolated) ".minecraft/versions/$id" else null
                    created = "%015d".format(own.lastModified())
                }
            }
            LauncherProfiles.write()
        }.onFailure { Log.w(TAG, "Could not bring over the old instances", it) }
    }

    @Synchronized
    fun select(instance: EpicInstance) {
        LauncherPreferences.DEFAULT_PREF.edit().putString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, instance.key).commit()
        _current.value = instance
    }

    private fun update(instance: EpicInstance, change: (MinecraftProfile) -> Unit) {
        LauncherProfiles.load()
        change(LauncherProfiles.mainProfileJson.profiles[instance.key] ?: return)
        LauncherProfiles.write()
        refresh()
    }

    fun rename(instance: EpicInstance, name: String) = update(instance) { it.name = name }
    fun profile(instance: EpicInstance): MinecraftProfile? = LauncherProfiles.mainProfileJson?.profiles?.get(instance.key)
    fun configure(instance: EpicInstance, change: (MinecraftProfile) -> Unit) = update(instance, change)

    @Synchronized
    fun delete(instance: EpicInstance) {
        LauncherProfiles.load()
        LauncherProfiles.mainProfileJson.profiles.remove(instance.key)
        LauncherProfiles.write()
        // Only a folder that belongs to this instance alone, never the shared .minecraft
        if (instance.dir.parentFile == File(Tools.DIR_GAME_HOME, FOLDER)) instance.dir.deleteRecursively()
        refresh()
    }

    /**
     * Minecraft 26.2 and newer try Vulkan first. If the phone's Vulkan lacks something, the game can't open a second
     * window for OpenGL and closes. So it starts with OpenGL, unless the player picked Vulkan in Minecraft's settings.
     */
    @JvmStatic
    fun graphicsArgument(minecraft: String, folder: File): String {
        val parts = minecraft.split('.', '-').mapNotNull { it.toIntOrNull() }
        val year = parts.getOrElse(0) { 0 }
        if (year < 26 || (year == 26 && parts.getOrElse(1) { 0 } < 2)) return ""
        val picked = runCatching { File(folder, "options.txt").readLines().find { it.startsWith("preferredGraphicsBackend:") } }.getOrNull()
        return if (picked?.contains("vulkan") == true) "" else " --graphicsBackend opengl"
    }

    private const val FOLDER = "instances"

    /** Installs the loader if needed and adds the instance. Minecraft itself downloads at the first start. */
    suspend fun create(activity: EpicActivity, name: String, minecraft: String, loader: EpicLoader, loaderVersion: String? = null): EpicInstance =
        withContext(Dispatchers.IO) {
            EpicWork.status(if (loader == EpicLoader.Vanilla) "" else "Installing ${loader.title}")
            val versionId = when (loader) {
                EpicLoader.Vanilla, EpicLoader.Other -> minecraft
                EpicLoader.Forge, EpicLoader.NeoForge -> installForge(activity, minecraft, loader, loaderVersion)
                else -> installLoader(minecraft, loader, loaderVersion)
            }
            add(name, versionId)
        }

    /** Forge and NeoForge come with their own installer, a Java program that runs in a window of its own. */
    private suspend fun installForge(activity: EpicActivity, minecraft: String, loader: EpicLoader, wanted: String?): String {
        val neo = loader == EpicLoader.NeoForge
        val version = wanted ?: if (neo) {
            // NeoForge 21.1.x is for Minecraft 1.21.1, and 26.1.0.x for Minecraft 26.1
            val parts = minecraft.removePrefix("1.").split('.')
            val prefix = (parts + List(((if (minecraft.startsWith("1.")) 2 else 3) - parts.size).coerceAtLeast(0)) { "0" }).joinToString(".") + "."
            val all = NeoForgeInstallFragment.downloadNeoForgeVersions().orEmpty().filter { it.startsWith(prefix) }.sortedWith(::compareLoose)
            all.lastOrNull { "-" !in it } ?: all.lastOrNull()
        } else {
            ForgeUtils.downloadForgeVersions().orEmpty().filter { it.startsWith("$minecraft-") }.map { it.removePrefix("$minecraft-") }.maxWithOrNull(::compareLoose)
        } ?: throw IOException("${loader.title} has no build for Minecraft $minecraft")

        ensureVanilla(minecraft, versionList())
        EpicRuntimes.ensure(activity, requiredJava(minecraft), true) { text, progress -> EpicWork.status(text, progress) }
        EpicWork.status("Installing ${loader.title} $version")
        val before = File(Tools.DIR_HOME_VERSION).list().orEmpty().toSet()
        val url = if (neo) "https://maven.neoforged.net/releases/net/neoforged/neoforge/$version/neoforge-$version-installer.jar" else ForgeUtils.getInstallerUrl("$minecraft-$version")
        val jar = File(Tools.DIR_CACHE, "installer.jar")
        EpicNet.file(url, jar) { done, total -> EpicWork.status("Downloading ${loader.title} $version", if (total > 0) done.toFloat() / total else null) }
        val api = ModLoader(if (neo) ModLoader.MOD_LOADER_NEOFORGE else ModLoader.MOD_LOADER_FORGE, version.substringBefore("-$minecraft"), minecraft)
        activity.runAndReturn(api.getInstallationIntent(activity, jar))
        jar.delete()
        fun installed(id: String) = versionJson(id)?.optString("inheritsFrom") == minecraft
        val names = File(Tools.DIR_HOME_VERSION).list().orEmpty().toList()
        return names.firstOrNull { it !in before && installed(it) }
            ?: names.firstOrNull { loader.name.lowercase() in it.lowercase() && version.substringBefore("-$minecraft") in it && installed(it) }
            ?: throw IOException("${loader.title} wasn't installed. Please try again.")
    }

    private fun compareLoose(a: String, b: String): Int = EpicMods.compareVersions(a.substringBefore('-'), b.substringBefore('-'))

    internal fun installLoader(minecraft: String, loader: EpicLoader, wanted: String? = null): String {
        val base = "${loader.meta}/versions/loader/${URLEncoder.encode(minecraft, "UTF-8")}"
        val version = wanted ?: run {
            val loaders = EpicNet.array(base).objects().map { it.getJSONObject("loader") }
            if (loaders.isEmpty()) throw IOException("${loader.title} has no build for Minecraft $minecraft")
            (loaders.firstOrNull { it.optBoolean("stable") } ?: loaders.first { "beta" !in it.getString("version") }).getString("version")
        }
        val json = EpicNet.text("$base/${URLEncoder.encode(version, "UTF-8")}/profile/json")
        val id = JSONObject(json).getString("id")
        File(Tools.DIR_HOME_VERSION, "$id/$id.json").apply { parentFile?.mkdirs() }.writeText(json)
        return id
    }

    @Synchronized
    internal fun add(name: String, versionId: String): EpicInstance {
        LauncherProfiles.load()
        val slug = name.replace(Regex("[^A-Za-z0-9._-]+"), "-").trim('-', '.').ifEmpty { "instance" }
        val home = File(Tools.DIR_GAME_HOME, FOLDER)
        val folder = generateSequence(1) { it + 1 }.map { if (it == 1) slug else "$slug-$it" }.first { !File(home, it).exists() }
        File(home, folder).mkdirs()
        val key = LauncherProfiles.getFreeProfileKey()
        LauncherProfiles.mainProfileJson.profiles[key] = MinecraftProfile().apply {
            this.name = name
            type = TYPE
            lastVersionId = versionId
            gameDir = "$FOLDER/$folder"
            created = "%015d".format(System.currentTimeMillis())
        }
        LauncherProfiles.write()
        refresh()
        return instances.value.first { it.key == key }.also { select(it) }
    }

    // ---- accounts ----

    private val _accounts = MutableStateFlow<List<MinecraftAccount>>(emptyList())
    val accounts = _accounts.asStateFlow()
    private val _account = MutableStateFlow<MinecraftAccount?>(null)
    val account = _account.asStateFlow()

    fun refreshAccounts(context: Context) {
        val list = PojavProfile.getAllProfiles()
        val name = PojavProfile.getCurrentProfileName(context)
        _accounts.value = list.sortedBy { it.username.lowercase() }
        _account.value = list.find { it.username == name } ?: list.firstOrNull()?.also { PojavProfile.setCurrentProfile(context, it.username) }
    }

    fun useAccount(context: Context, account: MinecraftAccount) {
        PojavProfile.setCurrentProfile(context, account.username)
        refreshAccounts(context)
    }

    fun removeAccount(context: Context, account: MinecraftAccount) {
        File(Tools.DIR_ACCOUNT_NEW, "${account.username}.json").delete()
        refreshAccounts(context)
    }

    fun isNameValid(name: String) = name.matches(Regex("[A-Za-z0-9_]{3,16}"))

    /** A local account, as on PC: singleplayer, LAN and servers in offline mode. */
    fun addLocal(context: Context, name: String) {
        val account = MinecraftAccount()
        account.username = name
        // the id Minecraft itself gives this name on a server in offline mode
        account.profileId = UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray()).toString()
        File(Tools.DIR_ACCOUNT_NEW).mkdirs()
        account.save()
        useAccount(context, account)
    }

    private suspend fun login(context: Context, code: String, refresh: Boolean): MinecraftAccount {
        val result = CompletableDeferred<MinecraftAccount>()
        MicrosoftBackgroundLogin(refresh, code).performLogin(null, { result.complete(it) }) {
            result.completeExceptionally(IOException((it as? PresentedException)?.toString(context) ?: EpicWork.readable(it)))
        }
        return result.await()
    }

    suspend fun signIn(context: Context, code: String) {
        val account = login(context, code, false)
        EpicSkins.forget()
        useAccount(context, account)
    }

    /** The account in use, with a Minecraft token that still works. */
    suspend fun freshAccount(context: Context): MinecraftAccount? {
        val account = account.value ?: return null
        if (!account.isMicrosoft || System.currentTimeMillis() < account.expiresAt) return account
        return login(context, account.msaRefreshToken, true).also { refreshAccounts(context) }
    }

    // ---- versions ----

    suspend fun versions(): List<EpicVersion> {
        val list = versionList() ?: return emptyList()
        return list.versions.orEmpty().filter { it.type == "release" || it.type == "snapshot" }
            .map { EpicVersion(it.id, it.type == "release", it.releaseTime) }
            .filter { it.time >= "2014-05-14" } // 1.7.10 and newer, as on PC
    }

    private suspend fun versionList(): JMinecraftVersionList? {
        (ExtraCore.getValue(ExtraConstants.RELEASE_TABLE) as? JMinecraftVersionList)?.let { return it }
        val result = CompletableDeferred<JMinecraftVersionList?>()
        AsyncVersionList().getVersionList({ result.complete(it) }, false)
        return result.await()?.also { ExtraCore.setValue(ExtraConstants.RELEASE_TABLE, it) }
    }

    // ---- start ----

    private fun requiredJava(id: String): Int {
        val json = versionJson(id) ?: return 8
        json.optJSONObject("javaVersion")?.optInt("majorVersion")?.takeIf { it > 0 }?.let { return it }
        return json.optString("inheritsFrom").ifEmpty { null }?.let(::requiredJava) ?: 8
    }

    private fun ensureVanilla(minecraft: String, list: JMinecraftVersionList?) {
        if (versionJson(minecraft) != null) return
        val listed = list?.versions?.find { it.id == minecraft }
            ?: throw IOException("Connect to the internet once so Epic Client can download Minecraft $minecraft.")
        EpicNet.file(listed.url, File(Tools.DIR_HOME_VERSION, "$minecraft/$minecraft.json"), "SHA-1", listed.sha1)
    }

    /** Gets everything ready and starts Minecraft. This process ends when the game takes over. */
    suspend fun launch(activity: Activity, instance: EpicInstance, status: (String, Float?) -> Unit) = withContext(Dispatchers.IO) {
        val online = Tools.isOnline(activity)
        select(instance)
        val list = if (online) versionList() else null
        // the vanilla description says which Java is needed
        ensureVanilla(instance.minecraft, list)
        if (online) freshAccount(activity)
        val java = EpicRuntimes.ensure(activity, requiredJava(instance.versionId), online, status)
        update(instance) {
            it.javaDir = Tools.LAUNCHERPROFILES_RTPREFIX + java
            it.lastUsed = "%015d".format(System.currentTimeMillis())
        }
        EpicMods.prepare(instance, online, activity) { status(it, null) }
        EpicPhone.videoSettings(instance, activity)
        val id = instance.versionId
        Log.i(TAG, "Starting $id with $java")
        val finished = CompletableDeferred<Unit>()
        val opener = ContextAwareDoneListener(activity, id)
        val listener = object : AsyncMinecraftDownloader.DoneListener {
            override fun onDownloadDone() = opener.onDownloadDone()
            override fun onDownloadFailed(throwable: Throwable) {
                finished.completeExceptionally(throwable)
            }
        }
        val progress = object : ProgressListener {
            override fun onProgressStarted() = Unit
            override fun onProgressEnded() = Unit
            override fun onProgressUpdated(progress: Int, resid: Int, vararg va: Any?) =
                status(if (resid > 0) activity.getString(resid, *va) else "", if (progress in 0..100) progress / 100f else null)
        }
        status("Checking the game files", null)
        AsyncAssetManager.finishComponents(activity)
        ProgressKeeper.addListener(ProgressLayout.DOWNLOAD_MINECRAFT, progress)
        try {
            withContext(Dispatchers.Main) { MinecraftDownloader().start(activity, AsyncMinecraftDownloader.getListedVersion(id), id, listener) }
            finished.await() // this process ends when the game opens
        } finally {
            ProgressKeeper.removeListener(ProgressLayout.DOWNLOAD_MINECRAFT, progress)
        }
    }
}

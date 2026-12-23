package com.epicstudios.epicclient

import android.app.Activity
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import net.kdt.pojavlaunch.PojavProfile
import net.kdt.pojavlaunch.R
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.extra.ExtraConstants
import net.kdt.pojavlaunch.extra.ExtraCore
import net.kdt.pojavlaunch.lifecycle.ContextAwareDoneListener
import net.kdt.pojavlaunch.multirt.MultiRTUtils
import net.kdt.pojavlaunch.prefs.LauncherPreferences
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
    Other("Modded", null, false);

    companion object {
        /** The Fabric that exists for a Minecraft version, or null before 1.7.10. */
        fun fabricFor(minecraft: String): EpicLoader? = when {
            !minecraft.matches(Regex("""\d+(\.\d+)*""")) -> Fabric // snapshots
            EpicMods.compareVersions(minecraft, "1.14") >= 0 -> Fabric
            EpicMods.compareVersions(minecraft, "1.13.2") <= 0 && EpicMods.compareVersions(minecraft, "1.7.10") >= 0 -> LegacyFabric
            else -> null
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
        val parent = json?.optString("inheritsFrom").orEmpty()
        val loader = when {
            id.startsWith("fabric-loader") || "net.fabricmc" in json?.optString("mainClass").orEmpty() ->
                if ("legacyfabric" in json?.toString().orEmpty()) EpicLoader.LegacyFabric else EpicLoader.Fabric
            id.startsWith("quilt-loader") -> EpicLoader.Quilt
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

    private const val FOLDER = "instances"

    /** Installs the loader if needed and adds the instance. Minecraft itself downloads at the first start. */
    suspend fun create(name: String, minecraft: String, loader: EpicLoader): EpicInstance = withContext(Dispatchers.IO) {
        val versionId = if (loader.meta == null) minecraft else installLoader(minecraft, loader)
        add(name, versionId)
    }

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

    // ---- versions ----

    suspend fun versions(): List<EpicVersion> {
        val list = versionList() ?: return emptyList()
        return list.versions.orEmpty().filter { it.type == "release" || it.type == "snapshot" }
            .map { EpicVersion(it.id, it.type == "release", it.releaseTime) }
            .filter { it.time >= "2014-05-14" } // 1.7.10 and newer, as on PC
    }

    private suspend fun versionList(): net.kdt.pojavlaunch.JMinecraftVersionList? {
        (ExtraCore.getValue(ExtraConstants.RELEASE_TABLE) as? net.kdt.pojavlaunch.JMinecraftVersionList)?.let { return it }
        val result = CompletableDeferred<net.kdt.pojavlaunch.JMinecraftVersionList?>()
        AsyncVersionList().getVersionList({ result.complete(it) }, false)
        return result.await()?.also { ExtraCore.setValue(ExtraConstants.RELEASE_TABLE, it) }
    }

    // ---- start ----

    private fun requiredJava(id: String): Int {
        val json = versionJson(id) ?: return 8
        json.optJSONObject("javaVersion")?.optInt("majorVersion")?.takeIf { it > 0 }?.let { return it }
        return json.optString("inheritsFrom").ifEmpty { null }?.let(::requiredJava) ?: 8
    }

    /** Gets everything ready and starts Minecraft. This process ends when the game takes over. */
    suspend fun launch(activity: Activity, instance: EpicInstance, status: (String, Float?) -> Unit) = withContext(Dispatchers.IO) {
        val online = Tools.isOnline(activity)
        select(instance)
        val list = if (online) versionList() else null
        // the vanilla description says which Java is needed
        if (versionJson(instance.minecraft) == null) {
            val listed = list?.versions?.find { it.id == instance.minecraft }
                ?: throw IOException(activity.getString(R.string.epic_need_internet))
            EpicNet.file(listed.url, File(Tools.DIR_HOME_VERSION, "${listed.id}/${listed.id}.json"), "SHA-1", listed.sha1)
        }
        val java = EpicRuntimes.ensure(activity, requiredJava(instance.versionId), online, status)
        update(instance) {
            it.javaDir = Tools.LAUNCHERPROFILES_RTPREFIX + java
            it.lastUsed = "%015d".format(System.currentTimeMillis())
        }
        EpicMods.prepare(instance, online, activity) { status(it, null) }
        val id = instance.versionId
        Log.i(TAG, "Starting $id with $java")
        withContext(Dispatchers.Main) {
            MinecraftDownloader().start(activity, AsyncMinecraftDownloader.getListedVersion(id), id, ContextAwareDoneListener(activity, id))
        }
    }
}

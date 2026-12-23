package com.epicstudios.epicclient

import android.content.Context
import net.kdt.pojavlaunch.Architecture
import net.kdt.pojavlaunch.R
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.multirt.MultiRTUtils
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** Java isn't in the .apk. The copy a Minecraft version needs is downloaded once, from the list in assets/epic/runtimes.json. */
object EpicRuntimes {
    private val versions = listOf(8, 17, 21, 25)

    private fun name(major: Int) = "Java-$major"

    fun installed(): List<Int> = versions.filter { MultiRTUtils.read(name(it)).javaVersion == it }

    fun remove(major: Int) = MultiRTUtils.removeRuntimeNamed(name(major))

    /** Returns the name of the installed copy. */
    @Synchronized
    fun ensure(context: Context, required: Int, online: Boolean, status: (String, Float?) -> Unit): String {
        val major = versions.first { it >= required }
        val name = name(major)
        if (MultiRTUtils.forceReread(name).javaVersion == major) return name
        if (!online) throw IOException(context.getString(R.string.epic_java_offline, major))

        val list = JSONObject(context.assets.open("epic/runtimes.json").use { it.readBytes().decodeToString() })
        val arch = Architecture.archAsString(Architecture.getDeviceArchitecture())
        val file = "jre$major-android-$arch.tar.xz"
        val hash = list.getJSONObject("sha256").getString(file)
        val archive = File(Tools.DIR_CACHE, file)
        val progress = { done: Long, total: Long ->
            status(context.getString(R.string.epic_java_downloading, major, done shr 20, total shr 20), if (total > 0) done.toFloat() / total else null)
        }
        try {
            try {
                EpicNet.file("${list.getString("mirror")}/$file", archive, "SHA-256", hash, progress)
            } catch (_: IOException) {
                EpicNet.file(list.getString("source").format(major) + "/$file", archive, "SHA-256", hash, progress)
            }
            status(context.getString(R.string.epic_java_unpacking, major), null)
            MultiRTUtils.installRuntimeNamed(Tools.NATIVE_LIB_DIR, archive.inputStream(), name)
            MultiRTUtils.postPrepare(name)
        } finally {
            archive.delete()
        }
        if (MultiRTUtils.forceReread(name).javaVersion != major) throw IOException("Java $major could not be installed")
        return name
    }
}

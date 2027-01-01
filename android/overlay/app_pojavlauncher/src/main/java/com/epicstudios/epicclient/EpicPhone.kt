package com.epicstudios.epicclient

import android.content.Context
import android.util.Log
import net.kdt.pojavlaunch.Tools
import java.io.File

/**
 * What makes Minecraft fast on a phone: its video settings and how Java runs it. Minecraft's own settings are made for
 * PCs (VSync on, 12 chunks, the nicest graphics), which a phone draws several times slower than it could.
 */
object EpicPhone {
    /** Marks an instance whose settings were set here. Runs once per schema version, keeping anything the player changed. */
    private const val MARK = "epic-video.txt"
    private const val VERSION = "2"

    /** Call before every start of an instance. */
    fun videoSettings(instance: EpicInstance, context: Context) = videoSettings(instance.dir, Tools.getTotalDeviceMemory(context))

    internal fun videoSettings(dir: File, totalMb: Int) {
        val mark = File(dir, MARK)
        if (mark.isFile && runCatching { mark.readText().trim() }.getOrNull() == VERSION) return
        runCatching {
            dir.mkdirs()
            val file = File(dir, "options.txt")
            val options = LinkedHashMap<String, String>()
            if (file.isFile) file.readLines().forEach { if (':' in it) options[it.substringBefore(':')] = it.substringAfter(':') }
            // a phone with 8 GB of memory says a bit less than that
            val distance = if (totalMb > 6500) "8" else "6"
            val entityDistance = if (totalMb > 6500) "0.75" else "0.5"
            if ("renderDistance" !in options) {
                // Minecraft hasn't saved its settings here yet, so they are all still its own
                mapOf(
                    "enableVsync" to "false", "maxFps" to "260", "renderDistance" to distance, "simulationDistance" to "6",
                    "entityDistanceScaling" to entityDistance, "entityShadows" to "false", "fancyGraphics" to "false",
                    "graphicsMode" to "0", "renderClouds" to "false", "mipmapLevels" to "2", "particles" to "1",
                    "biomeBlendRadius" to "0", "menuBackgroundBlurriness" to "0",
                    "textureFiltering" to "0", // 1.21.11 and newer: smoothing that costs a lot of FPS
                ).forEach { (key, value) -> options.putIfAbsent(key, value) }
            } else {
                // played before: change only what still has Minecraft's own value
                fun change(key: String, from: String, to: String) {
                    if (options[key]?.trim('"') == from) options[key] = to
                }
                change("enableVsync", "true", "false")
                change("maxFps", "120", "260")
                change("renderDistance", "12", distance)
                change("simulationDistance", "12", "6")
                change("entityShadows", "true", "false")
                change("graphicsMode", "1", "0")
                change("biomeBlendRadius", "2", "0")
                change("menuBackgroundBlurriness", "5", "0")
                change("textureFiltering", "1", "0") // 1.21.11 and newer: smoothing that costs a lot of FPS
            }
            file.writeText(options.entries.joinToString("") { "${it.key}:${it.value}\n" })
            mark.writeText(VERSION)
        }.onFailure { Log.w("EpicPhone", "Could not set the video settings", it) }
    }

    /**
     * The same settings the PC app gives Java (src/main/java-args.js), tuned for mobile heap sizes. The player's own
     * arguments win: what they set is left out here.
     */
    @JvmStatic
    fun javaArguments(java: Int, own: String?): List<String> {
        val set = own.orEmpty()
        fun hasFlag(name: String) = Regex("""(?:^|\s)-XX:(?:[+-])?$name(?:=|\s|$)""").containsMatchIn(set)
        val out = mutableListOf("-XX:+IgnoreUnrecognizedVMOptions")
        // Java prepares the fast code of a method after some thousand uses; phones stayed slow for minutes after a start
        if (java >= 17 && !hasFlag("CompileThresholdScaling")) out += "-XX:CompileThresholdScaling=0.2"
        if (java >= 25 && !hasFlag("UseCompactObjectHeaders")) out += "-XX:+UseCompactObjectHeaders"
        // fewer and shorter pauses for cleaning up memory, including on Java 8 (1.7.10 - 1.16.5)
        if (!Regex("""-XX:[+-]Use\w*GC(?![A-Za-z])""").containsMatchIn(set)) {
            out += listOf("-XX:+UnlockExperimentalVMOptions", "-XX:+UseG1GC")
            if (!hasFlag("G1NewSizePercent")) out += "-XX:G1NewSizePercent=20"
            if (!hasFlag("G1ReservePercent")) out += "-XX:G1ReservePercent=20"
            if (!hasFlag("MaxGCPauseMillis")) out += "-XX:MaxGCPauseMillis=50"
            if (!hasFlag("G1HeapRegionSize")) out += "-XX:G1HeapRegionSize=8M"
            if (!hasFlag("ParallelRefProcEnabled")) out += "-XX:+ParallelRefProcEnabled"
            if (!hasFlag("ExplicitGCInvokesConcurrent")) out += "-XX:+ExplicitGCInvokesConcurrent"
        }
        if (!hasFlag("PerfDisableSharedMem")) out += "-XX:+PerfDisableSharedMem"
        return out
    }
}

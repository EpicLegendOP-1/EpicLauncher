package com.epicstudios.epicclient

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import net.kdt.pojavlaunch.prefs.LauncherPreferences

/** A setting that screens follow by themselves. Upstream's own settings use the same file and keys. */
class EpicPref<T : Any>(private val key: String, private val default: T) {
    private val state by lazy { mutableStateOf(read()) }

    @Suppress("UNCHECKED_CAST")
    private fun read(): T = with(LauncherPreferences.DEFAULT_PREF) {
        when (default) {
            is Boolean -> getBoolean(key, default)
            is Int -> getInt(key, default)
            else -> getString(key, default as String)
        } as T
    }

    var value: T
        get() = state.value
        set(value) {
            state.value = value
            LauncherPreferences.DEFAULT_PREF.edit().apply {
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    else -> putString(key, value as String)
                }
            }.apply()
        }
}

object EpicPrefs {
    val sounds = EpicPref("epic_sounds", true)
    val animations = EpicPref("epic_animations", true)
    val accent = EpicPref("epic_accent", 0xFF8B5CF6.toInt())
    val dark = EpicPref("epic_dark", true)
    val iconOpacity = EpicPref("epic_icon_opacity", 60)
    val controlsOpacity = EpicPref("epic_controls_opacity", 100)
    val graphics = EpicPref("epic_renderer", "opengles_mobileglues")

    // upstream's settings, read again by LauncherPreferences.loadPreferences
    val memory by lazy { EpicPref("allocation", LauncherPreferences.PREF_RAM_ALLOCATION) }
    val resolution by lazy { EpicPref("resolutionRatio", (LauncherPreferences.PREF_SCALE_FACTOR * 100).toInt()) }
    val javaArgs = EpicPref("javaArgs", "")
    val buttonSize = EpicPref("buttonscale", 100)
    val mouseSpeed = EpicPref("mousespeed", 100)
    val noGestures = EpicPref("disableGestures", false)
    val longPress = EpicPref("timeLongPressTrigger", 300)
    val gyro = EpicPref("enableGyro", false)
    val gyroSpeed = EpicPref("gyroSensitivity", 100)
    val gyroInvertX = EpicPref("gyroInvertX", false)
    val gyroInvertY = EpicPref("gyroInvertY", false)

    fun applyToGame(context: Context) = LauncherPreferences.loadPreferences(context)
}

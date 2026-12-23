package com.epicstudios.epicclient

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import net.kdt.pojavlaunch.R

/** The launcher's sounds, the same recipes as src/renderer/sound.js on PC (rendered to small files in res/raw). */
object EpicSound {
    enum class Sound(val res: Int, val volume: Float) {
        Click(R.raw.epic_click, 0.5f),
        Page(R.raw.epic_page, 0.6f),
        On(R.raw.epic_on, 0.6f),
        Off(R.raw.epic_off, 0.6f),
        Success(R.raw.epic_success, 0.7f),
        Error(R.raw.epic_error, 0.6f),
        Launch(R.raw.epic_launch, 0.8f),
    }

    private var pool: SoundPool? = null
    private var ids = emptyMap<Sound, Int>()
    private var lastPlayed = 0L

    fun load(context: Context) {
        if (pool != null) return
        pool = SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
            .also { pool -> ids = Sound.entries.associateWith { pool.load(context.applicationContext, it.res, 1) } }
    }

    fun play(sound: Sound) {
        if (!EpicPrefs.sounds.value) return
        lastPlayed = SystemClock.uptimeMillis()
        ids[sound]?.let { pool?.play(it, sound.volume, sound.volume, 1, 0, 1f) }
    }

    /** The plain click, unless the button that was tapped has just played a sound of its own. */
    internal fun click() {
        if (SystemClock.uptimeMillis() - lastPlayed > 80) play(Sound.Click)
    }
}

/** Plays the click for every button inside: only a tap that something reacted to is consumed when it ends. */
fun Modifier.epicTapSound(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            if (!change.pressed) {
                if (change.isConsumed) EpicSound.click()
                break
            }
        }
    }
}

package com.epicstudios.epicclient

import android.content.Intent
import android.util.Log
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** Debug builds can create and start an instance from adb: am start ... -e epic_test 1.8.9 [-e renderer opengles_mobileglues] [-e angle 1] */
internal object EpicDebug {
    fun run(activity: EpicActivity, intent: Intent?) {
        intent?.getStringExtra("page")?.let { EpicNav.open(EpicPage.valueOf(it)) }
        val minecraft = intent?.getStringExtra("epic_test") ?: return
        val renderer = intent.getStringExtra("renderer")
        activity.lifecycleScope.launch {
            try {
                if (EpicGame.account.value == null) EpicGame.addLocal(activity, "EpicTester")
                val loader = if (intent.getBooleanExtra("vanilla", false)) EpicLoader.Vanilla else EpicLoader.fabricFor(minecraft)!!
                val instance = EpicGame.create(activity, "Test $minecraft", minecraft, loader)
                if (renderer != null) EpicGame.configure(instance) { it.pojavRendererName = renderer }
                if (intent.getStringExtra("angle") != null) EpicGame.configure(instance) { it.useANGLE = true }
                EpicGame.launch(activity, instance) { text, _ -> Log.i("EpicTest", text) }
            } catch (e: Exception) {
                Log.e("EpicTest", "FAILED", e)
            }
        }
    }
}

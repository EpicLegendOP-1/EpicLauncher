package com.epicstudios.epicclient

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.kdt.pojavlaunch.lifecycle.ContextExecutor
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles

/** The launcher. */
class EpicActivity : ComponentActivity() {
    val scope: CoroutineScope get() = lifecycleScope
    private var ready by mutableStateOf(false)
    private var paused = false
    private var returned: CompletableDeferred<Unit>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        EpicSound.load(this)
        setContent { EpicTheme { EpicApp(ready) } }
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                LauncherProfiles.load()
                EpicGame.importOld(this@EpicActivity)
                EpicGame.refresh()
                EpicGame.refreshAccounts(this@EpicActivity)
                EpicMods.recommendedVersions(this@EpicActivity) // reads the jars once
            }
            ready = true
            EpicSharing.start(this@EpicActivity, null)
            EpicDebug.run(this@EpicActivity, intent)
            EpicUpdates.check()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (ready) EpicDebug.run(this, intent)
    }

    /** Opens another screen of the app and waits until the player is back. */
    suspend fun runAndReturn(intent: Intent) = withContext(Dispatchers.Main) {
        val back = CompletableDeferred<Unit>()
        returned = back
        startActivity(intent)
        back.await()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onResume() {
        super.onResume()
        ContextExecutor.setActivity(this)
        if (paused) {
            paused = false
            returned?.complete(Unit)
            returned = null
        }
    }

    override fun onPause() {
        super.onPause()
        paused = true
        ContextExecutor.clearActivity()
    }
}

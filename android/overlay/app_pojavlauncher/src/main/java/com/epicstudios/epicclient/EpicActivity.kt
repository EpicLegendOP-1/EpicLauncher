package com.epicstudios.epicclient

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import net.kdt.pojavlaunch.lifecycle.ContextExecutor

/** The launcher. */
class EpicActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Text("Epic Client") }
        EpicGame.refresh()
        EpicGame.refreshAccounts(this)
        EpicDebug.run(this, intent)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        EpicDebug.run(this, intent)
    }

    override fun onResume() {
        super.onResume()
        ContextExecutor.setActivity(this)
    }

    override fun onPause() {
        super.onPause()
        ContextExecutor.clearActivity()
    }
}

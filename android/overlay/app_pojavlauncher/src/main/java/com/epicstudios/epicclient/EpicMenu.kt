package com.epicstudios.epicclient

import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.kdt.pojavlaunch.R
import net.kdt.pojavlaunch.prefs.LauncherPreferences
import net.kdt.pojavlaunch.utils.MCOptionUtils
import org.lwjgl.glfw.CallbackBridge

/** What the menu can ask the game screen to do. */
interface EpicMenuHost {
    fun editControls()
    fun settingsChanged()
    fun showLog()
    fun sendKey()
    fun forceClose()
}

private enum class Tab(val title: String, val icon: ImageVector) {
    Controls("Controls", Icons.Rounded.TouchApp),
    Mods("Mods", Icons.Rounded.RocketLaunch),
    Appearance("Appearance", Icons.Rounded.Palette),
    Game("Game", Icons.Rounded.SportsEsports),
}

/** The Epic Client menu behind the settings icon in the game. Nothing of it is drawn while it's closed. */
class EpicMenu(private val view: ComposeView, private val host: EpicMenuHost) {
    private var open by mutableStateOf(false)
    private var inWorld by mutableStateOf(false)
    private var filled = false
    val isOpen get() = open

    fun show() {
        if (!filled) {
            filled = true
            EpicSound.load(view.context)
            view.setContent { EpicTheme { Menu() } }
        }
        inWorld = CallbackBridge.isGrabbing()
        open = true
    }

    fun close() {
        open = false
    }

    /** Presses the key that opens the Epic Client mods, also when the player picked another one. */
    private fun openMods() {
        close()
        val key = keyCode(runCatching { MCOptionUtils.get("key_key.epiclauncher.menu") }.getOrNull())
        view.postDelayed({ CallbackBridge.sendKeyPress(key) }, 200)
    }

    private fun keyCode(option: String?): Int {
        val name = option?.removePrefix("key.keyboard.") ?: return RIGHT_SHIFT
        val function = name.removePrefix("f").toIntOrNull()
        return when {
            name.length == 1 && name[0].isLetterOrDigit() && option != name -> name[0].uppercaseChar().code
            name.startsWith("f") && function != null -> 289 + function
            else -> mapOf("insert" to 260, "home" to 268, "end" to 269, "page.up" to 266, "page.down" to 267, "left.alt" to 342, "right.alt" to 346, "right.control" to 345, "grave.accent" to 96)[name] ?: RIGHT_SHIFT
        }
    }

    @Composable
    private fun Menu() {
        var tab by remember { mutableStateOf(Tab.Controls) }
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable(remember { MutableInteractionSource() }, null, onClick = ::close))
            }
            AnimatedVisibility(open, enter = fadeIn() + scaleIn(initialScale = 0.94f), exit = fadeOut() + scaleOut(targetScale = 0.94f)) {
                Surface(
                    Modifier.fillMaxHeight(0.92f).fillMaxWidth(0.84f).widthIn(max = 860.dp).border(1.dp, epicLine(), RoundedCornerShape(20.dp)).epicTapSound(),
                    shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.background
                ) {
                    Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.width(160.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Image(painterResource(R.drawable.epic_logo), null, Modifier.size(28.dp))
                                EpicWordmark(MaterialTheme.typography.titleMedium)
                            }
                            Tab.entries.forEach { EpicSideItem(it.title, it.icon, it == tab) { tab = it } }
                            EpicSideItem("Back to game", Icons.Rounded.Close, false, ::close)
                        }
                        key(tab) {
                            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).epicEnter(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                when (tab) {
                                    Tab.Controls -> Controls()
                                    Tab.Mods -> Mods()
                                    Tab.Appearance -> Appearance()
                                    Tab.Game -> Game()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Controls() {
        EpicRow("Touch buttons", "Move, resize, add and remove the buttons on the screen") {
            EpicButton("Edit", icon = Icons.Rounded.Edit) {
                close()
                host.editControls()
            }
        }
        EpicControlSettings(::changed)
    }

    @Composable
    private fun Mods() {
        val context = view.context
        var changed by remember { mutableStateOf(false) }
        var ready by remember { mutableStateOf<Boolean?>(null) }
        val mods by produceState(emptyList<EpicMods.Mod>()) {
            withContext(Dispatchers.IO) {
                EpicGame.refresh()
                EpicGame.current.value?.let { it to EpicMods.hasModsMenu(it, context) }?.let { (instance, menu) ->
                    ready = menu
                    EpicMods.list(instance)
                }
            }?.let { value = it }
        }
        EpicRow(
            "Position and settings",
            when {
                ready == false -> "They need Fabric and a Minecraft version marked Recommended."
                !inWorld -> "Join a world or server first, then open this."
                else -> "Move the mods around the screen and change their colors and keys."
            }
        ) { EpicButton("Open", icon = Icons.Rounded.RocketLaunch, enabled = ready == true && inWorld, onClick = ::openMods) }
        val own = rememberOwnMods()
        if (own != null && ready == true) {
            EpicOwnModsHeader(own)
            own.rows.forEach { EpicOwnModsRow(own, it) }
        }
        Text(
            if (changed) "Restart Minecraft to apply your changes" else "Mods you added", Modifier.padding(top = 4.dp),
            color = if (changed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall
        )
        if (mods.isEmpty()) Text("None yet. Add mods in the launcher, on the Discover page.", color = epicMuted(), style = MaterialTheme.typography.bodySmall)
        mods.forEach { EpicModRow(it) { changed = true } }
    }

    @Composable
    private fun Appearance() {
        EpicColors()
        EpicSwitch("Dark theme", EpicPrefs.dark)
        EpicSlider("Button opacity", EpicPrefs.controlsOpacity, 10..100, 5, "%") { changed() }
        EpicSlider("Settings icon opacity", EpicPrefs.iconOpacity, 15..100, 5, "%") { changed() }
        EpicSwitch("Sounds", EpicPrefs.sounds)
        Text("Themes for the HUD and the mods are in Mods, Open, Appearance.", color = epicMuted(), style = MaterialTheme.typography.bodySmall)
    }

    @Composable
    private fun Game() {
        EpicSlider("Resolution", EpicPrefs.resolution, 25..100, 5, "%", "Lower is faster and less sharp") { changed() }
        EpicRow("Press a key", "Keys that have no button on the screen") { EpicButton("Choose", icon = Icons.Rounded.Keyboard, quiet = true) { close(); host.sendKey() } }
        EpicRow("Game log", "Helps when something goes wrong") { EpicButton("Show", icon = Icons.AutoMirrored.Rounded.Notes, quiet = true) { close(); host.showLog() } }
        EpicRow("Force close", "Only when the game is stuck. Unsaved progress is lost.") { EpicButton("Close", icon = Icons.Rounded.PowerSettingsNew, quiet = true) { close(); host.forceClose() } }
    }

    private fun changed() {
        LauncherPreferences.loadPreferences(view.context)
        host.settingsChanged()
    }

    private companion object {
        const val RIGHT_SHIFT = 344
    }
}

package com.epicstudios.epicclient

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import net.kdt.pojavlaunch.BuildConfig
import net.kdt.pojavlaunch.CustomControlsActivity
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.prefs.LauncherPreferences

private enum class Section(val title: String, val icon: ImageVector) {
    Appearance("Appearance", Icons.Rounded.Palette),
    Game("Game", Icons.Rounded.SportsEsports),
    Controls("Controls", Icons.Rounded.TouchApp),
    Java("Java", Icons.Rounded.Coffee),
    Updates("Updates", Icons.Rounded.SystemUpdate),
    Privacy("Privacy", Icons.Rounded.Shield),
    GitHub("GitHub", Icons.Rounded.Code), // always the last one
}

@Composable
fun EpicSettingsScreen() {
    var section by remember { mutableStateOf(Section.Appearance) }
    Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.width(150.dp).fillMaxHeight().verticalScroll(rememberScrollState()).epicEnter(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Section.entries.forEach { EpicSideItem(it.title, it.icon, it == section) { section = it } }
        }
        key(section) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 14.dp).epicEnter(1), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (section) {
                    Section.Appearance -> Appearance()
                    Section.Game -> Game()
                    Section.Controls -> Controls()
                    Section.Java -> Java()
                    Section.Updates -> Updates()
                    Section.Privacy -> Privacy()
                    Section.GitHub -> GitHub()
                }
            }
        }
    }
}

@Composable
internal fun EpicSideItem(title: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().epicClickable(onClick = onClick).clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = color)
        Text(title, color = color, maxLines = 1, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun EpicRow(title: String, text: String? = null, content: @Composable RowScope.() -> Unit) {
    EpicCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                text?.let { Text(it, color = epicMuted(), style = MaterialTheme.typography.bodySmall) }
            }
            content()
        }
    }
}

@Composable
internal fun EpicSwitch(title: String, pref: EpicPref<Boolean>, text: String? = null, invert: Boolean = false, onChange: (Boolean) -> Unit = {}) = EpicRow(title, text) {
    Switch(pref.value != invert, {
        pref.value = it != invert
        EpicSound.play(if (it) EpicSound.Sound.On else EpicSound.Sound.Off)
        onChange(it)
    })
}

@Composable
internal fun EpicSlider(title: String, pref: EpicPref<Int>, range: IntRange, step: Int, unit: String, text: String? = null, onChange: (Int) -> Unit = {}) {
    var value by remember { mutableIntStateOf(pref.value) }
    EpicCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text("$value $unit", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
            text?.let { Text(it, color = epicMuted(), style = MaterialTheme.typography.bodySmall) }
            Slider(
                value.toFloat(), { value = (Math.round((it - range.first) / step) * step + range.first).coerceIn(range) },
                Modifier.height(34.dp), valueRange = range.first.toFloat()..range.last.toFloat(),
                onValueChangeFinished = { pref.value = value; onChange(value) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EpicColors() = EpicRow("Color") {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EPIC_ACCENTS.forEach { accent ->
            val selected = EpicPrefs.accent.value == accent.toArgb()
            Box(Modifier.size(32.dp).epicClickable { EpicPrefs.accent.value = accent.toArgb() }.clip(CircleShape).background(accent)
                .border(3.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape))
        }
    }
}

@Composable
private fun Appearance() {
    EpicColors()
    EpicSwitch("Dark theme", EpicPrefs.dark)
    EpicSwitch("Animations", EpicPrefs.animations)
    EpicSwitch("Sounds", EpicPrefs.sounds, "Clicks, page changes and the start of the game")
}

@Composable
private fun Game() {
    val context = epicActivity()
    val total = remember { Tools.getTotalDeviceMemory(context) }
    val free = remember { Tools.getFreeDeviceMemory(context) }
    EpicSlider("Memory for Minecraft", EpicPrefs.memory, 512..maxOf(1024, total * 3 / 4 / 128 * 128), 128, "MB", "Your phone has $total MB, $free MB free now. Too much makes Android close the game.")
    EpicSlider("Resolution", EpicPrefs.resolution, 25..100, 5, "%", "Lower is faster and less sharp")
    EpicCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Graphics", style = MaterialTheme.typography.titleSmall)
            EpicGraphicsChoice(EpicPrefs.graphics.value) { if (it != null) EpicPrefs.graphics.value = it }
            Text("Try another one when a version looks wrong or crashes. MobileGlues works for most.", color = epicMuted(), style = MaterialTheme.typography.bodySmall)
        }
    }
    EpicCard(Modifier.fillMaxWidth()) {
        OutlinedTextField(EpicPrefs.javaArgs.value, { EpicPrefs.javaArgs.value = it }, Modifier.fillMaxWidth().padding(14.dp), label = { Text("Java arguments") }, singleLine = true, shape = RoundedCornerShape(12.dp))
    }
}

@Composable
private fun Controls() {
    val activity = epicActivity()
    EpicRow("Touch buttons", "Move, resize, add and remove the buttons on the screen") {
        EpicButton("Edit", icon = Icons.Rounded.Edit) {
            LauncherPreferences.loadPreferences(activity)
            activity.startActivity(Intent(activity, CustomControlsActivity::class.java))
        }
    }
    EpicControlSettings {}
}

/** Also used by the menu in the game. */
@Composable
internal fun EpicControlSettings(onChange: () -> Unit) {
    EpicSlider("Button size", EpicPrefs.buttonSize, 50..200, 5, "%") { onChange() }
    EpicSlider("Button opacity", EpicPrefs.controlsOpacity, 10..100, 5, "%") { onChange() }
    EpicSlider("Camera and mouse speed", EpicPrefs.mouseSpeed, 25..300, 5, "%") { onChange() }
    EpicSwitch("Touch gestures", EpicPrefs.noGestures, "Tap to place, hold to break", invert = true) { onChange() }
    EpicSlider("Hold time to break blocks", EpicPrefs.longPress, 100..1000, 10, "ms") { onChange() }
    EpicSwitch("Aim by moving the phone", EpicPrefs.gyro, "Uses the gyroscope") { onChange() }
    if (EpicPrefs.gyro.value) {
        EpicSlider("Gyroscope speed", EpicPrefs.gyroSpeed, 25..300, 5, "%") { onChange() }
        EpicSwitch("Invert left and right", EpicPrefs.gyroInvertX) { onChange() }
        EpicSwitch("Invert up and down", EpicPrefs.gyroInvertY) { onChange() }
    }
}

@Composable
private fun Java() {
    var installed by remember { mutableStateOf(EpicRuntimes.installed()) }
    Text("Minecraft runs on Java. Epic Client downloads the right one the first time you need it.", color = epicMuted())
    if (installed.isEmpty()) Text("Nothing downloaded yet.", color = epicMuted())
    installed.forEach { major ->
        EpicRow("Java $major", mapOf(8 to "Minecraft 1.7.10 to 1.16.5", 17 to "Minecraft 1.17 to 1.20.4", 21 to "Minecraft 1.20.5 to 1.21.11", 25 to "Minecraft 26.1 and newer")[major]) {
            EpicButton("Remove", icon = Icons.Rounded.Delete, quiet = true) {
                EpicRuntimes.remove(major)
                installed = EpicRuntimes.installed()
            }
        }
    }
}

@Composable
private fun Updates() {
    val activity = epicActivity()
    val update by EpicUpdates.available.collectAsState()
    var state by remember { mutableStateOf<Boolean?>(null) }
    var round by remember { mutableIntStateOf(0) }
    LaunchedEffect(round) { state = null; state = EpicUpdates.check() }
    val new = update
    EpicRow(
        "Epic Client ${BuildConfig.VERSION_NAME}",
        when { new != null -> "Version ${new.version} is ready"; state == null -> "Looking for updates"; state == true -> "You have the newest version"; else -> "No connection to the internet" }
    ) {
        if (new != null) EpicButton("Update", icon = Icons.Rounded.SystemUpdate) { EpicWork.run(activity.scope, "Downloading Epic Client ${new.version}") { EpicUpdates.install(activity, new) } }
        else EpicButton("Check again", icon = Icons.Rounded.Refresh, quiet = true) { round++ }
    }
}

@Composable
private fun Privacy() {
    EpicRow("Anti-cheat activity sharing", "Helps to catch cheaters. It is always on.") { Text("Always on", color = epicMuted(), style = MaterialTheme.typography.labelLarge) }
    EpicCard(Modifier.fillMaxWidth()) { Box(Modifier.padding(14.dp)) { EpicSharing.NoticeList() } }
}

internal fun openWeb(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }.onFailure { EpicWork.show("There is no browser to open $url") }
}

private class Part(val name: String, val by: String, val license: String, val url: String)

/** What the app is made of. The licenses ask for these names and notices to stay with the app. */
private val PARTS = listOf(
    Part("Amethyst for Android", "Angel Aura Amethyst Team and contributors", "LGPL-3.0", "https://github.com/AngelAuraMC/Amethyst-Android"),
    Part("PojavLauncher", "artDev, SerpentSpirale, khanhduytran0 and contributors", "LGPL-3.0", "https://github.com/PojavLauncherTeam/PojavLauncher"),
    Part("Boardwalk", "zhuowei", "Apache-2.0", "https://github.com/zhuowei/Boardwalk"),
    Part("OpenJDK (downloaded when needed)", "Oracle and contributors", "GPL-2.0 with Classpath Exception", "https://github.com/AngelAuraMC/angelauramc-openjdk-build"),
    Part("LWJGL", "LWJGL contributors", "BSD-3-Clause", "https://github.com/LWJGL/lwjgl3"),
    Part("MobileGlues", "MobileGL-Dev", "LGPL-2.1", "https://github.com/MobileGL-Dev/MobileGlues"),
    Part("GL4ES and Krypton Wrapper", "ptitSeb, BZLZHH and contributors", "MIT", "https://github.com/BZLZHH/NG-GL4ES"),
    Part("Mesa (Zink)", "Mesa contributors", "MIT", "https://gitlab.freedesktop.org/mesa/mesa"),
    Part("ANGLE", "The ANGLE Project Authors", "BSD-3-Clause", "https://chromium.googlesource.com/angle/angle"),
    Part("SDL 3", "Sam Lantinga and contributors", "Zlib", "https://github.com/libsdl-org/SDL"),
    Part("OpenAL Soft", "Chris Robinson and contributors", "GPL-2.0", "https://github.com/kcat/openal-soft"),
    Part("bhook", "ByteDance", "MIT", "https://github.com/bytedance/bhook"),
    Part("Commons Codec, XZ for Java, Gson, JNA, Android Jetpack", "Their authors", "Apache-2.0 and public domain", "https://github.com/AngelAuraMC/Amethyst-Android#credits--third-party-components-and-their-licenses-if-available"),
    Part("ExtendedView, gamepad remapper, virtual joystick", "Mathias Boulay, controlwear", "See source", "https://github.com/Mathias-Boulay"),
    Part("CheckerboardDrawable, portrait-sdp, portrait-ssp", "duanhong169, Intuit, PojavLauncherTeam", "Apache-2.0 and MIT", "https://github.com/PojavLauncherTeam"),
    Part("Plus Jakarta Sans and Space Grotesk", "Their font project authors", "SIL OFL 1.1", "https://openfontlicense.org"),
    Part("Material Icons", "Google", "Apache-2.0", "https://github.com/google/material-design-icons"),
)

@Composable
private fun GitHub() {
    val activity = epicActivity()
    var license by remember { mutableStateOf<Pair<String, String>?>(null) }
    fun show(title: String, asset: String) {
        license = title to activity.assets.open("epic/licenses/$asset").use { it.readBytes().decodeToString() }
    }
    EpicRow("Epic Client on GitHub", "The source code of this app, under the GNU LGPL version 3") {
        EpicButton("Open GitHub", icon = Icons.Rounded.OpenInNew) { openWeb(activity, "https://github.com/EpicLegendOP-1/EpicLauncher/tree/main/android") }
    }
    Text(
        "Epic Client for Android is made by Epic Studios. It is a modified version of Amethyst for Android, changed in December 2026. " +
                "It comes without any warranty. Not affiliated with Mojang or Microsoft.",
        color = epicMuted(), style = MaterialTheme.typography.bodySmall
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        EpicButton("LGPL-3.0", quiet = true) { show("GNU LGPL version 3", "lgpl-3.0.txt") }
        EpicButton("GPL-3.0", quiet = true) { show("GNU GPL version 3", "gpl-3.0.txt") }
        EpicButton("Other notices", quiet = true) { show("Other notices", "notices.txt") }
    }
    Text("Made with", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall)
    PARTS.forEach { part ->
        EpicCard(Modifier.fillMaxWidth(), onClick = { openWeb(activity, part.url) }) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(part.name, style = MaterialTheme.typography.titleSmall)
                    Text(part.by, color = epicMuted(), style = MaterialTheme.typography.bodySmall)
                }
                EpicBadge(part.license)
            }
        }
    }
    license?.let { (title, text) ->
        AlertDialog(
            onDismissRequest = { license = null },
            confirmButton = { TextButton({ license = null }) { Text("Close") } },
            title = { Text(title) },
            text = { Text(text, Modifier.verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall) }
        )
    }
}

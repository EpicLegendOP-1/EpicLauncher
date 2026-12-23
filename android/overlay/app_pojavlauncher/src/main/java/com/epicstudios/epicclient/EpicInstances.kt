package com.epicstudios.epicclient

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.kdt.pojavlaunch.Tools

@Composable
fun EpicInstancesScreen() {
    val activity = epicActivity()
    val instances by EpicGame.instances.collectAsState()
    LazyVerticalGrid(
        modifier = Modifier.fillMaxSize(),
        columns = GridCells.Adaptive(260.dp),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().epicEnter(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (instances.isEmpty()) "An instance is one Minecraft version with its own mods and worlds." else if (instances.size == 1) "1 instance" else "${instances.size} instances",
                    Modifier.weight(1f), color = epicMuted(), style = MaterialTheme.typography.bodyMedium
                )
                EpicButton("New instance", icon = Icons.Rounded.Add) { EpicNav.open(EpicScreen.NewInstance) }
            }
        }
        itemsIndexed(instances, key = { _, it -> it.key }) { index, instance ->
            EpicCard(Modifier.animateItem().epicEnter(index + 1), onClick = { EpicNav.open(EpicScreen.Instance(instance.key)) }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EpicInstanceIcon(instance, Modifier.size(46.dp))
                    Column(Modifier.weight(1f)) {
                        Text(instance.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                        Text(instance.summary, color = epicMuted(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                    }
                    EpicButton("Play", icon = Icons.Rounded.PlayArrow) { activity.play(instance) }
                }
            }
        }
    }
}

@Composable
fun EpicInstanceScreen(key: String) {
    val activity = epicActivity()
    val instances by EpicGame.instances.collectAsState()
    val instance = instances.find { it.key == key } ?: return
    var rename by remember { mutableStateOf<String?>(null) }
    var delete by remember { mutableStateOf(false) }

    Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.width(250.dp).fillMaxHeight().verticalScroll(rememberScrollState()).epicEnter(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EpicCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        EpicInstanceIcon(instance, Modifier.size(50.dp))
                        Column {
                            Text(instance.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                            Text(instance.summary, color = epicMuted(), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    EpicButton("Play", Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayArrow, large = true) { activity.play(instance) }
                }
            }
            EpicButton("Open folder", Modifier.fillMaxWidth(), icon = Icons.Rounded.FolderOpen, quiet = true) { Tools.openPath(activity, instance.dir, false) }
            EpicButton("Rename", Modifier.fillMaxWidth(), icon = Icons.Rounded.Edit, quiet = true) { rename = instance.name }
            EpicButton("Delete", Modifier.fillMaxWidth(), icon = Icons.Rounded.Delete, quiet = true) { delete = true }
            Text("Graphics", style = MaterialTheme.typography.titleSmall)
            EpicGraphicsChoice(EpicGame.profile(instance)?.pojavRendererName, allowDefault = true) { choice ->
                EpicGame.configure(instance) { it.pojavRendererName = choice }
            }
        }
        EpicModList(instance, Modifier.weight(1f).epicEnter(1))
    }

    rename?.let { text ->
        AlertDialog(
            onDismissRequest = { rename = null },
            title = { Text("Rename instance") },
            text = { OutlinedTextField(text, { rename = it.take(40) }, singleLine = true) },
            confirmButton = { TextButton({ if (text.isNotBlank()) EpicGame.rename(instance, text.trim()); rename = null }) { Text("Save") } },
            dismissButton = { TextButton({ rename = null }) { Text("Cancel") } }
        )
    }
    if (delete) AlertDialog(
        onDismissRequest = { delete = false },
        title = { Text("Delete ${instance.name}?") },
        text = { Text("Its worlds, mods and screenshots are deleted too. This can't be undone.") },
        confirmButton = {
            TextButton({
                delete = false
                EpicNav.back()
                EpicWork.run(activity.scope, "Deleting ${instance.name}") { withContext(Dispatchers.IO) { EpicGame.delete(instance) } }
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton({ delete = false }) { Text("Cancel") } }
    )
}

/** The graphics layers this phone can use. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EpicGraphicsChoice(current: String?, allowDefault: Boolean = false, onChoose: (String?) -> Unit) {
    val context = LocalContext.current
    val list = remember { Tools.getCompatibleRenderers(context).run { rendererIds.zip(rendererDisplayNames.toList()) }.also { Tools.releaseRenderersCache() } }
    val names = mapOf("opengles_mobileglues" to "MobileGlues", "opengles2" to "Krypton", "opengles3_desktopgl_zink_kopper" to "Zink (Vulkan)", "vulkan_zink" to "Zink (old)", "opengles3_ltw" to "LTW")
    var selected by remember(current) { mutableStateOf(current) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (allowDefault) EpicChip("Same as Settings", selected == null, { selected = null; onChoose(null) })
        for ((id, name) in list) EpicChip(names[id] ?: name, selected == id, { selected = id; onChoose(id) })
    }
}

/** The in-game mods page: the mods of the instance that is picked at the top. */
@Composable
fun EpicModsScreen() {
    val instances by EpicGame.instances.collectAsState()
    val current by EpicGame.current.collectAsState()
    val instance = current
    if (instance == null) {
        EmptyPage("In-game mods show up here once you have an instance.")
        return
    }
    Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()).epicEnter(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            instances.forEach { item -> EpicChip(item.name, item.key == instance.key, { EpicGame.select(item) }) }
        }
        EpicModList(instance, Modifier.weight(1f))
    }
}

@Composable
internal fun EmptyPage(text: String) {
    Column(Modifier.fillMaxSize().epicEnter(), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Text(text, color = epicMuted(), style = MaterialTheme.typography.bodyLarge)
        EpicButton("New instance", icon = Icons.Rounded.Add, large = true) { EpicNav.open(EpicScreen.NewInstance) }
    }
}

@Composable
private fun EpicModList(instance: EpicInstance, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val mods by produceState<List<EpicMods.Mod>?>(null, instance.key) { value = withContext(Dispatchers.IO) { EpicMods.list(instance) } }
    val recommended = instance.loader.runsFabricMods && remember(instance) { EpicMods.isRecommended(instance.minecraft, context) }
    var on by remember(instance) { mutableStateOf(EpicMods.isModOn(instance)) }
    val own = rememberOwnMods()
    LazyColumn(modifier.fillMaxHeight(), contentPadding = PaddingValues(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            EpicCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.RocketLaunch, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text(if (!recommended) "Without the Epic Client mods" else if (on) "Epic Client is in this instance" else "Epic Client is off in this instance", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (recommended) "Switch its mods on and off here, or in the game from the settings icon at the top middle."
                            else "They need Fabric and a Minecraft version marked Recommended.",
                            color = epicMuted(), style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (recommended) Switch(on, {
                        on = it
                        EpicMods.setModOn(instance, it)
                        EpicSound.play(if (it) EpicSound.Sound.On else EpicSound.Sound.Off)
                    })
                }
            }
        }
        item {
            EpicSection("Mods you added") {
                if (instance.loader != EpicLoader.Vanilla) EpicButton("Get mods", icon = Icons.Rounded.Explore, quiet = true) {
                    EpicGame.select(instance)
                    EpicNav.open(EpicPage.Discover)
                }
            }
        }
        val list = mods
        if (list != null && list.isEmpty()) item {
            Text(if (recommended) "None yet. Epic Client also adds a few that make the game faster the first time you play." else "None yet.", color = epicMuted())
        }
        items(list.orEmpty(), key = { it.key }) { EpicModRow(it) {} }
        if (own != null && recommended && on) {
            item { EpicOwnModsHeader(own) }
            items(own.rows) { EpicOwnModsRow(own, it) }
        }
    }
}

/** One installed mod with its switch. */
@Composable
internal fun EpicModRow(mod: EpicMods.Mod, onChanged: () -> Unit) {
    var state by remember(mod) { mutableStateOf(mod) }
    EpicCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 14.dp, end = 10.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(mod.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                mod.version?.let { Text(it, color = epicMuted(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall) }
            }
            Switch(state.enabled, { on ->
                EpicSound.play(if (on) EpicSound.Sound.On else EpicSound.Sound.Off)
                EpicMods.setEnabled(state, on)?.let {
                    state = it
                    onChanged()
                }
            })
        }
    }
}

private enum class VersionFilter(val title: String) { Recommended("Recommended"), Releases("All releases"), Snapshots("Snapshots") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EpicNewInstanceScreen() {
    val activity = epicActivity()
    var name by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(VersionFilter.Recommended) }
    val recommended = remember { EpicMods.recommendedVersions(activity) }
    var version by remember { mutableStateOf(recommended.first()) }
    var loader by remember { mutableStateOf(EpicLoader.fabricFor(version) ?: EpicLoader.Vanilla) }
    val versions by produceState<List<EpicVersion>?>(null) { value = withContext(Dispatchers.IO) { EpicGame.versions() } }
    val loaders = remember(version) { EpicLoader.choices(version) }
    fun choose(id: String) {
        version = id
        if (loader !in EpicLoader.choices(id)) loader = EpicLoader.choices(id).first()
    }

    Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f).epicEnter(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VersionFilter.entries.forEach { EpicChip(it.title, it == filter, { filter = it }) }
            }
            val shown = when (filter) {
                VersionFilter.Recommended -> recommended
                VersionFilter.Releases -> versions.orEmpty().filter { it.release }.map { it.id }
                VersionFilter.Snapshots -> versions.orEmpty().filter { !it.release }.map { it.id }
            }
            if (shown.isEmpty()) Text(if (versions == null) "Loading the versions" else "Connect to the internet to see these versions.", color = epicMuted())
            LazyVerticalGrid(
                GridCells.Adaptive(118.dp), Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(shown, key = { _, it -> it }) { index, id ->
                    EpicCard(Modifier.epicEnter(index), selected = id == version, onClick = { choose(id) }) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Text(id, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                            if (id in recommended) Text("Epic Client", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                            else Text("Minecraft", color = epicMuted(), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        EpicCard(Modifier.width(270.dp).fillMaxHeight().epicEnter(1)) {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp),
                        label = { Text("Name") }, placeholder = { Text("Minecraft $version") }
                    )
                    Text("Mod loader", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        loaders.forEach { EpicChip(it.title, it == loader, { loader = it }) }
                    }
                    val full = version in recommended && loader.runsFabricMods
                    Text(
                        when {
                            full -> "Comes with the Epic Client mods, the HUD editor and faster FPS."
                            loader == EpicLoader.Vanilla -> "Plain Minecraft without mods."
                            loader.runsFabricMods -> "Epic Client's mods menu needs a version marked Recommended. Other mods work."
                            else -> "For ${loader.title} mods. The Epic Client mods need Fabric."
                        },
                        color = if (full) MaterialTheme.colorScheme.primary else epicMuted(), style = MaterialTheme.typography.bodySmall
                    )
                }
                EpicButton("Create", Modifier.fillMaxWidth(), icon = Icons.Rounded.Add, large = true) {
                    val title = name.trim().ifEmpty { "Minecraft $version" }
                    EpicWork.run(activity.scope, "Creating $title") {
                        EpicGame.create(activity, title, version, loader)
                        EpicNav.open(EpicPage.Home)
                    }
                }
            }
        }
    }
}

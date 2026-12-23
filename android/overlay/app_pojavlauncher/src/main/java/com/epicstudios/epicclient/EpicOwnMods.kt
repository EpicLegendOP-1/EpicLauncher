package com.epicstudios.epicclient

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

/**
 * Epic Client's own mods (FPS, keystrokes, zoom...) with their switches. The in-game mod writes the list and reads the
 * switches once a second, or at the next start when no game is running. Before the first game the list comes with the app.
 */
object EpicOwnMods {
    data class Item(val id: String, val name: String, val text: String, val category: String, val on: Boolean)

    /** The in-game mod gets this path through EPIC_MODS_FILE. */
    @JvmStatic
    val file: File get() = File(EpicMods.bridgeFile.parentFile, "mods.json")
    private val switches: File get() = File(file.path + ".switch")

    fun load(context: Context): List<Item> {
        val text = runCatching { file.readText() }.getOrNull() ?: context.assets.open("epic/mods.json").use { it.readBytes().decodeToString() }
        val waiting = waiting()
        return JSONArray(text).objects().map {
            val id = it.getString("id")
            Item(id, it.getString("name"), it.getString("text"), it.getString("category"), waiting[id] ?: it.getBoolean("on"))
        }
    }

    private fun waiting(): Map<String, Boolean> = runCatching {
        switches.readLines().map { it.split(' ') }.filter { it.size == 2 }.associate { it[0] to (it[1] == "on") }
    }.getOrDefault(emptyMap())

    @Synchronized
    fun switch(id: String, on: Boolean) {
        try {
            val temp = File(switches.path + ".tmp")
            temp.writeText((waiting() + (id to on)).entries.joinToString("\n") { "${it.key} ${if (it.value) "on" else "off"}" })
            temp.renameTo(switches)
        } catch (e: Exception) {
            Log.w("EpicOwnMods", "Could not switch $id", e)
        }
    }
}

internal class EpicOwnModsState(val items: List<EpicOwnMods.Item>) {
    val categories = items.groupBy { it.category }.entries.sortedByDescending { it.value.size }.map { it.key }
    var category by mutableStateOf(categories.firstOrNull())
    val on = mutableStateMapOf<String, Boolean>().apply { items.forEach { put(it.id, it.on) } }
    val rows get() = items.filter { it.category == category }.chunked(2)
}

@Composable
internal fun rememberOwnMods(): EpicOwnModsState? {
    val context = LocalContext.current
    val state by produceState<EpicOwnModsState?>(null) { value = withContext(Dispatchers.IO) { EpicOwnModsState(EpicOwnMods.load(context)) } }
    return state
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EpicOwnModsHeader(state: EpicOwnModsState) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Epic Client mods", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text("${state.on.values.count { it }} of ${state.items.size} on", color = epicMuted(), style = MaterialTheme.typography.bodySmall)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.categories.forEach { EpicChip(it, it == state.category, { state.category = it }) }
    }
}

/** Two mods next to each other. */
@Composable
internal fun EpicOwnModsRow(state: EpicOwnModsState, row: List<EpicOwnMods.Item>) = Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    for (item in row) EpicCard(Modifier.weight(1f).fillMaxHeight()) {
        Row(Modifier.fillMaxHeight().padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Text(item.text, color = epicMuted(), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
            Switch(state.on[item.id] == true, {
                state.on[item.id] = it
                EpicOwnMods.switch(item.id, it)
                EpicSound.play(if (it) EpicSound.Sound.On else EpicSound.Sound.Off)
            })
        }
    }
    if (row.size == 1) Spacer(Modifier.weight(1f))
}

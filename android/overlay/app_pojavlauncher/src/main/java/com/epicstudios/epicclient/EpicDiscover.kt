package com.epicstudios.epicclient

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private fun short(count: Long) = when {
    count >= 1_000_000 -> "%.1fM".format(count / 1e6)
    count >= 1_000 -> "${count / 1000}K"
    else -> "$count"
}

@Composable
fun EpicDiscoverScreen() {
    val activity = epicActivity()
    val current by EpicGame.current.collectAsState()
    var kind by remember { mutableStateOf(EpicModrinth.Kind.Mods) }
    var text by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<EpicModrinth.Project>>(emptyList()) }
    var state by remember { mutableStateOf("Loading") }
    var more by remember { mutableStateOf(true) }
    var page by remember { mutableIntStateOf(0) }
    val added = remember { mutableStateListOf<String>() }
    var have by remember { mutableStateOf(EpicModrinth.Have()) }
    val grid = rememberLazyGridState()

    LaunchedEffect(kind, text, current?.key) {
        if (text.isNotEmpty()) delay(350) // wait until the player stops typing
        state = "Loading"
        added.clear()
        try {
            results = withContext(Dispatchers.IO) { EpicModrinth.search(text.trim(), kind, current, 0) }
            page = 0
            more = results.size == 30
            state = if (results.isEmpty()) "Nothing found" else ""
            grid.scrollToItem(0)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            results = emptyList()
            state = EpicWork.readable(e)
        }
    }
    LaunchedEffect(kind, current?.key) {
        have = EpicModrinth.Have()
        val instance = current ?: return@LaunchedEffect
        have = withContext(Dispatchers.IO) { EpicModrinth.installed(instance, kind) }
    }
    val atEnd by remember { derivedStateOf { (grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= results.size - 6 } }
    LaunchedEffect(atEnd, results.size) {
        if (!atEnd || !more || results.isEmpty()) return@LaunchedEffect
        more = false
        runCatching { withContext(Dispatchers.IO) { EpicModrinth.search(text.trim(), kind, current, (page + 1) * 30) } }.onSuccess { next ->
            page++
            results = (results + next).distinctBy { it.id }
            more = next.size == 30
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().epicEnter(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                text, { text = it }, Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(14.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, placeholder = { Text("Search ${kind.title.lowercase()}") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EpicModrinth.Kind.entries.forEach { EpicChip(it.title, it == kind, { kind = it }) }
            }
        }
        val instance = current
        Text(
            when {
                kind == EpicModrinth.Kind.Modpacks -> "A modpack becomes a new instance"
                instance == null -> "Make an instance first, then you can add ${kind.title.lowercase()}"
                kind == EpicModrinth.Kind.Mods && instance.loader == EpicLoader.Vanilla -> "${instance.name} has no mod loader, so it can't use mods. Pick or make another instance."
                else -> "For ${instance.name}, ${instance.summary}"
            }, color = epicMuted(), style = MaterialTheme.typography.bodySmall
        )
        if (state.isNotEmpty()) Text(state, color = epicMuted())
        LazyVerticalGrid(
            GridCells.Adaptive(290.dp), Modifier.weight(1f), grid, PaddingValues(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(results, key = { it.id }) { project ->
                EpicCard {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), Alignment.Center) {
                            EpicPicture(project.icon, 96, Modifier.fillMaxSize()) { Icon(Icons.Rounded.Extension, null, tint = epicMuted()) }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(project.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                            Text(project.text, color = epicMuted(), maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                            Text("${short(project.downloads)} downloads · ${project.author}", color = epicMuted(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                        val there = project.id in added || project in have
                        val usable = kind == EpicModrinth.Kind.Modpacks || (instance != null && (kind != EpicModrinth.Kind.Mods || instance.loader != EpicLoader.Vanilla))
                        EpicButton(if (there) "Added" else "Add", icon = if (there) Icons.Rounded.Check else Icons.Rounded.Download, quiet = there, enabled = usable && !there) {
                            EpicWork.run(activity.scope, "Adding ${project.title}") {
                                if (kind == EpicModrinth.Kind.Modpacks) {
                                    EpicModrinth.installPack(activity, project)
                                    EpicNav.open(EpicPage.Home)
                                } else have = withContext(Dispatchers.IO) {
                                    EpicModrinth.install(project, kind, instance!!)
                                    EpicModrinth.installed(instance, kind)
                                }
                                added += project.id
                            }
                        }
                    }
                }
            }
        }
    }
}

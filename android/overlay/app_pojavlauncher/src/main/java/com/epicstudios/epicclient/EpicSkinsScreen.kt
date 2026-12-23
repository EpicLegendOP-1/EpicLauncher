package com.epicstudios.epicclient

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.provider.OpenableColumns

@Composable
fun EpicSkinsScreen() {
    val activity = epicActivity()
    val account by EpicGame.account.collectAsState()
    var refresh by remember { mutableIntStateOf(0) }
    val worn = rememberSkin(account, refresh)
    var saved by remember { mutableStateOf(EpicSkins.saved(activity)) }
    var selected by remember { mutableStateOf<String?>(null) }
    val pick = saved.find { it.id == selected }
    val shown = remember(pick, worn) { pick?.let { runCatching { EpicSkin(EpicSkins.decode(it.file.readBytes()), it.slim) }.getOrNull() } ?: worn }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) runCatching {
            val name = activity.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Skin"
            val bytes = activity.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            EpicSkins.add(activity, bytes, name.substringBeforeLast('.').take(40))
            saved = EpicSkins.saved(activity)
            selected = saved.first().id
            EpicSound.play(EpicSound.Sound.Success)
        }.onFailure { EpicWork.show(it.message) }
    }

    Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        EpicCard(Modifier.width(230.dp).fillMaxHeight().epicEnter()) {
            Column(Modifier.fillMaxSize().padding(12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                EpicPlayerModel(shown, Modifier.weight(1f).fillMaxWidth())
                Text(pick?.name ?: account?.username ?: "No account", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Text(if (pick == null) "Your skin now. Drag to turn." else if (pick.slim) "Slim arms" else "Wide arms", color = epicMuted(), style = MaterialTheme.typography.bodySmall)
            }
        }
        LazyVerticalGrid(
            GridCells.Adaptive(130.dp), Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.epicEnter(1), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EpicSection("Saved skins") { EpicButton("Add skin", icon = Icons.Rounded.Add) { open.launch("image/png") } }
                    if (pick != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EpicButton("Use this skin", icon = Icons.Rounded.Check, enabled = account?.isMicrosoft == true) {
                            EpicWork.run(activity.scope, "Changing your skin") {
                                val token = EpicGame.freshAccount(activity)!!.accessToken
                                withContext(Dispatchers.IO) { EpicSkins.wear(token, pick) }
                                selected = null
                                refresh++
                            }
                        }
                        EpicButton(if (pick.slim) "Slim arms" else "Wide arms", icon = Icons.Rounded.SwapHoriz, quiet = true) {
                            EpicSkins.update(activity, pick.copy(slim = !pick.slim))
                            saved = EpicSkins.saved(activity)
                        }
                        EpicButton("Delete", icon = Icons.Rounded.Delete, quiet = true) {
                            EpicSkins.remove(activity, pick)
                            selected = null
                            saved = EpicSkins.saved(activity)
                        }
                    }
                    if (account?.isMicrosoft != true) Text(
                        "You can look at skins here. Minecraft keeps skins on Microsoft accounts, so a local account can't wear one on servers.",
                        color = epicMuted(), style = MaterialTheme.typography.bodySmall
                    )
                    if (saved.isEmpty()) Text("No saved skins yet. Add a 64x64 skin picture (.png) from your phone.", color = epicMuted())
                }
            }
            itemsIndexed(saved, key = { _, it -> it.id }) { index, item ->
                val skin = remember(item) { runCatching { EpicSkin(EpicSkins.decode(item.file.readBytes()), item.slim) }.getOrDefault(EpicSkins.default) }
                EpicCard(Modifier.epicEnter(index + 2), selected = item.id == selected, onClick = { selected = if (selected == item.id) null else item.id }) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                        EpicPlayerModel(skin, Modifier.height(110.dp).fillMaxWidth())
                        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

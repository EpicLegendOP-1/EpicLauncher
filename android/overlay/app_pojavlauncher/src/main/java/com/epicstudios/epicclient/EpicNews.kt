package com.epicstudios.epicclient

import android.content.Context
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import net.kdt.pojavlaunch.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Epic Client's news.json and Minecraft's patch notes, the same as src/main/news.js on PC. */
object EpicNewsFeed {
    data class Item(val title: String, val text: String, val date: String, val tag: String, val image: String? = null)

    private const val EPIC = "https://raw.githubusercontent.com/EpicLegendOP-1/EpicLauncher/main/news.json"
    private const val MOJANG = "https://launchercontent.mojang.com"
    private const val MAX_AGE = 10 * 60 * 1000L

    private val _items = MutableStateFlow<List<Item>>(emptyList())
    val items = _items.asStateFlow()
    private var loadedAt = 0L

    private fun epic(): List<Item> = EpicNet.json(EPIC).getJSONArray("items").objects().take(8).map {
        Item(it.getString("title"), it.optString("text"), it.optString("date"), it.optString("version").ifEmpty { null }?.let { v -> "v$v" } ?: "Epic Client")
    }

    private fun minecraft(): List<Item> = EpicNet.json("$MOJANG/v2/javaPatchNotes.json").getJSONArray("entries").objects()
        .filter { it.optString("type") == "release" }.take(4).map {
            val text = it.optString("shortText").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
            Item(it.getString("title"), text, it.optString("date"), "Minecraft ${it.optString("version")}", it.optJSONObject("image")?.optString("url")?.let { url -> MOJANG + url })
        }

    private fun read(text: String): List<Item> = JSONArray(text).objects().map {
        Item(it.getString("title"), it.getString("text"), it.getString("date"), it.getString("tag"), it.optString("image").ifEmpty { null })
    }

    private fun write(items: List<Item>): String = JSONArray(items.map {
        JSONObject().put("title", it.title).put("text", it.text).put("date", it.date).put("tag", it.tag).put("image", it.image.orEmpty())
    }).toString()

    /** Shows the saved news right away, then the new ones when there is a connection. */
    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        if (System.currentTimeMillis() - loadedAt < MAX_AGE) return@withContext
        val saved = File(context.cacheDir, "epic-news.json")
        if (_items.value.isEmpty() && saved.isFile) runCatching { _items.value = read(saved.readText()) }
        val (ours, notes) = coroutineScope {
            val epic = async { load(::epic) }
            val notes = async { load(::minecraft) }
            epic.await() to notes.await()
        }
        if (ours != null) loadedAt = System.currentTimeMillis()
        // both use ISO dates in UTC, so they sort as text
        val merged = (ours.orEmpty() + notes.orEmpty()).sortedByDescending { it.date }
        if (merged.isNotEmpty() && (ours != null || _items.value.isEmpty())) {
            _items.value = merged
            runCatching { saved.writeText(write(merged)) }
        }
    }

    private fun load(from: () -> List<Item>): List<Item>? = runCatching(from).onFailure { Log.w("EpicNews", "Could not load the news", it) }.getOrNull()
}

private fun shortDate(date: String): String = runCatching {
    val parsed: Date = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(date)!!
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(parsed)
}.getOrDefault("")

/** The news, loaded once the caller is on screen. */
@Composable
internal fun rememberEpicNews(): List<EpicNewsFeed.Item> {
    val context = LocalContext.current
    LaunchedEffect(Unit) { EpicNewsFeed.refresh(context) }
    val items by EpicNewsFeed.items.collectAsState()
    return items
}

@Composable
private fun NewsPicture(item: EpicNewsFeed.Item, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier.background(Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), EpicOrange.copy(alpha = 0.4f)))),
        contentAlignment = Alignment.Center
    ) {
        if (item.image != null) {
            EpicPicture(item.image, 480, Modifier.fillMaxSize())
        } else {
            Image(modifier = Modifier.size(46.dp), painter = painterResource(R.drawable.epic_logo), contentDescription = null)
        }
    }
}

@Composable
internal fun EpicNewsCard(item: EpicNewsFeed.Item, modifier: Modifier = Modifier, onClick: () -> Unit) {
    EpicCard(modifier = modifier, onClick = onClick) {
        Column {
            NewsPicture(item, Modifier.fillMaxWidth().height(84.dp))
            Column(modifier = Modifier.padding(all = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    EpicBadge(item.tag, color = if (item.image != null) EpicOrange else MaterialTheme.colorScheme.primary)
                    Text(shortDate(item.date), color = epicMuted(), maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }
                Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(item.text, color = epicMuted(), minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The whole text of one news item. */
@Composable
internal fun EpicNewsDialog(item: EpicNewsFeed.Item, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        EpicCard(modifier = Modifier.fillMaxWidth(0.62f).padding(vertical = 20.dp)) {
            Column(modifier = Modifier.padding(all = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    EpicBadge(item.tag)
                    Text(shortDate(item.date), color = epicMuted(), style = MaterialTheme.typography.labelSmall)
                }
                Text(item.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(item.text, style = MaterialTheme.typography.bodyMedium)
                }
                EpicButton(text = "Close", modifier = Modifier.align(Alignment.End), quiet = true, onClick = onDismiss)
            }
        }
    }
}

@Composable
fun EpicNewsScreen() {
    val news = rememberEpicNews()
    var open by remember { mutableStateOf<EpicNewsFeed.Item?>(null) }
    Box(modifier = Modifier.fillMaxSize()) {
        if (news.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text("Loading the news", color = epicMuted(), textAlign = TextAlign.Center)
            }
        }
        LazyVerticalGrid(
            modifier = Modifier.fillMaxSize(),
            columns = GridCells.Adaptive(220.dp),
            contentPadding = PaddingValues(all = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(news) { index, item ->
                EpicNewsCard(item, Modifier.epicEnter(index)) {
                    EpicSound.play(EpicSound.Sound.Page)
                    open = item
                }
            }
        }
    }
    open?.let { EpicNewsDialog(it) { open = null } }
}

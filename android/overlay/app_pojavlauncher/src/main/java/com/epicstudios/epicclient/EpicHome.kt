package com.epicstudios.epicclient

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.kdt.pojavlaunch.R
import java.util.Calendar

/** Starts an instance, or asks for an account first. */
internal fun EpicActivity.play(instance: EpicInstance) {
    if (EpicGame.account.value == null) {
        EpicNav.open(EpicScreen.Accounts)
        return
    }
    EpicSound.play(EpicSound.Sound.Launch)
    EpicWork.run(scope, "Starting ${instance.name}", starting = true) {
        EpicSharing.checkBan(this)
        EpicGame.launch(this, instance) { text, progress -> EpicWork.status(text, progress) }
    }
}

@Composable
internal fun epicActivity() = LocalActivity.current as EpicActivity

@Composable
fun EpicHomeScreen() {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 560.dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeList(Modifier.weight(1f))
            if (wide) Player(Modifier.width(170.dp))
        }
    }
}

@Composable
private fun HomeList(modifier: Modifier) {
    val activity = epicActivity()
    val instances by EpicGame.instances.collectAsState()
    val current by EpicGame.current.collectAsState()
    val others = instances.filter { it.key != current?.key }.take(3)
    val news = rememberEpicNews()
    var open by remember { mutableStateOf<EpicNewsFeed.Item?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxHeight(),
        contentPadding = PaddingValues(start = 14.dp, top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Hero(current) { activity.play(it) } }
        if (others.isNotEmpty()) {
            item {
                EpicSection("Jump back in", Modifier.epicEnter(1)) {
                    EpicButton("New instance", icon = Icons.Rounded.Add, quiet = true) { EpicNav.open(EpicScreen.NewInstance) }
                }
            }
            itemsIndexed(others, key = { _, it -> it.key }) { index, instance ->
                InstanceRow(instance, Modifier.animateItem().epicEnter(index + 2)) { activity.play(instance) }
            }
        }
        if (news.isNotEmpty()) {
            item {
                EpicSection("News", Modifier.epicEnter(3)) { EpicButton("See all", quiet = true) { EpicNav.open(EpicPage.News) } }
            }
            item {
                LazyRow(Modifier.epicEnter(4), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(news.take(6)) { _, item ->
                        EpicNewsCard(item, Modifier.width(220.dp)) {
                            EpicSound.play(EpicSound.Sound.Page)
                            open = item
                        }
                    }
                }
            }
        }
    }
    open?.let { EpicNewsDialog(it) { open = null } }
}

@Composable
private fun Hero(current: EpicInstance?, onPlay: (EpicInstance) -> Unit) {
    val account by EpicGame.account.collectAsState()
    val accent = MaterialTheme.colorScheme.primary
    EpicCard(Modifier.fillMaxWidth().epicEnter()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.38f), accent.copy(alpha = 0.10f), EpicOrange.copy(alpha = 0.26f))))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Image(painterResource(R.drawable.epic_logo), null, Modifier.size(68.dp))
            Column(Modifier.weight(1f)) {
                val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
                    in 5..11 -> "Good morning"
                    in 12..17 -> "Good afternoon"
                    else -> "Good evening"
                }
                Text(
                    account?.let { "$greeting, ${it.username}" } ?: greeting,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge
                )
                EpicWordmark(MaterialTheme.typography.headlineMedium)
                if (current != null) Row(Modifier.epicClickable { EpicNav.open(EpicPage.Instances) }, verticalAlignment = Alignment.CenterVertically) {
                    Text(current.name, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    Icon(Icons.Rounded.ExpandMore, "Choose another", Modifier.size(20.dp))
                } else Text("Make your first instance to start playing", color = epicMuted(), maxLines = 2, style = MaterialTheme.typography.bodySmall)
            }
            if (current != null) EpicButton("Play", icon = Icons.Rounded.PlayArrow, large = true) { onPlay(current) }
            else EpicButton("New instance", icon = Icons.Rounded.Add, large = true) { EpicNav.open(EpicScreen.NewInstance) }
        }
    }
}

@Composable
private fun InstanceRow(instance: EpicInstance, modifier: Modifier, onPlay: () -> Unit) {
    EpicCard(modifier.fillMaxWidth(), onClick = { EpicNav.open(EpicScreen.Instance(instance.key)) }) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EpicInstanceIcon(instance, Modifier.size(38.dp))
            Column(Modifier.weight(1f)) {
                Text(instance.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Text(instance.summary, color = epicMuted(), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
            EpicButton("Play", icon = Icons.Rounded.PlayArrow, onClick = onPlay)
        }
    }
}

/** The player with their skin; a tap on the name opens Skins. */
@Composable
private fun Player(modifier: Modifier) {
    val account by EpicGame.account.collectAsState()
    Column(
        modifier = modifier.fillMaxHeight().padding(end = 14.dp, top = 4.dp, bottom = 14.dp).epicEnter(2),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EpicPlayerModel(rememberSkin(account), Modifier.weight(1f).fillMaxWidth())
        EpicCard(Modifier.fillMaxWidth(), onClick = { EpicNav.open(if (account == null) EpicScreen.Accounts else EpicScreen.Main(EpicPage.Skins)) }) {
            Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(account?.username ?: "Add account", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                account?.let { Text(it.kind, color = epicMuted(), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

/** A colored tile with the Minecraft version, always the same color for the same instance. */
@Composable
internal fun EpicInstanceIcon(instance: EpicInstance, modifier: Modifier = Modifier) {
    val color = EPIC_ACCENTS[Math.floorMod(instance.key.hashCode(), EPIC_ACCENTS.size - 1)]
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.55f)))),
        contentAlignment = Alignment.Center
    ) {
        Text(instance.minecraft.removePrefix("1.").take(6), color = androidx.compose.ui.graphics.Color.White, maxLines = 1, style = MaterialTheme.typography.labelSmall, fontSize = if (instance.minecraft.removePrefix("1.").length > 5) 9.sp else 11.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold)
    }
}

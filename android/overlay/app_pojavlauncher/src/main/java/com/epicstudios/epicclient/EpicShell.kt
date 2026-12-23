package com.epicstudios.epicclient

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import net.kdt.pojavlaunch.R

/** The whole launcher. [ready] turns true when everything it needs at the start is loaded. */
@Composable
fun EpicApp(ready: Boolean) {
    var intro by remember { mutableStateOf(true) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            if (ready) Launcher()
            if (ready && !intro) EpicSharing.Notice()
            AnimatedVisibility(intro, enter = EnterTransition.None, exit = fadeOut(tween(350)) + scaleOut(tween(350), targetScale = 1.08f)) {
                EpicStartup(ready) { intro = false }
            }
        }
    }
}

@Composable
private fun Launcher() {
    BackHandler(enabled = EpicNav.stack.size > 1) { EpicNav.back() }
    val screen = EpicNav.current
    Row(Modifier.fillMaxSize().epicTapSound()) {
        EpicRail(screen.page) { EpicNav.open(it) }
        Column(Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Bottom))) {
            EpicTopBar(screen)
            AnimatedContent(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                targetState = screen,
                transitionSpec = {
                    if (!EpicPrefs.animations.value) EnterTransition.None togetherWith ExitTransition.None
                    else {
                        // pages move the way the bar does, screens on top come from the right
                        val down = targetState.page.ordinal > initialState.page.ordinal
                        val enter = if (targetState is EpicScreen.Main) slideInVertically(tween(260)) { if (down) it / 12 else -it / 12 } else slideInHorizontally(tween(260)) { it / 12 }
                        (fadeIn(tween(220)) + enter) togetherWith fadeOut(tween(110))
                    }
                },
                label = "screen"
            ) { EpicScreenContent(it) }
        }
    }
    val work by EpicWork.state.collectAsState()
    var shown by remember { mutableStateOf<EpicWork.State?>(null) }
    work?.let { shown = it }
    AnimatedVisibility(work != null, enter = fadeIn(), exit = fadeOut()) { shown?.let { WorkOverlay(it) } }
    val message by EpicWork.message.collectAsState()
    message?.let {
        AlertDialog(
            onDismissRequest = { EpicWork.show(null) },
            confirmButton = { TextButton({ EpicWork.show(null) }) { Text("OK") } },
            title = { Text(if (it.startsWith("You are banned")) "Banned" else "Something went wrong") },
            text = { Text(it, Modifier.verticalScroll(rememberScrollState())) }
        )
    }
}

@Composable
private fun EpicScreenContent(screen: EpicScreen) = when (screen) {
    is EpicScreen.Main -> when (screen.page) {
        EpicPage.Home -> EpicHomeScreen()
        EpicPage.Instances -> EpicInstancesScreen()
        EpicPage.Mods -> EpicModsScreen()
        EpicPage.Discover -> EpicDiscoverScreen()
        EpicPage.Skins -> EpicSkinsScreen()
        EpicPage.News -> EpicNewsScreen()
        EpicPage.Settings -> EpicSettingsScreen()
    }
    is EpicScreen.NewInstance -> EpicNewInstanceScreen()
    is EpicScreen.Instance -> EpicInstanceScreen(screen.key)
    is EpicScreen.Accounts -> EpicAccountsScreen()
    is EpicScreen.MicrosoftLogin -> EpicMicrosoftScreen()
}

private val ItemHeight = 44.dp

@Composable
private fun EpicRail(page: EpicPage, onPage: (EpicPage) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom))
            .width(92.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(painterResource(R.drawable.epic_logo), null, Modifier.size(34.dp))
        Spacer(Modifier.height(6.dp))
        Box {
            val top by animateDpAsState(ItemHeight * page.ordinal, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow), label = "page")
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, top.roundToPx()) }
                    .fillMaxWidth()
                    .height(ItemHeight)
                    .padding(vertical = 1.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(Modifier.width(3.dp).height(20.dp).clip(CircleShape).background(accent))
            }
            Column {
                EpicPage.entries.forEach { item ->
                    val color by animateColorAsState(if (item == page) accent else epicMuted(), label = "color")
                    Column(
                        modifier = Modifier.fillMaxWidth().height(ItemHeight).clip(RoundedCornerShape(12.dp)).epicClickable { onPage(item) },
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(item.icon, null, Modifier.size(20.dp), tint = color)
                        Text(if (item == EpicPage.Mods) "Mods" else item.title, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun EpicTopBar(screen: EpicScreen) {
    val account by EpicGame.account.collectAsState()
    Row(
        modifier = Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AnimatedVisibility(EpicNav.stack.size > 1) {
            IconButton({ EpicNav.back() }, Modifier.size(36.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", Modifier.size(22.dp)) }
        }
        val title = when (screen) {
            is EpicScreen.Main -> screen.page.title
            is EpicScreen.NewInstance -> "New instance"
            is EpicScreen.Instance -> EpicGame.instances.collectAsState().value.find { it.key == screen.key }?.name ?: "Instance"
            is EpicScreen.Accounts -> "Accounts"
            is EpicScreen.MicrosoftLogin -> "Microsoft account"
        }
        Crossfade(title, Modifier.weight(1f), label = "title") {
            Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge)
        }
        Row(
            modifier = Modifier.epicClickable { EpicNav.open(EpicScreen.Accounts) }.clip(CircleShape).background(epicPanel())
                .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val user = account
            if (user != null) EpicFace(user, Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)))
            else Icon(Icons.Rounded.PersonAdd, null, Modifier.size(22.dp))
            Text(user?.username ?: "Add account", maxLines = 1, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Covers the launcher during an install or while Minecraft starts. */
@Composable
private fun WorkOverlay(work: EpicWork.State) {
    val scrim = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier.fillMaxSize().background(scrim.copy(alpha = if (work.starting) 0.97f else 0.88f))
            .clickable(remember { MutableInteractionSource() }, null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(painterResource(R.drawable.epic_logo), null, Modifier.size(76.dp).epicEnter())
            Text(work.title, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.epicEnter(1))
            EpicBar(work.progress, Modifier.width(300.dp))
            Text(work.text, color = epicMuted(), textAlign = TextAlign.Center, minLines = 2, maxLines = 2, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(440.dp))
            TextButton({ EpicWork.cancel() }) { Text("Cancel") }
        }
    }
}

/** A progress bar in the brand colors. Without a number it moves back and forth. */
@Composable
internal fun EpicBar(progress: Float?, modifier: Modifier = Modifier) {
    Box(modifier.height(5.dp).clip(CircleShape).background(epicLine())) {
        if (progress != null) {
            val width by animateFloatAsState(progress.coerceIn(0f, 1f), tween(250), label = "bar")
            Box(Modifier.fillMaxHeight().fillMaxWidth(width).clip(CircleShape).background(epicGradient()))
        } else {
            val move by rememberInfiniteTransition(label = "bar").animateFloat(-0.35f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing)), label = "bar")
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val full = maxWidth
                Box(Modifier.fillMaxHeight().width(full * 0.35f).offset { IntOffset((full * move).roundToPx(), 0) }.clip(CircleShape).background(epicGradient()))
            }
        }
    }
}

/** The startup: the logo pops in, then who made it, then a loading bar that waits for [ready]. */
@Composable
private fun EpicStartup(ready: Boolean, onDone: () -> Unit) {
    val grow = remember { Animatable(0f) }
    val words = remember { Animatable(0f) }
    val bar = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)) }
    LaunchedEffect(Unit) {
        delay(350)
        EpicSound.play(EpicSound.Sound.Success)
        words.animateTo(1f, tween(600))
    }
    LaunchedEffect(ready) {
        if (!ready) bar.animateTo(0.7f, tween(1500)) else {
            bar.animateTo(1f, tween(((1f - bar.value) * 1500).toInt(), easing = FastOutSlowInEasing))
            delay(120)
            onDone()
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.28f), EpicOrange.copy(alpha = 0.06f), accent.copy(alpha = 0f))))
            .clickable(remember { MutableInteractionSource() }, null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.epic_logo), null,
                Modifier.size(112.dp).graphicsLayer {
                    scaleX = 0.5f + 0.5f * grow.value
                    scaleY = scaleX
                    rotationZ = (1f - grow.value) * -14f
                    alpha = grow.value.coerceIn(0f, 1f)
                }
            )
            Spacer(Modifier.height(12.dp))
            EpicWordmark(MaterialTheme.typography.displaySmall, Modifier.graphicsLayer {
                alpha = words.value
                translationY = (1f - words.value) * 14.dp.toPx()
            })
            Text(
                modifier = Modifier.padding(top = 4.dp).graphicsLayer { alpha = (words.value * 2f - 1f).coerceIn(0f, 1f) },
                text = "Made by Epic Studios",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.height(22.dp))
            Box(Modifier.width(220.dp).height(5.dp).clip(CircleShape).background(epicLine())) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(bar.value).clip(CircleShape).background(epicGradient()))
            }
        }
    }
}

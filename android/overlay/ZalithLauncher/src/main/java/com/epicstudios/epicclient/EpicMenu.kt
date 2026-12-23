/*
 * Epic Client for Android
 * Copyright (C) 2026 Epic Studios
 * Part of an unofficial modified version of Zalith Launcher 2 (Copyright (C) 2025-2026 MovTery and contributors).
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version. It comes WITHOUT ANY WARRANTY.
 * See <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.epicstudios.epicclient

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.mod.AllModReader
import com.movtery.zalithlauncher.game.version.mod.LocalMod
import com.movtery.zalithlauncher.setting.GameUiSettings
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.setting.enums.DarkMode
import com.movtery.zalithlauncher.setting.unit.floatRange
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.MenuSliderLayout
import com.movtery.zalithlauncher.ui.components.MenuState
import com.movtery.zalithlauncher.ui.components.MenuSwitchButton
import com.movtery.zalithlauncher.ui.components.lazyScrollWithBar
import com.movtery.zalithlauncher.ui.theme.ColorThemeType
import com.movtery.zalithlauncher.ui.theme.backgroundColor
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onBackgroundColor
import com.movtery.zalithlauncher.ui.theme.onCardColor
import kotlinx.coroutines.launch

/** The accents of the Epic Client menu on PC (mod/src/client/.../Style.java). */
val EPIC_ACCENTS = listOf(
    Color(0xFF8B5CF6), Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFF10B981),
    Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF9AA1AD),
)

enum class EpicTab(val title: Int, val icon: Int) {
    Controls(R.string.epic_tab_controls, R.drawable.ic_touch_app_filled),
    Mods(R.string.epic_tab_mods, R.drawable.ic_extension_outlined),
    Appearance(R.string.epic_tab_appearance, R.drawable.ic_epic_palette),
    Game(R.string.epic_tab_game, R.drawable.ic_sports_esports_filled),
}

/**
 * The Epic Client menu behind the settings icon in the game.
 * @param controls the page with the touch, mouse, gesture, gyroscope and gamepad settings
 * @param game the page with resolution, FPS, logs and force close
 */
@Composable
fun EpicMenu(
    state: MenuState,
    version: Version,
    inWorld: Boolean,
    closeScreen: () -> Unit,
    onEditLayout: () -> Unit,
    onOpenModsMenu: () -> Unit,
    controls: @Composable () -> Unit,
    game: @Composable ColumnScope.() -> Unit,
) {
    val visible = state == MenuState.SHOW
    var tab by rememberSaveable { mutableStateOf(EpicTab.Controls) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = closeScreen
                    )
            )
        }
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + scaleIn(initialScale = 0.96f),
            exit = fadeOut() + scaleOut(targetScale = 0.96f)
        ) {
            BackgroundCard(
                modifier = Modifier
                    .fillMaxHeight(0.92f)
                    .fillMaxWidth(0.86f)
                    .widthIn(max = 860.dp),
                influencedByBackground = false,
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = backgroundColor(),
                    contentColor = onBackgroundColor()
                )
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Sidebar(tab = tab, onTab = { tab = it }, closeScreen = closeScreen)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(end = 8.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        when (tab) {
                            EpicTab.Controls -> {
                                Button(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp),
                                    onClick = {
                                        onEditLayout()
                                        closeScreen()
                                    }
                                ) {
                                    Text(stringResource(R.string.epic_edit_buttons))
                                }
                                controls()
                            }
                            EpicTab.Mods -> ModsPage(version, inWorld, onOpenModsMenu)
                            EpicTab.Appearance -> AppearancePage()
                            EpicTab.Game -> game()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Sidebar(tab: EpicTab, onTab: (EpicTab) -> Unit, closeScreen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(168.dp)
            .verticalScroll(rememberScrollState())
            .padding(all = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                modifier = Modifier.size(28.dp),
                painter = painterResource(R.drawable.img_launcher),
                contentDescription = null
            )
            Text(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
                text = "Epic Client",
                maxLines = 1,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            IconButton(modifier = Modifier.size(32.dp), onClick = closeScreen) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.generic_close)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        EpicTab.entries.forEach { item ->
            val selected = item == tab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable { onTab(item) }
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val color = if (selected) MaterialTheme.colorScheme.primary else onBackgroundColor()
                Icon(
                    modifier = Modifier.size(18.dp),
                    painter = painterResource(item.icon),
                    contentDescription = null,
                    tint = color
                )
                Text(
                    modifier = Modifier.padding(start = 10.dp),
                    text = stringResource(item.title),
                    color = color,
                    maxLines = 1,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun ModsPage(version: Version, inWorld: Boolean, onOpenModsMenu: () -> Unit) {
    var mods by remember { mutableStateOf<List<LocalMod>?>(null) }
    var hasMenu by remember { mutableStateOf(false) }
    var changed by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(version) {
        hasMenu = EpicMods.hasModsMenu(version)
        mods = AllModReader(EpicMods.modsDir(version)).readAllLocals()
            .filterNot { it.notMod }
            .sortedBy { it.name.lowercase() }
    }

    val listState = rememberLazyListState()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .lazyScrollWithBar(listState),
        state = listState,
        contentPadding = PaddingValues(all = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = hasMenu && inWorld,
                onClick = onOpenModsMenu
            ) {
                Text(stringResource(R.string.epic_open_mods_menu))
            }
            val hint = when {
                !hasMenu -> R.string.epic_mods_menu_missing
                !inWorld -> R.string.epic_mods_menu_join
                else -> R.string.epic_mods_menu_hint
            }
            Text(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                text = stringResource(hint),
                style = MaterialTheme.typography.bodySmall
            )
        }
        item {
            Text(
                modifier = Modifier.padding(horizontal = 4.dp),
                text = stringResource(if (changed) R.string.epic_mods_restart else R.string.epic_mods_installed),
                color = if (changed) MaterialTheme.colorScheme.primary else Color.Unspecified,
                style = MaterialTheme.typography.titleSmall
            )
        }
        val list = mods
        if (list != null && list.isEmpty()) {
            item { Text(modifier = Modifier.padding(4.dp), text = stringResource(R.string.epic_mods_none)) }
        }
        items(list.orEmpty(), key = { it.file.name.removeSuffix(".disabled") }) { mod ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(cardColor(false))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(mod.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = onCardColor(), style = MaterialTheme.typography.titleSmall)
                    mod.version?.let {
                        Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, color = onCardColor(), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Switch(
                    checked = !mod.file.name.endsWith(".disabled"),
                    onCheckedChange = { on ->
                        scope.launch {
                            if ((if (on) mod.enable() else mod.disable()) != null) changed = true
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AppearancePage() {
    val listState = rememberLazyListState()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .lazyScrollWithBar(listState),
        state = listState,
        contentPadding = PaddingValues(all = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(stringResource(R.string.epic_accent), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                modifier = Modifier.padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val custom = LauncherSettings.launcherColorTheme.state == ColorThemeType.CUSTOM
                EPIC_ACCENTS.forEach { accent ->
                    val selected = custom && LauncherSettings.launcherCustomColor.state == accent.toArgb()
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent)
                            .border(3.dp, if (selected) onBackgroundColor() else Color.Transparent, CircleShape)
                            .clickable {
                                LauncherSettings.launcherCustomColor.save(accent.toArgb())
                                LauncherSettings.launcherColorTheme.save(ColorThemeType.CUSTOM)
                            }
                    )
                }
            }
        }
        item {
            MenuSwitchButton(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(R.string.epic_dark_menu),
                switch = LauncherSettings.launcherDarkMode.state != DarkMode.Disable,
                onSwitch = { LauncherSettings.launcherDarkMode.save(if (it) DarkMode.Enable else DarkMode.Disable) },
                color = cardColor(false),
                contentColor = onCardColor(),
            )
        }
        item {
            MenuSliderLayout(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.game_menu_option_controls_opacity),
                value = GameUiSettings.controlsOpacity.state,
                valueRange = GameUiSettings.controlsOpacity.floatRange,
                onValueChange = { GameUiSettings.controlsOpacity.updateState(it) },
                onValueChangeFinished = { GameUiSettings.controlsOpacity.save(it) },
                suffix = "%",
                color = cardColor(false),
                contentColor = onCardColor(),
            )
        }
        item {
            MenuSliderLayout(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.epic_icon_opacity),
                value = GameUiSettings.menuBallOpacity.state,
                valueRange = GameUiSettings.menuBallOpacity.floatRange,
                onValueChange = { GameUiSettings.menuBallOpacity.updateState(it) },
                onValueChangeFinished = { GameUiSettings.menuBallOpacity.save(it) },
                suffix = "%",
                color = cardColor(false),
                contentColor = onCardColor(),
            )
        }
        item {
            MenuSwitchButton(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(R.string.epic_show_fps),
                switch = GameUiSettings.showFPS.state,
                onSwitch = { GameUiSettings.showFPS.save(it) },
                color = cardColor(false),
                contentColor = onCardColor(),
            )
        }
        item {
            Text(
                modifier = Modifier.padding(horizontal = 4.dp),
                text = stringResource(R.string.epic_appearance_hint),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

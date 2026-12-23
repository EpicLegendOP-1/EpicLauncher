package com.epicstudios.epicclient

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.vector.ImageVector

/** The pages in the bar on the left. */
enum class EpicPage(val title: String, val icon: ImageVector) {
    Home("Home", Icons.Rounded.Home),
    Instances("Instances", Icons.Rounded.Inventory2),
    Mods("In-game mods", Icons.Rounded.RocketLaunch),
    Discover("Discover", Icons.Rounded.Explore),
    Skins("Skins", Icons.Rounded.Checkroom),
    News("News", Icons.Rounded.Newspaper),
    Settings("Settings", Icons.Rounded.Settings),
}

sealed interface EpicScreen {
    val page: EpicPage

    data class Main(override val page: EpicPage) : EpicScreen
    data object NewInstance : EpicScreen { override val page = EpicPage.Instances }
    data class Instance(val key: String) : EpicScreen { override val page = EpicPage.Instances }
    data object Accounts : EpicScreen { override val page = EpicPage.Skins }
    data object MicrosoftLogin : EpicScreen { override val page = EpicPage.Skins }
}

/** Where the player is. Home always stays underneath, so Back leads there. */
object EpicNav {
    val stack = mutableStateListOf<EpicScreen>(EpicScreen.Main(EpicPage.Home))
    val current get() = stack.last()

    fun open(screen: EpicScreen) {
        if (current == screen) return
        EpicSound.play(EpicSound.Sound.Page)
        if (screen is EpicScreen.Main) {
            stack.clear()
            stack += EpicScreen.Main(EpicPage.Home)
            if (screen.page != EpicPage.Home) stack += screen
        } else stack += screen
    }

    fun open(page: EpicPage) = open(EpicScreen.Main(page))

    fun back(): Boolean {
        if (stack.size < 2) return false
        stack.removeAt(stack.lastIndex)
        return true
    }
}

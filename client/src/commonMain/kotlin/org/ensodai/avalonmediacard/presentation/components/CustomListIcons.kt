package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.ui.graphics.vector.ImageVector
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.Bookmark
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.ChartColumn
import com.composables.icons.lucide.Clapperboard
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Coffee
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.Crown
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Gamepad2
import com.composables.icons.lucide.Gem
import com.composables.icons.lucide.Ghost
import com.composables.icons.lucide.Gift
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.House
import com.composables.icons.lucide.LayoutGrid
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Moon
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Rocket
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Shield
import com.composables.icons.lucide.Skull
import com.composables.icons.lucide.Smile
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Sun
import com.composables.icons.lucide.Tag
import com.composables.icons.lucide.Trophy
import com.composables.icons.lucide.Tv
import com.composables.icons.lucide.User
import com.composables.icons.lucide.Users
import com.composables.icons.lucide.Zap

object CustomListIcons {
    data class Option(
        val id: String,
        val label: String,
        val icon: ImageVector
    )

    val catalog: List<Option> = listOf(
        Option("list", "List", Lucide.List),
        Option("heart", "Heart", Lucide.Heart),
        Option("star", "Star", Lucide.Star),
        Option("bookmark", "Bookmark", Lucide.Bookmark),
        Option("movie", "Clapperboard", Lucide.Clapperboard),
        Option("tv", "TV", Lucide.Tv),
        Option("flame", "Flame", Lucide.Flame),
        Option("sparkles", "Sparkles", Lucide.Sparkles),
        Option("folder", "Folder", Lucide.Folder),
        Option("tag", "Tag", Lucide.Tag),
        Option("eye", "Eye", Lucide.Eye),
        Option("clock", "Clock", Lucide.Clock),
        Option("calendar", "Calendar", Lucide.Calendar),
        Option("trophy", "Trophy", Lucide.Trophy),
        Option("crown", "Crown", Lucide.Crown),
        Option("gem", "Gem", Lucide.Gem),
        Option("zap", "Zap", Lucide.Zap),
        Option("rocket", "Rocket", Lucide.Rocket),
        Option("globe", "Globe", Lucide.Globe),
        Option("compass", "Compass", Lucide.Compass),
        Option("moon", "Moon", Lucide.Moon),
        Option("sun", "Sun", Lucide.Sun),
        Option("coffee", "Coffee", Lucide.Coffee),
        Option("music", "Music", Lucide.Music),
        Option("gamepad", "Gamepad", Lucide.Gamepad2),
        Option("book", "Book", Lucide.BookOpen),
        Option("ghost", "Ghost", Lucide.Ghost),
        Option("skull", "Skull", Lucide.Skull),
        Option("smile", "Smile", Lucide.Smile),
        Option("gift", "Gift", Lucide.Gift),
        Option("shield", "Shield", Lucide.Shield),
        Option("users", "Users", Lucide.Users)
    )

    private val customListIconById: Map<String, ImageVector> = catalog.associate { it.id to it.icon }

    private val systemSidebarIconMap: Map<String, ImageVector> = mapOf(
        "home" to Lucide.House,
        "plus" to Lucide.Plus,
        "settings" to Lucide.Settings,
        "user" to Lucide.User,
        "LibraryBooks" to Lucide.Folder,
        "search" to Lucide.Search,
        "bell" to Lucide.Bell,
        "stats" to Lucide.ChartColumn,
        "chart" to Lucide.ChartColumn
    )

    fun resolve(iconName: String?): ImageVector? {
        val key = iconName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return customListIconById[key]
    }

    fun resolveSidebar(iconName: String?, isMainGroup: Boolean): ImageVector {
        val key = iconName?.trim()?.takeIf { it.isNotEmpty() }
        val resolved = key?.let { systemSidebarIconMap[it] ?: customListIconById[it] }
        return resolved ?: if (isMainGroup) Lucide.LayoutGrid else Lucide.List
    }
}

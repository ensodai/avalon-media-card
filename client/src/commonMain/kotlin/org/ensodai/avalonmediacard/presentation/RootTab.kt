package org.ensodai.avalonmediacard.presentation

import org.ensodai.avalonmediacard.contract.model.SidebarItem

sealed class RootTab {
    data class Plugin(val item: SidebarItem) : RootTab()
    data object WatchRooms : RootTab()
    data object AiRecommendations : RootTab()
    data object Settings : RootTab()
    data object Integrations : RootTab()
    data object Admin : RootTab()
}

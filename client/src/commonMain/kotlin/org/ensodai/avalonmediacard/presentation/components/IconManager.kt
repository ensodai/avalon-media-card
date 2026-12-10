package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.ui.graphics.vector.ImageVector
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Menu
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Video
import org.ensodai.avalonmediacard.contract.slot.IconType

object IconManager {
    private val iconMap: Map<IconType, ImageVector> = mapOf(
        IconType.PLAY to Lucide.Play,
        IconType.VIDEO to Lucide.Video,
        IconType.HEART to Lucide.Heart,
        // Lucide icons are outlined; tint differentiates filled state
        IconType.HEART_FILLED to Lucide.Heart,
        IconType.PLUS to Lucide.Plus,
        IconType.CHECK to Lucide.Check,
        IconType.STAR to Lucide.Star,
        IconType.STAR_FILLED to Lucide.Star,
        IconType.COLLECTION to Lucide.Folder,
        IconType.LIST to Lucide.List,
        IconType.MORE to Lucide.Menu
    )

    fun getIcon(type: IconType?): ImageVector = type?.let { iconMap[it] } ?: Lucide.Info
}

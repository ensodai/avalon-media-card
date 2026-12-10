package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.House
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.User
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val ROW_PADDING_V_DP = 12
private const val ROW_PADDING_H_DP = 16
private const val ICON_SIZE_DP = 20
private const val ICON_SPACING_DP = 12

private val sidebarViewIconMap: Map<String, ImageVector> = mapOf(
    "home" to Lucide.House,
    "folder" to Lucide.Folder,
    "list" to Lucide.List,
    "plus" to Lucide.Plus,
    "arrow-left" to Lucide.ArrowLeft,
    "settings" to Lucide.Settings,
    "heart" to Lucide.Heart,
    "eye" to Lucide.Eye,
    "star" to Lucide.Star,
    "user" to Lucide.User
)

@Composable
fun SidebarItemView(
    component: SidebarItem,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .avalonInteractive(
                shape = AvalonTheme.shapes.control,
                onClick = { component.screen?.let { onAction(ActionNavigate(it)) } }
            )
            .padding(vertical = ROW_PADDING_V_DP.dp, horizontal = ROW_PADDING_H_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val icon = component.iconName?.let { sidebarViewIconMap[it] }
        if (icon != null) {
            AvalonIcon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(ICON_SIZE_DP.dp),
                tint = AvalonTheme.colors.textSecondary
            )
            Spacer(modifier = Modifier.width(ICON_SPACING_DP.dp))
        }
        AvalonText(
            text = getLocalizedSidebarTitle(component),
            style = AvalonTheme.typography.cardTitle,
            fontWeight = FontWeight.Normal,
            color = AvalonTheme.colors.textSecondary
        )
    }
}

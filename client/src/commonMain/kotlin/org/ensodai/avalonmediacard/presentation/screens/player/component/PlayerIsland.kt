package org.ensodai.avalonmediacard.presentation.screens.player.component

import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect

/**
 * Базовый визуальный островок (Floating Island) для плеера.
 * Используется в топ-баре, контролах и информационных плашках.
 */
@Composable
fun PlayerIslandContainer(
    modifier: Modifier = Modifier,
    shape: Shape = AvalonTheme.shapes.container,
    backgroundColor: Color = AvalonTheme.colors.bgOverlay,
    borderColor: Color = AvalonTheme.colors.borderOverlay,
    borderWidth: Dp = 1.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(borderWidth, borderColor, shape),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Кнопка-островок с поддержкой D-Pad фокуса на ТВ и hover-эффектов.
 */
@Composable
fun PlayerIslandIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    tint: Color = AvalonTheme.colors.textPrimary,
    backgroundColor: Color = AvalonTheme.colors.bgOverlay,
    borderColor: Color = AvalonTheme.colors.borderOverlay
) {
    Box(
        modifier = modifier
            .size(size)
            .tvAndWebHoverEffect(
                scaleTarget = 1.12f,
                shape = shape,
                activeBorderColor = AvalonTheme.colors.borderFocus,
                activeBorderWidth = AvalonTheme.elevation.focusBorderWidth,
                webHoverBorderColor = AvalonTheme.colors.borderStrong,
                webHoverBorderWidth = 1.dp,
                defaultBorderColor = borderColor,
                defaultBorderWidth = 1.dp,
                defaultBgColor = backgroundColor,
                hoverBgColor = AvalonTheme.colors.bgElevatedHover,
                onClick = onClick
            )
            .clip(shape),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Островок с заголовком и подзаголовком медиафайла / сериала.
 */
@Composable
fun PlayerIslandTitle(
    topText: String,
    bottomText: String,
    modifier: Modifier = Modifier,
    shape: Shape = AvalonTheme.shapes.container
) {
    val isSingleLine = topText.isBlank()
    val resolvedShape = if (isSingleLine) CircleShape else shape
    PlayerIslandContainer(
        modifier = modifier.defaultMinSize(minHeight = 44.dp),
        shape = resolvedShape
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (isSingleLine) 20.dp else 18.dp,
                vertical = if (isSingleLine) 6.dp else 8.dp
            ),
            verticalArrangement = Arrangement.Center
        ) {
            if (!isSingleLine) {
                AvalonText(
                    text = topText,
                    color = AvalonTheme.colors.textSecondary,
                    style = AvalonTheme.typography.metadata,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            AvalonText(
                text = bottomText,
                color = AvalonTheme.colors.textPrimary,
                style = if (isSingleLine) AvalonTheme.typography.sectionTitle else AvalonTheme.typography.cardTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Интерактивная кнопка-островок с иконкой и текстом (для статусов "Отметить", "Оценка" и др.)
 */
@Composable
fun PlayerIslandActionButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = AvalonTheme.colors.textPrimary,
    textColor: Color = AvalonTheme.colors.textPrimary,
    shape: Shape = AvalonTheme.shapes.control,
    backgroundColor: Color = AvalonTheme.colors.bgOverlay,
    borderColor: Color = AvalonTheme.colors.borderOverlay
) {
    Box(
        modifier = modifier
            .tvAndWebHoverEffect(
                scaleTarget = 1.08f,
                shape = shape,
                activeBorderColor = AvalonTheme.colors.borderFocus,
                activeBorderWidth = AvalonTheme.elevation.focusBorderWidth,
                webHoverBorderColor = AvalonTheme.colors.borderStrong,
                webHoverBorderWidth = 1.dp,
                defaultBorderColor = borderColor,
                defaultBorderWidth = 1.dp,
                defaultBgColor = backgroundColor,
                hoverBgColor = AvalonTheme.colors.bgElevatedHover,
                onClick = onClick
            )
            .clip(shape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            AvalonIcon(
                imageVector = icon,
                contentDescription = text,
                tint = iconTint,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            AvalonText(
                text = text,
                color = textColor,
                style = AvalonTheme.typography.labelSmall
            )
        }
    }
}

/**
 * Динамическая кнопка-островок со стабильной нодой фокуса.
 * Сохраняет FocusNode и позицию фокуса на ТВ при динамической смене состояния
 * (например, переход Глазик <-> Просмотрено или Звезда <-> Оценка).
 */
@Composable
fun PlayerIslandDynamicButton(
    icon: ImageVector,
    text: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    contentDescription: String? = null,
    iconTint: Color = AvalonTheme.colors.textPrimary,
    textColor: Color = AvalonTheme.colors.textPrimary,
    shape: Shape = AvalonTheme.shapes.control,
    backgroundColor: Color = AvalonTheme.colors.bgOverlay,
    borderColor: Color = AvalonTheme.colors.borderOverlay
) {
    val hasText = !text.isNullOrBlank()
    val finalShape = if (hasText) shape else CircleShape
    val boxModifier = modifier
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .then(if (hasText) Modifier else Modifier.size(44.dp))
        .tvAndWebHoverEffect(
            scaleTarget = 1.08f,
            shape = finalShape,
            activeBorderColor = AvalonTheme.colors.borderFocus,
            activeBorderWidth = AvalonTheme.elevation.focusBorderWidth,
            webHoverBorderColor = AvalonTheme.colors.borderStrong,
            webHoverBorderWidth = 1.dp,
            defaultBorderColor = borderColor,
            defaultBorderWidth = 1.dp,
            defaultBgColor = backgroundColor,
            hoverBgColor = AvalonTheme.colors.bgElevatedHover,
            onClick = onClick
        )
        .clip(finalShape)
        .then(if (hasText) Modifier.padding(horizontal = 14.dp, vertical = 9.dp) else Modifier)

    Box(modifier = boxModifier, contentAlignment = Alignment.Center) {
        DynamicIslandButtonContent(icon, text, hasText, contentDescription, iconTint, textColor)
    }
}

@Composable
private fun DynamicIslandButtonContent(
    icon: ImageVector,
    text: String?,
    hasText: Boolean,
    contentDescription: String?,
    iconTint: Color,
    textColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = contentDescription ?: text,
            tint = iconTint,
            modifier = Modifier.size(if (hasText) 17.dp else 22.dp)
        )
        if (hasText && text != null) {
            Spacer(modifier = Modifier.width(7.dp))
            AvalonText(
                text = text,
                color = textColor,
                style = AvalonTheme.typography.labelSmall
            )
        }
    }
}



package com.vutheanh.gameemuandroid.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R

internal enum class AppButtonStyle { Primary, Secondary, Outline }

private val ButtonShape = RoundedCornerShape(18.dp)

/** Nút của app: icon trong ô tròn, chữ căn trái, mũi tên khi [showArrow]. Thu nhỏ nhẹ khi nhấn. */
@Composable
internal fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    style: AppButtonStyle = AppButtonStyle.Primary,
    showArrow: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    // Nền tối: gradient tông container và không đổ bóng màu, tránh hiệu ứng neon.
    val dark = colors.background.luminance() < 0.5f

    val contentColor: Color
    val badgeColor: Color
    val badgeIconColor: Color
    val fill: Modifier
    when (style) {
        AppButtonStyle.Primary -> {
            val start = if (dark) colors.primaryContainer else colors.primary
            val end = if (dark) colors.tertiaryContainer else colors.tertiary
            contentColor = if (dark) colors.onPrimaryContainer else colors.onPrimary
            badgeColor = contentColor.copy(alpha = 0.18f)
            badgeIconColor = contentColor
            fill = Modifier.background(Brush.horizontalGradient(listOf(start, lerp(start, end, 0.6f))))
        }
        AppButtonStyle.Secondary -> {
            contentColor = colors.onSurface
            badgeColor = colors.primaryContainer
            badgeIconColor = colors.onPrimaryContainer
            fill = Modifier.background(colors.surfaceContainerHigh)
        }
        AppButtonStyle.Outline -> {
            contentColor = colors.onSurface
            badgeColor = colors.secondaryContainer
            badgeIconColor = colors.onSecondaryContainer
            fill = Modifier
        }
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(
                if (style == AppButtonStyle.Primary && !dark) {
                    Modifier.shadow(10.dp, ButtonShape, ambientColor = colors.primary, spotColor = colors.primary)
                } else {
                    Modifier
                }
            ),
        shape = ButtonShape,
        color = Color.Transparent,
        contentColor = contentColor,
        border = if (style == AppButtonStyle.Outline) BorderStroke(1.dp, colors.outlineVariant) else null,
        interactionSource = interaction
    ) {
        Row(
            modifier = fill.heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(badgeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(icon), contentDescription = null, tint = badgeIconColor, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.size(14.dp))
            }
            Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (showArrow) {
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.6f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

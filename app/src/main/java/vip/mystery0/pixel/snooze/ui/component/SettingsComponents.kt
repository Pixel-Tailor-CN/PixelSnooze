package vip.mystery0.pixel.snooze.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** 分组列表的区段与条目模型。 */
data class SettingsSection(
    val key: String,
    val title: String?,
    val rows: List<SettingsEntry>
)

data class SettingsEntry(
    val key: String,
    val content: @Composable () -> Unit
)

/**
 * 分组卡片中的单行容器：首尾外侧使用大圆角，相邻项内侧使用小圆角，配合 2dp 间距形成一体大卡片视觉。
 */
@Composable
fun SettingsRowContainer(
    first: Boolean,
    last: Boolean,
    active: Boolean = false,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    topStart = if (first) 24.dp else 4.dp,
                    topEnd = if (first) 24.dp else 4.dp,
                    bottomStart = if (last) 24.dp else 4.dp,
                    bottomEnd = if (last) 24.dp else 4.dp,
                )
            )
            .background(
                if (active) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
            )
    ) {
        content()
    }
}

/** 圆形彩色图标徽章，与 PixelText 设置列表样式保持一致。 */
@Composable
fun SettingsIconBadge(
    icon: ImageVector,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(containerColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = contentColor
        )
    }
}

@Composable
fun SettingsPreference(
    title: @Composable () -> Unit,
    summary: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    external: Boolean = false,
    showChevron: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    SettingsRow(
        modifier = if (onClick == null) {
            Modifier
        } else {
            Modifier.clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
        },
        title = title,
        summary = summary,
        icon = icon,
        enabled = enabled,
        trailing = trailing ?: if (onClick != null && (external || showChevron)) {
            {
                Icon(
                    imageVector = if (external) {
                        Icons.AutoMirrored.Rounded.OpenInNew
                    } else {
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight
                    },
                    contentDescription = if (external) "打开外部链接" else null,
                    modifier = Modifier.alpha(if (enabled) 1f else 0.38f),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            null
        },
    )
}

@Composable
fun SettingsSwitchPreference(
    value: Boolean,
    onValueChange: (Boolean) -> Unit,
    title: @Composable () -> Unit,
    summary: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    SettingsRow(
        modifier = Modifier.toggleable(
            value = value,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onValueChange,
        ),
        title = title,
        summary = summary,
        icon = icon,
        enabled = enabled,
        trailing = {
            // 整行提供唯一的开关语义，避免无障碍朗读重复或切换两次。
            Switch(
                checked = value,
                onCheckedChange = null,
                enabled = enabled,
                modifier = Modifier.clearAndSetSemantics {}
            )
        },
    )
}

@Composable
private fun SettingsRow(
    modifier: Modifier,
    title: @Composable () -> Unit,
    summary: (@Composable () -> Unit)?,
    icon: (@Composable () -> Unit)?,
    enabled: Boolean,
    trailing: (@Composable () -> Unit)?,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (summary == null) 56.dp else 72.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (icon != null) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .alpha(if (enabled) 1f else 0.38f),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurface.copy(
                    alpha = if (enabled) 1f else 0.6f,
                )
            ) {
                ProvideTextStyle(MaterialTheme.typography.bodyLarge, title)
            }
            if (summary != null) {
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = if (enabled) 1f else 0.6f,
                    )
                ) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, summary)
                }
            }
        }
        trailing?.invoke()
    }
}

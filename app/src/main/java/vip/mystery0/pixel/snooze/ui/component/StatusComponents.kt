package vip.mystery0.pixel.snooze.ui.component

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import vip.mystery0.pixel.snooze.ui.theme.AppDimens

@Composable
fun StatusPill(
    text: String,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = contentColorFor(color),
    highlighted: Boolean = false
) {
    val shape = RoundedCornerShape(AppDimens.PillCornerRadius)
    Surface(
        modifier = if (highlighted) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier,
        shape = shape, color = color, contentColor = contentColor
    ) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun NoticeBanner(
    message: String,
    title: String? = null,
    error: Boolean = false,
    icon: ImageVector = Icons.Rounded.Info,
    action: String? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val bg = if (error) colors.errorContainer else colors.surfaceContainerHighest
    val fg = if (error) colors.onErrorContainer else colors.onSurface
    AppCard(color = bg, contentColor = fg, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null)
            Column(Modifier.weight(1f)) {
                if (title != null) Text(title, style = MaterialTheme.typography.titleSmall)
                Text(message, style = MaterialTheme.typography.bodyMedium)
            }
            if (action != null && onClick != null) {
                Button(onClick = onClick, colors = ButtonDefaults.buttonColors(fg, bg),
                    contentPadding = PaddingValues(horizontal = 12.dp)) { Text(action) }
            }
        }
    }
}

@Composable
fun InlineEmptyState(title: String, message: String) {
    AppCard {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

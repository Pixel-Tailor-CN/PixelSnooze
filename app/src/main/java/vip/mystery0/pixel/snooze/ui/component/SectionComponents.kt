package vip.mystery0.pixel.snooze.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vip.mystery0.pixel.snooze.ui.theme.AppDimens

@Composable
fun SectionHeading(title: String, badge: String? = null, first: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(
            start = 4.dp,
            top = if (first) AppDimens.FirstSectionPadding else AppDimens.SectionTopPadding,
            bottom = AppDimens.SectionHeadingBottomGap
        ).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary)
        if (badge != null) StatusPill(badge)
    }
}

@Composable
fun SettingsGroup(
    count: Int,
    modifier: Modifier = Modifier,
    active: (Int) -> Boolean = { false },
    row: @Composable (Int) -> Unit
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AppDimens.GroupItemGap)) {
        repeat(count) { index ->
            SettingsRowContainer(index == 0, index == count - 1, active(index)) { row(index) }
        }
    }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = contentColorFor(color),
    padding: Dp = AppDimens.CardPadding,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(AppDimens.GroupOuterRadius),
        color = color, contentColor = contentColor) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: String,
    behavior: TopAppBarScrollBehavior,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            if (onBack != null) IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回")
            }
        },
        actions = actions,
        scrollBehavior = behavior,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    )
}

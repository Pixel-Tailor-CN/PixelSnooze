package vip.mystery0.pixel.snooze.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import vip.mystery0.pixel.snooze.schedule.displayText
import vip.mystery0.pixel.snooze.ui.component.*
import vip.mystery0.pixel.snooze.ui.theme.AppDimens

@Composable
internal fun CustomCalendar(today: LocalDate, selected: Set<LocalDate>, toggle: (LocalDate) -> Unit) {
    val last = today.plusDays(29)
    val firstMonth = YearMonth.from(today)
    val lastMonth = YearMonth.from(last)
    var viewed by rememberSaveable { mutableStateOf(firstMonth) }
    val month = viewed.coerceIn(firstMonth, lastMonth)
    val count = "含今天 30 天，共选 ${selected.size} 天"
    NoticeBanner("完全自定义仅使用手动标记的休息日，不叠加法定节假日和调休补班。")
    Spacer(Modifier.height(AppDimens.CardGap))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // 按实际可用宽度判断，保证每个日期至少有 44dp 的点击宽度。
        if (maxWidth < 320.dp || LocalDensity.current.fontScale >= 1.5f) {
            Column {
                Text(count, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
                SettingsGroup(30) { index ->
                    val date = today.plusDays(index.toLong())
                    SettingsSwitchPreference(
                        value = date in selected, onValueChange = { toggle(date) },
                        title = { Text("${if (index == 0) "今天 · " else ""}${date.monthValue}月${date.dayOfMonth}日 ${date.dayOfWeek.displayText()}") },
                        summary = { Text(if (date in selected) "已标记休息" else "未标记") }
                    )
                }
            }
        } else {
            AppCard(padding = 6.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(enabled = month > firstMonth, onClick = { viewed = month.minusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "上个月")
                    }
                    Text("${month.year} 年 ${month.monthValue} 月", Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium)
                    IconButton(enabled = month < lastMonth, onClick = { viewed = month.plusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "下个月")
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    "一二三四五六日".forEach {
                        Text(it.toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val offset = month.atDay(1).dayOfWeek.value - 1
                val length = month.lengthOfMonth()
                repeat((offset + length + 6) / 7) { week ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { day ->
                            val number = week * 7 + day - offset + 1
                            if (number in 1..length) {
                                val date = month.atDay(number)
                                DateCell(Modifier.weight(1f), date, date == today, date in today..last, date in selected) {
                                    toggle(date)
                                }
                            } else Spacer(Modifier.weight(1f))
                        }
                    }
                }
                FlowRow(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Text("○ 今天   ● 已选休息", style = MaterialTheme.typography.bodySmall)
                    StatusPill(count)
                }
            }
        }
    }
}

@Composable
private fun DateCell(
    modifier: Modifier,
    date: LocalDate,
    today: Boolean,
    enabled: Boolean,
    checked: Boolean,
    toggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val label = "${date.year} 年 ${date.monthValue} 月 ${date.dayOfMonth} 日 ${date.dayOfWeek.displayText()}" +
        (if (today) "，今天" else "") + when {
            !enabled -> "，不在编辑范围"
            checked -> "，已选休息"
            else -> "，未标记"
        }
    Box(
        modifier.height(AppDimens.MinTouchTarget).clip(CircleShape)
            .toggleable(checked, enabled, Role.Checkbox) { toggle() }
            .clearAndSetSemantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(40.dp)
                .then(if (checked) Modifier.background(colors.primaryContainer, CircleShape) else Modifier)
                .then(if (today) Modifier.border(2.dp, colors.primary, CircleShape) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Text(date.dayOfMonth.toString(), fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    !enabled -> colors.onSurfaceVariant.copy(alpha = 0.32f)
                    checked -> colors.onPrimaryContainer
                    else -> colors.onSurface
                })
        }
    }
}

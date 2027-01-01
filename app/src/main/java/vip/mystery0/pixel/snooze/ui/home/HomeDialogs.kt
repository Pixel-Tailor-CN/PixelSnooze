package vip.mystery0.pixel.snooze.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import vip.mystery0.pixel.snooze.holiday.HolidayCalendarState
import vip.mystery0.pixel.snooze.notification.AlarmDismissActionFinder
import vip.mystery0.pixel.snooze.preferences.UserPreferencesRepository
import vip.mystery0.pixel.snooze.preferences.toDismissWordList
import vip.mystery0.pixel.snooze.ui.component.*
import vip.mystery0.pixel.snooze.ui.theme.AppDimens

@Composable
internal fun KeywordEditDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var input by rememberSaveable { mutableStateOf(initial) }
    val default = UserPreferencesRepository.DEFAULT_KEYWORD
    AppEditDialog("关键词", onDismiss, { onSave(input) }) {
        Text("目标时钟通知的标题或正文需要包含此关键词。")
        OutlinedTextField(
            value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text("关键词") }, shape = RoundedCornerShape(AppDimens.InputCornerRadius),
            supportingText = {
                if (input.isBlank()) Text("留空后将不会匹配任何闹钟通知", color = MaterialTheme.colorScheme.error)
            }
        )
        TextButton(onClick = { input = default }) { Text("恢复默认（$default）") }
    }
}

@Composable
internal fun DismissWordsEditDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var input by rememberSaveable { mutableStateOf(initial) }
    AppEditDialog("跳过按钮文本", onDismiss, { onSave(input) }) {
        Text("通知按钮标题包含任意一个匹配词时，尝试执行对应操作。")
        OutlinedTextField(
            value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth(),
            minLines = 3, maxLines = 6, label = { Text("每行一个文本") },
            shape = RoundedCornerShape(AppDimens.InputCornerRadius),
            supportingText = {
                Text("当前共 ${input.toDismissWordList().size} 个有效匹配词，支持换行、顿号、逗号或分号分隔。留空保存将恢复默认列表。")
            }
        )
        TextButton(onClick = { input = AlarmDismissActionFinder.DEFAULT_DISMISS_WORDS.joinToString("\n") }) {
            Text("恢复默认")
        }
    }
}

@Composable
internal fun HolidayCalendarDialog(
    state: HolidayCalendarState,
    today: LocalDate,
    custom: Boolean,
    source: String,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val calendar = state.calendar
    val years = calendar.years.sortedByDescending { it.year }
    val last = if (state.lastSyncTimeMillis == 0L) "尚未云端更新" else {
        val time = Instant.ofEpochMilli(state.lastSyncTimeMillis).atZone(ZoneId.systemDefault())
        "上次云端更新 ${time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}"
    }
    AlertDialog(
        shape = RoundedCornerShape(AppDimens.DialogRadius),
        onDismissRequest = onDismiss,
        title = { Text("调休日历") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(source)
                Text(last, style = MaterialTheme.typography.bodySmall)
                val missing = calendar.missingYears(today)
                if (missing.isNotEmpty()) {
                    val details = missing.joinToString("。") { year ->
                        if (years.any { it.year == year }) "暂无 $year 年有效节假日数据" else "缺少 $year 年日历"
                    }
                    NoticeBanner("$details。发布后可手动更新或等待已开启的自动更新。" +
                        if (custom) "完全自定义排班不受影响。" else "", error = !custom)
                }
                years.forEach { year ->
                    key(year.year) {
                        var expanded by rememberSaveable { mutableStateOf(year.year == today.year) }
                        SettingsRowContainer(true, true) {
                            Column {
                                SettingsPreference(
                                    title = { Text("${year.year} 年") },
                                    summary = { Text("休息 ${year.holidayCount()} 天 · 补班 ${year.workdayCount()} 天") },
                                    onClick = { expanded = !expanded },
                                    trailing = {
                                        Icon(if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            if (expanded) "收起" else "展开")
                                    }
                                )
                                if (expanded) {
                                    Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (year.holidays.isEmpty() && year.workdays.isEmpty()) Text("暂无日期数据")
                                        listOf("法定休息日" to year.holidays, "调休补班日" to year.workdays)
                                            .forEachIndexed { index, (label, dates) ->
                                                if (dates.isNotEmpty()) {
                                                    Text(label, style = MaterialTheme.typography.titleSmall)
                                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        dates.sorted().forEach { date ->
                                                            val text = "${date.monthValue}/${date.dayOfMonth}"
                                                            Box(Modifier.clearAndSetSemantics {
                                                                contentDescription = "${date}，$label" +
                                                                    if (date == today) "，今天" else ""
                                                            }) {
                                                                StatusPill(text, if (index == 0) colors.secondaryContainer
                                                                    else colors.tertiaryContainer, highlighted = date == today)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            FilledTonalButton(onClick = onRefresh, enabled = !isRefreshing) {
                if (isRefreshing) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text(if (isRefreshing) "更新中" else "立即更新")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

package vip.mystery0.pixel.snooze.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import vip.mystery0.pixel.snooze.history.AlarmHistoryRepository
import vip.mystery0.pixel.snooze.history.AlarmHistorySnapshot
import vip.mystery0.pixel.snooze.ui.component.*
import vip.mystery0.pixel.snooze.ui.theme.AppDimens

@Composable
internal fun AlarmHistoryContent(snapshot: AlarmHistorySnapshot, today: LocalDate, onOpen: (HistoryRecord) -> Unit) {
    val skips = snapshot.skipEvents.map {
        HistoryRecord(it.timestamp, it.packageName, it.title, it.text, "已发送跳过操作", null, true)
    }
    val notifications = snapshot.notificationExecutionEvents.map {
        val sent = it.action == AlarmHistoryRepository.ACTION_CLICK_SKIP
        HistoryRecord(
            it.timestamp, it.packageName, it.title, it.text,
            when (it.action) {
                AlarmHistoryRepository.ACTION_CLICK_SKIP -> "已发送跳过操作"
                AlarmHistoryRepository.ACTION_IGNORE_NOTIFICATION -> "未执行跳过"
                else -> it.action.ifBlank { "处理结果未知" }
            }, it.reason, sent
        )
    }

    SectionHeading("自动跳过记录", skips.size.toString())
    if (skips.isEmpty()) {
        InlineEmptyState("还没有跳过记录", "今天是休息日且收到符合条件的闹钟通知后，发送的跳过操作会记录在这里。")
    } else {
        RecordGroup(skips, today, 3, onOpen)
        Text("记录仅代表已发送跳过操作，不代表系统闹钟最终响铃状态。", Modifier.padding(start = 4.dp, top = 8.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SectionHeading("最近 ${AlarmHistoryRepository.MAX_NOTIFICATION_EVENT_COUNT} 次闹钟通知")
    if (notifications.isEmpty()) {
        InlineEmptyState("尚未收到闹钟通知", "收到目标时钟应用的通知后，这里会保留最近的处理结果和原因。")
    } else {
        RecordGroup(notifications, today, 1, onOpen)
    }
}

internal data class HistoryRecord(
    val timestamp: Long,
    val packageName: String,
    val title: String?,
    val text: String?,
    val result: String,
    val reason: String?,
    val sent: Boolean
) : HomeDialogState

@Composable
private fun RecordGroup(records: List<HistoryRecord>, today: LocalDate, limit: Int, onOpen: (HistoryRecord) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val extra = records.size - limit
    val visible = if (expanded) records else records.take(limit)
    val colors = MaterialTheme.colorScheme
    SettingsGroup(visible.size + if (extra > 0) 1 else 0) { index ->
        if (index == visible.size) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AppDimens.MinTouchTarget)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(horizontal = AppDimens.RowHorizontalPadding, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        expanded -> if (limit == 1) "收起通知详情" else "收起记录"
                        limit == 1 -> "展开其余 $extra 条通知"
                        else -> "查看其余 $extra 条"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary
                )
            }
        } else {
            val record = visible[index]
            SettingsPreference(
                title = {
                    val label = listOfNotNull(record.title, record.text).firstOrNull { it.isNotBlank() }
                    Text(label ?: "无标题闹钟通知", maxLines = 2, overflow = TextOverflow.Ellipsis)
                },
                summary = {
                    record.reason?.takeIf { it.isNotBlank() }?.let {
                        Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(record.timestamp.historyTime(today), style = MaterialTheme.typography.bodySmall)
                },
                onClick = { onOpen(record) },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val label = if (record.sent) "已发送" else if (record.result == "未执行跳过") "未跳过" else "未知"
                        StatusPill(label, if (record.sent) colors.secondaryContainer else colors.surfaceContainerHighest)
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                    }
                }
            )
        }
    }
}

@Composable
internal fun HistoryRecordDetailDialog(record: HistoryRecord, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val time = record.timestamp.historyTime(LocalDate.now(), exact = true)
    val fields = listOf("来源包名" to record.packageName, "通知标题" to record.title, "通知正文" to record.text)
    AlertDialog(
        shape = RoundedCornerShape(AppDimens.DialogRadius),
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("记录详情", Modifier.weight(1f))
                IconButton(onClick = {
                    val info = buildString {
                        appendLine(record.result)
                        record.reason?.let { appendLine(it) }
                        appendLine(time)
                        fields.forEach { (label, value) -> appendLine("$label：${value ?: "未提供"}") }
                    }
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("闹钟排查信息", info))
                    Toast.makeText(context, "已复制排查信息", Toast.LENGTH_SHORT).show()
                }) { Icon(Icons.Rounded.ContentCopy, "复制排查信息") }
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusPill(record.result, if (record.sent) colors.secondaryContainer else colors.surfaceContainerHighest)
                Text(time)
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        record.reason?.let { HistoryDetailField("处理原因", it) }
                        Surface(shape = RoundedCornerShape(AppDimens.InputCornerRadius), color = colors.surfaceContainerHighest) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                fields.forEach { (label, value) -> HistoryDetailField(label, value) }
                            }
                        }
                    }
                }
                if (record.sent) Text("此记录仅表示已发送跳过操作，不代表已确认系统闹钟最终状态。")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun HistoryDetailField(label: String, value: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value?.takeIf { it.isNotBlank() } ?: "未提供", style = MaterialTheme.typography.bodyMedium)
    }
}

private fun Long.historyTime(today: LocalDate, exact: Boolean = false): String {
    val time = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())
    if (exact) return time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX"))
    val day = when (time.toLocalDate()) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> time.format(DateTimeFormatter.ofPattern(if (time.year == today.year) "MM月dd日" else "yyyy年MM月dd日"))
    }
    return "$day ${time.format(DateTimeFormatter.ofPattern("HH:mm"))}"
}

package vip.mystery0.pixel.snooze.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vip.mystery0.pixel.snooze.history.AlarmHistoryRepository
import vip.mystery0.pixel.snooze.history.AlarmHistorySnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun AlarmHistoryContent(
    snapshot: AlarmHistorySnapshot,
    listenerEnabled: Boolean,
    onOpenListenerSettings: () -> Unit
) {
    var showAllSkips by rememberSaveable { mutableStateOf(false) }
    var showNotifications by rememberSaveable { mutableStateOf(false) }
    var selectedRecord by remember { mutableStateOf<HistoryRecord?>(null) }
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

    HistoryCard("自动跳过闹钟记录", "最近保存 ${skips.size} 条 · 记录跳过操作，不代表响铃确认") {
        if (skips.isEmpty()) {
            HistoryEmptyState(
                "还没有跳过记录",
                "今天是休息日且收到符合条件的闹钟通知后，发送的跳过操作会显示在这里。",
                listenerEnabled, onOpenListenerSettings
            )
        } else {
            val visibleRecords = if (showAllSkips) skips else skips.take(3)
            visibleRecords.forEachIndexed { index, record ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                HistoryRecordRow(record) { selectedRecord = record }
            }
            if (skips.size > 3) {
                TextButton(onClick = { showAllSkips = !showAllSkips }) {
                    Text(if (showAllSkips) "收起记录" else "查看其余 ${skips.size - 3} 条")
                }
            }
        }
    }

    HistoryCard(
        "最近 ${AlarmHistoryRepository.MAX_NOTIFICATION_EVENT_COUNT} 次闹钟通知",
        "通知处理详情 · 用于排查未跳过的原因"
    ) {
        if (notifications.isEmpty()) {
            HistoryEmptyState(
                "尚未收到闹钟通知",
                "收到目标时钟应用的通知后，这里会保留最近的处理结果和原因。",
                listenerEnabled, onOpenListenerSettings
            )
        } else {
            if (!showNotifications) {
                val latest = notifications.first()
                Text("最近一次 · ${latest.timestamp.historyTime()}", style = MaterialTheme.typography.labelMedium)
                Text(latest.result, style = MaterialTheme.typography.bodyMedium)
                Text(
                    latest.reason.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            } else {
                notifications.forEachIndexed { index, record ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    HistoryRecordRow(record) { selectedRecord = record }
                }
            }
            TextButton(onClick = { showNotifications = !showNotifications }) {
                Text(if (showNotifications) "收起通知详情" else "展开 ${notifications.size} 条通知")
            }
        }
    }

    selectedRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { selectedRecord = null },
            title = { Text("记录详情") },
            text = {
                SelectionContainer {
                    Column(
                        modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HistoryDetailField("处理结果", record.result)
                        record.reason?.let { HistoryDetailField("处理原因", it) }
                        HistoryDetailField("记录时间", record.timestamp.historyTime(exact = true))
                        HistoryDetailField("来源包名", record.packageName)
                        HistoryDetailField("通知标题", record.title)
                        HistoryDetailField("通知正文", record.text)
                        if (record.sent) Text("此记录表示跳过操作已发送，不代表已确认系统闹钟最终状态。")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedRecord = null }) { Text("关闭") } }
        )
    }
}

private data class HistoryRecord(
    val timestamp: Long,
    val packageName: String,
    val title: String?,
    val text: String?,
    val result: String,
    val reason: String?,
    val sent: Boolean
)

@Composable
private fun HistoryCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        tonalElevation = 1.dp,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun HistoryRecordRow(record: HistoryRecord, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "查看记录详情", onClick = onClick).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            listOfNotNull(record.title, record.text).firstOrNull { it.isNotBlank() } ?: "无标题闹钟通知",
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Surface(
            color = if (record.sent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.small
        ) {
            Text(record.result, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
        }
        record.reason?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(record.timestamp.historyTime(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("查看详情", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun HistoryEmptyState(title: String, description: String, listenerEnabled: Boolean, onOpenSettings: () -> Unit) {
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!listenerEnabled) {
            Text("通知监听尚未开启，无法接收并处理闹钟通知。", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onOpenSettings) { Text("开启通知监听") }
        }
    }
}

@Composable
private fun HistoryDetailField(label: String, value: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value?.takeIf { it.isNotBlank() } ?: "未提供", style = MaterialTheme.typography.bodyMedium)
    }
}

private fun Long.historyTime(exact: Boolean = false): String {
    val time = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())
    if (exact) return time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX"))
    val today = LocalDate.now()
    val day = when (time.toLocalDate()) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> time.format(DateTimeFormatter.ofPattern(if (time.year == today.year) "MM月dd日" else "yyyy年MM月dd日"))
    }
    return "$day ${time.format(DateTimeFormatter.ofPattern("HH:mm"))}"
}

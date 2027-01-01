package vip.mystery0.pixel.snooze.ui.home

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import java.time.LocalDate
import vip.mystery0.pixel.snooze.R
import vip.mystery0.pixel.snooze.temporaryrest.*
import vip.mystery0.pixel.snooze.ui.component.*

@Composable
fun TemporaryRestCard(
    state: TemporaryRestState,
    today: LocalDate,
    onCheckedChange: (Boolean) -> Unit,
    onConfigure: () -> Unit
) {
    val active = state.isActive(today)
    val colors = MaterialTheme.colorScheme
    val badgeColor = if (active) colors.primary else colors.primaryContainer
    val iconColor = if (active) colors.onPrimary else colors.onPrimaryContainer
    SettingsGroup(2, active = { active }) { index ->
        if (index == 0) {
            SettingsSwitchPreference(
                value = active, onValueChange = onCheckedChange,
                title = { Text("临时休息") },
                summary = { Text(if (active) state.summaryText(today) else "临时请假时，今天按休息日处理") },
                icon = { SettingsIconBadge(painterResource(R.drawable.ic_temporary_rest), badgeColor, iconColor) }
            )
        } else {
            SettingsPreference(
                title = { Text(if (active) "修改有效时长" else "设置有效时长") },
                icon = { SettingsIconBadge(Icons.Rounded.Schedule, badgeColor, iconColor) },
                showChevron = true, onClick = onConfigure
            )
        }
    }
}

private enum class DurationChoice { TODAY, DATE, MANUAL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemporaryRestDurationDialog(
    state: TemporaryRestState,
    today: LocalDate,
    onApply: (LocalDate?) -> Unit,
    onDisable: () -> Unit,
    onDismiss: () -> Unit
) {
    val active = state.isActive(today)
    var endDate by rememberSaveable {
        mutableStateOf((state as? TemporaryRestState.UntilDate)?.endDate?.takeIf { it > today })
    }
    var choice by rememberSaveable {
        mutableStateOf(when {
            state == TemporaryRestState.UntilDisabled -> DurationChoice.MANUAL
            endDate != null -> DurationChoice.DATE
            else -> DurationChoice.TODAY
        })
    }
    var picking by rememberSaveable { mutableStateOf(false) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    if (picking) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = maxOf(endDate ?: today, today).toEpochDay() * MILLIS_PER_DAY,
            selectableDates = remember(today) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= today.toEpochDay() * MILLIS_PER_DAY
                }
            }
        )
        val back = { picking = false; invalid = false }
        DatePickerDialog(
            onDismissRequest = back,
            confirmButton = {
                TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                    picker.selectedDateMillis?.let {
                        val date = LocalDate.ofEpochDay(it / MILLIS_PER_DAY)
                        if (date < LocalDate.now()) invalid = true else {
                            endDate = date
                            choice = DurationChoice.DATE
                            back()
                        }
                    }
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = back) { Text("返回") } }
        ) {
            if (invalid) Text("请重新选择今天或之后的日期", color = MaterialTheme.colorScheme.error)
            DatePicker(picker)
        }
        return
    }

    AppEditDialog(
        title = "临时休息", onDismiss = onDismiss,
        confirmLabel = if (active) "保存" else "开启",
        onConfirm = {
            val now = LocalDate.now()
            when (choice) {
                DurationChoice.TODAY -> onApply(now)
                DurationChoice.MANUAL -> onApply(null)
                DurationChoice.DATE -> {
                    val date = endDate
                    if (date == null || date < now) invalid = true else onApply(date)
                }
            }
        }
    ) {
        Text("开启期间，今天按休息日处理，原有排班规则保持不变。")
        val choices = DurationChoice.entries
        SettingsGroup(choices.size, Modifier.selectableGroup(), active = { choices[it] == choice }) { index ->
            val option = choices[index]
            val (title, summary) = when (option) {
                DurationChoice.TODAY -> "仅今天" to "次日自动恢复原排班"
                DurationChoice.DATE -> "至指定日期" to (endDate?.let { "有效至 ${it.year} 年 ${it.monthValue} 月 ${it.dayOfMonth} 日（含当天）" }
                    ?: "点击选择结束日期 ›")
                DurationChoice.MANUAL -> "直到手动关闭" to "持续按休息日处理"
            }
            SettingsRadioPreference(title, summary, option == choice) {
                invalid = false
                if (option == DurationChoice.DATE) picking = true else choice = option
            }
        }
        if (invalid) Text("日期已经变化，请重新选择结束日期", color = MaterialTheme.colorScheme.error)
        if (active) TextButton(onClick = onDisable) {
            Text("立即关闭临时休息", color = MaterialTheme.colorScheme.error)
        }
    }
}

fun requestTemporaryRestTile(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(
            context,
            "请下拉快捷设置并在编辑页面手动添加“临时休息”磁贴",
            Toast.LENGTH_LONG
        ).show()
        return
    }

    val statusBarManager = context.getSystemService(StatusBarManager::class.java)
    runCatching {
        statusBarManager.requestAddTileService(
            ComponentName(context, TemporaryRestTileService::class.java),
            context.getString(R.string.temporary_rest_tile_label),
            Icon.createWithResource(context, R.drawable.ic_temporary_rest),
            context.mainExecutor
        ) { result ->
            val message = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "快捷设置磁贴已添加"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "快捷设置磁贴已经存在"
                else -> "未添加快捷设置磁贴"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }.onFailure {
        Toast.makeText(
            context,
            "无法请求添加磁贴，请在快捷设置编辑页面手动添加",
            Toast.LENGTH_LONG
        ).show()
    }
}

private const val MILLIS_PER_DAY = 86_400_000L

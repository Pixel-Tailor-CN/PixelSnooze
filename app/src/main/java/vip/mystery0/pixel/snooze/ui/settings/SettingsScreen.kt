package vip.mystery0.pixel.snooze.ui.settings

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.util.Calendar
import kotlinx.coroutines.Deferred
import vip.mystery0.pixel.snooze.BuildConfig
import vip.mystery0.pixel.snooze.R
import vip.mystery0.pixel.snooze.holiday.HolidayDataConfig
import vip.mystery0.pixel.snooze.holiday.HolidayRefreshResult
import vip.mystery0.pixel.snooze.holiday.HolidayRepository
import vip.mystery0.pixel.snooze.preferences.UserPreferencesRepository
import vip.mystery0.pixel.snooze.reminder.HolidayReminderNotification
import vip.mystery0.pixel.snooze.reminder.HolidayReminderScheduler
import vip.mystery0.pixel.snooze.ui.component.*
import vip.mystery0.pixel.snooze.ui.home.requestTemporaryRestTile
import vip.mystery0.pixel.snooze.ui.theme.AppDimens
import vip.mystery0.pixel.snooze.widget.HolidaySnoozeWidgetReceiver

private enum class SettingsDialog { TIME, SOURCE }

// 保留仓库已发起的请求，旋转屏幕时重新等待同一次检测。
class SourceUpdateState : ViewModel() {
    var request by mutableStateOf<Deferred<HolidayRefreshResult>?>(null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    holidayRepository: HolidayRepository,
    preferencesRepository: UserPreferencesRepository,
    holidayReminderScheduler: HolidayReminderScheduler,
    notification: HolidayReminderNotification,
    sourceUpdate: SourceUpdateState,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val behavior = TopAppBarDefaults.pinnedScrollBehavior()
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    var autoUpdate by remember { mutableStateOf(preferencesRepository.isAutoUpdateHolidayEnabled()) }
    var url by remember { mutableStateOf(preferencesRepository.holidayDataUrl()) }
    var enabled by remember { mutableStateOf(preferencesRepository.isHolidayReminderEnabled()) }
    var available by remember { mutableStateOf(notification.canPostReminders()) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var hour by remember { mutableIntStateOf(preferencesRepository.holidayReminderHour()) }
    var minute by remember { mutableIntStateOf(preferencesRepository.holidayReminderMinute()) }
    var use24h by remember { mutableStateOf(DateFormat.is24HourFormat(context)) }

    LifecycleResumeEffect(Unit) {
        available = notification.canPostReminders()
        enabled = preferencesRepository.isHolidayReminderEnabled()
        use24h = DateFormat.is24HourFormat(context)
        if (available) denied = false
        onPauseOrDispose {}
    }

    fun setReminder(value: Boolean) {
        enabled = value
        preferencesRepository.updateHolidayReminderEnabled(value)
        if (value) holidayReminderScheduler.scheduleNextReminder() else holidayReminderScheduler.cancelReminder()
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        available = notification.canPostReminders()
        denied = !available
        setReminder(granted && available)
    }
    val colors = MaterialTheme.colorScheme
    val time = DateFormat.getTimeFormat(context).format(Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }.time)
    val blocked = !available && (enabled || denied)
    val sections = listOf(
        SettingsSection("shortcuts", "提醒与快捷入口", listOf(
            SettingsEntry("reminder") {
                SettingsSwitchPreference(
                    value = enabled && available,
                    onValueChange = { value ->
                        if (value) notification.ensureChannel()
                        if (!value) setReminder(false)
                        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (!notification.canPostReminders()) {
                            available = false
                            denied = true
                        } else setReminder(true)
                    },
                    title = { Text("调休与节假日提醒") },
                    summary = { Text("在调休补班或放假前一天提醒") },
                    icon = { SettingsIconBadge(Icons.Rounded.Notifications) }
                )
            },
            SettingsEntry("time") {
                SettingsPreference(
                    title = { Text("提醒时间") },
                    summary = { Text("前一天 $time" + if (enabled && available) "" else " · 开启提醒后生效") },
                    icon = { SettingsIconBadge(Icons.Rounded.Schedule) },
                    enabled = enabled && available, showChevron = true, onClick = { dialog = SettingsDialog.TIME }
                )
            },
            SettingsEntry("tile") {
                SettingsPreference(
                    title = { Text("添加快捷设置磁贴") },
                    summary = { Text("下拉快捷设置，一键开关今日临时休息") },
                    icon = { SettingsIconBadge(painterResource(R.drawable.ic_temporary_rest)) },
                    showChevron = true, onClick = { requestTemporaryRestTile(context) }
                )
            },
            SettingsEntry("widget") {
                SettingsPreference(
                    title = { Text("添加桌面小部件") },
                    summary = { Text("在主屏幕查看今日作息并开关临时休息") },
                    icon = { SettingsIconBadge(Icons.Rounded.Widgets) },
                    showChevron = true, onClick = { context.pinWidget() }
                )
            }
        )),
        SettingsSection("data", "节假日数据", listOf(
            SettingsEntry("auto_update") {
                SettingsSwitchPreference(
                    value = autoUpdate,
                    onValueChange = { autoUpdate = it; holidayRepository.setAutoUpdateEnabled(it) },
                    title = { Text("自动更新调休日历") },
                    summary = { Text(if (autoUpdate) "联网时定期后台更新，缺少所需年份时加快重试"
                        else "已关闭自动更新，仍可在首页手动更新") },
                    icon = { SettingsIconBadge(Icons.Rounded.Sync, colors.secondaryContainer, colors.onSecondaryContainer) }
                )
            },
            SettingsEntry("source") {
                SettingsPreference(
                    title = { Text("云端数据地址") },
                    summary = {
                        Text(if (preferencesRepository.isUsingDefaultHolidayDataUrl()) "默认中国大陆数据源"
                            else "自定义 · ${url.toUri().host.orEmpty()}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    icon = { SettingsIconBadge(Icons.Rounded.CloudSync, colors.secondaryContainer, colors.onSecondaryContainer) },
                    showChevron = true, onClick = { dialog = SettingsDialog.SOURCE }
                )
            },
            SettingsEntry("guide") {
                SettingsPreference(
                    title = { Text("自建节假日数据指南") },
                    summary = { Text("查看 JSON 格式、字段说明和生成方法") },
                    icon = { SettingsIconBadge(Icons.AutoMirrored.Rounded.Article, colors.secondaryContainer, colors.onSecondaryContainer) },
                    external = true, onClick = { context.openExternalUrl(HolidayDataConfig.CUSTOM_DATA_GUIDE_URL) }
                )
            }
        )),
        SettingsSection("about", "关于", listOf(
            SettingsEntry("version") {
                SettingsPreference(
                    title = { Text("应用版本") },
                    summary = { Text("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})") },
                    icon = { SettingsIconBadge(Icons.Rounded.Info, colors.tertiaryContainer, colors.onTertiaryContainer) }
                )
            },
            SettingsEntry("github") {
                SettingsPreference(
                    title = { Text("GitHub 开源仓库") }, summary = { Text("查看源代码与提交反馈") },
                    icon = { SettingsIconBadge(painterResource(R.drawable.ic_github), colors.tertiaryContainer, colors.onTertiaryContainer) },
                    external = true, onClick = { context.openExternalUrl("https://github.com/Pixel-Tailor-CN/PixelSnooze") }
                )
            },
            SettingsEntry("pixel_tailor") {
                SettingsPreference(
                    title = { Text("Pixel Tailor") }, summary = { Text("为中国 Pixel 用户精心缝补纯净 Android 体验") },
                    icon = { SettingsIconBadge(painterResource(R.drawable.ic_pixel_tailor), colors.surfaceContainerHighest, Color.Unspecified) },
                    external = true, onClick = { context.openExternalUrl("https://pixel.mystery0.app") }
                )
            },
            SettingsEntry("telegram") {
                SettingsPreference(
                    title = { Text("Telegram 频道") }, summary = { Text("关注频道获取最新动态") },
                    icon = { SettingsIconBadge(Icons.Rounded.Forum, colors.tertiaryContainer, colors.onTertiaryContainer) },
                    external = true, onClick = { context.openExternalUrl("https://t.me/pixel_tailor_cn") }
                )
            }
        ))
    )
    Scaffold(
        modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
        containerColor = colors.surface,
        topBar = { AppTopBar("设置", behavior, onNavigateBack) }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = AppDimens.PageHorizontalPadding,
                end = AppDimens.PageHorizontalPadding, bottom = AppDimens.PageBottomPadding)
        ) {
            if (blocked) item("permission") {
                NoticeBanner(
                    "请开启应用通知和提醒渠道。发送权限不影响闹钟自动跳过。",
                    "提醒通知不可用", true, Icons.Rounded.NotificationsOff, "去设置"
                ) {
                    notification.ensureChannel()
                    context.openExternalPage(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }
            }
            sections.forEachIndexed { index, section ->
                item(section.key) {
                    section.title?.let { SectionHeading(it, first = index == 0) }
                    SettingsGroup(section.rows.size) { row ->
                        val entry = section.rows[row]
                        key(entry.key) { entry.content() }
                    }
                }
            }
        }
    }
    when (dialog) {
        SettingsDialog.TIME -> ReminderTimePickerDialog(hour, minute, use24h, { dialog = null }) { h, m ->
            preferencesRepository.updateHolidayReminderTime(h, m)
            hour = h
            minute = m
            if (enabled) holidayReminderScheduler.scheduleNextReminder()
            dialog = null
        }
        SettingsDialog.SOURCE -> HolidayDataUrlDialog(url, holidayRepository, sourceUpdate, { dialog = null }) {
            url = preferencesRepository.holidayDataUrl()
            dialog = null
        }
        null -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePickerDialog(
    hour: Int, minute: Int, use24h: Boolean, onDismiss: () -> Unit, save: (Int, Int) -> Unit
) {
    val picker = rememberTimePickerState(hour, minute, use24h)
    AlertDialog(
        modifier = Modifier
            .padding(horizontal = AppDimens.PageHorizontalPadding)
            .widthIn(max = 380.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        shape = RoundedCornerShape(AppDimens.DialogRadius),
        onDismissRequest = onDismiss,
        title = { Text("提醒时间") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state = picker, layoutType = TimePickerLayoutType.Vertical)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        confirmButton = { Button(onClick = { save(picker.hour, picker.minute) }) { Text("保存") } }
    )
}

@Composable
private fun HolidayDataUrlDialog(
    initial: String,
    repository: HolidayRepository,
    update: SourceUpdateState,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    var input by rememberSaveable { mutableStateOf(initial) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val request = update.request
    val checking = request != null
    val restoring = input.isBlank()
    LaunchedEffect(request) {
        if (request != null) {
            val result = request.await()
            update.request = null
            if (result.success) {
                Toast.makeText(context, if (restoring) "已恢复默认节假日数据地址" else "节假日数据已检测并缓存",
                    Toast.LENGTH_SHORT).show()
                onSaved()
            } else error = result.errorMessage ?: "节假日数据不可用"
        }
    }
    AppEditDialog(
        title = "云端数据地址", onDismiss = onDismiss, busy = checking,
        confirmLabel = if (restoring) "确认恢复" else "检测并保存",
        onConfirm = {
            val url = input.trim()
            val uri = url.toUri()
            if (!restoring && (!uri.scheme.equals("https", true) || uri.host.isNullOrBlank() || url.any { it.isWhitespace() })) {
                error = "请输入有效的 https:// 地址"
            } else if (update.request == null) {
                error = null
                update.request = if (restoring) repository.resetToDefault() else repository.switchSource(url)
            }
        }
    ) {
        Text("保存前会检测地址并缓存可用数据，检测失败时保留原地址。")
        OutlinedTextField(
            value = input, onValueChange = { input = it; error = null },
            label = { Text("HTTPS 地址") }, shape = RoundedCornerShape(AppDimens.InputCornerRadius),
            enabled = !checking, isError = error != null, minLines = 2, maxLines = 5, modifier = Modifier.fillMaxWidth(),
            supportingText = {
                Text(error ?: when {
                    checking && restoring -> "正在恢复默认数据"
                    checking -> "正在检测并缓存节假日数据"
                    restoring -> "确认后将恢复默认数据源"
                    else -> "留空可恢复默认数据源"
                })
            }
        )
        if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
        TextButton(onClick = { input = ""; error = null }, enabled = !checking) { Text("恢复默认数据源") }
        Text("恢复默认将清除当前缓存并重置更新时间。", style = MaterialTheme.typography.bodySmall)
    }
}

private fun Context.pinWidget() {
    val accepted = runCatching {
        val manager = getSystemService(AppWidgetManager::class.java)
        manager.isRequestPinAppWidgetSupported &&
            manager.requestPinAppWidget(ComponentName(this, HolidaySnoozeWidgetReceiver::class.java), null, null)
    }.getOrDefault(false)
    if (!accepted) Toast.makeText(this, "无法自动添加，请长按桌面手动添加小部件", Toast.LENGTH_LONG).show()
}

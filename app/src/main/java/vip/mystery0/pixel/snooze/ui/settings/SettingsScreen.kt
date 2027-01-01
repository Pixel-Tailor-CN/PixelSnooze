package vip.mystery0.pixel.snooze.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import vip.mystery0.pixel.snooze.BuildConfig
import vip.mystery0.pixel.snooze.R
import vip.mystery0.pixel.snooze.holiday.HolidayDataConfig
import vip.mystery0.pixel.snooze.holiday.HolidayRepository
import vip.mystery0.pixel.snooze.preferences.UserPreferencesRepository
import vip.mystery0.pixel.snooze.reminder.HolidayReminderScheduler
import vip.mystery0.pixel.snooze.ui.component.SettingsEntry
import vip.mystery0.pixel.snooze.ui.component.SettingsIconBadge
import vip.mystery0.pixel.snooze.ui.component.SettingsPreference
import vip.mystery0.pixel.snooze.ui.component.SettingsRowContainer
import vip.mystery0.pixel.snooze.ui.component.SettingsSection
import vip.mystery0.pixel.snooze.ui.component.SettingsSwitchPreference
import vip.mystery0.pixel.snooze.widget.HolidaySnoozeWidgetReceiver

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    holidayRepository: HolidayRepository,
    preferencesRepository: UserPreferencesRepository,
    holidayReminderScheduler: HolidayReminderScheduler,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var autoUpdateHoliday by remember {
        mutableStateOf(preferencesRepository.isAutoUpdateHolidayEnabled())
    }
    var holidayDataUrl by remember { mutableStateOf(preferencesRepository.holidayDataUrl()) }
    var isUsingDefaultHolidayDataUrl by remember {
        mutableStateOf(preferencesRepository.isUsingDefaultHolidayDataUrl())
    }
    var showHolidayDataUrlDialog by remember { mutableStateOf(false) }

    var isReminderEnabled by remember {
        mutableStateOf(preferencesRepository.isHolidayReminderEnabled())
    }
    var reminderHour by remember {
        mutableIntStateOf(preferencesRepository.holidayReminderHour())
    }
    var reminderMinute by remember {
        mutableIntStateOf(preferencesRepository.holidayReminderMinute())
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            preferencesRepository.updateHolidayReminderEnabled(true)
            holidayReminderScheduler.scheduleNextReminder()
            isReminderEnabled = true
            Toast.makeText(context, "已开启调休与节假日提醒", Toast.LENGTH_SHORT).show()
        } else {
            preferencesRepository.updateHolidayReminderEnabled(false)
            holidayReminderScheduler.cancelReminder()
            isReminderEnabled = false
            Toast.makeText(context, "未授予通知权限，无法开启提醒", Toast.LENGTH_SHORT).show()
        }
    }

    fun onToggleReminder(enabled: Boolean) {
        if (enabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                preferencesRepository.updateHolidayReminderEnabled(true)
                holidayReminderScheduler.scheduleNextReminder()
                isReminderEnabled = true
            }
        } else {
            preferencesRepository.updateHolidayReminderEnabled(false)
            holidayReminderScheduler.cancelReminder()
            isReminderEnabled = false
        }
    }

    fun showTimePickerDialog() {
        TimePickerDialog(
            context,
            { _, selectedHour, selectedMinute ->
                preferencesRepository.updateHolidayReminderTime(selectedHour, selectedMinute)
                reminderHour = selectedHour
                reminderMinute = selectedMinute
                if (isReminderEnabled) {
                    holidayReminderScheduler.scheduleNextReminder()
                }
            },
            reminderHour,
            reminderMinute,
            true
        ).show()
    }

    val colors = MaterialTheme.colorScheme
    val sections = listOf(
        SettingsSection(
            key = "category_holiday_reminder",
            title = "提醒通知",
            rows = listOf(
                SettingsEntry("holiday_reminder_enabled") {
                    SettingsSwitchPreference(
                        value = isReminderEnabled,
                        onValueChange = ::onToggleReminder,
                        title = { Text("调休与节假日提醒") },
                        summary = { Text("在调休上班或节假日休息的前一天发出通知提醒") },
                        icon = {
                            SettingsIconBadge(
                                icon = Icons.Rounded.Notifications,
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            )
                        }
                    )
                },
                SettingsEntry("holiday_reminder_time") {
                    SettingsPreference(
                        title = { Text("提醒时间") },
                        summary = {
                            Text("前一天 %02d:%02d".format(reminderHour, reminderMinute))
                        },
                        enabled = isReminderEnabled,
                        icon = {
                            SettingsIconBadge(
                                icon = Icons.Rounded.Schedule,
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            )
                        },
                        showChevron = true,
                        onClick = ::showTimePickerDialog
                    )
                },
                SettingsEntry("add_desktop_widget") {
                    SettingsPreference(
                        title = { Text("添加桌面小部件") },
                        summary = { Text("将作息与闹钟预告小部件添加到主屏幕") },
                        icon = {
                            SettingsIconBadge(
                                icon = Icons.Rounded.Widgets,
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer
                            )
                        },
                        showChevron = true,
                        onClick = {
                            val appWidgetManager = context.getSystemService(AppWidgetManager::class.java)
                            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                val provider = ComponentName(context, HolidaySnoozeWidgetReceiver::class.java)
                                appWidgetManager.requestPinAppWidget(provider, null, null)
                            } else {
                                Toast.makeText(
                                    context,
                                    "当前桌面不支持自动添加小部件，请长按桌面手动添加",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
            )
        ),
        SettingsSection(
            key = "category_holiday_data",
            title = "节假日数据",
            rows = listOf(
                SettingsEntry("auto_update_holiday") {
                    SettingsSwitchPreference(
                        value = autoUpdateHoliday,
                        onValueChange = { enabled ->
                            autoUpdateHoliday = enabled
                            holidayRepository.setAutoUpdateEnabled(enabled)
                        },
                        title = { Text("自动更新调休日历") },
                        summary = { Text("有网络时定期在后台更新调休日历，跨年或当年数据缺失时自动加快重试") },
                        icon = {
                            SettingsIconBadge(
                                icon = Icons.Rounded.Sync,
                                containerColor = colors.secondaryContainer,
                                contentColor = colors.onSecondaryContainer
                            )
                        }
                    )
                },
                SettingsEntry("holiday_data_url") {
                    SettingsPreference(
                        title = { Text("云端数据地址") },
                        summary = {
                            Text(holidayDataUrl.summaryText(isUsingDefaultHolidayDataUrl))
                        },
                        icon = {
                            SettingsIconBadge(
                                icon = Icons.Rounded.CloudSync,
                                containerColor = colors.secondaryContainer,
                                contentColor = colors.onSecondaryContainer
                            )
                        },
                        showChevron = true,
                        onClick = { showHolidayDataUrlDialog = true }
                    )
                },
                SettingsEntry("custom_holiday_data_guide") {
                    SettingsPreference(
                        title = { Text("自建节假日数据指南") },
                        summary = { Text("查看 JSON 格式、字段含义和推荐生成方案") },
                        icon = {
                            SettingsIconBadge(
                                icon = Icons.AutoMirrored.Rounded.Article,
                                containerColor = colors.secondaryContainer,
                                contentColor = colors.onSecondaryContainer
                            )
                        },
                        external = true,
                        onClick = { context.openUrl(HolidayDataConfig.CUSTOM_DATA_GUIDE_URL) }
                    )
                }
            )
        ),
        SettingsSection(
            key = "category_about",
            title = "关于",
            rows = listOf(
                SettingsEntry("version_name") {
                    SettingsPreference(
                        title = { Text("版本名称") },
                        summary = { Text(BuildConfig.VERSION_NAME) },
                        icon = {
                            SettingsIconBadge(
                                icon = Icons.Rounded.Info,
                                containerColor = colors.tertiaryContainer,
                                contentColor = colors.onTertiaryContainer
                            )
                        }
                    )
                },
                SettingsEntry("version_code") {
                    SettingsPreference(
                        title = { Text("版本号") },
                        summary = { Text(BuildConfig.VERSION_CODE.toString()) },
                        icon = {
                            SettingsIconBadge(
                                icon = Icons.Filled.PrivacyTip,
                                containerColor = colors.tertiaryContainer,
                                contentColor = colors.onTertiaryContainer
                            )
                        }
                    )
                },
                SettingsEntry("pixel_tailor") {
                    SettingsPreference(
                        title = { Text("Pixel Tailor") },
                        summary = { Text("为中国 Pixel 用户精心缝补纯净 Android 体验") },
                        icon = {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(colors.surfaceContainerHighest, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_pixel_tailor),
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        },
                        external = true,
                        onClick = { context.openUrl("https://pixel.mystery0.app") }
                    )
                },
                SettingsEntry("telegram_channel") {
                    SettingsPreference(
                        title = { Text("Telegram 频道") },
                        summary = { Text("关注 Telegram 频道获取最新动态") },
                        icon = {
                            SettingsIconBadge(
                                icon = Icons.Rounded.Forum,
                                containerColor = colors.tertiaryContainer,
                                contentColor = colors.onTertiaryContainer
                            )
                        },
                        external = true,
                        onClick = { context.openUrl("https://t.me/pixel_tailor_cn") }
                    )
                }
            )
        )
    )

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                title = {
                    Text(
                        text = "设置",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding(),
                bottom = 24.dp
            )
        ) {
            sections.forEachIndexed { sectionIndex, section ->
                if (section.title != null) {
                    item(key = section.key, contentType = "heading") {
                        Text(
                            text = section.title,
                            modifier = Modifier
                                .padding(
                                    start = 4.dp,
                                    top = if (sectionIndex == 0) 12.dp else 24.dp,
                                    bottom = 8.dp
                                )
                                .semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                section.rows.forEachIndexed { index, row ->
                    item(key = row.key, contentType = "setting") {
                        val bottom = if (index == section.rows.lastIndex) 0.dp else 2.dp
                        Box(modifier = Modifier.padding(bottom = bottom)) {
                            SettingsRowContainer(
                                first = index == 0,
                                last = index == section.rows.lastIndex,
                                content = row.content
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHolidayDataUrlDialog) {
        fun finishUpdate(message: String) {
            holidayDataUrl = preferencesRepository.holidayDataUrl()
            isUsingDefaultHolidayDataUrl = preferencesRepository.isUsingDefaultHolidayDataUrl()
            showHolidayDataUrlDialog = false
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }

        HolidayDataUrlDialog(
            initialUrl = holidayDataUrl,
            onDismiss = { showHolidayDataUrlDialog = false },
            onSave = { url, onComplete ->
                scope.launch {
                    val result = if (url.isEmpty()) {
                        holidayRepository.resetToDefault().await()
                    } else {
                        holidayRepository.switchSource(url).await()
                    }
                    if (result.success) {
                        finishUpdate(if (url.isEmpty()) "已恢复默认节假日数据地址" else "节假日数据已检测并缓存")
                        onComplete(null)
                    } else {
                        onComplete(result.errorMessage ?: "节假日数据不可用")
                    }
                }
            }
        )
    }
}

@Composable
private fun HolidayDataUrlDialog(
    initialUrl: String,
    onDismiss: () -> Unit,
    onSave: (String, (String?) -> Unit) -> Unit
) {
    var input by remember(initialUrl) { mutableStateOf(initialUrl) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isChecking by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }

    fun submit(url: String) {
        if (!url.isSupportedHolidayDataUrl()) {
            errorText = "请输入有效的 https:// 地址"
            return
        }
        isChecking = true
        restoring = url.isEmpty()
        errorText = null
        onSave(url) { failureMessage ->
            isChecking = false
            errorText = failureMessage
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!isChecking) onDismiss()
        },
        title = { Text("云端数据地址") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "保存前会先检测该地址并缓存一份可用数据。检测失败时不会保存 URL。",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        errorText = null
                    },
                    label = { Text("HTTPS URL") },
                    supportingText = {
                        Text(
                            errorText ?: if (isChecking) {
                                if (restoring) "正在恢复默认数据" else "正在检测并缓存节假日数据"
                            } else {
                                "留空或恢复默认将使用内置的默认数据源。"
                            }
                        )
                    },
                    enabled = !isChecking,
                    isError = errorText != null,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { submit(input.trim()) },
                enabled = !isChecking
            ) {
                Text(if (isChecking && !restoring) "检测中" else "保存")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { submit("") }, enabled = !isChecking) {
                    Text("恢复默认")
                }
                TextButton(onClick = onDismiss, enabled = !isChecking) {
                    Text("取消")
                }
            }
        }
    )
}

private fun String.summaryText(isDefault: Boolean): String {
    return if (isDefault) {
        "使用默认中国大陆数据源"
    } else {
        "使用自定义数据源：$this"
    }
}

private fun String.isSupportedHolidayDataUrl(): Boolean {
    if (isBlank()) return true
    val uri = toUri()
    return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
}

private fun Context.openUrl(url: String) {
    runCatching {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    }
}

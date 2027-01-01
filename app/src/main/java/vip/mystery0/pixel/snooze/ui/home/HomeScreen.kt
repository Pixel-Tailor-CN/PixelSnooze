package vip.mystery0.pixel.snooze.ui.home

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import vip.mystery0.pixel.snooze.R
import vip.mystery0.pixel.snooze.history.AlarmHistoryRepository
import vip.mystery0.pixel.snooze.holiday.HolidayCalendar
import vip.mystery0.pixel.snooze.holiday.HolidayCalendarState
import vip.mystery0.pixel.snooze.holiday.HolidayRepository
import vip.mystery0.pixel.snooze.notification.PixelSnoozeNotificationListenerService
import vip.mystery0.pixel.snooze.preferences.UserPreferencesRepository
import vip.mystery0.pixel.snooze.schedule.RestDayRepository
import vip.mystery0.pixel.snooze.schedule.summaryText
import vip.mystery0.pixel.snooze.temporaryrest.TemporaryRestManager
import vip.mystery0.pixel.snooze.temporaryrest.TemporaryRestState
import vip.mystery0.pixel.snooze.ui.component.SettingsIconBadge
import vip.mystery0.pixel.snooze.ui.component.SettingsPreference
import vip.mystery0.pixel.snooze.ui.component.SettingsRowContainer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    holidayRepository: HolidayRepository,
    preferencesRepository: UserPreferencesRepository,
    restDayRepository: RestDayRepository,
    temporaryRestManager: TemporaryRestManager,
    historyRepository: AlarmHistoryRepository,
    onOpenRestSchedule: () -> Unit,
    onOpenSettings: () -> Unit,
    showTemporaryRestDialog: Boolean,
    onShowTemporaryRestDialog: () -> Unit,
    onHideTemporaryRestDialog: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var listenerEnabled by remember { mutableStateOf(isNotificationListenerEnabled(context)) }
    var historySnapshot by remember { mutableStateOf(historyRepository.snapshot()) }
    var keyword by remember { mutableStateOf(preferencesRepository.keyword()) }
    var dismissWordsText by remember { mutableStateOf(preferencesRepository.dismissWordsText()) }
    var restRule by remember { mutableStateOf(restDayRepository.currentRule()) }
    var temporaryRestState by remember {
        mutableStateOf(temporaryRestManager.currentState())
    }
    var showKeywordDialog by remember { mutableStateOf(false) }
    var showDismissWordsDialog by remember { mutableStateOf(false) }
    var showCalendarDialog by remember { mutableStateOf(false) }
    var showOnboardingGuideDialog by remember {
        mutableStateOf(!preferencesRepository.hasSeenOnboardingGuide())
    }
    var isRefreshingCalendar by remember { mutableStateOf(false) }
    val calendarState = holidayRepository.calendarState.collectAsState().value
    var today by remember { mutableStateOf(LocalDate.now()) }
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        temporaryRestManager.refreshSurfaces()
        temporaryRestState = temporaryRestManager.currentState()
    }

    fun requestNotificationPermissionIfNeeded() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED &&
            temporaryRestManager.shouldRequestNotificationPermission()
        ) {
            temporaryRestManager.markNotificationPermissionRequested()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    DisposableEffect(
        lifecycleOwner,
        context,
        historyRepository,
        holidayRepository,
        restDayRepository,
        temporaryRestManager
    ) {
        val temporaryRestStateListener: (TemporaryRestState) -> Unit = { state ->
            mainHandler.post {
                temporaryRestState = state
            }
        }
        temporaryRestManager.addStateListener(temporaryRestStateListener)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerEnabled = isNotificationListenerEnabled(context)
                historySnapshot = historyRepository.snapshot()
                restRule = restDayRepository.currentRule()
                temporaryRestState = temporaryRestManager.currentState()
                today = LocalDate.now()
                holidayRepository.refreshIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            temporaryRestManager.removeStateListener(temporaryRestStateListener)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Pixel Snooze",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    IconButton(onClick = { showOnboardingGuideDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = "使用引导"
                        )
                    }
                    IconButton(
                        onClick = {
                            context.openUrl("https://github.com/Pixel-Tailor-CN/PixelSnooze")
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_github),
                            contentDescription = "GitHub"
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "设置"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "本地优先的节假日闹钟跳过工具",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            TemporaryRestCard(
                state = temporaryRestState,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        temporaryRestManager.enableToday()
                        requestNotificationPermissionIfNeeded()
                    } else {
                        temporaryRestManager.disable()
                    }
                    temporaryRestState = temporaryRestManager.currentState()
                },
                onConfigure = onShowTemporaryRestDialog,
                onAddTile = { requestTemporaryRestTile(context) }
            )

            // 核心配置收拢为一体式分组大卡片，项间仅保留 2dp 间距并按首尾调整圆角。
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val colors = MaterialTheme.colorScheme
                val calendarMissing = calendarState?.calendar?.missingYears(today)?.isNotEmpty() == true

                SettingsRowContainer(first = true, last = false) {
                    SettingsPreference(
                        title = { Text("通知监听") },
                        summary = {
                            Text(
                                text = if (listenerEnabled) "已启用" else "未启用 · 点击前往系统设置开启",
                                color = if (listenerEnabled) colors.onSurfaceVariant else colors.error
                            )
                        },
                        icon = {
                            SettingsIconBadge(
                                icon = if (listenerEnabled) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Rounded.NotificationsOff
                                },
                                containerColor = if (listenerEnabled) {
                                    colors.primaryContainer
                                } else {
                                    colors.errorContainer
                                },
                                contentColor = if (listenerEnabled) {
                                    colors.onPrimaryContainer
                                } else {
                                    colors.onErrorContainer
                                }
                            )
                        },
                        showChevron = true,
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    )
                }

                SettingsRowContainer(first = false, last = false) {
                    SettingsPreference(
                        title = { Text("关键词") },
                        summary = {
                            Text(
                                text = keyword,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = {
                            SettingsIconBadge(icon = Icons.AutoMirrored.Rounded.Label)
                        },
                        showChevron = true,
                        onClick = { showKeywordDialog = true }
                    )
                }

                SettingsRowContainer(first = false, last = false) {
                    SettingsPreference(
                        title = { Text("跳过按钮文本") },
                        summary = {
                            Text(
                                text = dismissWordsText.toSingleLineSummary(),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = {
                            SettingsIconBadge(icon = Icons.Rounded.AlarmOff)
                        },
                        showChevron = true,
                        onClick = { showDismissWordsDialog = true }
                    )
                }

                SettingsRowContainer(first = false, last = false) {
                    SettingsPreference(
                        title = { Text("休息日规则") },
                        summary = {
                            Text(
                                text = restRule.summaryText(),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = {
                            SettingsIconBadge(icon = Icons.Rounded.EventRepeat)
                        },
                        showChevron = true,
                        onClick = onOpenRestSchedule
                    )
                }

                SettingsRowContainer(first = false, last = true) {
                    SettingsPreference(
                        title = { Text("调休日历") },
                        summary = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(text = calendarState?.calendar?.summaryText() ?: "正在加载")
                                if (calendarState != null) {
                                    HolidaySyncStatus(calendarState, today)
                                }
                            }
                        },
                        icon = {
                            SettingsIconBadge(
                                icon = Icons.Rounded.CalendarMonth,
                                containerColor = if (calendarMissing) {
                                    colors.errorContainer
                                } else {
                                    colors.primaryContainer
                                },
                                contentColor = if (calendarMissing) {
                                    colors.onErrorContainer
                                } else {
                                    colors.onPrimaryContainer
                                }
                            )
                        },
                        showChevron = calendarState != null,
                        onClick = if (calendarState == null) null else ({ showCalendarDialog = true })
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !listenerEnabled
            ) {
                Text(if (listenerEnabled) "通知监听已开启" else "打开通知监听设置")
            }

            AlarmHistoryContent(
                snapshot = historySnapshot,
                listenerEnabled = listenerEnabled,
                onOpenListenerSettings = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            )
        }
    }

    if (showOnboardingGuideDialog) {
        OnboardingGuideDialog(
            listenerEnabled = listenerEnabled,
            onOpenNotificationListenerSettings = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            },
            onOpenRestSchedule = {
                onOpenRestSchedule()
            },
            onDismiss = {
                preferencesRepository.markOnboardingGuideSeen()
                showOnboardingGuideDialog = false
            }
        )
    }

    if (showTemporaryRestDialog) {
        TemporaryRestDurationDialog(
            state = temporaryRestState,
            onEnableToday = {
                temporaryRestManager.enableToday()
                temporaryRestState = temporaryRestManager.currentState()
                requestNotificationPermissionIfNeeded()
                onHideTemporaryRestDialog()
            },
            onEnableUntil = { endDate ->
                temporaryRestManager.enableUntil(endDate)
                temporaryRestState = temporaryRestManager.currentState()
                requestNotificationPermissionIfNeeded()
                onHideTemporaryRestDialog()
            },
            onEnableUntilDisabled = {
                temporaryRestManager.enableUntilDisabled()
                temporaryRestState = temporaryRestManager.currentState()
                requestNotificationPermissionIfNeeded()
                onHideTemporaryRestDialog()
            },
            onDisable = {
                temporaryRestManager.disable()
                temporaryRestState = TemporaryRestState.Disabled
                onHideTemporaryRestDialog()
            },
            onDismiss = onHideTemporaryRestDialog
        )
    }

    if (showKeywordDialog) {
        KeywordEditDialog(
            initialKeyword = keyword,
            onDismiss = { showKeywordDialog = false },
            onSave = { input ->
                preferencesRepository.updateKeyword(input)
                keyword = preferencesRepository.keyword()
                showKeywordDialog = false
                Toast.makeText(context, "关键词已保存", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showDismissWordsDialog) {
        DismissWordsEditDialog(
            initialText = dismissWordsText,
            onDismiss = { showDismissWordsDialog = false },
            onSave = { input ->
                preferencesRepository.updateDismissWords(input)
                dismissWordsText = preferencesRepository.dismissWordsText()
                showDismissWordsDialog = false
                Toast.makeText(context, "跳过按钮文本已保存", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showCalendarDialog && calendarState != null) {
        HolidayCalendarDialog(
            state = calendarState,
            today = today,
            isRefreshing = isRefreshingCalendar,
            onRefresh = {
                if (isRefreshingCalendar) return@HolidayCalendarDialog
                scope.launch {
                    isRefreshingCalendar = true
                    try {
                        val result = holidayRepository.refreshFromRemote().await()
                        Toast.makeText(
                            context,
                            if (result.success) "调休日历已更新" else result.errorMessage ?: "调休日历更新失败",
                            Toast.LENGTH_SHORT
                        ).show()
                    } finally {
                        isRefreshingCalendar = false
                    }
                }
            },
            onDismiss = { showCalendarDialog = false }
        )
    }
}

@Composable
private fun KeywordEditDialog(
    initialKeyword: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var input by remember(initialKeyword) { mutableStateOf(initialKeyword) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("关键词") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "当闹钟通知标题或正文命中这里的内容时，应用会继续尝试执行通知里的跳过操作。",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("关键词") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(input) }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun DismissWordsEditDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var input by remember(initialText) { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("跳过按钮文本") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "应用会在闹钟通知的按钮标题中查找这些文本，匹配到任意一项后执行对应操作。",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("每行一个文本") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(input) }) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun HolidaySyncStatus(state: HolidayCalendarState, today: LocalDate) {
    val lastSync = state.lastSyncTimeMillis
    val missing = state.calendar.missingYears(today)
    Text(
        text = if (lastSync == 0L) "尚未云端更新" else {
            val time = Instant.ofEpochMilli(lastSync).atZone(ZoneId.systemDefault())
            "上次云端更新 ${time.format(syncTimeFormatter)}"
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (missing.isNotEmpty()) {
        Text(
            text = "缺少 ${missing.joinToString("、")} 年节假日数据，请检查网络或手动更新",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun HolidayCalendarDialog(
    state: HolidayCalendarState,
    today: LocalDate,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("调休日历") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = state.calendar.summaryText(),
                    style = MaterialTheme.typography.bodyMedium
                )
                HolidaySyncStatus(state, today)
                state.calendar.years.forEach { yearData ->
                    Text(
                        text = "${yearData.year} 年（休息 ${yearData.holidayCount()}，调休上班 ${yearData.workdayCount()}）",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (yearData.holidays.isNotEmpty()) {
                        Text(
                            text = "休息日",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        yearData.holidays.sorted().forEach { date ->
                            Text(
                                text = date.format(calendarDateFormatter),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    if (yearData.workdays.isNotEmpty()) {
                        Text(
                            text = "调休上班",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        yearData.workdays.sorted().forEach { date ->
                            Text(
                                text = date.format(calendarDateFormatter),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onRefresh,
                enabled = !isRefreshing
            ) {
                Text(if (isRefreshing) "更新中" else "更新")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val enabledListeners = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    )
    if (enabledListeners.isNullOrBlank()) return false

    val expectedName = ComponentName(
        context,
        PixelSnoozeNotificationListenerService::class.java
    ).flattenToString()

    return TextUtils.split(enabledListeners, ":").any { it.equals(expectedName, ignoreCase = true) }
}

private val calendarDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val syncTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

private fun HolidayCalendar.yearRangeText(): String {
    if (populatedYears.isEmpty()) return "暂无有效年份"
    val firstYear = populatedYears.min()
    val lastYear = populatedYears.max()
    return if (firstYear == lastYear) {
        "$firstYear 年"
    } else {
        "$firstYear-$lastYear 年"
    }
}

private fun HolidayCalendar.summaryText(): String {
    return "${yearRangeText()} · 休息 ${holidayCount()} 天 · 补班 ${workdayCount()} 天"
}

private fun String.toSingleLineSummary(): String {
    return lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString("、")
}

private fun Context.openUrl(url: String) {
    runCatching {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    }
}

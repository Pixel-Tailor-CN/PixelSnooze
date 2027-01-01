package vip.mystery0.pixel.snooze.ui.home

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalDate
import kotlinx.coroutines.launch
import vip.mystery0.pixel.snooze.history.AlarmHistoryRepository
import vip.mystery0.pixel.snooze.holiday.HolidayCalendar
import vip.mystery0.pixel.snooze.holiday.HolidayRepository
import vip.mystery0.pixel.snooze.notification.PixelSnoozeNotificationListenerService
import vip.mystery0.pixel.snooze.preferences.UserPreferencesRepository
import vip.mystery0.pixel.snooze.schedule.*
import vip.mystery0.pixel.snooze.temporaryrest.TemporaryRestManager
import vip.mystery0.pixel.snooze.temporaryrest.TemporaryRestState
import vip.mystery0.pixel.snooze.temporaryrest.isActive
import vip.mystery0.pixel.snooze.ui.component.*
import vip.mystery0.pixel.snooze.ui.theme.AppDimens

internal sealed interface HomeDialogState : java.io.Serializable {
    data object Guide : HomeDialogState
    data object Duration : HomeDialogState
    data object Keyword : HomeDialogState
    data object DismissWords : HomeDialogState
    data object Calendar : HomeDialogState
}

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
    var dialog by rememberSaveable { mutableStateOf<HomeDialogState?>(null) }
    var guidePending by rememberSaveable { mutableStateOf(!preferencesRepository.hasSeenOnboardingGuide()) }
    LaunchedEffect(showTemporaryRestDialog, dialog, guidePending) {
        if (showTemporaryRestDialog) {
            dialog = HomeDialogState.Duration
            onHideTemporaryRestDialog()
        } else if (guidePending && dialog == null) {
            dialog = HomeDialogState.Guide
            guidePending = false
        }
    }
    var isRefreshingCalendar by remember { mutableStateOf(false) }
    val calendarState = holidayRepository.calendarState.collectAsState().value
    var today by remember { mutableStateOf(LocalDate.now()) }
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted && temporaryRestManager.currentState().isActive()) {
            Toast.makeText(context, "临时休息已开启（状态栏常驻通知未授权）", Toast.LENGTH_SHORT).show()
        }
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

    val behavior = TopAppBarDefaults.pinnedScrollBehavior()
    val colors = MaterialTheme.colorScheme
    val calendar = calendarState?.calendar
    val custom = restRule is RestScheduleRule.Custom
    val missing = calendar?.missingYears(today).orEmpty()
    val warn = !custom && missing.isNotEmpty()
    val decision = if (calendar != null || custom || temporaryRestState.isActive(today)) {
        restDayRepository.evaluateToday(today, restRule, temporaryRestState) { checkNotNull(calendar) }
    } else null
    val openListener = { context.openExternalPage(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }

    fun applyRest(end: LocalDate?) {
        if (end == null) temporaryRestManager.enableUntilDisabled() else temporaryRestManager.enableUntil(end)
        temporaryRestState = temporaryRestManager.currentState()
        dialog = null
        requestNotificationPermissionIfNeeded()
    }

    Scaffold(
        modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
        containerColor = colors.surface,
        topBar = {
            AppTopBar("Pixel Snooze", behavior) {
                IconButton(onClick = { dialog = HomeDialogState.Guide }) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, "使用引导")
                }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, "设置") }
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDimens.PageHorizontalPadding)
                .padding(top = AppDimens.FirstSectionPadding, bottom = AppDimens.PageBottomPadding)
        ) {
            TodayCard(decision, listenerEnabled)
            if (!listenerEnabled) {
                Spacer(Modifier.height(8.dp))
                NoticeBanner(
                    "暂时无法读取并自动跳过闹钟通知", "通知监听未开启", true,
                    Icons.Rounded.NotificationsOff, "去开启", openListener
                )
            }
            Spacer(Modifier.height(AppDimens.CardGap))
            TemporaryRestCard(
                state = temporaryRestState,
                today = today,
                onCheckedChange = {
                    if (it) {
                        temporaryRestManager.enableToday()
                        requestNotificationPermissionIfNeeded()
                    } else temporaryRestManager.disable()
                    temporaryRestState = temporaryRestManager.currentState()
                },
                onConfigure = { dialog = HomeDialogState.Duration }
            )
            SectionHeading("闹钟与休息日")
            SettingsGroup(5) { index ->
                when (index) {
                    0 -> SettingsPreference(
                        title = { Text("通知监听") },
                        summary = {
                            Text(if (listenerEnabled) "已开启" else "未开启 · 点击前往系统设置开启",
                                color = if (listenerEnabled) colors.onSurfaceVariant else colors.error)
                        },
                        icon = {
                            if (listenerEnabled) SettingsIconBadge(Icons.Rounded.NotificationsActive)
                            else SettingsIconBadge(Icons.Rounded.NotificationsOff, colors.errorContainer, colors.onErrorContainer)
                        },
                        external = true, onClick = openListener
                    )
                    1 -> SettingsPreference(
                        title = { Text("关键词") },
                        summary = {
                            Text(keyword.ifBlank { "未设置（不会匹配任何闹钟）" }, maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (keyword.isBlank()) colors.error else colors.onSurfaceVariant)
                        },
                        icon = { SettingsIconBadge(Icons.AutoMirrored.Rounded.Label) },
                        showChevron = true, onClick = { dialog = HomeDialogState.Keyword }
                    )
                    2 -> SettingsPreference(
                        title = { Text("跳过按钮文本") },
                        summary = {
                            val words = dismissWordsText.lines()
                            val suffix = if (words.size > 3) " 等 ${words.size} 项" else ""
                            Text(words.take(3).joinToString("、") + suffix, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        },
                        icon = { SettingsIconBadge(Icons.Rounded.AlarmOff) },
                        showChevron = true, onClick = { dialog = HomeDialogState.DismissWords }
                    )
                    3 -> SettingsPreference(
                        title = { Text("休息日规则") },
                        summary = { Text(restRule.summaryText(today), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        icon = { SettingsIconBadge(Icons.Rounded.EventRepeat) },
                        showChevron = true, onClick = onOpenRestSchedule
                    )
                    4 -> SettingsPreference(
                        title = { Text("调休日历") },
                        summary = {
                            Text(calendar?.summaryText() ?: "正在加载", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val note = when {
                                missing.isNotEmpty() -> "暂无 ${missing.joinToString("、")} 年有效数据"
                                calendarState?.lastSyncTimeMillis == 0L -> "尚未云端更新"
                                else -> null
                            }
                            if (note != null) Text(note, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = if (warn) colors.error else colors.onSurfaceVariant)
                        },
                        icon = {
                            if (warn) SettingsIconBadge(Icons.Rounded.CalendarMonth, colors.errorContainer, colors.onErrorContainer)
                            else SettingsIconBadge(Icons.Rounded.CalendarMonth)
                        },
                        enabled = calendar != null, showChevron = calendar != null,
                        onClick = { dialog = HomeDialogState.Calendar }
                    )
                }
            }
            AlarmHistoryContent(historySnapshot, today) { dialog = it }
        }
    }

    val close = { dialog = null }
    when (val current = dialog) {
        HomeDialogState.Guide -> OnboardingGuideDialog(
            listenerEnabled = listenerEnabled,
            keyword = keyword,
            onOpenNotificationListenerSettings = openListener,
            onOpenRestSchedule = onOpenRestSchedule,
            onDismiss = {
                preferencesRepository.markOnboardingGuideSeen()
                close()
            }
        )
        HomeDialogState.Duration -> TemporaryRestDurationDialog(
            state = temporaryRestState,
            today = today,
            onApply = ::applyRest,
            onDisable = {
                temporaryRestManager.disable()
                temporaryRestState = temporaryRestManager.currentState()
                close()
            },
            onDismiss = close
        )
        HomeDialogState.Keyword -> KeywordEditDialog(keyword, close) {
            preferencesRepository.updateKeyword(it)
            keyword = preferencesRepository.keyword()
            close()
            Toast.makeText(context, "关键词已保存", Toast.LENGTH_SHORT).show()
        }
        HomeDialogState.DismissWords -> DismissWordsEditDialog(dismissWordsText, close) {
            preferencesRepository.updateDismissWords(it)
            dismissWordsText = preferencesRepository.dismissWordsText()
            close()
            Toast.makeText(context, "跳过按钮文本已保存", Toast.LENGTH_SHORT).show()
        }
        is HistoryRecord -> HistoryRecordDetailDialog(current, close)
        HomeDialogState.Calendar -> if (calendarState != null) {
            HolidayCalendarDialog(
                state = calendarState,
                today = today,
                custom = custom,
                source = if (preferencesRepository.isUsingDefaultHolidayDataUrl()) "默认中国大陆数据源"
                    else "自定义 · ${preferencesRepository.holidayDataUrl().toUri().host.orEmpty()}",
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
                onDismiss = close
            )
        }
        null -> Unit
    }
}

@Composable
private fun TodayCard(decision: TodayRestDecision?, listenerEnabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    if (decision == null) {
        AppCard { Text("正在读取今日作息", style = MaterialTheme.typography.titleMedium) }
        return
    }
    val (bg, fg, accent) = when (decision.reasonType) {
        RestReason.TEMPORARY_REST, RestReason.HOLIDAY_REST ->
            Triple(colors.primaryContainer, colors.onPrimaryContainer, colors.primary)
        RestReason.CUSTOM_REST, RestReason.SCHEDULE_REST ->
            Triple(colors.secondaryContainer, colors.onSecondaryContainer, colors.secondary)
        RestReason.MAKEUP_WORKDAY -> Triple(colors.tertiaryContainer, colors.onTertiaryContainer, colors.tertiary)
        else -> Triple(colors.surfaceContainerLow, colors.onSurface, colors.surfaceContainerHighest)
    }
    val policy = when {
        decision.reasonType == RestReason.MAKEUP_WORKDAY -> "调休补班优先于排班，不自动跳过"
        !decision.isRestDay -> "今天不执行自动跳过"
        !listenerEnabled -> "开启监听后可尝试自动跳过"
        else -> "符合条件的闹钟通知将尝试自动跳过"
    }
    AppCard(color = bg, contentColor = fg) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = CircleShape, color = accent) {
                Icon(if (decision.isRestDay) Icons.Rounded.AlarmOff else Icons.Rounded.Alarm,
                    null, Modifier.size(40.dp).padding(8.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(decision.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    StatusPill(decision.label, accent)
                }
                val date = decision.date
                Text("${date.monthValue}月${date.dayOfMonth}日 ${date.dayOfWeek.displayText()} · $policy",
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val component = ComponentName(context, PixelSnoozeNotificationListenerService::class.java)
    return context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(component)
}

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

package vip.mystery0.pixel.snooze.widget

import android.app.AlarmManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.koin.mp.KoinPlatform
import vip.mystery0.pixel.snooze.MainActivity
import vip.mystery0.pixel.snooze.R
import vip.mystery0.pixel.snooze.schedule.RestDayRepository
import vip.mystery0.pixel.snooze.schedule.RestReason
import vip.mystery0.pixel.snooze.schedule.displayText
import vip.mystery0.pixel.snooze.schedule.shortName
import vip.mystery0.pixel.snooze.temporaryrest.TemporaryRestManager
import vip.mystery0.pixel.snooze.temporaryrest.isActive
import vip.mystery0.pixel.snooze.temporaryrest.shortSummaryText

class HolidaySnoozeWidget : GlanceAppWidget() {

    companion object {
        val SMALL_1X1 = DpSize(60.dp, 60.dp)
        val TALL_2X3 = DpSize(120.dp, 180.dp)
        val MEDIUM_3X2 = DpSize(180.dp, 100.dp)
        private val WIDE = DpSize(248.dp, 120.dp)
        val KEY_LAST_UPDATE = longPreferencesKey("widget_last_update_timestamp")
    }

    override val stateDefinition = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SMALL_1X1, TALL_2X3, MEDIUM_3X2, WIDE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            GlanceTheme {
                // 订阅主动刷新信号，系统刷新和尺寸变化时也要重新读取今日作息。
                @Suppress("UNUSED_VARIABLE")
                val _timestamp = currentState<Preferences>()[KEY_LAST_UPDATE]
                val data = buildHolidayWidgetData(context)
                val size = LocalSize.current

                // 按宽度与高度选择布局，避免窄高尺寸套用横向卡片导致文字折叠
                when {
                    size.width < 110.dp || size.height < 90.dp -> {
                        WidgetContent1x1(data = data)
                    }
                    size.width < 180.dp -> {
                        WidgetContent2x3(data = data)
                    }
                    else -> {
                        WidgetContent3x2(data, wide = size.width >= WIDE.width)
                    }
                }
            }
        }
    }
}

/**
 * 小部件渲染所需的核心数据模型
 */
data class HolidayWidgetData(
    val dateTitle: String,
    val badgeTag: String,
    val statusIconRes: Int,
    val primaryStatusText: String,
    val reasonDetailText: String,
    val reason: RestReason,
    val isTemporaryRestActive: Boolean,
    val btnStateText: String,
    val alarmTimeSummary: String?
)

/**
 * 构建小部件数据
 *
 * 遵循项目核心语义：
 * 1. Pixel Snooze 运行时只判断今天是否是休息日，绝不把作息逻辑移至明天。
 * 2. 优先级：临时休息 > 调休上班日 > 节假日休息日 > 用户排班规则。
 * 3. 闹钟时间信息仅用于辅助提示。
 */
fun buildHolidayWidgetData(context: Context): HolidayWidgetData {
    val decision = KoinPlatform.getKoin().get<RestDayRepository>().evaluateToday()
    val today = decision.date
    val temporary = decision.reasonType == RestReason.TEMPORARY_REST
    val tomorrow = today.plusDays(1)
    // 获取系统下一个闹钟（用于提示时间）
    val alarmManager = context.getSystemService(AlarmManager::class.java)
    val nextAlarm = alarmManager?.nextAlarmClock
    val nextAlarmDateTime = nextAlarm?.let {
        Instant.ofEpochMilli(it.triggerTime).atZone(ZoneId.systemDefault()).toLocalDateTime()
    }
    val nextAlarmDate = nextAlarmDateTime?.toLocalDate()

    val alarmTimeStr = if (nextAlarmDateTime != null && nextAlarmDate != null) {
        val prefix = when (nextAlarmDate) {
            today -> "今天"
            tomorrow -> "明天"
            else -> "${nextAlarmDate.monthValue}/${nextAlarmDate.dayOfMonth}"
        }
        "$prefix ${nextAlarmDateTime.format(DateTimeFormatter.ofPattern("HH:mm"))}"
    } else {
        null
    }

    val detail = when (decision.reasonType) {
        RestReason.TEMPORARY_REST -> decision.temporary.shortSummaryText(today)
        RestReason.MAKEUP_WORKDAY -> "不自动跳过"
        RestReason.HOLIDAY_REST, RestReason.SCHEDULE_REST, RestReason.CUSTOM_REST -> "尝试自动跳过"
        RestReason.CUSTOM_UNMARKED -> "按自定义排班"
        RestReason.SCHEDULE_WORK -> "按${decision.rule.shortName()}排班"
    }
    return HolidayWidgetData(
        dateTitle = "${today.monthValue}月${today.dayOfMonth}日 ${today.dayOfWeek.displayText()}",
        badgeTag = if (decision.reasonType == RestReason.CUSTOM_REST) "自定义" else decision.label,
        statusIconRes = when {
            temporary -> R.drawable.ic_temporary_rest
            decision.isRestDay -> R.drawable.ic_alarm_off
            else -> R.drawable.ic_alarm
        },
        primaryStatusText = decision.title,
        reasonDetailText = detail,
        reason = decision.reasonType,
        isTemporaryRestActive = temporary,
        btnStateText = if (temporary) "已开启" else "已关闭",
        alarmTimeSummary = alarmTimeStr
    )
}

@Composable
private fun badgeColors(reason: RestReason): Pair<ColorProvider, ColorProvider> {
    val colors = GlanceTheme.colors
    return when (reason) {
        RestReason.TEMPORARY_REST, RestReason.HOLIDAY_REST -> colors.primaryContainer to colors.onPrimaryContainer
        RestReason.SCHEDULE_REST, RestReason.CUSTOM_REST -> colors.secondaryContainer to colors.onSecondaryContainer
        RestReason.MAKEUP_WORKDAY -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.surfaceVariant to colors.onSurfaceVariant
    }
}

@Composable
private fun WidgetBadge(data: HolidayWidgetData) {
    val (bg, fg) = badgeColors(data.reason)
    Box(GlanceModifier.background(bg).cornerRadius(12.dp).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(data.badgeTag, style = TextStyle(color = fg, fontSize = 11.sp, fontWeight = FontWeight.Medium), maxLines = 1)
    }
}

@Composable
private fun WidgetToggle(data: HolidayWidgetData, modifier: GlanceModifier, compact: Boolean = false) {
    val colors = GlanceTheme.colors
    val (bg, fg) = when {
        data.isTemporaryRestActive -> colors.primary to colors.onPrimary
        compact -> colors.surface to colors.onSurface
        else -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    Box(
        modifier.background(bg).cornerRadius(18.dp).clickable(actionRunCallback<ToggleTemporaryRestAction>()),
        contentAlignment = Alignment.Center
    ) {
        if (compact) {
            Text(if (data.isTemporaryRestActive) "关闭临休" else "临时休息",
                style = TextStyle(color = fg, fontSize = 11.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        } else {
            Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                Text("临时休息", style = TextStyle(color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                Text(data.btnStateText, style = TextStyle(color = fg, fontSize = 11.sp))
            }
        }
    }
}

@Composable
private fun WidgetContent1x1(data: HolidayWidgetData) {
    val (bg, fg) = badgeColors(data.reason)
    Column(GlanceModifier.fillMaxSize().background(bg).cornerRadius(20.dp).padding(4.dp)) {
        Box(GlanceModifier.fillMaxWidth().defaultWeight().clickable(actionStartActivity<MainActivity>()),
            contentAlignment = Alignment.Center) {
            Text(data.primaryStatusText, style = TextStyle(color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                maxLines = 1)
        }
        WidgetToggle(data, GlanceModifier.fillMaxWidth().height(25.dp), compact = true)
    }
}

@Composable
private fun WidgetContent2x3(data: HolidayWidgetData) {
    val colors = GlanceTheme.colors
    Column(GlanceModifier.fillMaxSize().background(colors.widgetBackground).cornerRadius(24.dp).padding(10.dp)) {
        Column(
            GlanceModifier.fillMaxWidth().defaultWeight().clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally
        ) {
            Text(data.dateTitle, style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp), maxLines = 1)
            Spacer(GlanceModifier.height(6.dp))
            WidgetBadge(data)
            Spacer(GlanceModifier.height(4.dp))
            Text(data.primaryStatusText, style = TextStyle(color = colors.onSurface, fontSize = 18.sp,
                fontWeight = FontWeight.Bold), maxLines = 1)
            Text(data.reasonDetailText, style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp), maxLines = 1)
        }
        WidgetToggle(data, GlanceModifier.fillMaxWidth().height(44.dp))
    }
}

@Composable
private fun WidgetContent3x2(data: HolidayWidgetData, wide: Boolean) {
    val colors = GlanceTheme.colors
    Row(GlanceModifier.fillMaxSize().background(colors.widgetBackground).cornerRadius(24.dp).padding(8.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically) {
        Column(
            GlanceModifier.fillMaxHeight().defaultWeight().clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                WidgetBadge(data)
                if (wide) {
                    Spacer(GlanceModifier.width(6.dp))
                    Text(data.dateTitle, style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp), maxLines = 1)
                }
            }
            Spacer(GlanceModifier.height(if (wide) 8.dp else 3.dp))
            Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                if (wide) {
                    Image(ImageProvider(data.statusIconRes), null, GlanceModifier.size(20.dp),
                        colorFilter = ColorFilter.tint(colors.onSurface))
                    Spacer(GlanceModifier.width(4.dp))
                }
                Text(data.primaryStatusText, style = TextStyle(color = colors.onSurface,
                    fontSize = if (wide) 22.sp else 17.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            }
            Spacer(GlanceModifier.height(4.dp))
            Text(data.reasonDetailText, style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp), maxLines = 1)
            if (wide && data.alarmTimeSummary != null) {
                Text("下次系统闹钟 ${data.alarmTimeSummary}",
                    style = TextStyle(color = colors.onSurfaceVariant, fontSize = 11.sp), maxLines = 1)
            }
        }
        Spacer(GlanceModifier.width(6.dp))
        WidgetToggle(data, GlanceModifier.width(72.dp).fillMaxHeight())
    }
}

class ToggleTemporaryRestAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val koin = KoinPlatform.getKoin()
        val temporaryRestManager = koin.get<TemporaryRestManager>()

        // 管理器统一通知所有小部件、磁贴和状态通知。
        if (temporaryRestManager.currentState().isActive()) {
            temporaryRestManager.disable()
        } else {
            temporaryRestManager.enableToday()
        }
    }
}

package vip.mystery0.pixel.snooze.ui.schedule

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import vip.mystery0.pixel.snooze.schedule.*
import vip.mystery0.pixel.snooze.ui.component.*
import vip.mystery0.pixel.snooze.ui.theme.AppDimens
import vip.mystery0.pixel.snooze.widget.HolidaySnoozeWidgetReceiver

private const val MAX_CYCLE_DAYS = 60

private fun window(today: LocalDate) = List(30) { today.plusDays(it.toLong()) }

private data class ScheduleDraft(
    val today: LocalDate,
    val mode: RestScheduleMode,
    val single: DayOfWeek,
    val large: Set<DayOfWeek>,
    val small: Set<DayOfWeek>,
    val week: AlternatingWeekType,
    val length: String,
    val index: String,
    val rests: Set<Int>,
    val custom: Set<LocalDate>
) : java.io.Serializable {
    val days get() = length.toIntOrNull()?.takeIf { it in 1..MAX_CYCLE_DAYS }
    val current get() = index.toIntOrNull()?.takeIf { it in 1..(days ?: 0) }

    // 只比较实际将写入的模式，切换后再切回不会误触发保存或重设锚点。
    fun differsFrom(original: ScheduleDraft): Boolean = mode != original.mode || when (mode) {
        RestScheduleMode.HOLIDAY_AND_WEEKEND -> false
        RestScheduleMode.HOLIDAY_AND_SINGLE_DAY_OFF -> single != original.single
        RestScheduleMode.HOLIDAY_AND_ALTERNATING_WEEK ->
            large != original.large || small != original.small || week != original.week
        RestScheduleMode.HOLIDAY_AND_CYCLE ->
            length != original.length || index != original.index || rests != original.rests
        RestScheduleMode.CUSTOM -> custom != original.custom
    }

    // 跨午夜后只平移时间基准，保留用户对仍可编辑日期的修改。
    fun shiftedTo(next: LocalDate, saved: Set<LocalDate>): ScheduleDraft {
        val range = window(next).toSet()
        val old = window(today).toSet()
        val weeks = ChronoUnit.WEEKS.between(today.startOfWeek(), next.startOfWeek())
        val cycleIndex = current?.let {
            val offset = ChronoUnit.DAYS.between(today, next)
            Math.floorMod(it - 1L + offset, length.toLong()) + 1
        }
        return copy(
            today = next,
            week = if (weeks % 2L == 0L) week else week.opposite(),
            index = cycleIndex?.toString() ?: index,
            custom = custom.intersect(range) + (saved - old)
        )
    }

    fun save(repository: RestSchedulePreferencesRepository) {
        when (mode) {
            RestScheduleMode.HOLIDAY_AND_WEEKEND -> repository.updateHolidayAndWeekend()
            RestScheduleMode.HOLIDAY_AND_SINGLE_DAY_OFF -> repository.updateSingleDayOff(single)
            RestScheduleMode.HOLIDAY_AND_ALTERNATING_WEEK -> repository.updateAlternatingWeek(large, small, week)
            RestScheduleMode.HOLIDAY_AND_CYCLE -> {
                val count = requireNotNull(days)
                repository.updateCycle(count, rests.filterTo(mutableSetOf()) { it in 1..count }, requireNotNull(current))
            }
            RestScheduleMode.CUSTOM -> {
                repository.updateFutureCustomRestDates(window(today), custom)
                repository.updateCustomMode()
            }
        }
    }
}

private fun RestSchedulePreferencesRepository.loadDraft(today: LocalDate): ScheduleDraft {
    val rule = currentRule()
    val alternating = rule as? RestScheduleRule.HolidayAndAlternatingWeek
    val cycle = rule as? RestScheduleRule.HolidayAndCycle
    return ScheduleDraft(
        today, rule.mode,
        (rule as? RestScheduleRule.HolidayAndSingleDayOff)?.restDayOfWeek ?: DayOfWeek.SUNDAY,
        alternating?.largeWeekRestDays ?: setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
        alternating?.smallWeekRestDays ?: setOf(DayOfWeek.SUNDAY),
        alternating?.currentWeekType(today) ?: AlternatingWeekType.LARGE,
        cycle?.cycleDays?.toString() ?: "5",
        cycle?.currentCycleDayIndex(today)?.toString() ?: "1",
        cycle?.restDayIndexes ?: setOf(4, 5),
        futureCustomRestDates(window(today))
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestScheduleScreen(
    schedulePreferencesRepository: RestSchedulePreferencesRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val behavior = TopAppBarDefaults.pinnedScrollBehavior()
    var draft by rememberSaveable { mutableStateOf(schedulePreferencesRepository.loadDraft(LocalDate.now())) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val original = remember(draft.today) { schedulePreferencesRepository.loadDraft(draft.today) }
    val hasUnsavedChanges = draft.differsFrom(original)
    val cycle = draft.mode == RestScheduleMode.HOLIDAY_AND_CYCLE
    val isFormValid = !cycle || draft.current != null

    fun refreshDay() {
        val now = LocalDate.now()
        if (draft.today != now) {
            draft = draft.shiftedTo(now, schedulePreferencesRepository.futureCustomRestDates(window(now)))
        }
    }

    LifecycleResumeEffect(Unit) {
        refreshDay()
        onPauseOrDispose {}
    }
    BackHandler(enabled = hasUnsavedChanges) { discard = true }
    if (discard) DiscardChangesDialog({ discard = false }, onNavigateBack)

    Scaffold(
        modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            AppTopBar("休息日规则", behavior, onBack = {
                if (hasUnsavedChanges) discard = true else onNavigateBack()
            })
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Button(
                    enabled = hasUnsavedChanges && isFormValid,
                    onClick = {
                        if (draft.today != LocalDate.now()) {
                            refreshDay()
                            Toast.makeText(context, "日期已变化，请确认排班后保存", Toast.LENGTH_SHORT).show()
                        } else {
                            draft.save(schedulePreferencesRepository)
                            context.sendBroadcast(
                                Intent(context, HolidaySnoozeWidgetReceiver::class.java)
                                    .setAction(HolidaySnoozeWidgetReceiver.ACTION_REFRESH_WIDGET)
                            )
                            Toast.makeText(context, "休息日规则已保存", Toast.LENGTH_SHORT).show()
                            onNavigateBack()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
                        .padding(horizontal = AppDimens.PageHorizontalPadding, vertical = 12.dp)
                        .heightIn(min = 52.dp)
                ) { Text("保存") }
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            contentPadding = PaddingValues(start = AppDimens.PageHorizontalPadding,
                end = AppDimens.PageHorizontalPadding, bottom = AppDimens.PageBottomPadding)
        ) {
            item("modes") {
                SectionHeading("选择规则", first = true)
                ModeChoices(draft) { draft = draft.copy(mode = it) }
            }
            item("parameters") {
                SectionHeading(if (draft.mode == RestScheduleMode.CUSTOM) "自定义休息日期" else "规则参数")
                if (draft.mode == RestScheduleMode.CUSTOM) {
                    CustomCalendar(draft.today, draft.custom) { draft = draft.copy(custom = draft.custom.toggle(it)) }
                } else {
                    RuleParameters(draft) { draft = it }
                }
            }
            if (cycle && isFormValid) {
                val days = requireNotNull(draft.days)
                val current = requireNotNull(draft.current)
                item("cycle_heading") { SectionHeading("周期作息安排") }
                items(days, key = { "cycle_$it" }) { offset ->
                    val index = (current - 1 + offset) % days + 1
                    val date = draft.today.plusDays(offset.toLong())
                    SettingsRowContainer(offset == 0, offset == days - 1) {
                        SettingsSwitchPreference(
                            value = index in draft.rests,
                            onValueChange = { draft = draft.copy(rests = draft.rests.toggle(index)) },
                            title = {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("周期第 $index 天")
                                    if (offset == 0) StatusPill("今天", MaterialTheme.colorScheme.primaryContainer)
                                }
                            },
                            summary = {
                                val status = if (index in draft.rests) "休息" else "上班"
                                Text("$status · 参考 ${date.monthValue} 月 ${date.dayOfMonth} 日 ${date.dayOfWeek.displayText()}")
                            }
                        )
                    }
                    if (offset < days - 1) Spacer(Modifier.height(AppDimens.GroupItemGap))
                }
            }
        }
    }
}

@Composable
private fun ModeChoices(draft: ScheduleDraft, select: (RestScheduleMode) -> Unit) {
    val modes = RestScheduleMode.entries
    SettingsGroup(modes.size, Modifier.selectableGroup(), active = { modes[it] == draft.mode }) { index ->
        val mode = modes[index]
        val (title, summary) = when (mode) {
            RestScheduleMode.HOLIDAY_AND_WEEKEND -> "节假日 + 双休" to "周六、周日和法定节假日休息"
            RestScheduleMode.HOLIDAY_AND_SINGLE_DAY_OFF -> "节假日 + 单休" to
                "每周${draft.single.displayText()}和法定节假日休息"
            RestScheduleMode.HOLIDAY_AND_ALTERNATING_WEEK -> "节假日 + 大小周" to
                "本周按${draft.week.displayText()}计算，叠加法定节假日"
            RestScheduleMode.HOLIDAY_AND_CYCLE -> "节假日 + 周期排班" to
                "${draft.days ?: "N"} 天一个循环，叠加法定节假日"
            RestScheduleMode.CUSTOM -> "完全自定义" to "只看手动标记，不叠加节假日和调休"
        }
        SettingsRadioPreference(title, summary, draft.mode == mode) { select(mode) }
    }
}

@Composable
private fun RuleParameters(draft: ScheduleDraft, update: (ScheduleDraft) -> Unit) {
    val context = LocalContext.current
    fun adjust(days: Set<DayOfWeek>, day: DayOfWeek): Set<DayOfWeek> {
        return days.toggle(day).ifEmpty {
            Toast.makeText(context, "每组至少保留 1 个休息日", Toast.LENGTH_SHORT).show()
            days
        }
    }
    AppCard {
        when (draft.mode) {
            RestScheduleMode.HOLIDAY_AND_WEEKEND -> Text("法定节假日或周六、周日视为休息日。")
            RestScheduleMode.HOLIDAY_AND_SINGLE_DAY_OFF -> {
                Weekdays("每周休息日", setOf(draft.single), singleChoice = true) { update(draft.copy(single = it)) }
            }
            RestScheduleMode.HOLIDAY_AND_ALTERNATING_WEEK -> {
                Text("本周类型", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlternatingWeekType.entries.forEach {
                        FilterChip(
                            selected = draft.week == it,
                            onClick = { update(draft.copy(week = it)) },
                            modifier = Modifier.semantics { role = Role.RadioButton },
                            label = { Text(it.displayText()) }
                        )
                    }
                }
                Weekdays("大周休息日", draft.large) { update(draft.copy(large = adjust(draft.large, it))) }
                Weekdays("小周休息日", draft.small) { update(draft.copy(small = adjust(draft.small, it))) }
            }
            RestScheduleMode.HOLIDAY_AND_CYCLE -> {
                val days = draft.days
                val hint = when {
                    days == null -> "请输入 1 到 $MAX_CYCLE_DAYS 之间的整数"
                    draft.rests.any { it > days } -> "保存后将移除超出周期范围的休息日"
                    else -> "每个周期最多 $MAX_CYCLE_DAYS 天"
                }
                NumericField("周期天数", draft.length, days == null, hint) { update(draft.copy(length = it)) }
                NumericField("今天是周期第几天", draft.index, days != null && draft.current == null,
                    if (days == null) "请先填写有效周期" else "请输入 1 到 $days 之间的整数") {
                    update(draft.copy(index = it))
                }
            }
            RestScheduleMode.CUSTOM -> Unit
        }
        Text("调休上班日优先于节假日和本地排班。", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NumericField(label: String, value: String, error: Boolean, hint: String, change: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { if (it.all(Char::isDigit)) change(it) }, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(AppDimens.InputCornerRadius),
        isError = error, supportingText = { Text(hint) }
    )
}

@Composable
private fun Weekdays(
    title: String,
    selected: Set<DayOfWeek>,
    singleChoice: Boolean = false,
    toggle: (DayOfWeek) -> Unit
) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    FlowRow(
        modifier = if (singleChoice) Modifier.selectableGroup() else Modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DayOfWeek.entries.forEach { day ->
            FilterChip(
                selected = day in selected,
                onClick = { toggle(day) },
                modifier = if (singleChoice) Modifier.semantics { role = Role.RadioButton } else Modifier,
                label = { Text(day.displayText()) }
            )
        }
    }
}

private fun <T> Set<T>.toggle(value: T) = if (value in this) this - value else this + value

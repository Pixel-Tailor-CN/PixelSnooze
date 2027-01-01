package vip.mystery0.pixel.snooze.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import vip.mystery0.pixel.snooze.R
import vip.mystery0.pixel.snooze.ui.theme.AppDimens

@Composable
fun OnboardingGuideDialog(
    listenerEnabled: Boolean,
    keyword: String,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenRestSchedule: () -> Unit,
    onDismiss: () -> Unit
) {
    val steps = remember(listenerEnabled, keyword) { onboardingGuideSteps(listenerEnabled, keyword) }
    var currentStepIndex by rememberSaveable { mutableIntStateOf(0) }
    val currentStep = steps[currentStepIndex]
    val isLastStep = currentStepIndex == steps.lastIndex
    val contentScrollState = rememberScrollState()
    LaunchedEffect(currentStepIndex) { contentScrollState.scrollTo(0) }

    AlertDialog(
        shape = RoundedCornerShape(AppDimens.DialogRadius),
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("使用引导", Modifier.weight(1f))
                    Text("第 ${currentStepIndex + 1} / ${steps.size} 步",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(steps.size) { index ->
                        LinearProgressIndicator(
                            progress = { if (index <= currentStepIndex) 1f else 0f },
                            modifier = Modifier.weight(1f), drawStopIndicator = {}
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().height(320.dp).verticalScroll(contentScrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(currentStep.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = currentStep.description,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (currentStepIndex == 1) {
                    Image(
                        painter = painterResource(R.drawable.onboarding_alarm_label),
                        contentDescription = "时钟应用的标签编辑示例：输入节假日闹钟，然后点击确定保存。",
                        modifier = Modifier.fillMaxWidth().aspectRatio(996f / 725f)
                    )
                    Text(
                        text = "图示为 Google 时钟，实际标签请使用当前关键词。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when (currentStep.action) {
                    OnboardingGuideAction.NotificationSettings -> {
                        OutlinedButton(
                            onClick = onOpenNotificationListenerSettings,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("打开通知监听设置")
                        }
                    }

                    OnboardingGuideAction.RestSchedule -> {
                        OutlinedButton(
                            onClick = onOpenRestSchedule,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("设置休息日规则")
                        }
                    }

                    null -> Unit
                }
            }
        },
        confirmButton = {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                if (isLastStep) Spacer(Modifier) else TextButton(onClick = onDismiss) { Text("跳过") }
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                    if (currentStepIndex > 0) {
                        TextButton(onClick = { currentStepIndex-- }) { Text("上一步") }
                    }
                    FilledTonalButton(onClick = {
                        if (isLastStep) onDismiss() else currentStepIndex++
                    }) { Text(if (isLastStep) "完成" else "下一步") }
                }
            }
        }
    )
}

private fun onboardingGuideSteps(listenerEnabled: Boolean, keyword: String): List<OnboardingGuideStep> {
    return listOf(
        OnboardingGuideStep(
            title = "开启通知监听",
            description = if (listenerEnabled) {
                "通知监听已经开启。Pixel Snooze 会在收到闹钟通知时读取通知内容，并只在今天是休息日时尝试执行跳过操作。"
            } else {
                "先授权 Pixel Snooze 读取通知。授权后应用才能看到闹钟通知，并在今天是休息日时尝试执行跳过操作。"
            },
            action = if (listenerEnabled) null else OnboardingGuideAction.NotificationSettings
        ),
        OnboardingGuideStep(
            title = "给闹钟设置标签",
            description = if (keyword.isBlank()) {
                "当前关键词为空，无法匹配闹钟。请先在首页设置关键词，再把它填入目标闹钟的标签。"
            } else {
                "1. 在时钟中展开需要跳过的闹钟。\n2. 点击“添加标签”或已有标签。\n3. 输入“$keyword”，点击“确定”保存。"
            }
        ),
        OnboardingGuideStep(
            title = "确认跳过按钮文本",
            description = "应用会匹配闹钟通知按钮里的文本。不同闹钟应用文案可能不同，必要时点击“跳过按钮文本”补充。"
        ),
        OnboardingGuideStep(
            title = "设置休息日规则",
            description = "根据你的作息选择双休、单休、大小周、周期排班或完全自定义。运行时只判断今天是否是休息日。",
            action = OnboardingGuideAction.RestSchedule
        ),
        OnboardingGuideStep(
            title = "查看执行记录",
            description = "收到闹钟通知后，主界面会记录最近识别到的闹钟通知和自动跳过记录。可查看处理原因。已发送操作不代表已确认系统闹钟最终状态。"
        )
    )
}

private data class OnboardingGuideStep(
    val title: String,
    val description: String,
    val action: OnboardingGuideAction? = null
)

private enum class OnboardingGuideAction {
    NotificationSettings,
    RestSchedule
}

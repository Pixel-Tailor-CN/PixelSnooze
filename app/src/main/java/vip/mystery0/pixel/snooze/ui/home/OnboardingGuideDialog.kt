package vip.mystery0.pixel.snooze.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import vip.mystery0.pixel.snooze.R

@Composable
fun OnboardingGuideDialog(
    listenerEnabled: Boolean,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenRestSchedule: () -> Unit,
    onDismiss: () -> Unit
) {
    val steps = remember(listenerEnabled) { onboardingGuideSteps(listenerEnabled) }
    var currentStepIndex by remember { mutableIntStateOf(0) }
    val currentStep = steps[currentStepIndex]
    val isLastStep = currentStepIndex == steps.lastIndex
    val contentScrollState = rememberScrollState()
    LaunchedEffect(currentStepIndex) { contentScrollState.scrollTo(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("入门引导")
                Text(
                    text = "${currentStepIndex + 1}/${steps.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 440.dp)
                    .verticalScroll(contentScrollState),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        text = currentStep.title,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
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
                        text = "图示为 Google 时钟。若已修改 Pixel Snooze 的关键词，请将标签设为包含该关键词的文字。",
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
            TextButton(
                onClick = {
                    if (isLastStep) {
                        onDismiss()
                    } else {
                        currentStepIndex += 1
                    }
                }
            ) {
                Text(if (isLastStep) "完成" else "下一步")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (currentStepIndex > 0) {
                    TextButton(onClick = { currentStepIndex -= 1 }) {
                        Text("上一步")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("跳过")
                }
            }
        }
    )
}

private fun onboardingGuideSteps(listenerEnabled: Boolean): List<OnboardingGuideStep> {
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
            description = "1. 打开时钟，在“闹钟”页展开要自动跳过的闹钟。\n2. 点击顶部“添加标签”（已有标签时点击标签文字）。\n3. 输入“节假日闹钟”，点击“确定”保存。\n\n这是 Pixel Snooze 默认匹配的关键词；只给希望在休息日自动跳过的闹钟设置此标签。"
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
            description = "收到闹钟通知后，主界面会记录最近识别到的闹钟通知和自动跳过记录。可以用它确认配置是否命中。"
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

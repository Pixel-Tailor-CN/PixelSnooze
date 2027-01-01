package vip.mystery0.pixel.snooze.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vip.mystery0.pixel.snooze.ui.theme.AppDimens

@Composable
fun AppEditDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmLabel: String = "保存",
    enabled: Boolean = true,
    busy: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        shape = RoundedCornerShape(AppDimens.DialogRadius),
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("取消") } },
        confirmButton = { Button(onClick = onConfirm, enabled = enabled && !busy) { Text(confirmLabel) } }
    )
}

@Composable
fun DiscardChangesDialog(onDismiss: () -> Unit, onDiscard: () -> Unit) {
    AlertDialog(
        shape = RoundedCornerShape(AppDimens.DialogRadius),
        onDismissRequest = onDismiss,
        title = { Text("放弃未保存的修改？") },
        text = { Text("本次对休息日规则的修改将不会保存。") },
        dismissButton = { TextButton(onClick = onDismiss) { Text("继续编辑") } },
        confirmButton = { TextButton(onClick = onDiscard) { Text("放弃修改", color = MaterialTheme.colorScheme.error) } }
    )
}

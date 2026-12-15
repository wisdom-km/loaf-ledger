package io.github.wisdomkm.loafledger.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ArkBlock(
    base: String,
    model: String,
    key: String,
    configured: Boolean,
    loaded: Boolean,
    formOpen: Boolean,
    savedMark: Boolean,
    showKey: Boolean,
    testing: Boolean,
    testNote: String,
    justSaved: Boolean,
    onToggle: () -> Unit,
    onBase: (String) -> Unit,
    onModel: (String) -> Unit,
    onKey: (String) -> Unit,
    onShowKey: () -> Unit,
    onProbe: () -> Unit,
    onSaveFields: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = loaded, onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("火山引擎", fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                when {
                    !loaded -> "正在读取…"
                    configured -> model
                    else -> "未配置，点击填写"
                },
                modifier = Modifier.padding(top = 2.dp),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (savedMark) {
            Text("已保存", modifier = Modifier.padding(end = 8.dp), color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
        }
        Text(
            if (formOpen) "收起 ▴" else "编辑 ▾",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (!formOpen) return
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompactField(base, onBase, "接入地址")
        CompactField(model, onModel, "模型 ID")
        Text(
            "从控制台复制。套餐地址带 /api/plan/v3 。",
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CompactField(
            value = key,
            onValue = onKey,
            label = "密钥",
            visual = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailing = {
                Text(
                    if (showKey) "隐藏" else "显示",
                    modifier = Modifier.padding(end = 12.dp).clickable(onClick = onShowKey),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 13.sp,
                )
            },
        )
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onProbe,
                    enabled = !testing,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                ) { Text(if (testing) "测试中…" else "测试连通") }
                Button(
                    onClick = onSaveFields,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("保存", fontWeight = FontWeight.SemiBold) }
            }
        }
        if (justSaved) Text("已保存", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
        if (testNote.isNotBlank()) Text(testNote, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun CompactField(
    value: String,
    onValue: (String) -> Unit,
    label: String,
    visual: VisualTransformation = VisualTransformation.None,
    trailing: @Composable (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        visualTransformation = visual,
        trailingIcon = trailing,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

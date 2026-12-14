package io.github.wisdomkm.loafledger.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import io.github.wisdomkm.loafledger.adapters.ArkSettings
import java.io.File

@Composable
fun SettingsScreen(
    load: suspend () -> ArkSettings,
    logFile: File,
    onSave: (ArkSettings) -> Unit,
    onBack: () -> Unit,
) {
    var base by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val current = load()
        base = current.baseUrl
        model = current.model
        key = current.apiKey
    }
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("火山引擎", style = MaterialTheme.typography.headlineMedium)
        Text("地址和密钥要成对。按量付费和套餐的地址不能混用。密钥只留在这台手机上。")
        OutlinedTextField(
            base,
            { base = it },
            Modifier.fillMaxWidth(),
            label = { Text("接入地址") },
            placeholder = { Text("https://ark.cn-beijing.volces.com/api/v3") },
            singleLine = true,
        )
        Text("套餐地址是 https://ark.cn-beijing.volces.com/api/plan/v3 。模型 ID 从控制台复制。")
        OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text("模型 ID") }, singleLine = true)
        OutlinedTextField(
            key,
            { key = it },
            Modifier.fillMaxWidth(),
            label = { Text("密钥") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
        Button(
            onClick = { onSave(ArkSettings(base, model, key)) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("保存") }
        Button(
            onClick = { shareLog(context, logFile) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("导出日志") }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("返回") }
    }
}

private fun shareLog(context: android.content.Context, file: File) {
    if (!file.isFile) return
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "导出日志"))
}

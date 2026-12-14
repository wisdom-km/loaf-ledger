package io.github.wisdomkm.loafledger.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wisdomkm.loafledger.LoafApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = (application as LoafApp).graph
        setContent {
            LoafTheme {
                Surface(Modifier.fillMaxSize()) {
                    val model: LedgerModel = viewModel(factory = LedgerModel.factory(graph))
                    val screen by model.screen.collectAsState()
                    val home by model.home.collectAsState()
                    val message by model.message.collectAsState()
                    val busy by model.busy.collectAsState()
                    when (val current = screen) {
                        Screen.Home -> HomeScreen(
                            sections = home,
                            message = message,
                            busy = busy,
                            onPhoto = model::onCaptured,
                            onDenied = { model.show("没有相机权限，无法拍照") },
                            onSettings = model::openSettings,
                            onAdd = { model.addOne(it.id, it.quantity) },
                            onMinus = { model.minusOne(it.id, it.quantity) },
                            onPull = { model.pull(it.id) },
                        )
                        is Screen.Confirm -> ConfirmScreen(
                            photoPath = current.photoPath,
                            name = current.name,
                            expiryText = current.expiryText,
                            quantity = current.quantity,
                            note = current.note,
                            merge = current.merge,
                            onName = { model.edit(name = it) },
                            onExpiry = { model.edit(expiryText = it) },
                            onQuantity = { model.edit(quantity = it) },
                            onSave = model::askOrSave,
                            onMerge = model::commitMerge,
                            onBack = model::closeSettings,
                        )
                        Screen.Settings -> SettingsScreen(
                            load = model::loadSettings,
                            logFile = graph.logFile,
                            onSave = { model.saveSettings(it) { model.closeSettings() } },
                            onBack = model::closeSettings,
                        )
                    }
                }
            }
        }
    }
}

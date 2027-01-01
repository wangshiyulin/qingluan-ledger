package com.qingluan.ledger

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.lifecycle.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal val autoUpdateKey = booleanPreferencesKey("checkUpdateOnOpen")

@Composable
internal fun UpdateOnStart() {
    val context = LocalContext.current
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val model: AppUpdateViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(key = "startup-updates")
    val state by model.state.collectAsState()
    val scope = rememberCoroutineScope()
    DisposableEffect(owner, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START)
                scope.launch {
                    if (
                        runCatching { context.preferences.data.first()[autoUpdateKey] }
                            .getOrNull() == true && model.state.value.release == null
                    )
                        model.check()
                }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    if (state.release != null) AppUpdateDialog(model) { model.cancel() }
}

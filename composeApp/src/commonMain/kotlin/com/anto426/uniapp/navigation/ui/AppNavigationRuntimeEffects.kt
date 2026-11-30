package com.anto426.uniapp.navigation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.anto426.uniapp.app.runtime.UniAppRuntime
import com.anto426.uniapp.data.UniCachePolicies
import com.anto426.uniapp.data.UniRepository
import kotlinx.coroutines.delay

@Composable
internal fun AppNavigationBackgroundEffects(
    runtime: UniAppRuntime,
    accountRepository: UniRepository,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, accountRepository) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            accountRepository.maintainFreshData()
        }
    }
    LaunchedEffect(lifecycle, runtime) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                runtime.updateController.refresh(force = false)
                delay(UniCachePolicies.AppUpdate.maxAgeMillis)
            }
        }
    }
    LaunchedEffect(runtime) {
        runtime.notificationManager.messages.collect { runtime.updateController.refresh() }
    }
}

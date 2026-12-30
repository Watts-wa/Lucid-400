package com.example.lucid400.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * While an album-related screen is resumed, re-scan MediaStore every couple of seconds. This is how
 * pictures deleted from the system gallery disappear without restarting Lucid 400.
 */
@Composable
fun GalleryAutoRefresh(
    onRefresh: () -> Unit,
    intervalMs: Long = 2_000L,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestRefresh by rememberUpdatedState(onRefresh)
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            latestRefresh()
            while (isActive) {
                delay(intervalMs)
                latestRefresh()
            }
        }
    }
}

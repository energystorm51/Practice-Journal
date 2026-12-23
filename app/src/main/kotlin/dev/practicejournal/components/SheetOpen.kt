package dev.practicejournal.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/** Tells the app frame while a sheet or dialog is open here, so the 已到期 prompt waits rather than stacking on it. */
@Composable
fun ReportSheetOpen(open: Boolean, onSheetOpen: (Boolean) -> Unit) {
    val latest by rememberUpdatedState(onSheetOpen)
    DisposableEffect(open) {
        latest(open)
        onDispose { if (open) latest(false) }
    }
}

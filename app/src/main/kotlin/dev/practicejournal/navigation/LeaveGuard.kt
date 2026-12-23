package dev.practicejournal.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState

/**
 * Lets the screen on show stop a tab switch while it has something to settle first, such as
 * the day screen's edit mode (spec §3.2). The tab bar calls [leave]; the screen decides when
 * (and whether) to go.
 */
class LeaveGuard {
    private var onLeave: ((go: () -> Unit) -> Unit)? by mutableStateOf(null)

    /** Whether a screen is holding tab switches now, such as while counts are being edited. */
    val active: Boolean get() = onLeave != null

    fun leave(go: () -> Unit) {
        onLeave?.invoke(go) ?: go()
    }

    /** While [active], tab switches go to [onLeave] instead, which calls `go` to carry on. */
    @Composable
    fun Guard(active: Boolean, onLeave: (go: () -> Unit) -> Unit) {
        val latest by rememberUpdatedState(onLeave)
        DisposableEffect(active) {
            if (active) this@LeaveGuard.onLeave = { go -> latest(go) }
            onDispose { if (active) this@LeaveGuard.onLeave = null }
        }
    }
}

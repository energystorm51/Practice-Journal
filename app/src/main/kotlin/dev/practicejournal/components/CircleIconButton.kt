package dev.practicejournal.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.practicejournal.theme.AppTheme

/**
 * A small icon in a gold ring, for a page's one action at its top right: ✎ on the day screen,
 * ＋ on 许愿. It rests in the border colour while [enabled] is false.
 */
@Composable
fun CircleIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tint = if (enabled) AppTheme.colors.accentText else AppTheme.colors.border
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Box(
            Modifier
                .size(ButtonSize)
                .border(ButtonBorder, tint, AppTheme.shapes.pill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = contentDescription, tint = tint, modifier = Modifier.size(IconSize))
        }
    }
}

private val ButtonSize = 36.dp
private val ButtonBorder = 1.5.dp
private val IconSize = 18.dp

package dev.practicejournal.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.theme.AppTheme

/** The small grey type name above a group of goals or vows of that type. */
@Composable
fun TypeGroupHeader(type: PracticeType, modifier: Modifier = Modifier) {
    Text(
        stringResource(type.nameRes),
        style = AppTheme.type.label,
        color = AppTheme.colors.textSecondary,
        modifier = modifier.padding(bottom = AppTheme.spacing.s),
    )
}

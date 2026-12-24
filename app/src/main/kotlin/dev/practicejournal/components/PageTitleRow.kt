package dev.practicejournal.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.practicejournal.theme.AppTheme

/** A tab's big title, with its + 添加 button at the top right, as on 功课 and 许愿. */
@Composable
fun PageTitleRow(title: String, addLabel: String, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = AppTheme.spacing.l),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = AppTheme.type.displayMonth, color = AppTheme.colors.textPrimary)
        Button(onClick = onAdd, shape = AppTheme.shapes.pill) { Text(addLabel) }
    }
}

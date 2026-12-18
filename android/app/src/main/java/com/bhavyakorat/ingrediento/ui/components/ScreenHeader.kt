package com.bhavyakorat.ingrediento.ui.components

/*
 * ScreenHeader: the big title block at the top of a screen.
 *   small muted line   ("Good evening 👋")
 *   big serif title    ("What's in your kitchen?")
 *   supporting text    ("Pick the ingredients you have…")
 * Reused by every main screen so they all look like one family.
 */

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Spacing

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
) {
    Column(modifier) {
        if (eyebrow != null) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.s))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.displayMedium,
            color = IngredientoTheme.colors.title,
            modifier = Modifier.semantics { heading() }, // TalkBack announces it as a heading
        )
        if (subtitle != null) {
            Spacer(Modifier.height(Spacing.m))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

package com.bhavyakorat.ingrediento.ui.components

/*
 * ChoiceRow: "pick exactly one" (System / Light / Dark, English / हिंदी / ગુજરાતી, Veg / Non-veg).
 *
 * Normal text:  one joined bar with equal parts   ( ✓ System | Light | Dark )
 * Big text:     separate chips that wrap onto more lines, because equal parts of a narrow
 *               screen cut the words off ("Sys…", "Englis").
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.bhavyakorat.ingrediento.ui.theme.Spacing

/** One option: the [value] your code uses, the [label] people read, maybe an [icon]. */
data class Choice<T>(val value: T, val label: String, val icon: ImageVector? = null)

@Composable
fun <T> ChoiceRow(choices: List<Choice<T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    if (isLargeText()) {
        val colors = MaterialTheme.colorScheme
        FlowRow(
            modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            choices.forEach { choice ->
                val isSelected = choice.value == selected
                val icon = if (isSelected) Icons.Rounded.Check else choice.icon
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(choice.value) },
                    label = { Text(choice.label) },
                    leadingIcon = icon?.let { { Icon(it, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) } },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.secondaryContainer,
                        selectedLabelColor = colors.onSecondaryContainer,
                        selectedLeadingIconColor = colors.onSecondaryContainer,
                    ),
                    modifier = Modifier.semantics { role = Role.RadioButton },
                )
            }
        }
    } else {
        SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
            choices.forEachIndexed { index, choice ->
                val isSelected = choice.value == selected
                SegmentedButton(
                    selected = isSelected,
                    onClick = { onSelect(choice.value) },
                    shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                    icon = {
                        // The selected part shows a ✓ instead of its own icon.
                        if (choice.icon == null) SegmentedButtonDefaults.Icon(active = isSelected)
                        else SegmentedButtonDefaults.Icon(
                            active = isSelected,
                            inactiveContent = {
                                Icon(choice.icon, contentDescription = null, Modifier.size(SegmentedButtonDefaults.IconSize))
                            },
                        )
                    },
                    label = { Text(choice.label, maxLines = 1) },
                )
            }
        }
    }
}

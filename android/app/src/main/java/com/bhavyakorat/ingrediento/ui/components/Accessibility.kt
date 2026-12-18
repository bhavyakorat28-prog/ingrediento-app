package com.bhavyakorat.ingrediento.ui.components

/*
 * Accessibility helpers: small tools that keep the app usable for everyone.
 *
 * Two things they help with:
 *  1. BIG TEXT. People can set the phone's font size up to 200% (phone Settings → Display).
 *     Some layouts that are lovely at 100% cut words off at 200%, so from 130% on we switch
 *     to a roomier version: ask isLargeText().
 *  2. TALKBACK, Android's screen reader: it reads the screen aloud for blind users.
 *     It should say "Potato", not "potato emoji, Potato": decorative() hides a picture from it.
 */

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.bhavyakorat.ingrediento.ui.theme.Spacing

/** From this font size on (1 = 100%) screens use their roomier layout. */
private const val LARGE_TEXT_SCALE = 1.3f

/** True when the phone's font size is 130% or more. */
@Composable
fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE

/** Normally at most [normal] lines (then "…"); with big text as many lines as it needs. */
@Composable
fun maxLinesFor(normal: Int): Int = if (isLargeText()) Int.MAX_VALUE else normal

/** For pictures that only repeat what the text next to them says: TalkBack skips them. */
fun Modifier.decorative(): Modifier = clearAndSetSemantics {}

/**
 * The floating "＋ New …" button. With big text only the ＋ is drawn, so the button doesn't cover
 * the list. The label sits on the ICON for TalkBack, because Material hides this button's text
 * from the screen reader (without it, TalkBack would only say "button").
 */
@Composable
fun AddFab(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        text = { Text(label) },
        icon = { Icon(Icons.Rounded.Add, contentDescription = label) },
        onClick = onClick,
        expanded = !isLargeText(),
        modifier = modifier,
    )
}

/**
 * Title + hint on the left, a switch on the right. The WHOLE row is the switch: easier to hit,
 * and TalkBack reads it as one thing ("Checked by a cook, switch, off").
 */
@Composable
fun SwitchRow(
    title: String,
    hint: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleSmall,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = titleStyle, color = MaterialTheme.colorScheme.onSurface)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(Spacing.m))
        Switch(checked = checked, onCheckedChange = null) // null: the row handles the tap
    }
}

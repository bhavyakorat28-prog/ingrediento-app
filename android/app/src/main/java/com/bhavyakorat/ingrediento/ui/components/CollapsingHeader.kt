package com.bhavyakorat.ingrediento.ui.components

/*
 * CollapsingHeader: a big title that slides away as you scroll the list, leaving a
 * small title bar at the top. Scroll back to the very top and the big title returns.
 *
 * How it works (you don't need to change this):
 *  - Material's "exitUntilCollapsed" scroll behaviour listens to the list's scrolling
 *    and stores how far the header has collapsed (state.heightOffset, 0 = fully open).
 *  - We measure the big part, tell the behaviour how tall it is (heightOffsetLimit),
 *    then draw it shorter and more transparent as heightOffset grows.
 *  - The small title fades in at the same time.
 *  - `pinnedContent` (search field + chips) never scrolls away.
 *  - `actions` (e.g. the ⚙ Settings button) sit at the top-right and never move.
 * Hook it up: the scrolling list needs Modifier.nestedScroll(scrollBehavior.nestedScrollConnection).
 *
 * alwaysSmall = true: only the small title bar, never the big title. Used on SHORT screens
 * (a phone turned sideways): there the big title filled the whole screen, the list got
 * zero height, and with nothing to scroll the big title could never collapse (stuck screen).
 */

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Spacing
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollapsingHeader(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    alwaysSmall: Boolean = false,
    pinnedContent: @Composable () -> Unit = {},
) {
    val state = scrollBehavior.state
    // How "closed" the header looks: always fully closed when alwaysSmall.
    val collapsed = { if (alwaysSmall) 1f else state.collapsedFraction }

    Box(modifier.fillMaxWidth().statusBarsPadding()) {
        Column(Modifier.fillMaxWidth()) {
            // Small title: height and opacity grow as the big title collapses.
            Box(
                Modifier
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val height = (placeable.height * collapsed()).roundToInt()
                        layout(placeable.width, height) { placeable.placeRelative(0, height - placeable.height) }
                    }
                    .graphicsLayer { alpha = collapsed() },
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = IngredientoTheme.colors.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .semantics { heading() }
                        .fillMaxWidth()
                        // Extra room on the right so a long title never runs under the ⚙.
                        .padding(start = Spacing.screen, end = Spacing.screen + Spacing.xxl, top = Spacing.m, bottom = Spacing.m),
                )
            }

            // Big title block: shrinks (slides up under the clip) and fades out.
            if (!alwaysSmall) Box(
                Modifier
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints.copy(maxHeight = Constraints.Infinity))
                        val limit = -placeable.height.toFloat()
                        if (state.heightOffsetLimit != limit) state.heightOffsetLimit = limit
                        val height = (placeable.height + state.heightOffset).roundToInt().coerceAtLeast(0)
                        layout(placeable.width, height) { placeable.placeRelative(0, height - placeable.height) }
                    }
                    .graphicsLayer { alpha = 1f - state.collapsedFraction },
            ) {
                ScreenHeader(
                    title = title,
                    eyebrow = eyebrow,
                    subtitle = subtitle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = Spacing.screen, end = Spacing.screen, top = Spacing.xl, bottom = Spacing.l),
                )
            }

            pinnedContent()
        }
        Row(Modifier.align(Alignment.TopEnd).padding(top = Spacing.xs, end = Spacing.xs), content = actions)
    }
}

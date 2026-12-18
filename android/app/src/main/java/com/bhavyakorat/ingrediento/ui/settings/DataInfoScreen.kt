package com.bhavyakorat.ingrediento.ui.settings

/*
 * DataInfoScreen: Settings -> "How your data works".
 * A short, plain-words page for everyone who uses the app (the long version for Bhavya is
 * Vault/07 Database and Backend Guide.md):
 *
 *   ←  How your data works
 *   📱 It all stays on your phone
 *   📦 Recipes that come with the app
 *   ✏️ Your changes
 *   💾 Keep a backup
 *   📥 Import never deletes
 *
 * Only text, no logic: every sentence lives in strings.xml (English, Hindi, Gujarati).
 */

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.ui.components.InfoCard
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import com.bhavyakorat.ingrediento.ui.theme.Spacing

/** One card on the page: an emoji, a title and a few sentences. */
private class DataInfoPart(val emoji: String, @StringRes val title: Int, @StringRes val body: Int)

private val parts = listOf(
    DataInfoPart("📱", R.string.data_info_phone_title, R.string.data_info_phone_body),
    DataInfoPart("📦", R.string.data_info_builtin_title, R.string.data_info_builtin_body),
    DataInfoPart("✏️", R.string.data_info_changes_title, R.string.data_info_changes_body),
    DataInfoPart("💾", R.string.data_info_backup_title, R.string.data_info_backup_body),
    DataInfoPart("📥", R.string.data_info_import_title, R.string.data_info_import_body),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataInfoScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Column(modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection)) {
        LargeTopAppBar(
            title = {
                Text(
                    stringResource(R.string.data_info_title),
                    color = IngredientoTheme.colors.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.detail_back))
                }
            },
            colors = TopAppBarDefaults.largeTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.background,
            ),
            scrollBehavior = scrollBehavior,
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = Spacing.screen, end = Spacing.screen, bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            parts.forEach { part ->
                InfoCard(emoji = part.emoji, title = stringResource(part.title), message = stringResource(part.body))
            }
        }
    }
}

@Preview(name = "How your data works · light", showBackground = true)
@Preview(name = "How your data works · dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DataInfoPreview() {
    IngredientoTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            DataInfoScreen(onBack = {})
        }
    }
}

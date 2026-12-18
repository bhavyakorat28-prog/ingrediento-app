package com.bhavyakorat.ingrediento.ui.components

/*
 * Checks the app like TalkBack (Android's screen reader) and like someone with a huge font would.
 * The screen parts are really drawn, but on the laptop (Robolectric), so no phone is needed.
 *
 * If a test here fails after you changed a screen: something became unreadable for blind users,
 * or gets cut off with big text. The test name says what.
 */

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.ui.kitchen.IngredientTile
import com.bhavyakorat.ingrediento.ui.theme.IngredientoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AccessibilityTest {

    @get:Rule
    val screen = createComposeRule()

    /** Draws [content] with the phone's font size set to [fontScale] (2f = 200%). */
    private fun show(fontScale: Float = 1f, content: @Composable () -> Unit) {
        screen.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                IngredientoTheme { content() }
            }
        }
    }

    @Test
    fun `a Kitchen tile is read as its name only, without the emoji`() {
        show { IngredientTile(Ingredient("potato", "Potato", "Vegetables", "🥔"), selected = true, onToggle = {}) }
        val tile = screen.onNode(isToggleable())
        tile.assertIsOn()
        val words = tile.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        assertEquals(listOf("Potato"), words)
    }

    @Test
    fun `the New recipe button has a name`() {
        show { AddFab("New recipe", onClick = {}) }
        screen.onNodeWithContentDescription("New recipe").assertHasClickAction()
    }

    @Test
    fun `the New recipe button keeps its name when only the plus is drawn`() {
        show(fontScale = 2f) { AddFab("New recipe", onClick = {}) }
        screen.onNodeWithContentDescription("New recipe").assertHasClickAction()
        screen.onNodeWithText("New recipe").assertDoesNotExist()
    }

    @Test
    fun `a switch row is one switch that says its title`() {
        var on = false
        show { SwitchRow("Checked by a cook", "Hint", checked = false, onChange = { on = it }) }
        screen.onNodeWithText("Checked by a cook").assertIsOff().performClick()
        assertEquals(true, on)
    }

    @Test
    fun `choices work at normal text`() = choicesWork(1f)

    @Test
    fun `choices work at 200 percent text`() = choicesWork(2f)

    private fun choicesWork(fontScale: Float) {
        var picked = "system"
        show(fontScale) {
            ChoiceRow(listOf(Choice("system", "System"), Choice("dark", "Dark")), selected = "system", onSelect = { picked = it })
        }
        screen.onNodeWithText("System").assertIsSelected()
        screen.onNodeWithText("Dark").performClick()
        assertEquals("dark", picked)
    }
}

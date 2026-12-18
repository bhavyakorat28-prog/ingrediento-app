package com.bhavyakorat.ingrediento.ui.guide

import androidx.lifecycle.SavedStateHandle
import com.bhavyakorat.ingrediento.data.DataCounts
import com.bhavyakorat.ingrediento.data.seed.SeedResult
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.RecipeIngredient
import com.bhavyakorat.ingrediento.ui.kitchen.KitchenViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The quick guide's rules: which step shows when, and that it ends and restarts properly. */
@OptIn(ExperimentalCoroutinesApi::class)
class QuickGuideTest {

    @Test
    fun kitchen_shows_step_1_until_something_is_ticked_and_next_is_pressed() {
        fun step(ticked: Boolean, next: Boolean) = GuideStep.forKitchen(guideOn = true, dataReady = true, hasSelection = ticked, pressedNext = next)
        assertEquals(GuideStep.PICK, step(ticked = false, next = false))
        assertEquals(GuideStep.PICK, step(ticked = true, next = false))   // still picking
        assertEquals(GuideStep.FIND, step(ticked = true, next = true))
        assertEquals(GuideStep.PICK, step(ticked = false, next = true))   // unticked everything
    }

    @Test
    fun no_guide_when_it_is_done_or_the_recipes_are_not_loaded() {
        assertNull(GuideStep.forKitchen(guideOn = false, dataReady = true, hasSelection = false, pressedNext = false))
        assertNull(GuideStep.forKitchen(guideOn = true, dataReady = false, hasSelection = false, pressedNext = false))
    }

    @Test
    fun steps_are_numbered_1_to_3() {
        assertEquals(listOf(1, 2, 3), GuideStep.entries.map { it.number })
        assertEquals(3, GuideStep.COUNT)
    }

    // ── With the real KitchenViewModel and a fake "guide_done" setting ──

    private val potato = Ingredient("potato", "Potato", "Vegetables", "🥔")
    private val guideDone = MutableStateFlow(false)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = KitchenViewModel(
        ingredients = flowOf(listOf(potato)),
        recipes = flowOf(listOf(Recipe("aloo", "Aloo", ingredients = listOf(RecipeIngredient("potato")), steps = listOf("Cook.")))),
        counts = flowOf(DataCounts(1, 1)),
        seedResult = flowOf(SeedResult.UpToDate),
        assumeStaples = flowOf(true),
        saveAssumeStaples = {},
        savedState = SavedStateHandle(),
        computeDispatcher = Dispatchers.Main,
        guideDone = guideDone,
        saveGuideDone = { guideDone.value = it },
    )

    @Test
    fun first_start_shows_the_guide_and_finishing_it_saves_that() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.showGuide.collect {} }
        assertTrue(vm.showGuide.first { it })

        vm.finishGuide()
        assertTrue(guideDone.value)
        assertFalse(vm.showGuide.first { !it })
    }

    @Test
    fun next_needs_a_tick_and_unticking_everything_goes_back_to_step_1() = runTest {
        val vm = viewModel()
        vm.guideNext()
        assertFalse("nothing ticked: Next does nothing", vm.guidePressedNext.value)

        vm.toggleIngredient("potato")
        vm.guideNext()
        assertTrue(vm.guidePressedNext.value)

        vm.toggleIngredient("potato") // untick the only one
        assertFalse(vm.guidePressedNext.value)
    }

    @Test
    fun show_the_guide_again_starts_from_an_empty_kitchen() = runTest {
        guideDone.value = true
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        vm.toggleIngredient("potato")
        vm.onQueryChange("pot")
        assertEquals(setOf("potato"), vm.uiState.first { it.selectedIds.isNotEmpty() }.selectedIds)

        guideDone.value = false // Settings → Show the quick guide again

        val state = vm.uiState.first { it.selectedIds.isEmpty() }
        assertEquals("", state.query)
        assertTrue(vm.showGuide.value)
    }
}

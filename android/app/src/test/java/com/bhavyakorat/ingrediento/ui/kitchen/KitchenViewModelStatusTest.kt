package com.bhavyakorat.ingrediento.ui.kitchen

import com.bhavyakorat.ingrediento.data.DataCounts
import com.bhavyakorat.ingrediento.data.seed.SeedResult
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks what the Kitchen "recipe book" card shows in each situation. */
class KitchenViewModelStatusTest {

    private val full = DataCounts(ingredients = 61, recipes = 32)

    @Test
    fun still_loading() =
        assertEquals(DataStatus.Loading, KitchenViewModel.toStatus(null, DataCounts(0, 0)))

    @Test
    fun loaded_shows_counts() =
        assertEquals(DataStatus.Ready(61, 32), KitchenViewModel.toStatus(SeedResult.Loaded(1, 0), full))

    @Test
    fun up_to_date_shows_counts() =
        assertEquals(DataStatus.Ready(61, 32), KitchenViewModel.toStatus(SeedResult.UpToDate, full))

    @Test
    fun failure_shows_the_message() =
        assertEquals(DataStatus.Error("oops"), KitchenViewModel.toStatus(SeedResult.Failed("oops"), full))

    @Test
    fun empty_book_is_an_error() =
        assertEquals(
            DataStatus.Error(null), // null = "empty book", shown in the app's language
            KitchenViewModel.toStatus(SeedResult.UpToDate, DataCounts(0, 0)),
        )
}

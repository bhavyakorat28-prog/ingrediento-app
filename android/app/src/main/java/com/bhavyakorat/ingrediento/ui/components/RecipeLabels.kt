package com.bhavyakorat.ingrediento.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.bhavyakorat.ingrediento.R
import com.bhavyakorat.ingrediento.domain.Contains
import com.bhavyakorat.ingrediento.domain.Diet
import com.bhavyakorat.ingrediento.domain.model.MealType

/*
 * The words for regions, meal types, diets and "contains", in the app's language.
 * Same idea as CategoryLabel.kt: recipes.json keeps the English word, the screen shows this.
 */

/** A region we don't know yet (one Bhavya adds later) shows as written in recipes.json. */
@Composable
fun regionLabel(region: String): String = when (region) {
    "Pan-India" -> stringResource(R.string.region_pan_india)
    "North India" -> stringResource(R.string.region_north_india)
    "South India" -> stringResource(R.string.region_south_india)
    "West India" -> stringResource(R.string.region_west_india)
    "Central India" -> stringResource(R.string.region_central_india)
    "Northeast India" -> stringResource(R.string.region_northeast_india)
    "Coastal India" -> stringResource(R.string.region_coastal_india)
    "Gujarat" -> stringResource(R.string.region_gujarat)
    "Maharashtra" -> stringResource(R.string.region_maharashtra)
    "Rajasthan" -> stringResource(R.string.region_rajasthan)
    "Punjab" -> stringResource(R.string.region_punjab)
    "Uttar Pradesh" -> stringResource(R.string.region_uttar_pradesh)
    "Bihar" -> stringResource(R.string.region_bihar)
    "Jharkhand" -> stringResource(R.string.region_jharkhand)
    "Madhya Pradesh" -> stringResource(R.string.region_madhya_pradesh)
    "Himachal Pradesh" -> stringResource(R.string.region_himachal_pradesh)
    "Uttarakhand" -> stringResource(R.string.region_uttarakhand)
    "Kashmir" -> stringResource(R.string.region_kashmir)
    "Bengal" -> stringResource(R.string.region_bengal)
    "Odisha" -> stringResource(R.string.region_odisha)
    "Assam" -> stringResource(R.string.region_assam)
    "Manipur" -> stringResource(R.string.region_manipur)
    "Meghalaya" -> stringResource(R.string.region_meghalaya)
    "Nagaland" -> stringResource(R.string.region_nagaland)
    "Mizoram" -> stringResource(R.string.region_mizoram)
    "Tripura" -> stringResource(R.string.region_tripura)
    "Arunachal Pradesh" -> stringResource(R.string.region_arunachal_pradesh)
    "Sikkim" -> stringResource(R.string.region_sikkim)
    "Goa" -> stringResource(R.string.region_goa)
    "Karnataka" -> stringResource(R.string.region_karnataka)
    "Kerala" -> stringResource(R.string.region_kerala)
    "Tamil Nadu" -> stringResource(R.string.region_tamil_nadu)
    "Andhra Pradesh" -> stringResource(R.string.region_andhra_pradesh)
    "Telangana" -> stringResource(R.string.region_telangana)
    "Sindhi" -> stringResource(R.string.region_sindhi)
    "Parsi" -> stringResource(R.string.region_parsi)
    "East India" -> stringResource(R.string.region_east_india)
    else -> region
}

@Composable
fun mealLabel(meal: MealType): String = stringResource(
    when (meal) {
        MealType.BREAKFAST -> R.string.meal_breakfast
        MealType.MAIN -> R.string.meal_main
        MealType.SNACK -> R.string.meal_snack
        MealType.SWEET -> R.string.meal_sweet
        MealType.SIDE -> R.string.meal_side
    },
)

@Composable
fun dietLabel(diet: Diet): String = stringResource(
    when (diet) {
        Diet.VEG -> R.string.results_veg
        Diet.VEGAN -> R.string.diet_vegan
        Diet.NO_ONION_GARLIC -> R.string.diet_no_onion_garlic
    },
)

@Composable
fun containsLabel(what: Contains): String = stringResource(
    when (what) {
        Contains.MILK -> R.string.contains_milk
        Contains.GLUTEN -> R.string.contains_gluten
        Contains.PEANUTS -> R.string.contains_peanuts
        Contains.NUTS -> R.string.contains_nuts
        Contains.SESAME -> R.string.contains_sesame
        Contains.EGG -> R.string.contains_egg
        Contains.FISH -> R.string.contains_fish
        Contains.PRAWNS -> R.string.contains_prawns
    },
)

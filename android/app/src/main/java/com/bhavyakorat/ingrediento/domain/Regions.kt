package com.bhavyakorat.ingrediento.domain

/*
 * Regions: which big region a state belongs to.
 *
 * Why: recipes.json says "Kerala" for Puttu and "South India" for Upma. When you pick
 * "South India" on the Results screen you want to see both. Pick "Kerala" and you only get Kerala.
 *
 * Recipes keep the words in English (like ingredient categories); ui/components/RecipeLabels.kt
 * shows them in the app's language. A region that isn't in this list simply stands on its own.
 */
object Regions {

    /** The big regions, in the order the filter menu shows them. */
    val BIG = listOf(
        "Pan-India", "North India", "West India", "Central India", "East India", "South India",
        "Northeast India", "Coastal India",
    )

    private val BIG_REGION_OF = mapOf(
        "Punjab" to "North India", "Uttar Pradesh" to "North India", "Himachal Pradesh" to "North India",
        "Uttarakhand" to "North India", "Kashmir" to "North India", "Rajasthan" to "North India",
        "Gujarat" to "West India", "Maharashtra" to "West India", "Goa" to "West India",
        "Sindhi" to "West India", "Parsi" to "West India",
        "Madhya Pradesh" to "Central India",
        "Bihar" to "East India", "Jharkhand" to "East India", "Bengal" to "East India", "Odisha" to "East India",
        "Karnataka" to "South India", "Kerala" to "South India", "Tamil Nadu" to "South India",
        "Andhra Pradesh" to "South India", "Telangana" to "South India",
        "Assam" to "Northeast India", "Manipur" to "Northeast India", "Meghalaya" to "Northeast India",
        "Nagaland" to "Northeast India", "Mizoram" to "Northeast India", "Tripura" to "Northeast India",
        "Arunachal Pradesh" to "Northeast India", "Sikkim" to "Northeast India",
    )

    /** ["Kerala"] -> ["Kerala", "South India"]: everything this dish should be found under. */
    fun withBigRegions(regions: List<String>): Set<String> =
        (regions + regions.mapNotNull { BIG_REGION_OF[it] }).toSet()

    /** Menu order: the big regions first, then the states A-Z. */
    fun sorted(regions: Collection<String>): List<String> =
        regions.distinct().sortedWith(compareBy<String> { BIG.indexOf(it).let { i -> if (i < 0) BIG.size else i } }.thenBy { it })
}

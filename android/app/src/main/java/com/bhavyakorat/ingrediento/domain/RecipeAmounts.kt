package com.bhavyakorat.ingrediento.domain

import com.bhavyakorat.ingrediento.domain.model.Recipe

/**
 * true = nobody has written down yet HOW MUCH of things goes into this recipe ("salt to taste"
 * alone doesn't count). Rule of this app: we never invent amounts, so some built-in recipes have
 * none. The recipe page says so, and Studio has a chip that lists them, so they can be filled in.
 */
fun Recipe.hasNoAmounts(): Boolean =
    ingredients.none { it.ingredientId != "salt" && it.quantity.isNotBlank() }

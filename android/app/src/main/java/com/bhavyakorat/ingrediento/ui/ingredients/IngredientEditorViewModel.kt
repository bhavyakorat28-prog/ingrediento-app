package com.bhavyakorat.ingrediento.ui.ingredients

/*
 * IngredientEditorViewModel: the brain of the ingredient editor (add or change one ingredient).
 *
 *  open    -> loads the ENGLISH ingredient + translations, or a blank form. A new ingredient
 *             opened from the recipe editor's picker comes pre-filled with what you searched
 *             for ([startName]) and the picker's group ([startCategory], e.g. spices).
 *  typing  -> edit { it.copy(name = …) }
 *  Save    -> problems? show them. None? -> new id if needed -> saveIngredient()
 *             -> savedId = "kokum" -> the screen closes (and the recipe editor adds it).
 *  Delete  -> only YOUR ingredients that no recipe uses (the repository checks again).
 *
 * The database functions come in as plain functions, so tests use fakes.
 */

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bhavyakorat.ingrediento.IngredientoApp
import com.bhavyakorat.ingrediento.data.IngredientDeleteResult
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class IngredientEditorUiState(
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val draft: IngredientDraft = IngredientDraft(),
    /** Every ingredient (to spot a name that is already used). */
    val others: List<Ingredient> = emptyList(),
    val problems: Set<IngredientProblem> = emptySet(),
    /** false until the first Save press: no red text on a fresh form. */
    val showProblems: Boolean = false,
    val hasChanges: Boolean = false,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
    /** Saved under this id: the screen closes itself. */
    val savedId: String? = null,
    /** One of YOUR ingredients (only those can be deleted). */
    val isMine: Boolean = false,
    /** A changed built-in ingredient ("Edited"). */
    val isEdited: Boolean = false,
    val deleting: Boolean = false,
    /** Delete was refused: this many recipes still use it. */
    val usedByRecipes: Int = 0,
    val deleteFailed: Boolean = false,
    val deleted: Boolean = false,
) {
    val isNew: Boolean get() = draft.id == null
}

class IngredientEditorViewModel(
    private val ingredientId: String?,
    startName: String,
    startCategory: String?,
    private val load: suspend (String) -> Ingredient?,
    private val newId: suspend (String) -> String,
    private val save: suspend (Ingredient) -> Unit,
    private val delete: suspend (String) -> IngredientDeleteResult,
    allIngredients: Flow<List<Ingredient>>,
) : ViewModel() {

    private val _state = MutableStateFlow(IngredientEditorUiState())
    val uiState: StateFlow<IngredientEditorUiState> = _state.asStateFlow()

    private var original = IngredientDraft()

    init {
        viewModelScope.launch {
            allIngredients.collect { list ->
                _state.update { it.copy(others = list, problems = it.draft.problems(list)) }
            }
        }
        viewModelScope.launch {
            if (ingredientId == null) {
                val blank = IngredientDraft()
                original = blank
                // "kokum" typed in the picker's search -> "Kokum" (capital first letters, like the other names).
                val niceName = startName.trim().split(" ").filter { it.isNotEmpty() }
                    .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase() } }
                val start = blank.copy(name = niceName, category = startCategory ?: blank.category)
                _state.update { it.copy(loading = false, draft = start, problems = start.problems(it.others), hasChanges = start != blank) }
            } else {
                val ingredient = load(ingredientId)
                if (ingredient == null) {
                    _state.update { it.copy(loading = false, notFound = true) }
                } else {
                    val draft = IngredientDraft.from(ingredient)
                    original = draft
                    _state.update {
                        it.copy(
                            loading = false, draft = draft, problems = draft.problems(it.others),
                            isMine = ingredient.isUserCreated, isEdited = ingredient.isUserModified,
                        )
                    }
                }
            }
        }
    }

    fun edit(change: (IngredientDraft) -> IngredientDraft) {
        _state.update {
            val draft = change(it.draft)
            it.copy(draft = draft, problems = draft.problems(it.others), hasChanges = !draft.sameContentAs(original), saveFailed = false)
        }
    }

    fun save() {
        val state = _state.value
        if (state.loading || state.saving || state.savedId != null || state.deleting || state.deleted) return
        if (state.problems.isNotEmpty()) {
            _state.update { it.copy(showProblems = true) }
            return
        }
        _state.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            val id = runCatching {
                val id = state.draft.id ?: newId(state.draft.name.trim())
                save(state.draft.toIngredient(id))
                id
            }.getOrNull()
            _state.update { if (id != null) it.copy(saving = false, savedId = id) else it.copy(saving = false, saveFailed = true) }
        }
    }

    /** Call only after the user said "Delete" in the dialog. */
    fun delete() {
        val state = _state.value
        val id = state.draft.id ?: return
        if (!state.isMine || state.deleting || state.deleted || state.saving) return
        _state.update { it.copy(deleting = true, deleteFailed = false, usedByRecipes = 0) }
        viewModelScope.launch {
            val result = runCatching { delete(id) }.getOrNull()
            _state.update {
                when (result) {
                    IngredientDeleteResult.Deleted, IngredientDeleteResult.NotFound -> it.copy(deleting = false, deleted = true)
                    is IngredientDeleteResult.UsedBy -> it.copy(deleting = false, usedByRecipes = result.recipes)
                    else -> it.copy(deleting = false, deleteFailed = true)
                }
            }
        }
    }

    companion object {
        /** @param ingredientId null = a new ingredient. */
        fun factory(ingredientId: String?, startName: String = "", startCategory: String? = null): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    val container = (this[APPLICATION_KEY] as IngredientoApp).container
                    val repository = container.recipeRepository
                    IngredientEditorViewModel(
                        ingredientId = ingredientId,
                        startName = startName,
                        startCategory = startCategory,
                        load = repository::getIngredientForEditing,
                        newId = repository::newIngredientId,
                        save = { ingredient ->
                            // You just flipped "Every kitchen has this" here: that is your newest
                            // answer, so an older tick in Settings -> Always at home must not win.
                            val before = repository.getIngredientForEditing(ingredient.id)
                            repository.saveIngredient(ingredient)
                            if (before != null && before.isStaple != ingredient.isStaple) {
                                container.settingsRepository.updateStapleChoices { it.without(ingredient.id) }
                            }
                        },
                        delete = repository::deleteIngredient,
                        allIngredients = repository.observeIngredientsForStudio(),
                    )
                }
            }
    }
}

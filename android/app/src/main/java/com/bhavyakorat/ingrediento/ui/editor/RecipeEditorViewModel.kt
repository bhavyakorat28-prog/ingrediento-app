package com.bhavyakorat.ingrediento.ui.editor

/*
 * RecipeEditorViewModel: the brain of the Studio recipe editor.
 *
 *  open    -> loads the ENGLISH recipe + translations (getRecipeForEditing), or a blank form
 *  typing  -> edit { it.withName(...) }  : every change makes a new RecipeDraft (see RecipeDraft.kt)
 *  Save    -> problems? show them under the fields. None? -> new id if needed -> saveRecipe()
 *             -> `saved = true` -> the screen closes and Studio's list updates by itself.
 *  Delete  -> (the screen asked "Delete?" first) -> delete() -> `deleted = true` -> the screen
 *             closes, and the app shows "… deleted · Undo" (see IngredientoAppRoot).
 *
 * The database functions come in as plain functions (load / newId / save), so tests can
 * pass fake ones and check everything without a phone or a database.
 */

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bhavyakorat.ingrediento.IngredientoApp
import com.bhavyakorat.ingrediento.domain.model.Ingredient
import com.bhavyakorat.ingrediento.domain.model.Recipe
import com.bhavyakorat.ingrediento.domain.model.isMasalaOrBasic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class EditorUiState(
    val loading: Boolean = true,
    /** The recipe to edit no longer exists (e.g. deleted meanwhile). */
    val notFound: Boolean = false,
    val draft: RecipeDraft = RecipeDraft(),
    /** Which language the text fields show: "en", "hi" or "gu". */
    val language: String = ENGLISH,
    /** Every ingredient by id (names in the app's language, for the list and the picker). */
    val ingredientsById: Map<String, Ingredient> = emptyMap(),
    val problems: Set<DraftProblem> = emptySet(),
    /** false until you press Save once: we don't shout "name missing" at an empty new form. */
    val showProblems: Boolean = false,
    /** true when the form differs from what was loaded -> ask before throwing it away. */
    val hasChanges: Boolean = false,
    val saving: Boolean = false,
    /** Saving went wrong (rare: e.g. a database error). The screen shows a message. */
    val saveFailed: Boolean = false,
    /** Saved: the screen closes itself. */
    val saved: Boolean = false,
    /** The recipe came with the app (not one you made). The delete question says so. */
    val isBuiltIn: Boolean = false,
    val deleting: Boolean = false,
    /** Deleting went wrong (rare). The screen shows a message. */
    val deleteFailed: Boolean = false,
    /** Deleted: the screen closes itself (and the recipe page under it). */
    val deleted: Boolean = false,
) {
    val isNew: Boolean get() = draft.id == null
}

class RecipeEditorViewModel(
    private val recipeId: String?,
    private val load: suspend (String) -> Recipe?,
    private val newId: suspend (String) -> String,
    private val save: suspend (Recipe) -> Unit,
    private val delete: suspend (String) -> Boolean,
    ingredients: Flow<List<Ingredient>>,
) : ViewModel() {

    private val _state = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _state.asStateFlow()

    /** The form as it was when opened (to know whether you changed anything). */
    private var original = RecipeDraft()
    private var stapleIds: Set<String> = emptySet()

    init {
        viewModelScope.launch {
            ingredients.collect { list ->
                stapleIds = list.filter { it.isStaple }.map { it.id }.toSet()
                _state.update { it.copy(ingredientsById = list.associateBy { i -> i.id }, problems = it.draft.problems(stapleIds)) }
            }
        }
        viewModelScope.launch {
            val recipe = recipeId?.let { load(it) }
            val draft = if (recipeId == null) RecipeDraft() else recipe?.let { RecipeDraft.from(it) }
            if (draft == null) {
                _state.update { it.copy(loading = false, notFound = true) }
            } else {
                original = draft
                val builtIn = recipe != null && !recipe.isUserCreated
                _state.update { it.copy(loading = false, draft = draft, problems = draft.problems(stapleIds), isBuiltIn = builtIn) }
            }
        }
    }

    /** Any change to the form, e.g. `edit { it.withName("hi", text) }`. */
    fun edit(change: (RecipeDraft) -> RecipeDraft) {
        _state.update {
            val draft = change(it.draft)
            it.copy(
                draft = draft,
                problems = draft.problems(stapleIds),
                hasChanges = !draft.sameContentAs(original),
                saveFailed = false,
            )
        }
    }

    fun setLanguage(language: String) = _state.update { it.copy(language = language) }

    fun save() {
        val state = _state.value
        if (state.loading || state.saving || state.saved || state.deleting || state.deleted) return
        if (state.problems.isNotEmpty()) {
            _state.update { it.copy(showProblems = true, language = ENGLISH) }   // problems are in the English fields
            return
        }
        _state.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            val ok = runCatching {
                val id = state.draft.id ?: newId(state.draft.name)
                // Main ingredients first, then masala & basics (same order as the editor shows).
                val byId = state.ingredientsById
                val ordered = state.draft.withMasalaLast { ingredientId -> byId[ingredientId]?.isMasalaOrBasic == true }
                save(ordered.toRecipe(id))
            }.isSuccess
            _state.update { if (ok) it.copy(saving = false, saved = true) else it.copy(saving = false, saveFailed = true) }
        }
    }

    /** Deletes the recipe being edited. Call it only after the user said "Delete" in the dialog. */
    fun delete() {
        val state = _state.value
        val id = state.draft.id ?: return            // a new, never-saved recipe: nothing to delete
        if (state.loading || state.saving || state.deleting || state.saved || state.deleted) return
        _state.update { it.copy(deleting = true, deleteFailed = false) }
        viewModelScope.launch {
            val ok = runCatching { delete(id) }.getOrDefault(false)
            _state.update { if (ok) it.copy(deleting = false, deleted = true) else it.copy(deleting = false, deleteFailed = true) }
        }
    }

    companion object {
        /** @param recipeId null = add a new recipe. */
        fun factory(recipeId: String?): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val repository = (this[APPLICATION_KEY] as IngredientoApp).container.recipeRepository
                RecipeEditorViewModel(
                    recipeId = recipeId,
                    load = repository::getRecipeForEditing,
                    newId = repository::newRecipeId,
                    save = repository::saveRecipe,
                    delete = repository::deleteRecipe,
                    ingredients = repository.observeIngredients(),
                )
            }
        }
    }
}

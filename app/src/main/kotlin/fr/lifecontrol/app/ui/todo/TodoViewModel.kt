package fr.lifecontrol.app.ui.todo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.lifecontrol.app.data.db.CardEntity
import fr.lifecontrol.app.data.repository.CardRules
import fr.lifecontrol.app.data.repository.CardService
import fr.lifecontrol.app.data.repository.JournalRepository
import fr.lifecontrol.app.data.repository.Todo
import fr.lifecontrol.app.data.repository.TodoRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Coup de pouce des tâches du jour sur la carte du jour. */
data class TodoLuck(
    val doneToday: Int,
    /** Chance que la carte du jour monte d'un cran (0..[CardRules.MAX_LUCK]). */
    val chance: Double,
    /** La carte du jour est déjà gagnée : les tâches cochées maintenant ne changent plus sa rareté. */
    val cardDrawn: Boolean,
    /** Sans objectif, pas de carte du jour. */
    val hasHabits: Boolean,
) {
    val isMax: Boolean get() = chance >= CardRules.MAX_LUCK
}

data class TodoUiState(
    val today: LocalDate,
    /** Liste affichée (hors archives), dans l'ordre d'ajout. */
    val todos: List<Todo>,
    /** Archives, les plus récentes d'abord. */
    val archived: List<Todo>,
    val luck: TodoLuck,
)

/**
 * Liste « À faire », indépendante des objectifs : cocher une tâche la date du jour logique (RG-02) et augmente
 * la chance d'obtenir une meilleure carte du jour.
 */
@HiltViewModel
class TodoViewModel @Inject constructor(
    private val todoRepository: TodoRepository,
    journalRepository: JournalRepository,
    cardService: CardService,
) : ViewModel() {

    val uiState: StateFlow<TodoUiState?> = combine(
        todoRepository.todos,
        journalRepository.journal.filterNotNull(),
        cardService.cards,
    ) { todos, journal, cards ->
        val today = journal.today
        val doneToday = todos.count { it.doneOn == today }
        TodoUiState(
            today = today,
            todos = todos.filter { !it.archived },
            archived = todos.filter { it.archived }.reversed(),
            luck = TodoLuck(
                doneToday = doneToday,
                chance = CardRules.upgradeChance(doneToday),
                cardDrawn = cards.any { it.id == CardEntity.dailyId(today.toString()) },
                hasHabits = journal.activeHabits.isNotEmpty(),
            ),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun add(text: String) {
        viewModelScope.launch { todoRepository.add(text) }
    }

    /** Coche la tâche pour aujourd'hui, ou la décoche. */
    fun toggle(todo: Todo) {
        val today = uiState.value?.today ?: return
        viewModelScope.launch { todoRepository.setDone(todo.id, if (todo.isDone) null else today) }
    }

    fun archive(todo: Todo, archived: Boolean = true) {
        viewModelScope.launch { todoRepository.setArchived(todo.id, archived) }
    }

    fun archiveDone() {
        viewModelScope.launch { todoRepository.archiveDone() }
    }

    fun delete(todo: Todo) {
        viewModelScope.launch { todoRepository.delete(todo.id) }
    }
}

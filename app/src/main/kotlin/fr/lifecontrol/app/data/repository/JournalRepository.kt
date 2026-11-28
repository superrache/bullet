package fr.lifecontrol.app.data.repository

import fr.lifecontrol.app.di.ApplicationScope
import fr.lifecontrol.domain.eval.HabitHistory
import fr.lifecontrol.domain.model.Entry
import fr.lifecontrol.domain.model.Habit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Instantané complet et évalué du journal, partagé par tous les écrans. */
data class Journal(
    val today: LocalDate,
    val settings: UserSettings,
    /** Toutes les habitudes (archivées comprises), triées. */
    val habits: List<Habit>,
    val histories: Map<String, HabitHistory>,
    val triggers: List<Trigger>,
) {
    val activeHabits: List<Habit> get() = habits.filter { !it.isArchived }
    fun history(habitId: String): HabitHistory? = histories[habitId]
    fun habit(habitId: String): Habit? = habits.firstOrNull { it.id == habitId }
}

@Singleton
class JournalRepository @Inject constructor(
    habitRepository: HabitRepository,
    todoRepository: TodoRepository,
    settingsRepository: SettingsRepository,
    dateProvider: DateProvider,
    @ApplicationScope scope: CoroutineScope,
) {
    private val entries = combine(habitRepository.entries, todoRepository.todos) { entries, todos ->
        entries to todos.doneCountByDay()
    }

    val journal: StateFlow<Journal?> = combine(
        habitRepository.habits,
        entries,
        settingsRepository.settings,
        dateProvider.today,
        habitRepository.triggers,
    ) { habits, (entries, tasksDone), settings, today, triggers ->
        val stored = entries.groupBy { it.habitId }
        val byHabit = habits.associate { h ->
            h.id to stored[h.id].orEmpty().let { if (h.countsTasks) withTaskCounts(h.id, it, tasksDone) else it }
        }
        Journal(
            today = today,
            settings = settings,
            habits = habits,
            histories = habits.associate { h ->
                h.id to HabitHistory(h, byHabit[h.id].orEmpty(), today, settings.firstDayOfWeek)
            },
            triggers = triggers,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, null)
}

/**
 * Objectif « tâches » : la quantité de chaque jour est le nombre de tâches cochées ce jour-là, jamais une saisie.
 * Les entrées enregistrées n'apportent que note, humeur et pause.
 */
internal fun withTaskCounts(habitId: String, stored: List<Entry>, tasksDone: Map<java.time.LocalDate, Int>): List<Entry> {
    val byDate = stored.associateBy { it.date }
    return (byDate.keys + tasksDone.keys).map { date ->
        val count = tasksDone[date]?.toDouble()
        byDate[date]?.copy(quantity = count, done = null)
            ?: Entry(id = "tasks-$habitId-$date", habitId = habitId, date = date, quantity = count)
    }
}

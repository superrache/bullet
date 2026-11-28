package fr.lifecontrol.app.data.repository

import fr.lifecontrol.app.data.db.AppDatabase
import fr.lifecontrol.app.data.db.TodoEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Élément de la liste « À faire ». */
data class Todo(
    val id: String,
    val text: String,
    /** Jour logique où la tâche a été cochée, null si elle n'est pas faite. */
    val doneOn: LocalDate?,
    val archived: Boolean,
) {
    val isDone: Boolean get() = doneOn != null
}

/** Nombre de tâches cochées par jour (archivées comprises) : chance d'améliorer la carte du jour. */
fun List<Todo>.doneCountByDay(): Map<LocalDate, Int> =
    mapNotNull { it.doneOn }.groupingBy { it }.eachCount()

@Singleton
class TodoRepository @Inject constructor(db: AppDatabase) {
    private val dao = db.todoDao()

    /** Toutes les tâches, archivées comprises, dans l'ordre d'ajout. */
    val todos: Flow<List<Todo>> = dao.observeAll().map { list -> list.map { it.toTodo() } }

    suspend fun add(text: String) {
        val clean = text.trim().take(MAX_TEXT)
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        dao.upsert(
            TodoEntity(
                id = UUID.randomUUID().toString(),
                text = clean,
                doneOn = null,
                archivedAt = null,
                sortOrder = dao.maxSortOrder() + 1,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    /** Coche la tâche pour [date] ou la décoche (null). */
    suspend fun setDone(id: String, date: LocalDate?) = change(id) { it.copy(doneOn = date) }

    suspend fun setArchived(id: String, archived: Boolean) =
        change(id) { it.copy(archivedAt = if (archived) System.currentTimeMillis() else null) }

    /** Archive d'un coup toutes les tâches faites encore affichées. */
    suspend fun archiveDone() {
        val now = System.currentTimeMillis()
        val done = dao.getAll().filter { it.doneOn != null && it.archivedAt == null }
        dao.upsertAll(done.map { it.copy(archivedAt = now, updatedAt = now) })
    }

    suspend fun delete(id: String) = dao.delete(id)

    private suspend fun change(id: String, transform: (TodoEntity) -> TodoEntity) {
        val todo = dao.get(id) ?: return
        dao.upsert(transform(todo).copy(updatedAt = System.currentTimeMillis()))
    }

    companion object {
        const val MAX_TEXT = 200
    }
}

private fun TodoEntity.toTodo() = Todo(id, text, doneOn, archivedAt != null)

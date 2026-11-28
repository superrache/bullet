package fr.lifecontrol.app.data

import android.database.sqlite.SQLiteDatabase
import com.google.common.truth.Truth.assertThat
import fr.lifecontrol.app.data.db.AppDatabase
import fr.lifecontrol.app.data.db.MIGRATION_5_6
import fr.lifecontrol.app.data.repository.ExportRepository
import fr.lifecontrol.app.data.repository.HabitDraft
import fr.lifecontrol.app.data.repository.HabitRepository
import fr.lifecontrol.app.data.repository.ImportMode
import fr.lifecontrol.app.data.repository.TASKS_UNIT
import fr.lifecontrol.app.data.repository.TodoRepository
import fr.lifecontrol.app.data.repository.doneCountByDay
import fr.lifecontrol.app.data.repository.withTaskCounts
import fr.lifecontrol.domain.eval.HabitHistory
import fr.lifecontrol.domain.model.DayStatus
import fr.lifecontrol.domain.model.Direction
import fr.lifecontrol.domain.model.Frequency
import fr.lifecontrol.domain.model.TrackingMode
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate

/** Liste « À faire » et objectifs « tâches ». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class TodoTest {

    private lateinit var db: AppDatabase
    private lateinit var habits: HabitRepository
    private lateinit var todos: TodoRepository
    private val start = LocalDate.of(2026, 11, 1)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun tasksDraft() = HabitDraft(
        name = "Avancer sur ma liste", emoji = "✅", colorIndex = 0, direction = Direction.START,
        trackingMode = TrackingMode.QUANTITY, unit = null, step = 5.0, startDate = start, unitCostCents = null,
        baselinePerDay = null, motivation = null, passiveMode = false, frequency = Frequency.Daily, threshold = 2.0,
        countsTasks = true,
    )

    @Before
    fun setUp() {
        db = inMemoryDb()
        habits = HabitRepository(db)
        todos = TodoRepository(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun addCheckArchiveDelete() = runTest {
        todos.add("  Appeler le dentiste  ")
        todos.add("   ")
        todos.add("Ranger le garage")
        val (dentist, garage) = todos.todos.first()
        assertThat(dentist.text).isEqualTo("Appeler le dentiste")

        todos.setDone(dentist.id, start)
        todos.archiveDone()
        var all = todos.todos.first().associateBy { it.id }
        assertThat(all[dentist.id]!!.archived).isTrue()
        assertThat(all[dentist.id]!!.doneOn).isEqualTo(start)
        assertThat(all[garage.id]!!.archived).isFalse()

        todos.setArchived(dentist.id, false)
        todos.delete(garage.id)
        all = todos.todos.first().associateBy { it.id }
        assertThat(all.keys).containsExactly(dentist.id)
        assertThat(all[dentist.id]!!.archived).isFalse()
    }

    @Test
    fun tasksHabitIsForcedToStartQuantity() = runTest {
        val id = habits.saveHabit(tasksDraft().copy(direction = Direction.LIMIT, trackingMode = TrackingMode.BINARY), start)
        val habit = habits.getHabit(id)!!
        assertThat(habit.countsTasks).isTrue()
        assertThat(habit.direction).isEqualTo(Direction.START)
        assertThat(habit.trackingMode).isEqualTo(TrackingMode.QUANTITY)
        assertThat(habit.unit).isEqualTo(TASKS_UNIT)
        assertThat(habit.step).isEqualTo(1.0)
    }

    @Test
    fun dailyValueIsTheNumberOfTasksCheckedThatDay_archivedIncluded() = runTest {
        val id = habits.saveHabit(tasksDraft(), start)
        val habit = habits.getHabit(id)!!
        repeat(3) { todos.add("Tâche $it") }
        val (a, b, c) = todos.todos.first()
        todos.setDone(a.id, start)
        todos.setDone(b.id, start)
        todos.setArchived(b.id, true)
        todos.setDone(c.id, start.plusDays(1))
        // Note saisie un jour sans tâche : gardée, sans valeur.
        habits.updateEntry(id, start.plusDays(2)) { it.copy(note = "Journée off", quantity = 9.0) }

        val entries = withTaskCounts(id, habits.entries.first(), todos.todos.first().doneCountByDay())
        val today = start.plusDays(3)
        val history = HabitHistory(habit, entries, today, DayOfWeek.MONDAY)
        assertThat(history.entry(start)!!.quantity).isEqualTo(2.0)
        assertThat(history.status(start)).isEqualTo(DayStatus.SUCCESS)
        assertThat(history.entry(start.plusDays(1))!!.quantity).isEqualTo(1.0)
        assertThat(history.status(start.plusDays(1))).isEqualTo(DayStatus.FAILURE)
        assertThat(history.entry(start.plusDays(2))!!.quantity).isNull()
        assertThat(history.entry(start.plusDays(2))!!.note).isEqualTo("Journée off")
    }

    @Test
    fun exportThenReplaceRestoresTodos() = runTest {
        val export = ExportRepository(db, settingsRepository(backgroundScope), json)
        habits.saveHabit(tasksDraft(), start)
        todos.add("Lire un chapitre")
        val todo = todos.todos.first().single()
        todos.setDone(todo.id, start)
        val text = export.export()

        export.deleteAll()
        export.import(export.parse(text), ImportMode.REPLACE)
        assertThat(todos.todos.first().single().doneOn).isEqualTo(start)
        assertThat(habits.habits.first().single().countsTasks).isTrue()
    }

    @Test
    fun oldExportWithoutTodosStillImports() = runTest {
        val export = ExportRepository(db, settingsRepository(backgroundScope), json)
        val file = export.parse(
            """{"schemaVersion":1,"exportedAt":"x","habits":[],"goals":[],"entries":[],"triggers":[],"reminders":[],"badgeUnlocks":[]}""",
        )
        assertThat(file.todos).isEmpty()
    }

    /** Base v5 créée depuis le schéma exporté, migrée, puis ouverte par Room (qui vérifie le schéma v6). */
    @Test
    fun migration5To6() = runTest {
        val file = File(context().cacheDir, "migration-5-6.db").apply { delete() }
        val schema = Json.parseToJsonElement(File("schemas/fr.lifecontrol.app.data.db.AppDatabase/5.json").readText())
            .jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(file, null).use { raw ->
            schema["entities"]!!.jsonArray.forEach { e ->
                val table = e.jsonObject
                raw.execSQL(table["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table["tableName"]!!.jsonPrimitive.content))
                table["indices"]?.jsonArray?.forEach { i ->
                    raw.execSQL(i.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table["tableName"]!!.jsonPrimitive.content))
                }
            }
            schema["setupQueries"]!!.jsonArray.forEach { raw.execSQL(it.jsonPrimitive.content) }
            raw.execSQL(
                "INSERT INTO habit (id, template_id, name, emoji, color_index, direction, tracking_mode, unit, step, " +
                    "start_date, unit_cost_cents, baseline_per_day, motivation, passive_mode, sort_order, archived_at, " +
                    "created_at, updated_at) VALUES ('h', NULL, 'Sport', '🏃', 0, 'START', 'BINARY', NULL, 1, " +
                    "'2026-11-01', NULL, NULL, NULL, 0, 0, NULL, 0, 0)",
            )
            raw.version = 5
        }

        val migrated = Room.databaseBuilder(context(), AppDatabase::class.java, file.absolutePath)
            .addMigrations(MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        try {
            assertThat(HabitRepository(migrated).getHabit("h")!!.countsTasks).isFalse()
            TodoRepository(migrated).add("Après migration")
            assertThat(TodoRepository(migrated).todos.first().single().text).isEqualTo("Après migration")
        } finally {
            migrated.close()
            file.delete()
        }
    }
}

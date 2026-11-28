package fr.lifecontrol.app.data

import android.database.sqlite.SQLiteDatabase
import com.google.common.truth.Truth.assertThat
import fr.lifecontrol.app.data.db.AppDatabase
import fr.lifecontrol.app.data.db.HabitEntity
import fr.lifecontrol.app.data.db.MIGRATION_5_6
import fr.lifecontrol.app.data.db.MIGRATION_6_7
import fr.lifecontrol.app.data.repository.withLegacyTaskCounts
import fr.lifecontrol.app.data.repository.ExportRepository
import fr.lifecontrol.app.data.repository.HabitRepository
import fr.lifecontrol.app.data.repository.ImportMode
import fr.lifecontrol.app.data.repository.TodoRepository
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
import java.time.LocalDate

/** Liste « À faire » et conversion des objectifs « tâches » de la v0.4.0. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class TodoTest {

    private lateinit var db: AppDatabase
    private lateinit var habits: HabitRepository
    private lateinit var todos: TodoRepository
    private val start = LocalDate.of(2026, 11, 1)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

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
    fun exportThenReplaceRestoresTodos() = runTest {
        val export = ExportRepository(db, settingsRepository(backgroundScope), json)
        todos.add("Lire un chapitre")
        val todo = todos.todos.first().single()
        todos.setDone(todo.id, start)
        val text = export.export()

        export.deleteAll()
        export.import(export.parse(text), ImportMode.REPLACE)
        assertThat(todos.todos.first().single().doneOn).isEqualTo(start)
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
            .addMigrations(MIGRATION_5_6, MIGRATION_6_7)
            .allowMainThreadQueries()
            .build()
        try {
            assertThat(migrated.habitDao().getHabits().single().countsTasks).isFalse()
            TodoRepository(migrated).add("Après migration")
            assertThat(TodoRepository(migrated).todos.first().single().text).isEqualTo("Après migration")
        } finally {
            migrated.close()
            file.delete()
        }
    }

    /** Base v6 avec un objectif « tâches » : les comptes calculés deviennent des saisies. */
    @Test
    fun migration6To7_materializesTaskCounts() = runTest {
        val file = File(context().cacheDir, "migration-6-7.db").apply { delete() }
        createFromSchema(file, version = 6)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { raw ->
            raw.execSQL(
                "INSERT INTO habit (id, template_id, name, emoji, color_index, direction, tracking_mode, unit, step, " +
                    "start_date, unit_cost_cents, baseline_per_day, motivation, passive_mode, sort_order, archived_at, " +
                    "created_at, updated_at, counts_tasks) VALUES ('t', NULL, 'Ma liste', '✅', 0, 'START', 'QUANTITY', " +
                    "'tâches', 1, '2026-11-01', NULL, NULL, NULL, 0, 0, NULL, 0, 0, 1)",
            )
            listOf("a" to "'2026-11-02'", "b" to "'2026-11-02'", "c" to "'2026-11-03'", "d" to "NULL").forEachIndexed { i, (id, day) ->
                raw.execSQL("INSERT INTO todo (id, text, done_on, archived_at, sort_order, created_at, updated_at) VALUES ('$id', '$id', $day, NULL, $i, 0, 0)")
            }
            // Note saisie le 3 : gardée, avec le compte du jour.
            raw.execSQL(
                "INSERT INTO entry (id, habit_id, date, binary_value, quantity, is_pause, note, mood, trigger_id, created_at, updated_at) " +
                    "VALUES ('e', 't', '2026-11-03', NULL, NULL, 0, 'Bonne journée', NULL, NULL, 0, 0)",
            )
            raw.version = 6
        }

        val migrated = Room.databaseBuilder(context(), AppDatabase::class.java, file.absolutePath)
            .addMigrations(MIGRATION_6_7)
            .allowMainThreadQueries()
            .build()
        try {
            assertThat(migrated.habitDao().getHabits().single().countsTasks).isFalse()
            val entries = HabitRepository(migrated).entries.first().associateBy { it.date }
            assertThat(entries.keys).containsExactly(start.plusDays(1), start.plusDays(2))
            assertThat(entries[start.plusDays(1)]!!.quantity).isEqualTo(2.0)
            assertThat(entries[start.plusDays(2)]!!.quantity).isEqualTo(1.0)
            assertThat(entries[start.plusDays(2)]!!.note).isEqualTo("Bonne journée")
            assertThat(TodoRepository(migrated).todos.first()).hasSize(4)
        } finally {
            migrated.close()
            file.delete()
        }
    }

    @Test
    fun legacyExport_tasksHabitBecomesQuantityEntries() = runTest {
        val export = ExportRepository(db, settingsRepository(backgroundScope), json)
        todos.add("Lire")
        todos.add("Courir")
        val (read, run) = todos.todos.first()
        todos.setDone(read.id, start)
        todos.setDone(run.id, start)
        val file = export.parse(export.export())
        val habit = HabitEntity(
            id = "t", templateId = null, name = "Ma liste", emoji = "✅", colorIndex = 0, direction = "START",
            trackingMode = "QUANTITY", unit = "tâches", step = 1.0, startDate = start, unitCostCents = null,
            baselinePerDay = null, motivation = null, passiveMode = false, sortOrder = 0, archivedAt = null,
            createdAt = 0, updatedAt = 0, countsTasks = true,
        )
        val converted = file.copy(habits = listOf(habit)).withLegacyTaskCounts()
        assertThat(converted.habits.single().countsTasks).isFalse()
        assertThat(converted.entries.single { it.habitId == "t" }.quantity).isEqualTo(2.0)
        assertThat(converted.entries.single { it.habitId == "t" }.date).isEqualTo(start)
    }

    private fun createFromSchema(file: File, version: Int) {
        val schema = Json.parseToJsonElement(File("schemas/fr.lifecontrol.app.data.db.AppDatabase/$version.json").readText())
            .jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(file, null).use { raw ->
            schema["entities"]!!.jsonArray.forEach { e ->
                val table = e.jsonObject
                val name = table["tableName"]!!.jsonPrimitive.content
                raw.execSQL(table["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", name))
                table["indices"]?.jsonArray?.forEach { i ->
                    raw.execSQL(i.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", name))
                }
            }
            schema["setupQueries"]!!.jsonArray.forEach { raw.execSQL(it.jsonPrimitive.content) }
        }
    }
}

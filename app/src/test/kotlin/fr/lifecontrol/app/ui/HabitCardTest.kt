package fr.lifecontrol.app.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import fr.lifecontrol.app.ui.theme.BulletTheme
import fr.lifecontrol.app.ui.today.HabitCard
import fr.lifecontrol.app.ui.today.HabitCardState
import fr.lifecontrol.app.ui.today.TodoSection
import fr.lifecontrol.app.data.repository.Todo
import fr.lifecontrol.domain.model.Entry
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import fr.lifecontrol.domain.model.DayStatus
import fr.lifecontrol.domain.model.Direction
import fr.lifecontrol.domain.model.Frequency
import fr.lifecontrol.domain.model.Goal
import fr.lifecontrol.domain.model.Habit
import fr.lifecontrol.domain.model.Streak
import fr.lifecontrol.domain.model.StreakUnit
import fr.lifecontrol.domain.model.TrackingMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class HabitCardTest {

    @get:Rule
    val compose = createComposeRule()

    private fun habit(direction: Direction, mode: TrackingMode, threshold: Double? = null) = Habit(
        id = "h", templateId = null, name = "Cigarette", emoji = "🚭", colorIndex = 0, direction = direction,
        trackingMode = mode, unit = "cigarettes", startDate = LocalDate.of(2026, 11, 1), unitCostCents = null,
        baselinePerDay = null, motivation = null, passiveMode = false, sortOrder = 0, archivedAt = null,
        goals = listOf(Goal(LocalDate.of(2026, 11, 1), Frequency.Daily, threshold)),
    )

    @Test
    fun quitBinary_showsHeldAndSlippedButtons() {
        var value: Boolean? = null
        compose.setContent {
            BulletTheme {
                HabitCard(
                    state = HabitCardState(habit(Direction.QUIT, TrackingMode.BINARY), DayStatus.PENDING, null, Streak(4, 4, StreakUnit.DAYS), null),
                    reorderMode = false, onOpen = {}, onDone = { value = it }, onIncrement = {}, onMove = {},
                )
            }
        }
        compose.onNodeWithText("🔥 4 jours").assertExists()
        compose.onNodeWithText("Craqué").performClick()
        assertThat(value).isFalse()
        compose.onNodeWithText("Tenu 💪").performClick()
        assertThat(value).isTrue()
    }

    @Test
    fun quantity_incrementUsesStep() {
        var delta = 0.0
        compose.setContent {
            BulletTheme {
                HabitCard(
                    state = HabitCardState(habit(Direction.LIMIT, TrackingMode.QUANTITY, 2.0), DayStatus.PENDING, null, Streak(0, 0, StreakUnit.DAYS), null),
                    reorderMode = false, onOpen = {}, onDone = {}, onIncrement = { delta += it }, onMove = {},
                )
            }
        }
        compose.onNodeWithText("≤ 2 cigarettes · tous les jours").assertExists()
        compose.onNodeWithContentDescription("Augmenter").performClick()
        assertThat(delta).isEqualTo(1.0)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun tasksHabit_showsComputedCount_andTodoSectionToggles() {
        val day = LocalDate.of(2026, 11, 28)
        val tasks = habit(Direction.START, TrackingMode.QUANTITY, 3.0).copy(name = "Avancer sur ma liste", emoji = "✅", unit = "tâches", countsTasks = true)
        var toggled: Todo? = null
        val todos = listOf(
            Todo("1", "Appeler le dentiste", doneOn = day, archived = false),
            Todo("2", "Ranger le garage", doneOn = null, archived = false),
        )
        compose.setContent {
            BulletTheme {
                Column(Modifier.padding(16.dp)) {
                    HabitCard(
                        state = HabitCardState(
                            tasks, DayStatus.PENDING, Entry("e", "h", day, quantity = 1.0), Streak(0, 0, StreakUnit.DAYS), 1f / 3, threshold = 3.0,
                        ),
                        reorderMode = false, onOpen = {}, onDone = {}, onIncrement = {}, onMove = {},
                    )
                    TodoSection(
                        todos = todos, archivedCount = 2, onAdd = {}, onToggle = { toggled = it }, onArchive = {},
                        onArchiveDone = {}, onOpenArchive = {}, modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
        compose.onNodeWithText("≥ 3 tâches · tous les jours").assertExists()
        compose.onNodeWithText("1 / 3").assertExists()
        compose.onNodeWithContentDescription("Augmenter").assertDoesNotExist()
        compose.onNodeWithText("Archiver les faites (1)").assertExists()
        compose.onNodeWithText("Archives (2)").assertExists()
        captureScreenRoboImage("build/outputs/roborazzi/todo_section.png")
        compose.onNodeWithText("Ranger le garage").performClick()
        assertThat(toggled?.id).isEqualTo("2")
    }
}

package fr.lifecontrol.app.ui.todo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.lifecontrol.app.R
import fr.lifecontrol.app.data.repository.CardRules
import fr.lifecontrol.app.data.repository.Todo
import fr.lifecontrol.app.data.repository.TodoRepository
import fr.lifecontrol.app.ui.components.CardShape
import fr.lifecontrol.app.ui.components.RoundedProgress
import fr.lifecontrol.app.ui.theme.LocalStatusColors
import kotlin.math.roundToInt

/** Onglet « À faire » : liste de tâches indépendante des objectifs, qui porte chance à la carte du jour. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: TodoViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showArchive by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.padding(contentPadding),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_todo)) }) },
    ) { padding ->
        val s = state
        if (s == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        TodoContent(
            state = s,
            onAdd = viewModel::add,
            onToggle = viewModel::toggle,
            onArchive = { viewModel.archive(it) },
            onArchiveDone = viewModel::archiveDone,
            onOpenArchive = { showArchive = true },
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
        )
        if (showArchive) {
            TodoArchiveSheet(
                archived = s.archived,
                onDismiss = { showArchive = false },
                onRestore = { viewModel.archive(it, archived = false) },
                onDelete = viewModel::delete,
            )
        }
    }
}

@Composable
fun TodoContent(
    state: TodoUiState,
    onAdd: (String) -> Unit,
    onToggle: (Todo) -> Unit,
    onArchive: (Todo) -> Unit,
    onArchiveDone: () -> Unit,
    onOpenArchive: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(16.dp),
) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (text.isNotBlank()) {
            onAdd(text)
            text = ""
        }
    }
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item(key = "luck") { LuckCard(state.luck, Modifier.padding(bottom = 12.dp)) }
        item(key = "add") {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(TodoRepository.MAX_TEXT) },
                placeholder = { Text(stringResource(R.string.todo_add_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                trailingIcon = {
                    IconButton(onClick = submit, enabled = text.isNotBlank()) {
                        Icon(Icons.Rounded.Add, stringResource(R.string.todo_add))
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            )
        }
        if (state.todos.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.todo_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        }
        items(state.todos, key = { it.id }) { todo ->
            TodoRow(todo, onToggle = { onToggle(todo) }, modifier = Modifier.animateItem()) {
                IconButton(onClick = { onArchive(todo) }) {
                    Icon(Icons.Rounded.Archive, stringResource(R.string.todo_archive), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val doneCount = state.todos.count { it.isDone }
        if (doneCount > 0 || state.archived.isNotEmpty()) {
            item(key = "footer") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (doneCount > 0) {
                        TextButton(onClick = onArchiveDone) { Text(stringResource(R.string.todo_archive_done, doneCount)) }
                    }
                    Spacer(Modifier.weight(1f))
                    if (state.archived.isNotEmpty()) {
                        TextButton(onClick = onOpenArchive) { Text(stringResource(R.string.todo_archives, state.archived.size)) }
                    }
                }
            }
        }
    }
}

/** Chance d'améliorer la carte du jour grâce aux tâches cochées aujourd'hui. */
@Composable
private fun LuckCard(luck: TodoLuck, modifier: Modifier = Modifier) {
    val percent = (luck.chance * 100).roundToInt()
    val maxPercent = (CardRules.MAX_LUCK * 100).roundToInt()
    val perTask = (CardRules.LUCK_PER_TASK * 100).roundToInt()
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🍀", fontSize = 36.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.todo_luck_title, percent),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Spacer(Modifier.height(8.dp))
                RoundedProgress(
                    fraction = (luck.chance / CardRules.MAX_LUCK).toFloat(),
                    color = MaterialTheme.colorScheme.tertiary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        !luck.hasHabits -> stringResource(R.string.todo_luck_no_habit)
                        luck.cardDrawn -> stringResource(R.string.todo_luck_drawn)
                        luck.isMax -> stringResource(R.string.todo_luck_max)
                        else -> stringResource(R.string.todo_luck_hint, perTask, maxPercent)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
    }
}

@Composable
private fun TodoRow(todo: Todo, onToggle: () -> Unit, modifier: Modifier = Modifier, action: @Composable () -> Unit) {
    val statusColors = LocalStatusColors.current
    Row(
        modifier.fillMaxWidth().clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = todo.isDone,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(checkedColor = statusColors.success, checkmarkColor = statusColors.onSuccess),
        )
        Text(
            todo.text,
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (todo.isDone) TextDecoration.LineThrough else null,
            color = if (todo.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        action()
    }
}

/** Tâches archivées : restaurer ou supprimer définitivement. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoArchiveSheet(
    archived: List<Todo>,
    onDismiss: () -> Unit,
    onRestore: (Todo) -> Unit,
    onDelete: (Todo) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.todo_archives_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            if (archived.isEmpty()) {
                Text(stringResource(R.string.todo_archives_empty), modifier = Modifier.padding(vertical = 16.dp))
            }
            LazyColumn {
                items(archived, key = { it.id }) { todo ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            todo.text,
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (todo.isDone) TextDecoration.LineThrough else null,
                            modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                        )
                        IconButton(onClick = { onRestore(todo) }) {
                            Icon(Icons.Rounded.Unarchive, stringResource(R.string.todo_restore))
                        }
                        IconButton(onClick = { onDelete(todo) }) {
                            Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.todo_delete))
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

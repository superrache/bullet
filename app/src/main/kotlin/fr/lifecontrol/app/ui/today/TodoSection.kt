package fr.lifecontrol.app.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import fr.lifecontrol.app.R
import fr.lifecontrol.app.data.repository.Todo
import fr.lifecontrol.app.data.repository.TodoRepository
import fr.lifecontrol.app.ui.components.CardShape
import fr.lifecontrol.app.ui.theme.LocalStatusColors

/** Liste « À faire » de l'écran du jour : ajout rapide, cases à cocher, archivage. */
@Composable
fun TodoSection(
    todos: List<Todo>,
    archivedCount: Int,
    onAdd: (String) -> Unit,
    onToggle: (Todo) -> Unit,
    onArchive: (Todo) -> Unit,
    onArchiveDone: () -> Unit,
    onOpenArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (text.isNotBlank()) {
            onAdd(text)
            text = ""
        }
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(stringResource(R.string.todo_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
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
                modifier = Modifier.fillMaxWidth(),
            )
            if (todos.isEmpty()) {
                Text(
                    stringResource(R.string.todo_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            todos.forEach { todo ->
                TodoRow(todo, onToggle = { onToggle(todo) }) {
                    IconButton(onClick = { onArchive(todo) }) {
                        Icon(Icons.Rounded.Archive, stringResource(R.string.todo_archive), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val doneCount = todos.count { it.isDone }
            if (doneCount > 0 || archivedCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (doneCount > 0) {
                        TextButton(onClick = onArchiveDone) { Text(stringResource(R.string.todo_archive_done, doneCount)) }
                    }
                    Spacer(Modifier.weight(1f))
                    if (archivedCount > 0) {
                        TextButton(onClick = onOpenArchive) { Text(stringResource(R.string.todo_archives, archivedCount)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoRow(todo: Todo, onToggle: () -> Unit, action: @Composable () -> Unit) {
    val statusColors = LocalStatusColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle),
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
            Text(
                stringResource(R.string.todo_archives_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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

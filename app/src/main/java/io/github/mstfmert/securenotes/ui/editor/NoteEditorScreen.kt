package io.github.mstfmert.securenotes.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ShareLocation
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mstfmert.securenotes.ui.components.remainingTime
import kotlinx.coroutines.launch

@Composable
fun NoteEditorRoute(
    onBack: () -> Unit,
    onShare: (Long) -> Unit,
    viewModel: NoteEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.isSaved, state.isDeleted) {
        if (state.isSaved || state.isDeleted) onBack()
    }
    NoteEditorScreen(
        state = state,
        onTitleChange = viewModel::onTitleChange,
        onBodyChange = viewModel::onBodyChange,
        onExpiryChange = viewModel::onExpiryChange,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onShare = { scope.launch { viewModel.saveNow()?.let(onShare) } },
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    state: NoteEditorUiState,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onExpiryChange: (ExpiryOption) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onBack: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "New note" else "Edit note") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = onShare, enabled = state.canSave, modifier = Modifier.testTag(EditorTestTags.SHARE)) {
                        Icon(Icons.Outlined.ShareLocation, "Share with a nearby device")
                    }
                    if (!state.isNew) {
                        IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag(EditorTestTags.DELETE)) {
                            Icon(Icons.Outlined.Delete, "Delete")
                        }
                    }
                    IconButton(onClick = onSave, enabled = state.canSave, modifier = Modifier.testTag(EditorTestTags.SAVE)) {
                        Icon(Icons.Outlined.Check, "Save")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.receivedFrom != null) {
                Text(
                    "Received from ${state.receivedFrom} over an end-to-end encrypted session",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            OutlinedTextField(
                value = state.title,
                onValueChange = onTitleChange,
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag(EditorTestTags.TITLE),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                Icon(Icons.Outlined.Timer, contentDescription = "Self-destruct timer")
                ExpiryOption.entries.forEach { option ->
                    FilterChip(
                        selected = state.expiry == option,
                        onClick = { onExpiryChange(option) },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag(EditorTestTags.expiry(option)),
                    )
                }
            }
            if (state.existingExpiresAt != null && state.expiry == null) {
                Text(
                    "Deletes itself in ${remainingTime(state.existingExpiresAt)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            OutlinedTextField(
                value = state.body,
                onValueChange = onBodyChange,
                label = { Text("Note") },
                modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 16.dp).testTag(EditorTestTags.BODY),
            )
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete note?") },
            text = { Text("The note is removed from the encrypted database. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

object EditorTestTags {
    const val TITLE = "editor_title"
    const val BODY = "editor_body"
    const val SAVE = "editor_save"
    const val DELETE = "editor_delete"
    const val SHARE = "editor_share"
    fun expiry(option: ExpiryOption) = "editor_expiry_${option.name}"
}

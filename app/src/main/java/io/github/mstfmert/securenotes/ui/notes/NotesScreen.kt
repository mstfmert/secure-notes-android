package io.github.mstfmert.securenotes.ui.notes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallReceived
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShareLocation
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mstfmert.securenotes.data.Note
import io.github.mstfmert.securenotes.ui.components.relativeTime
import io.github.mstfmert.securenotes.ui.components.remainingTime
import io.github.mstfmert.securenotes.ui.theme.SecureNotesTheme

@Composable
fun NotesRoute(
    onOpenNote: (Long) -> Unit,
    onNewNote: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenIdentity: () -> Unit,
    viewModel: NotesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    NotesScreen(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onOpenNote = onOpenNote,
        onNewNote = onNewNote,
        onOpenShare = onOpenShare,
        onOpenIdentity = onOpenIdentity,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    state: NotesUiState,
    onQueryChange: (String) -> Unit,
    onOpenNote: (Long) -> Unit,
    onNewNote: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenIdentity: () -> Unit,
    now: Long = System.currentTimeMillis(),
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Secure Notes") },
                actions = {
                    IconButton(onClick = onOpenShare, modifier = Modifier.testTag(NotesTestTags.SHARE)) {
                        Icon(Icons.Outlined.ShareLocation, contentDescription = "Nearby share")
                    }
                    IconButton(onClick = onOpenIdentity, modifier = Modifier.testTag(NotesTestTags.IDENTITY)) {
                        Icon(Icons.Outlined.Fingerprint, contentDescription = "Identity and trusted devices")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewNote,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New note") },
                modifier = Modifier.testTag(NotesTestTags.NEW_NOTE),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text("Search notes") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag(NotesTestTags.SEARCH),
            )
            when {
                state.isLoading -> Unit
                state.notes.isEmpty() -> EmptyState(isSearching = state.query.isNotBlank())
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.testTag(NotesTestTags.LIST),
                ) {
                    items(state.notes, key = { it.id }) { note ->
                        NoteCard(note = note, now = now, onClick = { onOpenNote(note.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteCard(note: Note, now: Long, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(NotesTestTags.note(note.id)),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = note.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (note.body.isNotBlank()) {
                Spacer(Modifier.size(4.dp))
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = relativeTime(note.updatedAt, now),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
                Spacer(Modifier.weight(1f))
                if (note.receivedFrom != null) {
                    AssistChip(
                        onClick = onClick,
                        label = { Text("From ${note.receivedFrom}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.CallReceived, null, Modifier.size(AssistChipDefaults.IconSize)) },
                    )
                }
                if (note.expiresAt != null) {
                    Spacer(Modifier.width(8.dp))
                    AssistChip(
                        onClick = onClick,
                        label = { Text(remainingTime(note.expiresAt, now)) },
                        leadingIcon = { Icon(Icons.Outlined.Timer, null, Modifier.size(AssistChipDefaults.IconSize)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(isSearching: Boolean) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.Lock,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.size(16.dp))
            Text(
                text = if (isSearching) "No matching notes" else "No notes yet",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag(NotesTestTags.EMPTY),
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = if (isSearching) "Try another search term." else
                    "Everything you write is stored in an encrypted database that only this device can open.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

object NotesTestTags {
    const val LIST = "notes_list"
    const val EMPTY = "notes_empty"
    const val SEARCH = "notes_search"
    const val NEW_NOTE = "notes_new"
    const val SHARE = "notes_share"
    const val IDENTITY = "notes_identity"
    fun note(id: Long) = "note_$id"
}

@Preview
@Composable
private fun NotesScreenPreview() {
    val now = System.currentTimeMillis()
    SecureNotesTheme(dynamicColor = false) {
        NotesScreen(
            state = NotesUiState(
                notes = listOf(
                    Note(1, "Wi-Fi password for the office", "Ask Deniz before sharing.", now, now - 60_000),
                    Note(2, "Meeting notes", "Ship v1 on Friday", now, now - 3_600_000, receivedFrom = "Pixel 8"),
                    Note(3, "Door code", "4821", now, now - 120_000, expiresAt = now + 3_600_000),
                ),
                isLoading = false,
            ),
            onQueryChange = {}, onOpenNote = {}, onNewNote = {}, onOpenShare = {}, onOpenIdentity = {},
            now = now,
        )
    }
}

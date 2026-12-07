package io.github.mstfmert.securenotes.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.mstfmert.securenotes.core.Clock
import io.github.mstfmert.securenotes.data.Note
import io.github.mstfmert.securenotes.data.NoteRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ExpiryOption(val label: String, val durationMillis: Long?) {
    Never("Never", null),
    OneHour("1 hour", 60 * 60 * 1000L),
    OneDay("1 day", 24 * 60 * 60 * 1000L),
    OneWeek("7 days", 7 * 24 * 60 * 60 * 1000L),
}

data class NoteEditorUiState(
    val noteId: Long = 0,
    val title: String = "",
    val body: String = "",
    /** null = keep the existing expiry of a loaded note (shown as a countdown instead of a chip). */
    val expiry: ExpiryOption? = ExpiryOption.Never,
    /** Absolute expiry of an existing note, kept unless the user picks a new option. */
    val existingExpiresAt: Long? = null,
    val receivedFrom: String? = null,
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
) {
    val canSave: Boolean get() = title.isNotBlank() || body.isNotBlank()
    val isNew: Boolean get() = noteId == 0L
}

@HiltViewModel
class NoteEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: NoteRepository,
    private val clock: Clock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoteEditorUiState())
    val uiState: StateFlow<NoteEditorUiState> = _uiState.asStateFlow()

    private var original: Note? = null
    private var expiryChanged = false

    init {
        // Type-safe navigation stores route properties under their names.
        val noteId = savedStateHandle.get<Long>("noteId") ?: 0L
        if (noteId != 0L) load(noteId)
    }

    private fun load(id: Long) {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val note = repository.get(id)
            original = note
            _uiState.update {
                if (note == null) it.copy(isLoading = false)
                else it.copy(
                    noteId = note.id,
                    title = note.title,
                    body = note.body,
                    existingExpiresAt = note.expiresAt,
                    expiry = if (note.expiresAt == null) ExpiryOption.Never else null,
                    receivedFrom = note.receivedFrom,
                    isLoading = false,
                )
            }
        }
    }

    fun onTitleChange(value: String) = _uiState.update { it.copy(title = value.take(MAX_TITLE)) }

    fun onBodyChange(value: String) = _uiState.update { it.copy(body = value.take(MAX_BODY)) }

    fun onExpiryChange(option: ExpiryOption) {
        expiryChanged = true
        _uiState.update { it.copy(expiry = option) }
    }

    /** Saves and returns the note id, or null if there is nothing to save. */
    suspend fun saveNow(): Long? {
        val state = _uiState.value
        if (!state.canSave) return null
        val now = clock.nowMillis()
        val expiresAt = if (expiryChanged) state.expiry?.durationMillis?.let { now + it } else state.existingExpiresAt
        val note = original?.copy(title = state.title.trim(), body = state.body, updatedAt = now, expiresAt = expiresAt)
            ?: Note(title = state.title.trim(), body = state.body, createdAt = now, updatedAt = now, expiresAt = expiresAt)
        val id = repository.save(note)
        original = note.copy(id = id)
        expiryChanged = false
        _uiState.update { it.copy(noteId = id, existingExpiresAt = expiresAt) }
        return id
    }

    fun save() {
        viewModelScope.launch {
            if (saveNow() != null) _uiState.update { it.copy(isSaved = true) }
        }
    }

    fun delete() {
        val id = _uiState.value.noteId
        viewModelScope.launch {
            if (id != 0L) repository.delete(id)
            _uiState.update { it.copy(isDeleted = true) }
        }
    }

    companion object {
        const val MAX_TITLE = 200
        const val MAX_BODY = 20_000
    }
}

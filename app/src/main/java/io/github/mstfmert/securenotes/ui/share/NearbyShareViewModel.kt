package io.github.mstfmert.securenotes.ui.share

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.mstfmert.securenotes.data.Note
import io.github.mstfmert.securenotes.data.NoteRepository
import io.github.mstfmert.securenotes.data.SettingsRepository
import io.github.mstfmert.securenotes.share.NearbyEndpoint
import io.github.mstfmert.securenotes.share.ShareSessionManager
import io.github.mstfmert.securenotes.share.ShareState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NearbyShareUiState(
    val share: ShareState = ShareState(),
    val noteToShare: Note? = null,
    val localName: String = "",
)

@HiltViewModel
class NearbyShareViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val manager: ShareSessionManager,
    private val notes: NoteRepository,
    settings: SettingsRepository,
) : ViewModel() {

    private val noteToShare = MutableStateFlow<Note?>(null)

    val uiState: StateFlow<NearbyShareUiState> = combine(
        manager.state,
        noteToShare,
        settings.displayName,
    ) { share, note, name -> NearbyShareUiState(share, note, name) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NearbyShareUiState())

    init {
        val noteId = savedStateHandle.get<Long>("noteId") ?: 0L
        if (noteId != 0L) viewModelScope.launch { noteToShare.value = notes.get(noteId) }
    }

    fun startAdvertising() = viewModelScope.launch { manager.startAdvertising() }
    fun startDiscovery() = viewModelScope.launch { manager.startDiscovery() }
    fun connect(endpoint: NearbyEndpoint) = viewModelScope.launch { manager.connect(endpoint) }
    fun markVerified() = viewModelScope.launch { manager.markPeerVerified() }
    fun sendNote() = viewModelScope.launch { noteToShare.value?.let { manager.sendNote(it) } }
    fun disconnect() = manager.disconnect()
    fun consumeEvent() = manager.consumeEvent()

    override fun onCleared() {
        // Leaving the screen stops advertising/discovery and drops the session keys.
        manager.stop()
    }
}

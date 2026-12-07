package io.github.mstfmert.securenotes.ui.identity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.mstfmert.securenotes.core.toHex
import io.github.mstfmert.securenotes.data.Peer
import io.github.mstfmert.securenotes.data.PeerRepository
import io.github.mstfmert.securenotes.data.SettingsRepository
import io.github.mstfmert.securenotes.security.IdentityKeyProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class IdentityUiState(
    val displayName: String = "",
    val identityFingerprint: String = "",
    val screenSecurity: Boolean = true,
    val peers: List<Peer> = emptyList(),
)

@HiltViewModel
class IdentityViewModel @Inject constructor(
    private val identity: IdentityKeyProvider,
    private val peers: PeerRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val fingerprint = MutableStateFlow("")

    val uiState: StateFlow<IdentityUiState> = combine(
        settings.displayName,
        fingerprint,
        settings.screenSecurity,
        peers.observePeers(),
    ) { name, fp, secure, peerList -> IdentityUiState(name, fp, secure, peerList) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IdentityUiState())

    init {
        viewModelScope.launch { fingerprint.value = formatKey(identity.identity().publicKey.toHex()) }
    }

    fun setDisplayName(name: String) = settings.setDisplayName(name)
    fun setScreenSecurity(enabled: Boolean) = settings.setScreenSecurity(enabled)
    fun setVerified(peer: Peer, verified: Boolean) = viewModelScope.launch { peers.setVerified(peer.identityKeyHex, verified) }
    fun forget(peer: Peer) = viewModelScope.launch { peers.forget(peer.identityKeyHex) }

    companion object {
        /** 64 hex chars -> 4 lines of 4 groups of 4. */
        fun formatKey(hex: String): String = hex.chunked(4).chunked(4).joinToString("\n") { it.joinToString(" ") }
    }
}

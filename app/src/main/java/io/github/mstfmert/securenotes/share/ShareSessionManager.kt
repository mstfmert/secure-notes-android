package io.github.mstfmert.securenotes.share

import io.github.mstfmert.securenotes.core.Clock
import io.github.mstfmert.securenotes.core.toHex
import io.github.mstfmert.securenotes.crypto.SafetyNumber
import io.github.mstfmert.securenotes.crypto.X25519KeyPair
import io.github.mstfmert.securenotes.data.Note
import io.github.mstfmert.securenotes.data.NoteRepository
import io.github.mstfmert.securenotes.data.PeerRepository
import io.github.mstfmert.securenotes.security.IdentityKeyProvider
import io.github.mstfmert.securenotes.share.protocol.Frame
import io.github.mstfmert.securenotes.share.protocol.SecureChannel
import io.github.mstfmert.securenotes.share.protocol.SecureMessage
import io.github.mstfmert.securenotes.share.transport.PeerTransport
import io.github.mstfmert.securenotes.share.transport.TransportEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.GeneralSecurityException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class ShareMode { Idle, Advertising, Discovering }

enum class SessionStatus { Connecting, Handshaking, Secure }

/** How much we trust the identity key the peer presented. */
enum class PeerTrust {
    /** First time we see this identity key. Compare the safety number! */
    New,
    /** Seen before, never verified. */
    Unverified,
    /** The safety number was compared and confirmed earlier. */
    Verified,
    /**
     * A peer with this display name was verified before, but with a different identity key:
     * either they reinstalled the app or someone is impersonating them.
     */
    KeyChanged,
}

data class NearbyEndpoint(val endpointId: String, val name: String)

data class PeerSession(
    val endpointId: String,
    val peerName: String,
    val status: SessionStatus,
    val safetyNumber: SafetyNumber? = null,
    val peerKeyHex: String? = null,
    val trust: PeerTrust? = null,
)

data class ShareState(
    val mode: ShareMode = ShareMode.Idle,
    val endpoints: List<NearbyEndpoint> = emptyList(),
    val session: PeerSession? = null,
    val lastEvent: ShareEvent? = null,
)

sealed interface ShareEvent {
    data class NoteSent(val title: String) : ShareEvent
    data class NoteDelivered(val title: String) : ShareEvent
    data class NoteReceived(val title: String, val from: String) : ShareEvent
    data class SecurityError(val reason: String) : ShareEvent
    data class Error(val reason: String) : ShareEvent
}

/**
 * Coordinates nearby discovery, the key-agreement handshake and encrypted note transfer.
 *
 * Flow per connection:
 * 1. Transport connects (both sides accept automatically; trust comes from the safety number).
 * 2. Each side sends a [Frame.Hello] with its identity key and a fresh ephemeral key.
 * 3. On receiving the peer's hello, both derive the same [SecureChannel] and show a [SafetyNumber].
 * 4. Notes travel as [SecureMessage.SharedNote] inside AES-256-GCM frames; the receiver stores
 *    them in its own encrypted database and replies with an encrypted [SecureMessage.Ack].
 *
 * All transport events are handled sequentially by one collector, so per-connection state needs
 * no extra locking; [mutex] only guards calls coming from the UI.
 */
class ShareSessionManager(
    private val transport: PeerTransport,
    private val identityProvider: IdentityKeyProvider,
    private val notes: NoteRepository,
    private val peers: PeerRepository,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val localName: () -> String,
) {
    private val _state = MutableStateFlow(ShareState())
    val state: StateFlow<ShareState> = _state.asStateFlow()

    private val mutex = Mutex()
    private val ephemeralKeys = ConcurrentHashMap<String, X25519KeyPair>()
    private val channels = ConcurrentHashMap<String, SecureChannel>()
    private val pendingShares = ConcurrentHashMap<String, String>() // shareId -> title

    init {
        scope.launch { transport.events.collect { handle(it) } }
    }

    suspend fun startAdvertising() = runTransport {
        transport.startAdvertising(localName())
        _state.update { it.copy(mode = ShareMode.Advertising) }
    }

    suspend fun startDiscovery() = runTransport {
        transport.startDiscovery()
        _state.update { it.copy(mode = ShareMode.Discovering) }
    }

    suspend fun connect(endpoint: NearbyEndpoint) = runTransport {
        _state.update { it.copy(session = PeerSession(endpoint.endpointId, endpoint.name, SessionStatus.Connecting)) }
        transport.requestConnection(endpoint.endpointId, localName())
    }

    /** Encrypts and sends a note to the connected, handshaken peer. */
    suspend fun sendNote(note: Note): Boolean = mutex.withLock {
        val session = _state.value.session ?: return false
        val channel = channels[session.endpointId] ?: return false
        val shareId = UUID.randomUUID().toString()
        val frame = channel.seal(SecureMessage.SharedNote(shareId, note.title, note.body, note.createdAt))
        if (frame.size > PeerTransport.MAX_PAYLOAD_BYTES) {
            emit(ShareEvent.Error("Note is too large to share (max ~30 KB)"))
            return false
        }
        // Register before sending: the encrypted ack can arrive before send() returns.
        pendingShares[shareId] = note.title
        emit(ShareEvent.NoteSent(note.title))
        return try {
            transport.send(session.endpointId, frame)
            true
        } catch (e: Exception) {
            pendingShares.remove(shareId)
            emit(ShareEvent.Error(e.message ?: "Send failed"))
            false
        }
    }

    /** Called after the user compared the safety number with the other person. */
    suspend fun markPeerVerified() {
        val keyHex = _state.value.session?.peerKeyHex ?: return
        peers.setVerified(keyHex, true)
        _state.update { s -> s.copy(session = s.session?.copy(trust = PeerTrust.Verified)) }
    }

    fun disconnect() {
        _state.value.session?.endpointId?.let { endpointId ->
            transport.disconnect(endpointId)
            clearConnection(endpointId)
        }
    }

    fun stop() {
        transport.stopAll()
        channels.values.forEach { it.close() }
        channels.clear()
        ephemeralKeys.clear()
        pendingShares.clear()
        _state.value = ShareState()
    }

    fun consumeEvent() = _state.update { it.copy(lastEvent = null) }

    internal suspend fun handle(event: TransportEvent) {
        when (event) {
            is TransportEvent.EndpointFound -> _state.update { s ->
                s.copy(endpoints = (s.endpoints.filterNot { it.endpointId == event.endpointId } + NearbyEndpoint(event.endpointId, event.name)))
            }
            is TransportEvent.EndpointLost -> _state.update { s ->
                s.copy(endpoints = s.endpoints.filterNot { it.endpointId == event.endpointId })
            }
            is TransportEvent.ConnectionInitiated -> {
                _state.update { s ->
                    s.copy(session = s.session?.takeIf { it.endpointId == event.endpointId }
                        ?: PeerSession(event.endpointId, event.name, SessionStatus.Connecting))
                }
                runCatching { transport.acceptConnection(event.endpointId) }
                    .onFailure { emit(ShareEvent.Error(it.message ?: "Could not accept connection")) }
            }
            is TransportEvent.Connected -> {
                _state.update { s -> s.copy(session = s.session?.copy(status = SessionStatus.Handshaking)) }
                ensureHelloSent(event.endpointId)
            }
            is TransportEvent.BytesReceived -> onBytes(event.endpointId, event.bytes)
            is TransportEvent.Disconnected -> clearConnection(event.endpointId)
            is TransportEvent.Failure -> emit(ShareEvent.Error(event.message))
        }
    }

    private suspend fun ensureHelloSent(endpointId: String): X25519KeyPair {
        ephemeralKeys[endpointId]?.let { return it }
        val ephemeral = X25519KeyPair.generate()
        ephemeralKeys[endpointId] = ephemeral
        val hello = SecureChannel.hello(localName(), identityProvider.identity(), ephemeral)
        runCatching { transport.send(endpointId, Frame.Hello(hello).encode()) }
            .onFailure { emit(ShareEvent.Error(it.message ?: "Handshake failed")) }
        return ephemeral
    }

    private suspend fun onBytes(endpointId: String, bytes: ByteArray) {
        try {
            when (val frame = Frame.decode(bytes)) {
                is Frame.Hello -> onHello(endpointId, frame)
                is Frame.Encrypted -> {
                    val channel = channels[endpointId]
                        ?: throw GeneralSecurityException("Encrypted frame before handshake")
                    onSecureMessage(endpointId, channel, channel.open(frame))
                }
            }
        } catch (e: GeneralSecurityException) {
            // Anything that fails authentication ends the session: no partial trust.
            emit(ShareEvent.SecurityError(e.message ?: "Rejected frame"))
            transport.disconnect(endpointId)
            clearConnection(endpointId)
        }
    }

    private suspend fun onHello(endpointId: String, frame: Frame.Hello) {
        if (channels.containsKey(endpointId)) throw GeneralSecurityException("Duplicate handshake")
        val ephemeral = ensureHelloSent(endpointId)
        val channel = SecureChannel.establish(identityProvider.identity(), ephemeral, frame.message)
        // The ephemeral private key is no longer needed once the session keys exist.
        ephemeral.privateKey.fill(0)
        channels[endpointId] = channel

        val keyHex = channel.peerIdentityKey.toHex()
        val known = peers.get(keyHex)
        val trust = when {
            known?.verified == true -> PeerTrust.Verified
            known != null -> PeerTrust.Unverified
            peers.findVerifiedByName(channel.peerDisplayName).isNotEmpty() -> PeerTrust.KeyChanged
            else -> PeerTrust.New
        }
        peers.recordSeen(keyHex, channel.peerDisplayName, clock.nowMillis())
        _state.update { s ->
            s.copy(
                session = PeerSession(
                    endpointId = endpointId,
                    peerName = channel.peerDisplayName,
                    status = SessionStatus.Secure,
                    safetyNumber = channel.safetyNumber,
                    peerKeyHex = keyHex,
                    trust = trust,
                ),
            )
        }
    }

    private suspend fun onSecureMessage(endpointId: String, channel: SecureChannel, message: SecureMessage) {
        when (message) {
            is SecureMessage.SharedNote -> {
                val now = clock.nowMillis()
                notes.save(
                    Note(
                        title = message.title.take(MAX_TITLE),
                        body = message.body.take(MAX_BODY),
                        createdAt = message.createdAt,
                        updatedAt = now,
                        receivedFrom = channel.peerDisplayName,
                        receivedFromKey = channel.peerIdentityKey.toHex(),
                    ),
                )
                emit(ShareEvent.NoteReceived(message.title, channel.peerDisplayName))
                runCatching { transport.send(endpointId, channel.seal(SecureMessage.Ack(message.shareId))) }
            }
            is SecureMessage.Ack -> {
                val title = pendingShares.remove(message.shareId) ?: return
                emit(ShareEvent.NoteDelivered(title))
            }
        }
    }

    private fun clearConnection(endpointId: String) {
        channels.remove(endpointId)?.close()
        ephemeralKeys.remove(endpointId)
        _state.update { s -> if (s.session?.endpointId == endpointId) s.copy(session = null) else s }
    }

    private suspend fun runTransport(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            emit(ShareEvent.Error(e.message ?: e.javaClass.simpleName))
        }
    }

    private fun emit(event: ShareEvent) = _state.update { it.copy(lastEvent = event) }

    companion object {
        private const val MAX_TITLE = 200
        private const val MAX_BODY = 20_000
    }
}

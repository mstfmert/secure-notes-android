package io.github.mstfmert.securenotes.testutil

import io.github.mstfmert.securenotes.share.transport.PeerTransport
import io.github.mstfmert.securenotes.share.transport.TransportEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Two linked in-memory transports. Lets two real [io.github.mstfmert.securenotes.share.ShareSessionManager]s
 * talk to each other in a JVM test, and lets a test act as an attacker on the wire via [interceptor].
 */
class InMemoryTransport private constructor(val endpointIdOfPeer: String) : PeerTransport {
    lateinit var peer: InMemoryTransport
    private var localName = ""
    private var accepted = false
    val sent = mutableListOf<ByteArray>()

    /** Return null to drop, or modified bytes to tamper. */
    var interceptor: (ByteArray) -> ByteArray? = { it }

    private val _events = MutableSharedFlow<TransportEvent>(extraBufferCapacity = 256)
    override val events: SharedFlow<TransportEvent> = _events

    override suspend fun startAdvertising(localName: String) {
        this.localName = localName
    }

    override suspend fun startDiscovery() {
        _events.emit(TransportEvent.EndpointFound(endpointIdOfPeer, peer.localName))
    }

    override suspend fun requestConnection(endpointId: String, localName: String) {
        this.localName = localName
        _events.emit(TransportEvent.ConnectionInitiated(endpointIdOfPeer, peer.localName))
        peer._events.emit(TransportEvent.ConnectionInitiated(peer.endpointIdOfPeer, localName))
    }

    override suspend fun acceptConnection(endpointId: String) {
        accepted = true
        if (peer.accepted) {
            _events.emit(TransportEvent.Connected(endpointIdOfPeer))
            peer._events.emit(TransportEvent.Connected(peer.endpointIdOfPeer))
        }
    }

    override suspend fun send(endpointId: String, bytes: ByteArray) {
        sent += bytes
        val delivered = interceptor(bytes) ?: return
        peer._events.emit(TransportEvent.BytesReceived(peer.endpointIdOfPeer, delivered))
    }

    /** Injects raw bytes as if they came from the peer (attacker on the wire). */
    suspend fun injectFromPeer(bytes: ByteArray) {
        _events.emit(TransportEvent.BytesReceived(endpointIdOfPeer, bytes))
    }

    override fun disconnect(endpointId: String) {
        accepted = false
        peer.accepted = false
        _events.tryEmit(TransportEvent.Disconnected(endpointIdOfPeer))
        peer._events.tryEmit(TransportEvent.Disconnected(peer.endpointIdOfPeer))
    }

    override fun stopAll() = Unit

    companion object {
        fun pair(): Pair<InMemoryTransport, InMemoryTransport> {
            val a = InMemoryTransport(endpointIdOfPeer = "endpoint-B")
            val b = InMemoryTransport(endpointIdOfPeer = "endpoint-A")
            a.peer = b
            b.peer = a
            return a to b
        }
    }
}

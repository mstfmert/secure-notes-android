package io.github.mstfmert.securenotes.share.transport

import kotlinx.coroutines.flow.Flow

/**
 * A byte pipe to nearby devices. It is treated as untrusted: everything sensitive that goes
 * through it is already end-to-end encrypted by [io.github.mstfmert.securenotes.share.protocol.SecureChannel].
 *
 * Production: [NearbyConnectionsTransport] (Bluetooth / BLE / Wi-Fi via Google Nearby Connections).
 * Tests: an in-memory pair that connects two session managers directly.
 */
interface PeerTransport {
    val events: Flow<TransportEvent>
    suspend fun startAdvertising(localName: String)
    suspend fun startDiscovery()
    suspend fun requestConnection(endpointId: String, localName: String)
    suspend fun acceptConnection(endpointId: String)
    suspend fun send(endpointId: String, bytes: ByteArray)
    fun disconnect(endpointId: String)
    fun stopAll()

    companion object {
        /** Nearby Connections BYTES payload limit. */
        const val MAX_PAYLOAD_BYTES = 32 * 1024
    }
}

sealed interface TransportEvent {
    data class EndpointFound(val endpointId: String, val name: String) : TransportEvent
    data class EndpointLost(val endpointId: String) : TransportEvent
    data class ConnectionInitiated(val endpointId: String, val name: String) : TransportEvent
    data class Connected(val endpointId: String) : TransportEvent
    data class Disconnected(val endpointId: String) : TransportEvent
    data class BytesReceived(val endpointId: String, val bytes: ByteArray) : TransportEvent
    data class Failure(val message: String) : TransportEvent
}

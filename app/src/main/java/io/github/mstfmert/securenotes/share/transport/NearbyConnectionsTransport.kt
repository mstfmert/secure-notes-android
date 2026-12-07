package io.github.mstfmert.securenotes.share.transport

import android.content.Context
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.tasks.await

/**
 * [PeerTransport] on top of Google Nearby Connections (P2P_POINT_TO_POINT: one peer at a time,
 * highest bandwidth; Nearby picks Bluetooth, BLE or Wi-Fi Direct/hotspot as available).
 *
 * Nearby already encrypts its link with UKEY2, but this app does not rely on that:
 * notes are sealed by [io.github.mstfmert.securenotes.share.protocol.SecureChannel] first.
 */
class NearbyConnectionsTransport(context: Context) : PeerTransport {

    private val client = Nearby.getConnectionsClient(context.applicationContext)
    private val _events = MutableSharedFlow<TransportEvent>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val events: SharedFlow<TransportEvent> = _events.asSharedFlow()

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes()
            if (payload.type == Payload.Type.BYTES && bytes != null) {
                _events.tryEmit(TransportEvent.BytesReceived(endpointId, bytes))
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private val lifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            _events.tryEmit(TransportEvent.ConnectionInitiated(endpointId, info.endpointName))
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            if (resolution.status.isSuccess) {
                _events.tryEmit(TransportEvent.Connected(endpointId))
            } else {
                _events.tryEmit(TransportEvent.Failure("Connection failed: ${resolution.status.statusMessage ?: resolution.status.statusCode}"))
                _events.tryEmit(TransportEvent.Disconnected(endpointId))
            }
        }

        override fun onDisconnected(endpointId: String) {
            _events.tryEmit(TransportEvent.Disconnected(endpointId))
        }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (info.serviceId == SERVICE_ID) {
                _events.tryEmit(TransportEvent.EndpointFound(endpointId, info.endpointName))
            }
        }

        override fun onEndpointLost(endpointId: String) {
            _events.tryEmit(TransportEvent.EndpointLost(endpointId))
        }
    }

    override suspend fun startAdvertising(localName: String) {
        val options = AdvertisingOptions.Builder().setStrategy(STRATEGY).build()
        client.startAdvertising(localName, SERVICE_ID, lifecycleCallback, options).await()
    }

    override suspend fun startDiscovery() {
        val options = DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
        client.startDiscovery(SERVICE_ID, discoveryCallback, options).await()
    }

    override suspend fun requestConnection(endpointId: String, localName: String) {
        client.requestConnection(localName, endpointId, lifecycleCallback).await()
    }

    override suspend fun acceptConnection(endpointId: String) {
        client.acceptConnection(endpointId, payloadCallback).await()
    }

    override suspend fun send(endpointId: String, bytes: ByteArray) {
        require(bytes.size <= PeerTransport.MAX_PAYLOAD_BYTES) { "Payload too large for a BYTES transfer" }
        client.sendPayload(endpointId, Payload.fromBytes(bytes)).await()
    }

    override fun disconnect(endpointId: String) = client.disconnectFromEndpoint(endpointId)

    override fun stopAll() {
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
    }

    companion object {
        const val SERVICE_ID = "io.github.mstfmert.securenotes.share"
        private val STRATEGY = Strategy.P2P_POINT_TO_POINT
    }
}

package com.ozzcorp.aac.shared.nearby

import android.content.Context
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*
import com.ozzcorp.aac.shared.protocol.SignedEnvelope
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class NearbyTransport(
    context: Context,
    private val onEnvelopeReceived: (endpointId: String, SignedEnvelope) -> Unit = { _, _ -> },
    private val onConnectionChanged: (endpointId: String, endpointName: String, connected: Boolean) -> Unit = { _, _, _ -> }
) {
    private val client = Nearby.getConnectionsClient(context.applicationContext)
    private val serviceId = "com.ozzcorp.aac.NEARBY_SYNC"
    private val json = Json { ignoreUnknownKeys = true }
    private val connectedEndpoints = mutableMapOf<String, String>() // endpointId -> endpointName

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            val envelope = runCatching {
                json.decodeFromString<SignedEnvelope>(bytes.decodeToString())
            }.getOrNull() ?: return
            onEnvelopeReceived(endpointId, envelope)
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private val lifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            connectedEndpoints[endpointId] = info.endpointName
            client.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val name = connectedEndpoints[endpointId] ?: endpointId
            if (result.status.isSuccess) {
                onConnectionChanged(endpointId, name, true)
            } else {
                connectedEndpoints.remove(endpointId)
                onConnectionChanged(endpointId, name, false)
            }
        }

        override fun onDisconnected(endpointId: String) {
            val name = connectedEndpoints.remove(endpointId) ?: endpointId
            onConnectionChanged(endpointId, name, false)
        }
    }

    // Called by Kid Tablet
    fun startAdvertising(tabletId: String) {
        val options = AdvertisingOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        client.startAdvertising(tabletId, serviceId, lifecycleCallback, options)
    }

    // Called by Parent & Teacher Apps
    fun startDiscovery(myDeviceName: String, targetTabletIds: Set<String>) {
        val options = DiscoveryOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        client.startDiscovery(serviceId, object : EndpointDiscoveryCallback() {
            override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
                if (info.endpointName in targetTabletIds) {
                    client.requestConnection(myDeviceName, endpointId, lifecycleCallback)
                }
            }
            override fun onEndpointLost(endpointId: String) = Unit
        }, options)
    }

    fun sendToTablet(tabletId: String, envelope: SignedEnvelope) {
        val endpointId = connectedEndpoints.entries.firstOrNull { it.value == tabletId }?.key ?: return
        val bytes = json.encodeToString(envelope).encodeToByteArray()
        client.sendPayload(endpointId, Payload.fromBytes(bytes))
    }

    fun broadcastAll(envelope: SignedEnvelope) {
        val bytes = json.encodeToString(envelope).encodeToByteArray()
        val payload = Payload.fromBytes(bytes)
        connectedEndpoints.keys.forEach { endpointId ->
            client.sendPayload(endpointId, payload)
        }
    }

    fun stopAll() {
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        connectedEndpoints.clear()
    }
}

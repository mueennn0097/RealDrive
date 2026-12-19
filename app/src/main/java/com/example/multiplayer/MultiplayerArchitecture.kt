package com.example.multiplayer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Separated multiplayer architecture module.
 * Per project architecture guidelines, this single-player build does NOT simulate fake online players
 * or pretend network multiplayer is active when no dedicated backend server is connected.
 */
sealed interface MultiplayerStatus {
    data class Offline(val reason: String) : MultiplayerStatus
    data class Connected(val roomCode: String, val peersCount: Int) : MultiplayerStatus
}

data class RemotePeerVehicle(
    val peerId: String,
    val displayName: String,
    val vehicleId: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawRad: Float,
    val speedKmh: Float
)

interface MultiplayerTransport {
    val status: StateFlow<MultiplayerStatus>
    val remotePeers: StateFlow<List<RemotePeerVehicle>>
    suspend fun connectToLobby(roomCode: String): Result<Unit>
    suspend fun disconnect()
}

class OfflineMultiplayerStub : MultiplayerTransport {
    private val _status = MutableStateFlow<MultiplayerStatus>(
        MultiplayerStatus.Offline("Dedicated multiplayer relay server is not configured in this local build.")
    )
    override val status: StateFlow<MultiplayerStatus> = _status.asStateFlow()

    private val _peers = MutableStateFlow<List<RemotePeerVehicle>>(emptyList())
    override val remotePeers: StateFlow<List<RemotePeerVehicle>> = _peers.asStateFlow()

    override suspend fun connectToLobby(roomCode: String): Result<Unit> {
        return Result.failure(
            IllegalStateException("Online multiplayer server unavailable in offline single-player build.")
        )
    }

    override suspend fun disconnect() {
        _peers.value = emptyList()
    }
}

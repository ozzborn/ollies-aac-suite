package com.ozzcorp.aac.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
enum class DeviceRole { PARENT, TEACHER }

@Serializable
data class PairingPayload(
    val tabletId: String,
    val studentName: String = "Ollie",
    val role: DeviceRole = DeviceRole.PARENT,
    val sharedSecret: String,
    val expiresAtEpochMs: Long
)

@Serializable
data class SignedEnvelope(
    val senderId: String,
    val role: DeviceRole,
    val timestampMs: Long,
    val payloadJson: String,
    val hmacSha256: String
)

@Serializable
data class TeacherNote(
    val id: String,
    val teacherName: String,
    val message: String,
    val timestampMs: Long
)

@Serializable
data class FoodItem(
    val id: String,
    val name: String,
    val emoji: String = "🍽️",
    val audioBase64: String? = null,
    val imageBase64: String? = null
)

@Serializable
sealed class ParentCommand {
    @Serializable
    data class SetLockState(val locked: Boolean) : ParentCommand()

    @Serializable
    data class SetWatchTimer(val maxMinutes: Int, val maxVideos: Int) : ParentCommand()

    @Serializable
    data class UpdateVideos(val videoIds: List<String>) : ParentCommand()

    @Serializable
    data class UpdateFoodMenu(val foods: List<FoodItem>, val allergyInfo: String) : ParentCommand()

    @Serializable
    data object TriggerOtaCheck : ParentCommand()

    @Serializable
    data class SetPairingLocked(val locked: Boolean) : ParentCommand()

    @Serializable
    data class VideoCallControl(val active: Boolean) : ParentCommand()

    @Serializable
    data class SuggestVideo(val videoId: String, val title: String, val teacherName: String) : ParentCommand()

    @Serializable
    data class SetWordMasking(val unmaskedWordIds: Set<String>) : ParentCommand()

    @Serializable
    data class ToggleGoItem(val itemId: String, val enabled: Boolean) : ParentCommand()

    @Serializable
    data class SetSchoolMode(val hideWatchTile: Boolean) : ParentCommand()

    @Serializable
    data class SetVolume(val levelPercent: Int) : ParentCommand()

    @Serializable
    data class SetMute(val muted: Boolean, val keepTtsActive: Boolean = false) : ParentCommand()

    @Serializable
    data class QueueTeacherNote(val note: TeacherNote) : ParentCommand()

    @Serializable
    data object FetchTeacherNotes : ParentCommand()
}

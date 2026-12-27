package com.ozzcorp.aac.shared.crypto

import android.util.Base64
import com.ozzcorp.aac.shared.protocol.DeviceRole
import com.ozzcorp.aac.shared.protocol.ParentCommand
import com.ozzcorp.aac.shared.protocol.SignedEnvelope
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object CryptoUtil {
    private val json = Json { ignoreUnknownKeys = true }

    fun generateSecret(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun signCommand(
        senderId: String,
        role: DeviceRole,
        secret: String,
        command: ParentCommand
    ): SignedEnvelope {
        val payloadJson = json.encodeToString(command)
        val ts = System.currentTimeMillis()
        val mac = hmacSha256("$senderId|$role|$ts|$payloadJson", secret)
        return SignedEnvelope(senderId, role, ts, payloadJson, mac)
    }

    fun verifyAndDecode(envelope: SignedEnvelope, secret: String): ParentCommand? {
        // Reject replay attacks older than 2 minutes
        if (kotlin.math.abs(System.currentTimeMillis() - envelope.timestampMs) > 120_000L) {
            return null
        }
        val expected = hmacSha256(
            "${envelope.senderId}|${envelope.role}|${envelope.timestampMs}|${envelope.payloadJson}",
            secret
        )
        if (!MessageDigest.isEqual(expected.toByteArray(), envelope.hmacSha256.toByteArray())) {
            return null
        }
        val cmd = runCatching { json.decodeFromString<ParentCommand>(envelope.payloadJson) }.getOrNull()
            ?: return null

        // Enforce role guardrails: Teachers cannot unlock Kiosk, change videos, lock QR, or trigger OTA
        if (envelope.role == DeviceRole.TEACHER) {
            when (cmd) {
                is ParentCommand.SetLockState,
                is ParentCommand.SetWatchTimer,
                is ParentCommand.UpdateVideos,
                is ParentCommand.UpdateFoodMenu,
                is ParentCommand.SetPairingLocked,
                is ParentCommand.VideoCallControl,
                is ParentCommand.TriggerOtaCheck -> return null
                else -> Unit
            }
        }
        return cmd
    }

    private fun hmacSha256(data: String, secretBase64: String): String {
        val keyBytes = Base64.decode(secretBase64, Base64.NO_WRAP)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA256"))
        return Base64.encodeToString(mac.doFinal(data.toByteArray()), Base64.NO_WRAP)
    }
}

package com.ozzcorp.aac.parent

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.ozzcorp.aac.parent.pairing.QrScannerScreen
import com.ozzcorp.aac.parent.ui.DashboardScreen
import com.ozzcorp.aac.shared.crypto.CryptoUtil
import com.ozzcorp.aac.shared.nearby.NearbyTransport
import com.ozzcorp.aac.shared.protocol.DeviceRole
import com.ozzcorp.aac.shared.protocol.PairingPayload
import com.ozzcorp.aac.shared.protocol.ParentCommand
import com.ozzcorp.aac.shared.protocol.TeacherNote
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("aac_parent_prefs", Context.MODE_PRIVATE)
        val json = Json { ignoreUnknownKeys = true }
        val savedNotes = runCatching {
            val raw = prefs.getString("teacher_notes_json", null)
            if (raw != null) json.decodeFromString<List<TeacherNote>>(raw) else emptyList()
        }.getOrDefault(emptyList())

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var pairedTabletId by remember { mutableStateOf(prefs.getString("tablet_id", null)) }
                var sharedSecret by remember { mutableStateOf(prefs.getString("shared_secret", null)) }
                var pendingPayload by remember { mutableStateOf<PairingPayload?>(null) }
                var connectionStatus by remember { mutableStateOf("Searching nearby...") }
                val teacherNotes = remember { mutableStateListOf<TeacherNote>().apply { addAll(savedNotes) } }

                val nearby = remember {
                    NearbyTransport(
                        context = this@MainActivity,
                        onEnvelopeReceived = { _, envelope ->
                            val secret = sharedSecret ?: return@NearbyTransport
                            val cmd = CryptoUtil.verifyAndDecode(envelope, secret) ?: return@NearbyTransport
                            if (cmd is ParentCommand.QueueTeacherNote) {
                                runOnUiThread {
                                    if (teacherNotes.none { it.id == cmd.note.id }) {
                                        teacherNotes.add(0, cmd.note)
                                        prefs.edit()
                                            .putString("teacher_notes_json", json.encodeToString(teacherNotes.toList()))
                                            .apply()
                                    }
                                }
                            }
                        },
                        onConnectionChanged = { _, name, connected ->
                            runOnUiThread {
                                connectionStatus = if (connected) "Connected ($name)" else "Searching nearby..."
                            }
                        }
                    )
                }

                DisposableEffect(pairedTabletId) {
                    val tid = pairedTabletId
                    if (tid != null) nearby.startDiscovery("parent_phone", setOf(tid))
                    onDispose { nearby.stopAll() }
                }

                if (pairedTabletId == null || sharedSecret == null) {
                    QrScannerScreen(onPaired = { payload -> pendingPayload = payload })
                } else {
                    DashboardScreen(
                        tabletId = pairedTabletId!!,
                        sharedSecret = sharedSecret!!,
                        connectionStatus = connectionStatus,
                        teacherNotes = teacherNotes,
                        onClearNotes = {
                            teacherNotes.clear()
                            prefs.edit().remove("teacher_notes_json").apply()
                        },
                        onRemoveNote = { noteId ->
                            teacherNotes.removeAll { it.id == noteId }
                            prefs.edit()
                                .putString("teacher_notes_json", json.encodeToString(teacherNotes.toList()))
                                .apply()
                        },
                        onSendCommand = { cmd ->
                            val env = CryptoUtil.signCommand(
                                senderId = "parent_phone",
                                role = DeviceRole.PARENT,
                                secret = sharedSecret!!,
                                command = cmd
                            )
                            nearby.sendToTablet(pairedTabletId!!, env)
                        },
                        onUnpair = {
                            prefs.edit().clear().apply()
                            pairedTabletId = null
                            sharedSecret = null
                        }
                    )
                }

                pendingPayload?.let { payload ->
                    AlertDialog(
                        onDismissRequest = { pendingPayload = null },
                        title = { Text("Tablet Paired!") },
                        text = {
                            Text("Connected to ${payload.studentName}'s tablet (${payload.tabletId}).\n\nWould you like to lock the tablet's QR code now so no one else can scan it?")
                        },
                        confirmButton = {
                            Button(onClick = {
                                prefs.edit()
                                    .putString("tablet_id", payload.tabletId)
                                    .putString("shared_secret", payload.sharedSecret)
                                    .apply()
                                pairedTabletId = payload.tabletId
                                sharedSecret = payload.sharedSecret
                                pendingPayload = null
                            }) { Text("Save & Lock QR") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                prefs.edit()
                                    .putString("tablet_id", payload.tabletId)
                                    .putString("shared_secret", payload.sharedSecret)
                                    .apply()
                                pairedTabletId = payload.tabletId
                                sharedSecret = payload.sharedSecret
                                pendingPayload = null
                            }) { Text("Save (Keep QR Open)") }
                        }
                    )
                }
            }
        }
    }
}

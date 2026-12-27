package com.ozzcorp.aac.teacher

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import com.ozzcorp.aac.shared.crypto.CryptoUtil
import com.ozzcorp.aac.shared.nearby.NearbyTransport
import com.ozzcorp.aac.shared.protocol.DeviceRole
import com.ozzcorp.aac.shared.protocol.ParentCommand
import com.ozzcorp.aac.teacher.pairing.TeacherQrScannerScreen
import com.ozzcorp.aac.teacher.ui.StudentTablet
import com.ozzcorp.aac.teacher.ui.TeacherDashboardScreen
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("ollie_teacher_prefs", Context.MODE_PRIVATE)
        val json = Json { ignoreUnknownKeys = true }

        val savedStudents = runCatching {
            val raw = prefs.getString("students_json", null)
            if (raw != null) json.decodeFromString<List<StudentTablet>>(raw) else emptyList()
        }.getOrDefault(emptyList())

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val students = remember { mutableStateListOf<StudentTablet>().apply { addAll(savedStudents) } }
                var connectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
                var showScanner by remember { mutableStateOf(students.isEmpty()) }
                var queuedCount by remember { mutableIntStateOf(0) }
                val outbox = remember { mutableMapOf<String, MutableList<ParentCommand>>() }

                lateinit var nearby: NearbyTransport
                nearby = remember {
                    NearbyTransport(
                        context = this@MainActivity,
                        onConnectionChanged = { _, tabletId, connected ->
                            runOnUiThread {
                                connectedIds = if (connected) connectedIds + tabletId else connectedIds - tabletId
                                // Auto-deliver queued notes/commands when a student's tablet comes in range
                                if (connected) {
                                    val student = students.firstOrNull { it.tabletId == tabletId }
                                    val pending = outbox.remove(tabletId)
                                    if (student != null && !pending.isNullOrEmpty()) {
                                        pending.forEach { cmd ->
                                            val env = CryptoUtil.signCommand(
                                                "teacher_device",
                                                DeviceRole.TEACHER,
                                                student.sharedSecret,
                                                cmd
                                            )
                                            nearby.sendToTablet(student.tabletId, env)
                                        }
                                        queuedCount = outbox.values.sumOf { it.size }
                                    }
                                }
                            }
                        }
                    )
                }

                fun dispatch(student: StudentTablet, cmd: ParentCommand) {
                    if (student.tabletId in connectedIds) {
                        val env = CryptoUtil.signCommand(
                            "teacher_device",
                            DeviceRole.TEACHER,
                            student.sharedSecret,
                            cmd
                        )
                        nearby.sendToTablet(student.tabletId, env)
                    } else {
                        outbox.getOrPut(student.tabletId) { mutableListOf() }.add(cmd)
                        queuedCount = outbox.values.sumOf { it.size }
                    }
                }

                DisposableEffect(students.size) {
                    if (students.isNotEmpty()) {
                        nearby.startDiscovery("teacher_device", students.map { it.tabletId }.toSet())
                    }
                    onDispose { nearby.stopAll() }
                }

                if (showScanner) {
                    TeacherQrScannerScreen(
                        onStudentAdded = { payload ->
                            val newStudent = StudentTablet(
                                tabletId = payload.tabletId,
                                studentName = payload.studentName,
                                sharedSecret = payload.sharedSecret
                            )
                            students.removeAll { it.tabletId == newStudent.tabletId }
                            students.add(newStudent)
                            prefs.edit().putString("students_json", json.encodeToString(students.toList())).apply()
                            showScanner = false
                            Toast.makeText(this, "Added ${newStudent.studentName}", Toast.LENGTH_SHORT).show()
                        },
                        onCancel = {
                            if (students.isNotEmpty()) showScanner = false
                        }
                    )
                } else {
                    TeacherDashboardScreen(
                        students = students,
                        connectedIds = connectedIds,
                        queuedOutboxCount = queuedCount,
                        onAddStudentClick = { showScanner = true },
                        onBroadcastAll = { cmd ->
                            students.forEach { dispatch(it, cmd) }
                            Toast.makeText(this, "Sent/queued for all ${students.size} students", Toast.LENGTH_SHORT).show()
                        },
                        onSendToStudent = { student, cmd ->
                            dispatch(student, cmd)
                            Toast.makeText(this, "Sent/queued for ${student.studentName}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}

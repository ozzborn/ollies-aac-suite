package com.ozzcorp.aac.teacher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozzcorp.aac.shared.protocol.ParentCommand
import com.ozzcorp.aac.shared.protocol.TeacherNote
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class StudentTablet(
    val tabletId: String,
    val studentName: String,
    val sharedSecret: String
)

@Composable
fun TeacherDashboardScreen(
    students: List<StudentTablet>,
    connectedIds: Set<String>,
    queuedOutboxCount: Int,
    onAddStudentClick: () -> Unit,
    onBroadcastAll: (ParentCommand) -> Unit,
    onSendToStudent: (StudentTablet, ParentCommand) -> Unit
) {
    var keepTtsOnMute by remember { mutableStateOf(true) }
    var selectedStudent by remember(students) { mutableStateOf(students.firstOrNull()) }
    var volumeLevel by remember { mutableFloatStateOf(70f) }
    var schoolModeEnabled by remember { mutableStateOf(true) }
    var teacherName by remember { mutableStateOf("Ms. Smith") }
    var noteText by remember { mutableStateOf("") }
    var suggestTitle by remember { mutableStateOf("") }
    var suggestUrl by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Classroom Control", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    "Connected: ${connectedIds.size}/${students.size}  •  Queued: $queuedOutboxCount",
                    fontSize = 13.sp,
                    color = Color(0xFFB0BEC5)
                )
            }
            Button(onClick = onAddStudentClick) { Text("+ Add Student") }
        }

        // 1. Classroom-wide Mute All & School Mode
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("All Class Tablets (${students.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Keep AAC Voice Active (Mute Watch Only)", color = Color.White, fontSize = 14.sp)
                    Switch(checked = keepTtsOnMute, onCheckedChange = { keepTtsOnMute = it })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { onBroadcastAll(ParentCommand.SetMute(true, keepTtsOnMute)) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350))
                    ) { Text("Mute All") }

                    Button(
                        onClick = { onBroadcastAll(ParentCommand.SetMute(false, false)) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF66BB6A))
                    ) { Text("Unmute All") }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { onBroadcastAll(ParentCommand.SetSchoolMode(true)) },
                        modifier = Modifier.weight(1f)
                    ) { Text("School Mode All") }

                    OutlinedButton(
                        onClick = { onBroadcastAll(ParentCommand.SetSchoolMode(false)) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Break Time All") }
                }
            }
        }

        // 2. Individual Student Controls
        if (selectedStudent != null) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Selected Student", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        students.forEach { student ->
                            val isOnline = student.tabletId in connectedIds
                            FilterChip(
                                selected = selectedStudent?.tabletId == student.tabletId,
                                onClick = { selectedStudent = student },
                                label = {
                                    Text("${if (isOnline) "● " else "○ "}${student.studentName}")
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("School Mode (Hide Watch Tile)", color = Color.White)
                        Switch(
                            checked = schoolModeEnabled,
                            onCheckedChange = { enabled ->
                                schoolModeEnabled = enabled
                                onSendToStudent(selectedStudent!!, ParentCommand.SetSchoolMode(enabled))
                            }
                        )
                    }

                    Text("Tablet Volume: ${volumeLevel.toInt()}%", color = Color.White)
                    Slider(
                        value = volumeLevel,
                        onValueChange = { volumeLevel = it },
                        valueRange = 0f..100f,
                        onValueChangeFinished = {
                            onSendToStudent(selectedStudent!!, ParentCommand.SetVolume(volumeLevel.toInt()))
                        }
                    )
                }
            }

            // 2b. Suggest Video (Requires Parent Approval)
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Suggest Video (Needs Parent Approval)", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    OutlinedTextField(
                        value = suggestTitle,
                        onValueChange = { suggestTitle = it },
                        label = { Text("Video Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = suggestUrl,
                        onValueChange = { suggestUrl = it },
                        label = { Text("YouTube URL or Video ID") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val id = extractTeacherYouTubeId(suggestUrl)
                            if (id.isNotBlank()) {
                                onSendToStudent(
                                    selectedStudent!!,
                                    ParentCommand.SuggestVideo(
                                        videoId = id,
                                        title = suggestTitle.trim().ifBlank { "Teacher Video" },
                                        teacherName = teacherName.trim().ifBlank { "Teacher" }
                                    )
                                )
                                suggestTitle = ""
                                suggestUrl = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Send to ${selectedStudent!!.studentName}'s Parent for Approval") }
                }
            }

            // 3. Parent Messaging (Individual OR All Parents)
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Parent Messaging", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    OutlinedTextField(
                        value = teacherName,
                        onValueChange = { teacherName = it },
                        label = { Text("Your Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Message (progress note, supplies, class update)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (noteText.isNotBlank()) {
                                    val note = TeacherNote(
                                        id = UUID.randomUUID().toString(),
                                        teacherName = teacherName.trim(),
                                        message = noteText.trim(),
                                        timestampMs = System.currentTimeMillis()
                                    )
                                    onSendToStudent(selectedStudent!!, ParentCommand.QueueTeacherNote(note))
                                    noteText = ""
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Send to ${selectedStudent!!.studentName}'s Parent") }

                        Button(
                            onClick = {
                                if (noteText.isNotBlank()) {
                                    val note = TeacherNote(
                                        id = UUID.randomUUID().toString(),
                                        teacherName = "${teacherName.trim()} (All Class)",
                                        message = noteText.trim(),
                                        timestampMs = System.currentTimeMillis()
                                    )
                                    onBroadcastAll(ParentCommand.QueueTeacherNote(note))
                                    noteText = ""
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7E57C2))
                        ) { Text("Send to All (${students.size})") }
                    }
                }
            }
        }
    }
}


private fun extractTeacherYouTubeId(input: String): String {
    val trimmed = input.trim()
    val vParam = Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(trimmed)?.groupValues?.get(1)
    if (vParam != null) return vParam
    val shortUrl = Regex("youtu\\.be/([a-zA-Z0-9_-]{11})").find(trimmed)?.groupValues?.get(1)
    if (shortUrl != null) return shortUrl
    return trimmed
}

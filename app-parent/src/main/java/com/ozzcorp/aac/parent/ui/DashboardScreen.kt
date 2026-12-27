package com.ozzcorp.aac.parent.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozzcorp.aac.parent.BuildConfig
import com.ozzcorp.aac.shared.crypto.QrCodeUtil
import com.ozzcorp.aac.shared.protocol.DeviceRole
import com.ozzcorp.aac.shared.protocol.FoodItem
import com.ozzcorp.aac.shared.protocol.PairingPayload
import com.ozzcorp.aac.shared.protocol.ParentCommand
import com.ozzcorp.aac.shared.protocol.TeacherNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.net.URL
import java.net.URLEncoder

private val Starter10Ids = setOf("i", "want", "more", "go", "stop", "help", "not", "finished", "open", "like")

@Composable
fun DashboardScreen(
    tabletId: String,
    sharedSecret: String,
    connectionStatus: String,
    teacherNotes: List<TeacherNote>,
    onClearNotes: () -> Unit,
    onRemoveNote: (String) -> Unit,
    onSendCommand: (ParentCommand) -> Unit,
    onUnpair: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf("controls") }
    var qrLocked by remember { mutableStateOf(false) }
    var allowWatch by remember { mutableStateOf(true) }
    var videoCallActive by remember { mutableStateOf(false) }
    var showTeacherQr by remember { mutableStateOf(false) }
    var downloadQrTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    var volume by remember { mutableFloatStateOf(80f) }

    var maxMinutes by remember { mutableStateOf("15") }
    var maxVideos by remember { mutableStateOf("2") }
    var videoIdInput by remember { mutableStateOf("") }
    var videoList by remember { mutableStateOf(emptyList<String>()) }

    var allergyInput by remember { mutableStateOf("") }
    var foodNameInput by remember { mutableStateOf("") }
    var foodEmojiInput by remember { mutableStateOf("🍽️") }
    var pendingFoodImageB64 by remember { mutableStateOf<String?>(null) }
    var foodList by remember {
        mutableStateOf(
            listOf(
                FoodItem("chicken", "Chicken", "🍗"),
                FoodItem("crackers", "Crackers", "🍘"),
                FoodItem("apple", "Apple", "🍎"),
                FoodItem("banana", "Banana", "🍌")
            )
        )
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream)
                    val scaled = Bitmap.createScaledBitmap(raw, 256, 256, true)
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 75, out)
                    pendingFoodImageB64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                }
            }
        }
    }

    val pendingVideoRequests = teacherNotes.mapNotNull { note ->
        val vidId = extractPendingVideoId(note)
        if (vidId != null) note to vidId else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Parent Dashboard", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("Tablet: $tabletId  |  $connectionStatus", fontSize = 14.sp, color = Color(0xFFB0BEC5))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { selectedTab = "controls" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedTab == "controls") Color(0xFF42A5F5) else Color(0xFF2C2C2C)
                )
            ) { Text("Controls") }

            val badge = if (pendingVideoRequests.isNotEmpty()) " (${pendingVideoRequests.size})" else ""
            Button(
                onClick = { selectedTab = "videos" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedTab == "videos") Color(0xFF42A5F5) else Color(0xFF2C2C2C)
                )
            ) { Text("Videos & Timer$badge") }
        }

        if (selectedTab == "controls") {
            // Device & Access
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Device & Access", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)

                    Button(
                        onClick = {
                            videoCallActive = !videoCallActive
                            onSendCommand(ParentCommand.VideoCallControl(videoCallActive))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (videoCallActive) Color(0xFFEF5350) else Color(0xFF7E57C2)
                        )
                    ) { Text(if (videoCallActive) "⏹ End Video Check-In" else "📹 Video Call / Check-In") }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onSendCommand(ParentCommand.SetLockState(true)) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350))
                        ) { Text("Lock Tablet") }

                        Button(
                            onClick = { onSendCommand(ParentCommand.SetLockState(false)) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF66BB6A))
                        ) { Text("Unlock") }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Lock Tablet QR Pairing", color = Color.White)
                        Switch(
                            checked = qrLocked,
                            onCheckedChange = {
                                qrLocked = it
                                onSendCommand(ParentCommand.SetPairingLocked(it))
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow Watch Tile", color = Color.White)
                        Switch(
                            checked = allowWatch,
                            onCheckedChange = { enabled ->
                                allowWatch = enabled
                                onSendCommand(ParentCommand.SetSchoolMode(hideWatchTile = !enabled))
                            }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val url = BuildConfig.OTA_BASE_URL.replace("ollies_app_parent", "ollies_app_kid")
                                downloadQrTarget = "Download Kid App" to url
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Kid App QR") }

                        OutlinedButton(
                            onClick = {
                                val url = BuildConfig.OTA_BASE_URL.replace("ollies_app_parent", "ollies_app_teacher")
                                downloadQrTarget = "Download Teacher App" to url
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Teacher App QR") }
                    }

                    Button(
                        onClick = { showTeacherQr = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF42A5F5))
                    ) { Text("Link Teacher to Kid Tablet (QR)") }
                }
            }

            // Volume & Mute
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Volume: ${volume.toInt()}%", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Slider(
                        value = volume,
                        onValueChange = { volume = it },
                        onValueChangeFinished = { onSendCommand(ParentCommand.SetVolume(volume.toInt())) },
                        valueRange = 0f..100f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onSendCommand(ParentCommand.SetMute(true)) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Mute") }
                        OutlinedButton(
                            onClick = { onSendCommand(ParentCommand.SetMute(false)) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Unmute") }
                    }
                }
            }

            // Core 36 Word Masking
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Core Words Grid", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onSendCommand(ParentCommand.SetWordMasking(emptySet())) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Show All 36") }
                        Button(
                            onClick = { onSendCommand(ParentCommand.SetWordMasking(Starter10Ids)) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Starter 10") }
                    }
                }
            }

            // Food Menu & Allergy FYI
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Food Menu & Allergies", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    OutlinedTextField(
                        value = allergyInput,
                        onValueChange = { allergyInput = it },
                        label = { Text("Allergy FYI (shown on Food screen)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = foodEmojiInput,
                            onValueChange = { foodEmojiInput = it },
                            label = { Text("Icon") },
                            modifier = Modifier.width(76.dp)
                        )
                        OutlinedTextField(
                            value = foodNameInput,
                            onValueChange = { foodNameInput = it },
                            label = { Text("Food Name") },
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val name = foodNameInput.trim()
                            if (name.isNotBlank()) {
                                val id = name.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                                val emoji = foodEmojiInput.trim().ifBlank { "🍽️" }
                                foodList = foodList + FoodItem(id, name, emoji, imageBase64 = pendingFoodImageB64)
                                foodNameInput = ""
                                pendingFoodImageB64 = null
                            }
                        }) { Text("Add") }
                    }
                    OutlinedButton(
                        onClick = { photoPicker.launch("image/*") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (pendingFoodImageB64 != null) "📷 Photo Attached (Tap to Change)" else "📷 Pick Food Photo (Optional)")
                    }

                    foodList.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${item.emoji}  ${item.name}", color = Color.White, fontSize = 15.sp)
                            TextButton(onClick = { foodList = foodList - item }) {
                                Text("Remove", color = Color(0xFFEF9A9A))
                            }
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                val enriched = withContext(Dispatchers.IO) {
                                    foodList.map { item ->
                                        val encoded = URLEncoder.encode("I want ${item.name}", "UTF-8")
                                        val b64 = runCatching {
                                            val bytes = URL("http://100.108.74.34:8085/api/tts?text=$encoded").readBytes()
                                            Base64.encodeToString(bytes, Base64.NO_WRAP)
                                        }.getOrNull()
                                        item.copy(audioBase64 = b64)
                                    }
                                }
                                onSendCommand(ParentCommand.UpdateFoodMenu(enriched, allergyInput.trim()))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Push Food Menu & Neural Voices to Tablet") }
                }
            }

            // Teacher Mailbox
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Teacher Mailbox (${teacherNotes.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onSendCommand(ParentCommand.FetchTeacherNotes) }) { Text("Sync") }
                            if (teacherNotes.isNotEmpty()) {
                                TextButton(onClick = onClearNotes) { Text("Clear", color = Color(0xFFEF9A9A)) }
                            }
                        }
                    }
                    if (teacherNotes.isEmpty()) {
                        Text("No unread notes from school.", color = Color(0xFF90A4AE), fontSize = 14.sp)
                    } else {
                        teacherNotes.forEach { note ->
                            val pendingVidId = extractPendingVideoId(note)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF141414))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(note.teacherName, fontWeight = FontWeight.Bold, color = Color(0xFF90CAF9), fontSize = 14.sp)
                                Text(note.message, color = Color.White, fontSize = 15.sp)
                                if (pendingVidId != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                if (pendingVidId !in videoList) {
                                                    videoList = videoList + pendingVidId
                                                }
                                                onSendCommand(ParentCommand.UpdateVideos(videoList))
                                                onRemoveNote(note.id)
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF66BB6A))
                                        ) { Text("✓ Approve") }

                                        OutlinedButton(
                                            onClick = { onRemoveNote(note.id) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("✕ Reject", color = Color(0xFFEF9A9A)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedTab == "videos") {
            // Pending Teacher Video Requests
            if (pendingVideoRequests.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF2B2215))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Pending Teacher Video Requests (${pendingVideoRequests.size})",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFCC80)
                        )
                        pendingVideoRequests.forEach { (note, vidId) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF1A1610))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(note.teacherName, fontWeight = FontWeight.Bold, color = Color(0xFF90CAF9), fontSize = 14.sp)
                                Text(note.message, color = Color.White, fontSize = 15.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            if (vidId !in videoList) {
                                                videoList = videoList + vidId
                                            }
                                            onSendCommand(ParentCommand.UpdateVideos(videoList))
                                            onRemoveNote(note.id)
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF66BB6A))
                                    ) { Text("✓ Approve & Push") }

                                    OutlinedButton(
                                        onClick = { onRemoveNote(note.id) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("✕ Reject", color = Color(0xFFEF9A9A)) }
                                }
                            }
                        }
                    }
                }
            }

            // Watch Timer & Limits
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Watch Timer & Limits", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = maxMinutes,
                            onValueChange = { maxMinutes = it.filter { c -> c.isDigit() } },
                            label = { Text("Max Minutes") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxVideos,
                            onValueChange = { maxVideos = it.filter { c -> c.isDigit() } },
                            label = { Text("Max Videos") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                onSendCommand(
                                    ParentCommand.SetWatchTimer(
                                        maxMinutes = maxMinutes.toIntOrNull()?.coerceAtLeast(1) ?: 15,
                                        maxVideos = maxVideos.toIntOrNull()?.coerceAtLeast(1) ?: 2
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Apply Limits") }

                        OutlinedButton(
                            onClick = {
                                onSendCommand(ParentCommand.SetWatchTimer(maxMinutes = 0, maxVideos = 0))
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Remove Timer") }
                    }
                }
            }

            // Approved YouTube Videos
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Approved YouTube Videos (${videoList.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = videoIdInput,
                            onValueChange = { videoIdInput = it },
                            label = { Text("YouTube URL or Video ID") },
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val id = extractYouTubeId(videoIdInput)
                            if (id.isNotBlank() && id !in videoList) {
                                videoList = videoList + id
                                videoIdInput = ""
                            }
                        }) { Text("Add") }
                    }
                    if (videoList.isEmpty()) {
                        Text("No videos added yet.", color = Color(0xFF90A4AE), fontSize = 14.sp)
                    } else {
                        videoList.forEach { vid ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(vid, color = Color.White, fontSize = 15.sp)
                                TextButton(onClick = { videoList = videoList - vid }) {
                                    Text("Remove", color = Color(0xFFEF9A9A))
                                }
                            }
                        }
                    }
                    Button(
                        onClick = { onSendCommand(ParentCommand.UpdateVideos(videoList)) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Push Video List to Tablet") }
                }
            }
        }

        // OTA & Unpair
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onSendCommand(ParentCommand.TriggerOtaCheck) },
                modifier = Modifier.weight(1f)
            ) { Text("Check Tablet OTA") }
            OutlinedButton(
                onClick = onUnpair,
                modifier = Modifier.weight(1f)
            ) { Text("Unpair Tablet", color = Color(0xFFEF9A9A)) }
        }
    }

    if (showTeacherQr) {
        val teacherPayload = remember(tabletId, sharedSecret) {
            Json.encodeToString(
                PairingPayload(
                    tabletId = tabletId,
                    studentName = "Ollie",
                    role = DeviceRole.TEACHER,
                    sharedSecret = sharedSecret,
                    expiresAtEpochMs = System.currentTimeMillis() + 300_000L
                )
            )
        }
        val qrBitmap = remember(teacherPayload) { QrCodeUtil.generateBitmap(teacherPayload, 512) }
        AlertDialog(
            onDismissRequest = { showTeacherQr = false },
            title = { Text("Link Teacher Device") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Teacher QR",
                        modifier = Modifier.size(250.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Scan with ollies_app_teacher (Expires in 5 minutes).")
                }
            },
            confirmButton = {
                TextButton(onClick = { showTeacherQr = false }) { Text("Done") }
            }
        )
    }

    downloadQrTarget?.let { (title, url) ->
        val dlBitmap = remember(url) { QrCodeUtil.generateBitmap(url, 512) }
        AlertDialog(
            onDismissRequest = { downloadQrTarget = null },
            title = { Text(title) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        bitmap = dlBitmap.asImageBitmap(),
                        contentDescription = title,
                        modifier = Modifier.size(250.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(url, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { downloadQrTarget = null }) { Text("Close") }
            }
        )
    }
}

private fun extractYouTubeId(input: String): String {
    val trimmed = input.trim()
    val vParam = Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(trimmed)?.groupValues?.get(1)
    if (vParam != null) return vParam
    val shortUrl = Regex("youtu\\.be/([a-zA-Z0-9_-]{11})").find(trimmed)?.groupValues?.get(1)
    if (shortUrl != null) return shortUrl
    return trimmed
}

private fun extractPendingVideoId(note: TeacherNote): String? {
    if (!note.teacherName.contains("(Video Request)")) return null
    return Regex("\\(([a-zA-Z0-9_-]{11})\\)").find(note.message)?.groupValues?.get(1)
}

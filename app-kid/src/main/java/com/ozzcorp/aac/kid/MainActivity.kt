package com.ozzcorp.aac.kid

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.ozzcorp.aac.kid.kiosk.LockTaskManager
import com.ozzcorp.aac.kid.ota.OtaUpdater
import com.ozzcorp.aac.kid.tts.SpeechEngine
import com.ozzcorp.aac.kid.ui.*
import com.ozzcorp.aac.shared.crypto.CryptoUtil
import com.ozzcorp.aac.shared.crypto.QrCodeUtil
import com.ozzcorp.aac.shared.nearby.NearbyTransport
import com.ozzcorp.aac.shared.protocol.DeviceRole
import com.ozzcorp.aac.shared.protocol.PairingPayload
import com.ozzcorp.aac.shared.protocol.ParentCommand
import com.ozzcorp.aac.shared.protocol.FoodItem
import com.ozzcorp.aac.shared.protocol.TeacherNote
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private enum class KidScreen { HOME, WATCH, NEEDS, WORDS, GO }

class MainActivity : ComponentActivity() {
    private lateinit var speechEngine: SpeechEngine
    private lateinit var lockTaskManager: LockTaskManager
    private lateinit var audioManager: AudioManager
    private lateinit var nearby: NearbyTransport

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speechEngine = SpeechEngine(this)
        lockTaskManager = LockTaskManager(this)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        val prefs = getSharedPreferences("ollie_kid_prefs", Context.MODE_PRIVATE)
        val tabletId = prefs.getString("tablet_id", null) ?: "tab_ollie_${UUID.randomUUID().toString().take(6)}".also {
            prefs.edit().putString("tablet_id", it).apply()
        }
        val sharedSecret = prefs.getString("shared_secret", null) ?: CryptoUtil.generateSecret().also {
            prefs.edit().putString("shared_secret", it).apply()
        }

        setContent {
            var isDarkMode by remember { mutableStateOf(prefs.getBoolean("dark_mode", false)) }
            val palette = if (isDarkMode) DarkKidPalette else LightKidPalette
            val scope = rememberCoroutineScope()

            MaterialTheme(colorScheme = if (isDarkMode) darkColorScheme() else lightColorScheme()) {
                var currentScreen by remember { mutableStateOf(KidScreen.HOME) }
                var unmaskedWordIds by remember { mutableStateOf<Set<String>>(emptySet()) }
                var enabledGoIds by remember { mutableStateOf<Set<String>>(emptySet()) }
                var approvedVideos by remember { mutableStateOf(DefaultApprovedVideos) }
                var foodMenu by remember {
                    val saved = prefs.getString("food_menu_json", null)
                    val list = runCatching {
                        if (saved != null) Json.decodeFromString<List<FoodItem>>(saved) else DefaultFoodItems
                    }.getOrDefault(DefaultFoodItems)
                    mutableStateOf(list)
                }
                var allergyInfo by remember { mutableStateOf(prefs.getString("allergy_info", "") ?: "") }
                var maxWatchMinutes by remember { mutableIntStateOf(15) }
                var maxWatchVideos by remember { mutableIntStateOf(2) }
                var hideWatchTile by remember { mutableStateOf(false) }
                var isPairingLocked by remember { mutableStateOf(prefs.getBoolean("pairing_locked", false)) }
                var showQrDialog by remember { mutableStateOf(false) }
                var videoCallActive by remember { mutableStateOf(false) }
                val teacherInbox = remember { mutableStateListOf<TeacherNote>() }

                fun triggerOta() {
                    scope.launch {
                        OtaUpdater.checkAndInstall(this@MainActivity) { status ->
                            runOnUiThread {
                                Toast.makeText(this@MainActivity, status, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                DisposableEffect(Unit) {
                    nearby = NearbyTransport(
                        context = this@MainActivity,
                        onEnvelopeReceived = { _, envelope ->
                            val cmd = CryptoUtil.verifyAndDecode(envelope, sharedSecret) ?: return@NearbyTransport
                            runOnUiThread {
                                when (cmd) {
                                    is ParentCommand.SetLockState -> {
                                        if (cmd.locked) lockTaskManager.enableKioskMode(this@MainActivity)
                                        else lockTaskManager.disableKioskMode(this@MainActivity)
                                    }
                                    is ParentCommand.SetWatchTimer -> {
                                        maxWatchMinutes = cmd.maxMinutes
                                        maxWatchVideos = cmd.maxVideos
                                    }
                                    is ParentCommand.UpdateVideos -> {
                                        approvedVideos = cmd.videoIds.mapIndexed { idx, id ->
                                            ApprovedVideo(id, "Video ${idx + 1}")
                                        }
                                    }
                                    is ParentCommand.SetWordMasking -> unmaskedWordIds = cmd.unmaskedWordIds
                                    is ParentCommand.ToggleGoItem -> {
                                        enabledGoIds = if (cmd.enabled) enabledGoIds + cmd.itemId else enabledGoIds - cmd.itemId
                                    }
                                    is ParentCommand.SetSchoolMode -> {
                                        hideWatchTile = cmd.hideWatchTile
                                        if (cmd.hideWatchTile && currentScreen == KidScreen.WATCH) {
                                            currentScreen = KidScreen.HOME
                                        }
                                    }
                                    is ParentCommand.SetVolume -> {
                                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                        val target = ((cmd.levelPercent.coerceIn(0, 100) / 100f) * maxVol).toInt()
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                    }
                                    is ParentCommand.SetMute -> {
                                        val flag = if (cmd.muted) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
                                        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, flag, 0)
                                    }
                                    is ParentCommand.SetPairingLocked -> {
                                        isPairingLocked = cmd.locked
                                        prefs.edit().putBoolean("pairing_locked", cmd.locked).apply()
                                        if (cmd.locked) showQrDialog = false
                                    }
                                    is ParentCommand.QueueTeacherNote -> {
                                        teacherInbox.add(cmd.note)
                                    }
                                    is ParentCommand.FetchTeacherNotes -> {
                                        teacherInbox.forEach { note ->
                                            val env = CryptoUtil.signCommand(
                                                senderId = tabletId,
                                                role = DeviceRole.TEACHER,
                                                secret = sharedSecret,
                                                command = ParentCommand.QueueTeacherNote(note)
                                            )
                                            nearby.broadcastAll(env)
                                        }
                                        teacherInbox.clear()
                                    }
                                    is ParentCommand.UpdateFoodMenu -> {
                                        val audioDir = java.io.File(filesDir, "audio").apply { mkdirs() }
                                        cmd.foods.forEach { item ->
                                            val b64 = item.audioBase64
                                            if (!b64.isNullOrBlank()) {
                                                val slug = "i_want_${item.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}.mp3"
                                                runCatching {
                                                    val bytes = android.util.Base64.decode(b64, android.util.Base64.NO_WRAP)
                                                    java.io.File(audioDir, slug).writeBytes(bytes)
                                                }
                                            }
                                        }
                                        val imgDir = java.io.File(filesDir, "food_images").apply { mkdirs() }
                                        cmd.foods.forEach { item ->
                                            val imgB64 = item.imageBase64
                                            if (!imgB64.isNullOrBlank()) {
                                                runCatching {
                                                    val bytes = android.util.Base64.decode(imgB64, android.util.Base64.NO_WRAP)
                                                    java.io.File(imgDir, "${item.id}.jpg").writeBytes(bytes)
                                                }
                                            }
                                        }
                                        foodMenu = cmd.foods.map { it.copy(audioBase64 = null, imageBase64 = null) }
                                        allergyInfo = cmd.allergyInfo
                                        prefs.edit()
                                            .putString("food_menu_json", Json.encodeToString(cmd.foods))
                                            .putString("allergy_info", cmd.allergyInfo)
                                            .apply()
                                    }
                                    is ParentCommand.VideoCallControl -> {
                                        videoCallActive = cmd.active
                                    }
                                    is ParentCommand.SuggestVideo -> {
                                        teacherInbox.add(
                                            TeacherNote(
                                                id = java.util.UUID.randomUUID().toString(),
                                                teacherName = "${cmd.teacherName} (Video Request)",
                                                message = "Approve video? ${cmd.title} (${cmd.videoId})",
                                                timestampMs = System.currentTimeMillis()
                                            )
                                        )
                                    }
                                    is ParentCommand.TriggerOtaCheck -> triggerOta()
                                }
                            }
                        }
                    )
                    nearby.startAdvertising(tabletId)
                    onDispose { nearby.stopAll() }
                }

                when (currentScreen) {
                    KidScreen.HOME -> HomeScreen(
                        palette = palette,
                        isDarkMode = isDarkMode,
                        hideWatchTile = hideWatchTile,
                        onToggleTheme = {
                            isDarkMode = !isDarkMode
                            prefs.edit().putBoolean("dark_mode", isDarkMode).apply()
                        },
                        onOpenWatch = { currentScreen = KidScreen.WATCH },
                        onOpenNeeds = { currentScreen = KidScreen.NEEDS },
                        onOpenWords = { currentScreen = KidScreen.WORDS },
                        onOpenGo = { currentScreen = KidScreen.GO },
                        onAdminUnlockTrigger = { lockTaskManager.disableKioskMode(this) },
                        onShowPairingQrTrigger = {
                            if (!isPairingLocked) showQrDialog = true
                        }
                    )
                    KidScreen.WATCH -> WatchScreen(
                        palette = palette,
                        videos = approvedVideos,
                        maxMinutes = maxWatchMinutes,
                        maxVideos = maxWatchVideos,
                        onTimeUp = {
                            speechEngine.speak("All done watching")
                            currentScreen = KidScreen.HOME
                        },
                        onBack = { currentScreen = KidScreen.HOME }
                    )
                    KidScreen.NEEDS -> NeedsScreen(
                        palette = palette,
                        foods = foodMenu,
                        allergyInfo = allergyInfo,
                        onSpeak = { speechEngine.speak(it) },
                        onBack = { currentScreen = KidScreen.HOME }
                    )
                    KidScreen.WORDS -> Core36Screen(
                        palette = palette,
                        unmaskedIds = unmaskedWordIds,
                        onSpeak = { speechEngine.speak(it) },
                        onBack = { currentScreen = KidScreen.HOME }
                    )
                    KidScreen.GO -> GoScreen(
                        palette = palette,
                        enabledIds = enabledGoIds,
                        onSpeak = { speechEngine.speak(it) },
                        onBack = { currentScreen = KidScreen.HOME }
                    )
                }

                if (videoCallActive) {
                    AlertDialog(
                        onDismissRequest = {},
                        title = { Text("📹 Parent Video Check-In") },
                        text = { Text("Mom / Dad is connected to check in on Ollie.") },
                        confirmButton = {
                            TextButton(onClick = { videoCallActive = false }) { Text("Hide") }
                        }
                    )
                }

                if (showQrDialog) {
                    val qrBitmap = remember {
                        val payload = PairingPayload(
                            tabletId = tabletId,
                            studentName = "Ollie",
                            role = DeviceRole.PARENT,
                            sharedSecret = sharedSecret,
                            expiresAtEpochMs = System.currentTimeMillis() + 300_000L
                        )
                        QrCodeUtil.generateBitmap(Json.encodeToString(payload), 512)
                    }
                    AlertDialog(
                        onDismissRequest = { showQrDialog = false },
                        title = { Text("Scan with ollies_app_parent") },
                        text = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Pairing QR",
                                    modifier = Modifier.size(260.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("Tablet ID: $tabletId  •  v${BuildConfig.VERSION_NAME}")
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showQrDialog = false }) { Text("Close") }
                        },
                        dismissButton = {
                            TextButton(onClick = { triggerOta() }) { Text("Check OTA Update") }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (lockTaskManager.isDeviceOwner()) {
            lockTaskManager.enableKioskMode(this)
        }
    }

    override fun onDestroy() {
        speechEngine.shutdown()
        super.onDestroy()
    }
}

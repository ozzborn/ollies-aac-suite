package com.ozzcorp.aac.kid.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.URL

data class ApprovedVideo(
    val id: String,
    val title: String,
    val color: Color = Color(0xFFEF9A9A)
)

val DefaultApprovedVideos = emptyList<ApprovedVideo>()

@Composable
fun WatchScreen(
    palette: KidPalette,
    videos: List<ApprovedVideo>,
    maxMinutes: Int,
    maxVideos: Int,
    onTimeUp: () -> Unit,
    onBack: () -> Unit
) {
    val totalSeconds = (maxMinutes * 60).coerceAtLeast(60)
    var remainingSeconds by remember { mutableIntStateOf(totalSeconds) }
    var videosWatched by remember { mutableIntStateOf(0) }
    var activeVideo by remember { mutableStateOf<ApprovedVideo?>(null) }

    LaunchedEffect(Unit) {
        if (maxMinutes <= 0) return@LaunchedEffect
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        onTimeUp()
    }

    LaunchedEffect(videosWatched) {
        if (maxVideos > 0 && videosWatched >= maxVideos) {
            onTimeUp()
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val timeLabel = "%d:%02d".format(mins, secs)
    val progress = remainingSeconds.toFloat() / totalSeconds.toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Button(
                onClick = {
                    if (activeVideo != null) activeVideo = null else onBack()
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.backBtnBg)
            ) {
                Text(
                    if (activeVideo != null) "← Videos" else "🏠 Home",
                    fontSize = 20.sp,
                    color = palette.backBtnText
                )
            }

            Text(
                text = "Videos: $videosWatched / $maxVideos   •   Time left: $timeLabel",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = if (remainingSeconds <= 60) Color(0xFFEF5350) else palette.text
            )
        }

        if (maxMinutes > 0) LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = if (remainingSeconds <= 60) Color(0xFFEF5350) else Color(0xFF81C784),
            trackColor = palette.maskedTile
        )

        Spacer(Modifier.height(16.dp))

        if (activeVideo == null && videos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No approved videos yet. Add videos from ollies_app_parent.",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.mutedText
                )
            }
        } else if (activeVideo == null) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(videos, key = { it.id }) { video ->
                    YouTubeVideoCard(
                        palette = palette,
                        video = video,
                        onClick = { activeVideo = video }
                    )
                }
            }
        } else {
            LockedYouTubePlayer(
                videoId = activeVideo!!.id,
                onVideoEnded = {
                    videosWatched++
                    activeVideo = null
                }
            )
        }
    }
}

@Composable
private fun YouTubeVideoCard(
    palette: KidPalette,
    video: ApprovedVideo,
    onClick: () -> Unit
) {
    val thumbnail by produceState<Bitmap?>(initialValue = null, key1 = video.id) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                URL("https://img.youtube.com/vi/${video.id}/mqdefault.jpg")
                    .openStream()
                    .use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail!!.asImageBitmap(),
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // YouTube-style red play badge
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xE6FF0000)),
                contentAlignment = Alignment.Center
            ) {
                Text("▶", fontSize = 22.sp, color = Color.White)
            }
        }

        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = video.title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Approved Video",
                fontSize = 14.sp,
                color = palette.mutedText
            )
        }
    }
}

@Composable
private fun LockedYouTubePlayer(
    videoId: String,
    onVideoEnded: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = context as? LifecycleOwner
    var playerRef by remember { mutableStateOf<YouTubePlayer?>(null) }
    var isPlaying by remember { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    YouTubePlayerView(ctx).apply {
                        enableAutomaticInitialization = false
                        lifecycleOwner?.lifecycle?.addObserver(this)

                        val options = IFramePlayerOptions.Builder()
                            .controls(0)
                            .rel(0)
                            .ivLoadPolicy(3)
                            .build()

                        initialize(object : AbstractYouTubePlayerListener() {
                            override fun onReady(youTubePlayer: YouTubePlayer) {
                                playerRef = youTubePlayer
                                youTubePlayer.loadVideo(videoId, 0f)
                            }

                            override fun onStateChange(
                                youTubePlayer: YouTubePlayer,
                                state: PlayerConstants.PlayerState
                            ) {
                                isPlaying = (state == PlayerConstants.PlayerState.PLAYING)
                                if (state == PlayerConstants.PlayerState.ENDED) {
                                    onVideoEnded()
                                }
                            }
                        }, options)
                    }
                },
                onRelease = { view ->
                    view.release()
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                if (isPlaying) playerRef?.pause() else playerRef?.play()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isPlaying) Color(0xFFFFB74D) else Color(0xFF81C784)
            )
        ) {
            Text(
                text = if (isPlaying) "⏸  Pause" else "▶  Play",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF111111)
            )
        }
    }
}

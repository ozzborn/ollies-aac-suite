package com.ozzcorp.aac.kid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(
    palette: KidPalette,
    isDarkMode: Boolean,
    hideWatchTile: Boolean,
    onToggleTheme: () -> Unit,
    onOpenWatch: () -> Unit,
    onOpenNeeds: () -> Unit,
    onOpenWords: () -> Unit,
    onOpenGo: () -> Unit,
    onAdminUnlockTrigger: () -> Unit,
    onShowPairingQrTrigger: () -> Unit
) {
    var leftTaps by remember { mutableIntStateOf(0) }
    var rightTaps by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (!hideWatchTile) {
                    HomeTile("▶ Watch", Color(0xFFFFAB91), Modifier.weight(1f), onOpenWatch)
                } else {
                    HomeTile("Watch (School Mode)", palette.maskedTile, Modifier.weight(1f), {}, palette.mutedText)
                }
                HomeTile("🍎 Needs", Color(0xFFFFE082), Modifier.weight(1f), onOpenNeeds)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                HomeTile("💬 Words", Color(0xFFA5D6A7), Modifier.weight(1f), onOpenWords)
                HomeTile("🚗 Go", Color(0xFF90CAF9), Modifier.weight(1f), onOpenGo)
            }
        }

        // Compact Light/Dark toggle at top-center
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .clip(RoundedCornerShape(50))
                .background(palette.backBtnBg)
                .clickable { onToggleTheme() }
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (isDarkMode) "☀️ Light" else "🌙 Dark",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = palette.backBtnText
            )
        }

        // Hidden 7-tap top-left: offline Kiosk Unlock safety net
        Box(
            modifier = Modifier
                .size(56.dp)
                .align(Alignment.TopStart)
                .clickable {
                    leftTaps++
                    if (leftTaps >= 7) {
                        leftTaps = 0
                        onAdminUnlockTrigger()
                    }
                }
        )

        // Hidden 7-tap top-right: open Parent Pairing QR & OTA check
        Box(
            modifier = Modifier
                .size(56.dp)
                .align(Alignment.TopEnd)
                .clickable {
                    rightTaps++
                    if (rightTaps >= 7) {
                        rightTaps = 0
                        onShowPairingQrTrigger()
                    }
                }
        )
    }
}

@Composable
private fun HomeTile(
    title: String,
    color: Color,
    modifier: Modifier,
    onClick: () -> Unit,
    textColor: Color = Color(0xFF1A2332)
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(24.dp))
            .background(color)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            fontSize = 40.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textColor
        )
    }
}

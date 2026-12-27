package com.ozzcorp.aac.kid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class GoPlace(val id: String, val label: String, val icon: String, val spoken: String, val color: Color)

val DefaultGoPlaces = listOf(
    GoPlace("park", "Park", "🛝", "I want to go to the park", Color(0xFFA5D6A7)),
    GoPlace("friends", "Friends", "👫", "I want to see friends", Color(0xFFFFF59D)),
    GoPlace("outside", "Outside", "🌳", "I want to go outside", Color(0xFF80DEEA)),
    GoPlace("car", "Car Ride", "🚗", "I want to go in the car", Color(0xFF90CAF9)),
    GoPlace("home", "Home", "🏠", "I want to go home", Color(0xFFFFAB91)),
    GoPlace("store", "Store", "🛒", "I want to go to the store", Color(0xFFCE93D8))
)

@Composable
fun GoScreen(
    palette: KidPalette,
    enabledIds: Set<String>,
    onSpeak: (String) -> Unit,
    onBack: () -> Unit
) {
    val visiblePlaces = DefaultGoPlaces.filter { enabledIds.isEmpty() || it.id in enabledIds }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = palette.backBtnBg)
            ) {
                Text("🏠 Home", fontSize = 20.sp, color = palette.backBtnText)
            }
            Spacer(Modifier.width(16.dp))
            Text("Go", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = palette.text)
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            visiblePlaces.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    rowItems.forEach { place ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(20.dp))
                                .background(place.color)
                                .clickable { onSpeak(place.spoken) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(text = place.icon, fontSize = 48.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = place.label,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF111111)
                            )
                        }
                    }
                }
            }
        }
    }
}

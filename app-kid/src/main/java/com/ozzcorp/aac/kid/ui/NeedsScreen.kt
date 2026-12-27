package com.ozzcorp.aac.kid.ui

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozzcorp.aac.shared.protocol.FoodItem
import java.io.File

val DefaultFoodItems = listOf(
    FoodItem("chicken", "Chicken", "🍗"),
    FoodItem("crackers", "Crackers", "🍘"),
    FoodItem("apple", "Apple", "🍎"),
    FoodItem("banana", "Banana", "🍌"),
    FoodItem("pasta", "Pasta", "🍝"),
    FoodItem("pizza", "Pizza", "🍕")
)

@Composable
fun NeedsScreen(
    palette: KidPalette,
    foods: List<FoodItem>,
    allergyInfo: String,
    onSpeak: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showFoodMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    if (showFoodMenu) showFoodMenu = false else onBack()
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.backBtnBg)
            ) {
                Text(
                    if (showFoodMenu) "← Needs" else "🏠 Home",
                    fontSize = 20.sp,
                    color = palette.backBtnText
                )
            }
            Spacer(Modifier.width(16.dp))
            Text(
                if (showFoodMenu) "Food Menu" else "Needs",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text
            )
        }

        if (!showFoodMenu) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                NeedCard("🍎", "Food", Color(0xFFFFE082), Modifier.weight(1f)) {
                    showFoodMenu = true
                }
                NeedCard("🥤", "Drink", Color(0xFF81D4FA), Modifier.weight(1f)) {
                    onSpeak("I want a drink")
                }
                NeedCard("🚽", "Bathroom", Color(0xFFA5D6A7), Modifier.weight(1f)) {
                    onSpeak("I need the bathroom")
                }
            }
        } else {
            if (allergyInfo.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFFEBEE))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⚠️", fontSize = 24.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "ALLERGY FYI: $allergyInfo",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFB71C1C)
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(foods, key = { it.id }) { food ->
                    val photoBitmap = remember(food.id) {
                        val file = File(context.filesDir, "food_images/${food.id}.jpg")
                        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                    }

                    Column(
                        modifier = Modifier
                            .height(170.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFFFFE082))
                            .clickable { onSpeak("I want ${food.name}") }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (photoBitmap != null) {
                            Image(
                                bitmap = photoBitmap.asImageBitmap(),
                                contentDescription = food.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            Text(text = food.emoji, fontSize = 48.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = food.name,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1A2332),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NeedCard(
    icon: String,
    label: String,
    color: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .background(color)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = icon, fontSize = 64.sp)
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF1A2332)
        )
    }
}

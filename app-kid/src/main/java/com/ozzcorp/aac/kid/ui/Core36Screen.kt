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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class CoreWord(
    val id: String,
    val label: String,
    val icon: String,
    val spoken: String = label,
    val color: Color
)

private val YellowPronoun = Color(0xFFFFF176)
private val GreenVerb = Color(0xFFA5D6A7)
private val RedControl = Color(0xFFEF9A9A)
private val BluePrep = Color(0xFF90CAF9)
private val CyanDesc = Color(0xFF80DEEA)
private val PurpleQuestion = Color(0xFFCE93D8)

val UniversalCore36: List<CoreWord> = listOf(
    CoreWord("i", "I", "🙋", "I", YellowPronoun),
    CoreWord("want", "want", "🤲", "want", GreenVerb),
    CoreWord("do", "do", "⚡", "do", GreenVerb),
    CoreWord("stop", "stop", "🛑", "stop", RedControl),
    CoreWord("more", "more", "➕", "more", CyanDesc),
    CoreWord("what", "what", "❓", "what", PurpleQuestion),
    CoreWord("you", "you", "👉", "you", YellowPronoun),
    CoreWord("go", "go", "🟢", "go", GreenVerb),
    CoreWord("put", "put", "📥", "put", GreenVerb),
    CoreWord("not", "not", "🚫", "not", RedControl),
    CoreWord("good", "good", "👍", "good", CyanDesc),
    CoreWord("where", "where", "🗺️", "where", PurpleQuestion),
    CoreWord("he", "he", "👦", "he", YellowPronoun),
    CoreWord("like", "like", "❤️", "like", GreenVerb),
    CoreWord("get", "get", "✊", "get", GreenVerb),
    CoreWord("finished", "all done", "✅", "all done", RedControl),
    CoreWord("different", "different", "🔀", "different", CyanDesc),
    CoreWord("who", "who", "👤", "who", PurpleQuestion),
    CoreWord("she", "she", "👧", "she", YellowPronoun),
    CoreWord("help", "help", "🤝", "help", GreenVerb),
    CoreWord("make", "make", "🛠️", "make", GreenVerb),
    CoreWord("in", "in", "📦", "in", BluePrep),
    CoreWord("same", "same", "👯", "same", CyanDesc),
    CoreWord("when", "when", "⏰", "when", PurpleQuestion),
    CoreWord("it", "it", "🧸", "it", YellowPronoun),
    CoreWord("look", "look", "👀", "look", GreenVerb),
    CoreWord("turn", "turn", "🔄", "turn", GreenVerb),
    CoreWord("on", "on", "🔛", "on", BluePrep),
    CoreWord("all", "all", "🌐", "all", CyanDesc),
    CoreWord("why", "why", "🤔", "why", PurpleQuestion),
    CoreWord("that", "that", "☝️", "that", YellowPronoun),
    CoreWord("open", "open", "📖", "open", GreenVerb),
    CoreWord("can", "can", "💪", "can", GreenVerb),
    CoreWord("up", "up", "⬆️", "up", BluePrep),
    CoreWord("some", "some", "🤏", "some", CyanDesc),
    CoreWord("here", "here", "📍", "here", PurpleQuestion)
)

@Composable
fun Core36Screen(
    palette: KidPalette,
    unmaskedIds: Set<String>,
    onSpeak: (String) -> Unit,
    onBack: () -> Unit
) {
    val isReduced = unmaskedIds.isNotEmpty()
    val visibleWords = if (isReduced) UniversalCore36.filter { it.id in unmaskedIds } else UniversalCore36
    val columns = if (isReduced && visibleWords.size <= 10) 5 else 6
    val spacing = if (isReduced) 14.dp else 8.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = palette.backBtnBg)
            ) {
                Text("🏠 Home", fontSize = 20.sp, color = palette.backBtnText)
            }
            Spacer(Modifier.width(16.dp))
            Text(
                if (isReduced) "Starter Words" else "Words",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            visibleWords.chunked(columns).forEach { rowWords ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    rowWords.forEach { word ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(if (isReduced) 20.dp else 12.dp))
                                .background(word.color)
                                .clickable { onSpeak(word.spoken) }
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(text = word.icon, fontSize = if (isReduced) 46.sp else 26.sp)
                            Text(
                                text = word.label,
                                fontSize = if (isReduced) 26.sp else 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF111111),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    // Keep last row balanced if count isn't a multiple of columns
                    repeat(columns - rowWords.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

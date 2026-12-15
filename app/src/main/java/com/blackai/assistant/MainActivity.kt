package com.blackai.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BlackAiApp() }
    }
}

private val Night = Color(0xFF070A13)
private val Panel = Color(0xFF111827)
private val Cyan = Color(0xFF39D9FF)
private val Violet = Color(0xFF8B5CF6)

@Composable
fun BlackAiApp() {
    var message by remember { mutableStateOf("") }
    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = Night) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("BLACK AI", color = Color.White, fontSize = 27.sp,
                    fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
                Text("YOUR PERSONAL AI ASSISTANT", color = Cyan,
                    fontSize = 10.sp, letterSpacing = 2.sp)
                Spacer(Modifier.weight(1f))
                AiOrb()
                Spacer(Modifier.height(34.dp))
                Text("আমি BLACK AI", color = Color.White, fontSize = 25.sp,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("তোমার ব্যক্তিগত AI সহকারী।", color = Color(0xFFB8C2D6), fontSize = 16.sp)
                Text("অনলাইন ও অফলাইন সহায়তার প্রস্তুতি চলছে",
                    color = Color(0xFF77839A), fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(24.dp))
                        .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = message, onValueChange = { message = it },
                        modifier = Modifier.weight(1f), singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        decorationBox = { inner ->
                            Box {
                                if (message.isEmpty()) Text("এখানে লিখে কথা বলো…", color = Color(0xFF77839A))
                                inner()
                            }
                        }
                    )
                    Button(
                        onClick = { message = "" },
                        colors = ButtonDefaults.buttonColors(containerColor = Violet),
                        shape = CircleShape
                    ) { Text("➤", color = Color.White, fontSize = 18.sp) }
                }
                Spacer(Modifier.height(14.dp))
                Text("প্রাথমিক ডিজাইন • AI সংযোগ এখনো যুক্ত হয়নি",
                    color = Color(0xFF667085), fontSize = 10.sp)
                Spacer(Modifier.height(18.dp))
                Text("DEVELOPED BY",
                    color = Cyan, fontSize = 9.sp, letterSpacing = 2.sp)
                Text("MD MOJAHIDUL ISLAM MUJAHID",
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("CEO • BLACK CYBER SECURITY BANGLADESH TEAM",
                    color = Color(0xFF8B9AB5), fontSize = 8.sp)
            }
        }
    }
}

@Composable
private fun AiOrb() {
    Box(
        Modifier.size(190.dp).background(
            Brush.radialGradient(listOf(Color(0xFF283E9B), Color(0xFF172554), Night)),
            CircleShape
        ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(116.dp).background(
                Brush.linearGradient(listOf(Cyan, Violet, Color(0xFF243B83))),
                CircleShape
            ),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(76.dp).background(
                Brush.radialGradient(listOf(Color(0xFF172554), Color(0xFF080D20))),
                CircleShape
            ))
        }
    }
}

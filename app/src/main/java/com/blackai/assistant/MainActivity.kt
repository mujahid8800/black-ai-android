package com.blackai.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private var speaker: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speaker = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val primaryLanguage = speaker?.setLanguage(Locale("bn", "BD"))
                if (primaryLanguage == TextToSpeech.LANG_MISSING_DATA ||
                    primaryLanguage == TextToSpeech.LANG_NOT_SUPPORTED) {
                    speaker?.setLanguage(Locale("bn", "IN"))
                }
                // Use a natural speaking pace and pitch for clearer Bengali speech.
                speaker?.setSpeechRate(0.76f)
                speaker?.setPitch(0.92f)
                speaker?.speak(
                    "আমি ব্ল্যাক... এ আই।\nআমি তোমার ব্যক্তিগত... এ আই সহকারী।\nতোমাকে স্বাগতম।",
                    TextToSpeech.QUEUE_FLUSH, null, "black-ai-welcome"
                )
            }
        }
        setContent { BlackAiApp() }
    }

    override fun onDestroy() {
        speaker?.stop()
        speaker?.shutdown()
        speaker = null
        super.onDestroy()
    }
}

private val Night = Color(0xFF070A13)
private val Panel = Color(0xFF111827)
private val Cyan = Color(0xFF39D9FF)
private val Violet = Color(0xFF8B5CF6)

@Composable
fun BlackAiApp() {
    var showIntro by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var voiceStatus by remember { mutableStateOf("মাইক্রোফোনে চাপ দিয়ে বাংলায় কথা বলো") }
    val context = LocalContext.current
    val recognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(recognizer) {
        onDispose { recognizer?.destroy() }
    }

    val startVoiceRecognition: () -> Unit = {
        if (recognizer == null) {
            voiceStatus = "এই ফোনে speech recognition পাওয়া যাচ্ছে না"
        } else {
            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "বাংলায় বলুন")
            }
            voiceStatus = "শুনছি… এখন বাংলায় বলো"
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { voiceStatus = "শুনছি… বলো" }
                override fun onBeginningOfSpeech() { voiceStatus = "তোমার কথা শুনছি…" }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { voiceStatus = "কথা বুঝে নিচ্ছি…" }
                override fun onError(error: Int) {
                    voiceStatus = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "কথা বুঝতে পারিনি, আবার চেষ্টা করো"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো কথা শোনা যায়নি"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "মাইক্রোফোনের অনুমতি প্রয়োজন"
                        else -> "ভয়েস পাওয়া যায়নি, আবার চেষ্টা করো"
                    }
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        message = spoken
                        voiceStatus = "কথা লেখায় এসেছে। পাঠাতে ➤ চাপ দাও।"
                    } else {
                        voiceStatus = "কথা বুঝতে পারিনি, আবার বলো"
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!partial.isNullOrBlank()) message = partial
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            recognizer.startListening(speechIntent)
        }
    }

    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceRecognition()
        else voiceStatus = "ভয়েস ব্যবহারে মাইক্রোফোনের অনুমতি দিতে হবে"
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = Night) {
            if (showIntro) {
                BlackAiIntro(onFinished = { showIntro = false })
            } else {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("BLACK AI", color = Color.White, fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
                    Text("YOUR PERSONAL AI ASSISTANT", color = Cyan,
                        fontSize = 10.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(38.dp))
                    AiOrb()
                    Spacer(Modifier.height(28.dp))
                    Text("আমি BLACK AI", color = Color.White, fontSize = 25.sp,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("তোমার ব্যক্তিগত AI সহকারী।", color = Color(0xFFB8C2D6), fontSize = 16.sp)
                    Text("অনলাইন ও অফলাইন সহায়তা", color = Color(0xFF77839A), fontSize = 12.sp)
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
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                                    == PackageManager.PERMISSION_GRANTED) {
                                    startVoiceRecognition()
                                } else {
                                    microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF164E63)),
                            shape = CircleShape
                        ) { Text("🎙", color = Color.White, fontSize = 17.sp) }
                        Spacer(Modifier.width(6.dp))
                        Button(
                            onClick = { message = "" },
                            colors = ButtonDefaults.buttonColors(containerColor = Violet),
                            shape = CircleShape
                        ) { Text("➤", color = Color.White, fontSize = 18.sp) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(voiceStatus, color = Cyan, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("ভয়েসে বলা কথা লেখায় আসবে; AI উত্তর দেওয়ার সুবিধা পরের ধাপে যুক্ত হবে",
                        color = Color(0xFF667085), fontSize = 10.sp)
                    Spacer(Modifier.height(24.dp))
                    Text("DEVELOPED BY", color = Cyan, fontSize = 9.sp, letterSpacing = 2.sp)
                    Text("MD MOJAHIDUL ISLAM MUJAHID",
                        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("CEO • BLACK CYBER SECURITY BANGLADESH TEAM",
                        color = Color(0xFF8B9AB5), fontSize = 8.sp)
                }
            }
        }
    }
}

@Composable
private fun BlackAiIntro(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(5200)
        onFinished()
    }
    val transition = rememberInfiniteTransition(label = "intro-orb")
    val rotation by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing),
            RepeatMode.Restart), label = "rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f, targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "pulse"
    )
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("BLACK AI", color = Color.White, fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold, letterSpacing = 7.sp)
        Spacer(Modifier.height(10.dp))
        Text("YOUR PERSONAL AI ASSISTANT", color = Cyan,
            fontSize = 12.sp, letterSpacing = 3.sp)
        Spacer(Modifier.height(76.dp))
        Box(
            Modifier.size(250.dp).graphicsLayer {
                scaleX = pulse
                scaleY = pulse
                rotationZ = rotation
                rotationX = 16f
                rotationY = -12f
            }.shadow(34.dp, CircleShape)
                .background(
                    Brush.sweepGradient(listOf(Color(0xFFB8F5FF), Cyan, Violet, Color(0xFF263C9B), Color(0xFFB8F5FF))),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(190.dp).background(
                Brush.radialGradient(listOf(Color(0xFF172554), Night)), CircleShape
            ), contentAlignment = Alignment.Center) {
                Box(Modifier.size(112.dp).background(
                    Brush.radialGradient(listOf(Color(0xFF263C9B), Color(0xFF080D20))),
                    CircleShape
                ))
            }
        }
        Spacer(Modifier.height(64.dp))
        Text("আমি BLACK AI", color = Color.White, fontSize = 29.sp,
            fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text("তোমার ব্যক্তিগত AI সহকারী", color = Color(0xFFB8C2D6), fontSize = 18.sp)
        Spacer(Modifier.height(12.dp))
        Text("স্বাগতম", color = Cyan, fontSize = 15.sp, letterSpacing = 3.sp)
    }
}

@Composable
private fun AiOrb() {
    val transition = rememberInfiniteTransition(label = "home-orb")
    val pulse by transition.animateFloat(
        initialValue = 0.96f, targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "home-pulse"
    )
    Box(
        Modifier.size(190.dp).graphicsLayer { scaleX = pulse; scaleY = pulse }
            .shadow(28.dp, CircleShape)
            .background(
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

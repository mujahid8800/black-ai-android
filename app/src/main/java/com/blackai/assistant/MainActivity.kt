package com.blackai.assistant

import android.Manifest
import android.content.Intent
import android.content.Context
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.content.pm.PackageManager
import android.os.Bundle
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import java.util.Locale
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BlackAiApp() }
        window.decorView.post { playEntryChime() }
    }

    private fun playEntryChime() {
        Thread {
            var track: AudioTrack? = null
            try {
                val sampleRate = 44100
                val durationSeconds = 0.82
                val count = (sampleRate * durationSeconds).toInt()
                val samples = ShortArray(count)
                for (i in 0 until count) {
                    val t = i.toDouble() / sampleRate
                    val firstNote = t < 0.30
                    val frequency = if (firstNote) 587.33 else 783.99
                    val localTime = if (firstNote) t else t - 0.30
                    val noteLength = if (firstNote) 0.30 else 0.52
                    val attack = (localTime / 0.035).coerceIn(0.0, 1.0)
                    val release = ((noteLength - localTime) / 0.14).coerceIn(0.0, 1.0)
                    val envelope = minOf(attack, release) * 0.32
                    val fundamental = kotlin.math.sin(2.0 * Math.PI * frequency * t)
                    val overtone = 0.18 * kotlin.math.sin(2.0 * Math.PI * frequency * 2.0 * t)
                    samples[i] = ((fundamental + overtone) * envelope * Short.MAX_VALUE)
                        .toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                Thread.sleep(450)
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.setVolume(0.75f)
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep((durationSeconds * 1000).toLong() + 80)
            } catch (_: Exception) {
                // Sound is optional; never let audio failure interrupt app startup.
            } finally {
                try { track?.release() } catch (_: Exception) { }
            }
        }.start()
    }
}

private val Night = Color(0xFF070A13)
private val Panel = Color(0xFF111827)
private val Cyan = Color(0xFF39D9FF)
private val Violet = Color(0xFF8B5CF6)

@Composable
fun BlackAiApp() {
    var showIntro by remember { mutableStateOf(true) }
    var startBackgroundAfterPermission by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var voiceStatus by remember { mutableStateOf("মাইক্রোফোনে চাপ দিয়ে বাংলায় কথা বলো") }
    var assistantReply by remember { mutableStateOf("আমি প্রস্তুত। অ্যাপ খোলা, অ্যালার্ম বা টাইমারের নির্দেশ দিতে পারো।") }
    val context = LocalContext.current
    val ttsRef = remember { mutableStateOf<TextToSpeech?>(null) }
    val tts = remember(context) {
        TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsRef.value?.language = Locale("bn", "BD")
            }
        }.also { ttsRef.value = it }
    }
    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
            ttsRef.value = null
        }
    }
    val speakReply: (String) -> Unit = { spokenText ->
        if (spokenText.isNotBlank()) {
            tts.language = Locale("bn", "BD")
            tts.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "black-ai-reply")
        }
    }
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
                        voiceStatus = "নির্দেশ বুঝেছি, কাজ করছি…"
                        assistantReply = handleBlackAiCommand(context, spoken)
                        speakReply(assistantReply)
                        message = ""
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

    val phonePermissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        voiceStatus = if (granted) {
            "Contacts অনুমতি চালু হয়েছে। এখন সেভ করা নাম বলে কল চাইতে পারো।"
        } else "সেভ করা নাম খুঁজতে Contacts অনুমতি দিতে হবে।"
    }

    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (startBackgroundAfterPermission) {
                startBackgroundAfterPermission = false
                ContextCompat.startForegroundService(context, Intent(context, BlackAiVoiceService::class.java))
                voiceStatus = "BLACK AI ব্যাকগ্রাউন্ডে শুনছে। নোটিফিকেশন থেকে Stop করতে পারো।"
            } else startVoiceRecognition()
        } else voiceStatus = "ভয়েস ব্যবহারে মাইক্রোফোনের অনুমতি দিতে হবে"
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = Night) {
            if (showIntro) {
                BlackAiIntro(onFinished = { showIntro = false })
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 22.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("BLACK AI", color = Color.White, fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
                    Text("YOUR PERSONAL AI ASSISTANT", color = Cyan,
                        fontSize = 10.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(38.dp))
                    IntroStyleOrb()
                    Spacer(Modifier.height(28.dp))
                    Text("আমি BLACK AI", color = Color.White, fontSize = 25.sp,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("তোমার ব্যক্তিগত AI সহকারী।", color = Color(0xFFB8C2D6), fontSize = 16.sp)
                    Text("অনলাইন ও অফলাইন সহায়তা", color = Color(0xFF77839A), fontSize = 12.sp)
                    Spacer(Modifier.height(20.dp))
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
                            onClick = {
                                if (message.isNotBlank()) {
                                    assistantReply = handleBlackAiCommand(context, message)
                                    speakReply(assistantReply)
                                    message = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Violet),
                            shape = CircleShape
                        ) { Text("➤", color = Color.White, fontSize = 18.sp) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(voiceStatus, color = Cyan, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                                    == PackageManager.PERMISSION_GRANTED) {
                                    ContextCompat.startForegroundService(context, Intent(context, BlackAiVoiceService::class.java))
                                    voiceStatus = "BLACK AI ব্যাকগ্রাউন্ডে শুনছে। নোটিফিকেশন থেকে Stop করতে পারো।"
                                } else {
                                    startBackgroundAfterPermission = true
                                    microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF164E63))
                        ) { Text("ব্যাকগ্রাউন্ড ভয়েস চালু") }
                        OutlinedButton(
                            onClick = {
                                context.stopService(Intent(context, BlackAiVoiceService::class.java))
                                voiceStatus = "ব্যাকগ্রাউন্ড ভয়েস বন্ধ"
                            }
                        ) { Text("বন্ধ") }
                    }
                    OutlinedButton(
                        onClick = {
                            phonePermissions.launch(Manifest.permission.READ_CONTACTS)
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Cyan)
                    ) { Text("সেভ করা নম্বরে কলের অনুমতি") }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Cyan)
                    ) {
                        Text(if (BlackAiAccessibilityBridge.isConnected()) "ফোন নিয়ন্ত্রণ চালু আছে" else "Smart App Control চালু করতে Settings")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(assistantReply, color = Color(0xFFD5E2F5), fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("উদাহরণ: YouTube খোলো • ৭টায় অ্যালার্ম দাও • ৫ মিনিটের টাইমার",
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



private fun launchInstalledAppByVoiceName(context: Context, command: String): String {
    val cleaned = command
        .replace("অ্যাপ্লিকেশন", "").replace("অ্যাপ", "")
        .replace("খুলে দাও", "").replace("খুলে", "").replace("খোলো", "")
        .replace("চালু করো", "").replace("চালু কর", "").replace("ওপেন", "")
        .replace("open", "").replace("launch", "")
        .trim()
    if (cleaned.isBlank()) return "কোন অ্যাপটি খুলব, তার নাম বলো।"
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val matches = context.packageManager.queryIntentActivities(launcherIntent, 0)
    val match = matches.firstOrNull { info ->
        val label = info.loadLabel(context.packageManager).toString().lowercase()
        label == cleaned || label.contains(cleaned) || cleaned.contains(label)
    } ?: matches.firstOrNull { info ->
        val label = info.loadLabel(context.packageManager).toString().lowercase()
        cleaned.split(Regex("\\s+")).any { it.length >= 3 && label.contains(it) }
    }
    return if (match != null) {
        val launch = context.packageManager.getLaunchIntentForPackage(match.activityInfo.packageName)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            "${match.loadLabel(context.packageManager)} খুলে দিচ্ছি।"
        } else "এই অ্যাপটি সরাসরি খোলা যাচ্ছে না।"
    } else "এই নামে কোনো ইনস্টল করা অ্যাপ খুঁজে পাইনি। অ্যাপের স্ক্রিনে যে নাম আছে, সেটি বলো।"
}

fun handleBlackAiCommand(context: Context, raw: String): String {
    val command = raw.trim().lowercase()
        .replace('০','0').replace('১','1').replace('২','2').replace('৩','3')
        .replace('৪','4').replace('৫','5').replace('৬','6').replace('৭','7')
        .replace('৮','8').replace('৯','9')
    fun launchApp(pkg: String, name: String): String {
        val launch = context.packageManager.getLaunchIntentForPackage(pkg)
        return if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            "$name খুলে দিচ্ছি।"
        } else "$name অ্যাপটি এই ফোনে পাওয়া যায়নি।"
    }
    return try {
        when {
            command.contains("গান") || command.contains("সঙ্গীত") ||
                command.contains("song") || command.contains("music") ||
                command.contains("play") || command.contains("চালাও") && command.contains("ইউটিউব") -> {
                val query = command
                    .replace("ইউটিউব", " ").replace("youtube", " ")
                    .replace("গান", " ").replace("সঙ্গীত", " ").replace("মিউজিক", " ")
                    .replace("চালিয়ে দাও", " ").replace("চালাও", " ")
                    .replace("শুনিয়ে দাও", " ").replace("শোনাও", " ")
                    .replace("শুনাও", " ").replace("শুনতে চাই", " ")
                    .replace("বের করে দাও", " ").replace("বের কর", " ")
                    .replace("খুঁজে দাও", " ").replace("খুঁজে", " ")
                    .replace("প্লে করো", " ").replace("প্লে", " ")
                    .replace("play", " ").replace("song", " ").replace("music", " ")
                    .replace("আমাকে", " ").replace("একটা", " ").replace("একটি", " ")
                    .replace("এর", " ").replace("র", " ")
                    .replace("দাও", " ").replace("করো", " ").replace("কর", " ")
                    .replace("please", " ").replace(Regex("\\s+"), " ")
                    .trim()
                    .ifBlank { "বাংলা জনপ্রিয় গান" }
                val searchUrl = "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
                val youtubeIntent = Intent(Intent.ACTION_VIEW, Uri.parse(searchUrl))
                    .setPackage("com.google.android.youtube")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (youtubeIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(youtubeIntent)
                } else {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(searchUrl))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                if (query == "বাংলা জনপ্রিয় গান") "YouTube-এ বাংলা জনপ্রিয় গানের ফলাফল খুলে দিচ্ছি।"
                else "YouTube-এ $query খুঁজে দিচ্ছি। গান চালাতে ফলাফল থেকে গানটি বেছে নাও।"
            }
            command.contains("পেছনে যাও") || command == "back" || command.contains("ফিরে যাও") -> {
                if (BlackAiAccessibilityBridge.execute("back")) "এক ধাপ পেছনে গিয়েছি।"
                else "আগে Settings থেকে BLACK AI-এর Accessibility অনুমতি চালু করো।"
            }
            command.contains("হোমে যাও") || command == "home" -> {
                if (BlackAiAccessibilityBridge.execute("home")) "ফোনের Home স্ক্রিনে যাচ্ছি।"
                else "আগে Settings থেকে BLACK AI-এর Accessibility অনুমতি চালু করো।"
            }
            command.contains("নিচে স্ক্রল") || command.contains("স্ক্রল ডাউন") -> {
                if (BlackAiAccessibilityBridge.execute("scroll_down")) "স্ক্রল করেছি।"
                else "স্ক্রল করা যায়নি। Accessibility অনুমতি ও স্ক্রলযোগ্য স্ক্রিন যাচাই করো।"
            }
            command.contains("উপরে স্ক্রল") || command.contains("স্ক্রল আপ") -> {
                if (BlackAiAccessibilityBridge.execute("scroll_up")) "উপরে স্ক্রল করেছি।"
                else "স্ক্রল করা যায়নি। Accessibility অনুমতি ও স্ক্রিন যাচাই করো।"
            }
            command.startsWith("ট্যাপ ") || command.startsWith("চাপ দাও ") -> {
                val label = command.substringAfter(' ').trim()
                if (BlackAiAccessibilityBridge.execute("tap:$label")) "‘$label’ বোতামে চাপ দিয়েছি।"
                else "‘$label’ লেখা বোতামটি পাওয়া যায়নি, অথবা Accessibility অনুমতি চালু নেই।"
            }
            command.contains("imo") || command.contains("ইমু") -> launchApp("com.imo.android.imoim", "imo")
            command.contains("youtube") || command.contains("ইউটিউব") -> launchApp("com.google.android.youtube", "YouTube")
            command.contains("whatsapp") || command.contains("হোয়াটসঅ্যাপ") || command.contains("হোয়াটসঅ্যাপ") -> launchApp("com.whatsapp", "WhatsApp")
            command.contains("facebook") || command.contains("ফেসবুক") -> launchApp("com.facebook.katana", "Facebook")
            command.contains("chrome") || command.contains("ক্রোম") -> launchApp("com.android.chrome", "Chrome")
            command.contains("maps") || command.contains("ম্যাপ") -> launchApp("com.google.android.apps.maps", "Google Maps")
            command.contains("সেটিংস") || command.contains("settings") -> {
                context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "ফোনের Settings খুলে দিয়েছি।"
            }
            command.contains("ক্যামেরা") || command.contains("camera") -> {
                context.startActivity(Intent("android.media.action.IMAGE_CAPTURE").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "ক্যামেরা খুলে দিয়েছি।"
            }
            command.contains("অ্যালার্ম") || command.contains("alarm") -> {
                val nums = Regex("\\d+").findAll(command).map { it.value.toInt() }.toList()
                if (nums.isEmpty()) "সময় বলো। যেমন: ৭টায় অ্যালার্ম দাও।"
                else {
                    val h = nums[0].coerceIn(0, 23)
                    val m = (nums.getOrNull(1) ?: 0).coerceIn(0, 59)
                    val minuteText = m.toString().padStart(2, '0')
                    context.startActivity(Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, h)
                        putExtra(AlarmClock.EXTRA_MINUTES, m)
                        putExtra(AlarmClock.EXTRA_MESSAGE, "BLACK AI অ্যালার্ম")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                    "অ্যালার্মের সময় $h:$minuteText দিয়ে Clock খুলেছি।"
                }
            }
            command.contains("টাইমার") || command.contains("timer") -> {
                val n = Regex("\\d+").find(command)?.value?.toIntOrNull()
                if (n == null || n <= 0) "কত মিনিটের টাইমার চাই? যেমন: ৫ মিনিটের টাইমার দাও।"
                else {
                    val sec = when {
                        command.contains("সেকেন্ড") || command.contains("second") -> n
                        command.contains("ঘণ্টা") || command.contains("hour") -> n * 3600
                        else -> n * 60
                    }
                    context.startActivity(Intent(AlarmClock.ACTION_SET_TIMER).apply {
                        putExtra(AlarmClock.EXTRA_LENGTH, sec)
                        putExtra(AlarmClock.EXTRA_MESSAGE, "BLACK AI টাইমার")
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                    "টাইমার সেট করার Clock স্ক্রিন খুলেছি।"
                }
            }
            command.contains("কল") || command.contains("call") || command.contains("ডায়াল") || command.contains("ফোন কর") -> {
                val number = Regex("[+]?\\\\d{6,15}").find(command)?.value
                if (number != null) {
                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "নম্বরটি Dialer-এ দিয়েছি। কল বোতাম চাপলে কল হবে।"
                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                    "আগে ‘সেভ করা নম্বরে কলের অনুমতি’ বোতামে চাপ দিয়ে Contacts অনুমতি চালু করো।"
                } else {
                    val person = command
                        .replace("আমার সেভ করা নাম্বারে", " ")
                        .replace("আমার সেভ করা নম্বরে", " ")
                        .replace("সেভ করা নাম্বার", " ")
                        .replace("সেভ করা নম্বর", " ")
                        .replace("কন্টাক্টস", " ")
                        .replace("কন্টাক্ট", " ")
                        .replace("আমাকে", " ").replace("দয়া করে", " ")
                        .replace("কল দাও", " ").replace("কল দিন", " ")
                        .replace("কল করো", " ").replace("কল কর", " ")
                        .replace("ফোন করো", " ").replace("ফোন কর", " ")
                        .replace("ফোন দাও", " ").replace("ডায়াল", " ")
                        .replace("কল", " ").replace("call", " ")
                        .replace("করবে", " ").replace("কর", " ")
                        .replace("দাও", " ").replace("দিয়ে দাও", " ")
                        .replace("নাম্বার", " ").replace("নম্বর", " ")
                        .replace("কে", " ").replace("র", " ")
                        .replace(Regex("\\\\s+"), " ").trim()
                    fun normalizeContactName(value: String): String =
                        value.lowercase(Locale.ROOT)
                            .replace(Regex("[^\\\\p{L}\\\\p{N}]"), "")
                    val wanted = normalizeContactName(person)
                    if (wanted.isBlank()) "কাকে কল করব? Contacts-এ সেভ করা ব্যক্তির নাম বলো।"
                    else {
                        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                        val all = mutableListOf<Pair<String, String>>()
                        context.contentResolver.query(uri, arrayOf(
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER
                        ), null, null, null)?.use { rows ->
                            while (rows.moveToNext()) {
                                val displayName = rows.getString(0) ?: ""
                                val phoneNumber = rows.getString(1) ?: ""
                                if (displayName.isNotBlank() && phoneNumber.isNotBlank() &&
                                    all.none { it.second == phoneNumber }) all.add(displayName to phoneNumber)
                            }
                        }
                        val wantedTokens = person.lowercase(Locale.ROOT).split(Regex("\\\\s+"))
                            .filter { it.length >= 2 }
                        val found = all.filter { (displayName, _) ->
                            val candidate = normalizeContactName(displayName)
                            candidate.contains(wanted) || wanted.contains(candidate) ||
                                (wantedTokens.isNotEmpty() && wantedTokens.all {
                                    normalizeContactName(displayName).contains(normalizeContactName(it))
                                })
                        }
                        when {
                            found.isEmpty() -> "Contacts-এ ‘$person’ নামে কাউকে পাইনি। নামটি যেভাবে সেভ করা আছে সেভাবে বলো।"
                            found.size > 1 -> "একাধিক মিল পেয়েছি: ${found.take(3).joinToString { it.first }}। পুরো নামটি বলো।"
                            else -> {
                                val selected = found.first()
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${selected.second}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                "${selected.first}-এর নম্বর Dialer-এ দিয়েছি। নিশ্চিত হয়ে কল বোতাম চাপো।"
                            }
                        }
                    }
                }
            }
            command.contains("মেসেজ") || command.contains("sms") -> {
                val number = Regex("[+]?\\d{6,15}").find(command)?.value
                if (number == null) "SMS লেখার জন্য নম্বরসহ নির্দেশ দাও।"
                else {
                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "SMS লেখার স্ক্রিন খুলেছি। পাঠানোর আগে নিজে Send চাপবে।"
                }
            }
            command.contains("ক্যালেন্ডার") || command.contains("calendar") -> {
                context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "ক্যালেন্ডার খুলে দিয়েছি।"
            }
            else -> launchInstalledAppByVoiceName(context, command)
        }
    } catch (_: Exception) {
        "এই কাজটি ফোনে চালু করা যায়নি। প্রয়োজনীয় অ্যাপটি ইনস্টল আছে কি না দেখো।"
    }
}

@Composable
private fun BlackAiIntro(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(3800)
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
        Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("BLACK AI", color = Color.White, fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold, letterSpacing = 7.sp)
        Spacer(Modifier.height(10.dp))
        Text("YOUR PERSONAL AI ASSISTANT", color = Cyan,
            fontSize = 12.sp, letterSpacing = 3.sp)
        Spacer(Modifier.height(76.dp))
        IntroStyleOrb(modifier = Modifier.size(300.dp).graphicsLayer {
            scaleX = pulse
            scaleY = pulse
            rotationZ = rotation
            rotationX = 10f
            rotationY = -8f
        })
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
private fun IntroStyleOrb(modifier: Modifier = Modifier.size(250.dp)) {
    Box(
        modifier.shadow(30.dp, CircleShape)
            .background(
                Brush.sweepGradient(
                    listOf(Color(0xFFB8F5FF), Cyan, Violet, Color(0xFF263C9B), Color(0xFFB8F5FF))
                ),
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.fillMaxSize(0.74f).background(
                Brush.radialGradient(listOf(Color(0xFF172554), Color(0xFF080D20), Night)),
                CircleShape
            ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.fillMaxSize(0.56f).background(
                    Brush.radialGradient(listOf(Color(0xFF263C9B), Color(0xFF080D20))),
                    CircleShape
                )
            )
        }
    }
}

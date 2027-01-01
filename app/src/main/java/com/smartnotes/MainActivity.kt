package com.smartnotes

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CyberpunkTheme {
                val context = LocalContext.current
                val settingsManager = remember { SettingsManager(context) }
                val database = remember { NoteDatabase.getDatabase(context) }
                val noteDao = database.noteDao()
                val modelName by settingsManager.modelNameFlow.collectAsState(initial = "gemini-3.5-flash-lite")
                val apiKey by settingsManager.apiKeyFlow.collectAsState(initial = "")
                var currentScreen by rememberSaveable { mutableStateOf("home") }

                // One-time migration: rewrite legacy plaintext rows so the
                // Room type converters store them AES-GCM encrypted, then
                // VACUUM so old plaintext pages leave the database file.
                LaunchedEffect(Unit) {
                    val prefs = context.getSharedPreferences("smartnotes_migration", android.content.Context.MODE_PRIVATE)
                    if (!prefs.getBoolean("notes_encrypted_v1", false) ||
                        !prefs.getBoolean("wal_truncated_v1", false)) {
                        withContext(Dispatchers.IO) {
                            if (!prefs.getBoolean("notes_encrypted_v1", false)) {
                                noteDao.getAllNotes().first().forEach {
                                    noteDao.updateNote(it.copy(
                                        originalText = NoteCrypto.encrypt(NoteCrypto.decrypt(it.originalText)),
                                        aiResponse = NoteCrypto.encrypt(NoteCrypto.decrypt(it.aiResponse))))
                                }
                                try { database.openHelper.writableDatabase.execSQL("VACUUM") } catch (e: Exception) { }
                            }
                            // Truncate the WAL so legacy plaintext pages from
                            // before the encryption migration do not remain
                            // in note_database-wal.
                            try {
                                database.openHelper.writableDatabase
                                    .query("PRAGMA wal_checkpoint(TRUNCATE)")
                                    .use { it.moveToFirst() }
                            } catch (e: Exception) { }
                        }
                        prefs.edit()
                            .putBoolean("notes_encrypted_v1", true)
                            .putBoolean("wal_truncated_v1", true)
                            .apply()
                    }
                }

                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    if (currentScreen == "home") {
                        SmartNotesScreen(apiKey, modelName, noteDao, settingsManager) { currentScreen = "settings" }
                    } else {
                        BackHandler { currentScreen = "home" }
                        Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                            Button(onClick = { currentScreen = "home" }, modifier = Modifier.padding(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)) { Text("<- RETURN", color = Color.Green, fontFamily = FontFamily.Monospace) }
                            SettingsScreen(noteDao)
                        }
                    }
                }
            }
        }
    }
}

suspend fun fetchAiResponse(prompt: String, apiKey: String, modelName: String): String = withContext(Dispatchers.IO) {
    val client = OkHttpClient.Builder().connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS).readTimeout(60, java.util.concurrent.TimeUnit.SECONDS).build()
    // Provider comes from the key prefix alone, never the model name,
    // so a Groq/OpenAI key can never be sent to Google (or vice versa).
    val provider = providerForApiKey(apiKey)
    if (provider == AiProvider.UNKNOWN) {
        return@withContext "ERROR: Unrecognized API key format. Use a Google AI Studio (AIza…), Groq (gsk_…), or OpenAI (sk-…) key."
    }
    val effectiveModel = modelForProvider(provider, modelName)
    val isGoogle = provider == AiProvider.GOOGLE

    val url = when (provider) {
        AiProvider.GOOGLE -> "https://generativelanguage.googleapis.com/v1beta/models/$effectiveModel:generateContent?key=$apiKey"
        AiProvider.GROQ -> "https://api.groq.com/openai/v1/chat/completions"
        else -> "https://api.openai.com/v1/chat/completions"
    }

    val jsonBody = if (isGoogle) {
        JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
    } else {
        JSONObject().put("model", effectiveModel).put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
    }

    val requestBuilder = Request.Builder().url(url).post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
    if (!isGoogle) requestBuilder.addHeader("Authorization", "Bearer $apiKey")

    try {
        val response = client.newCall(requestBuilder.build()).execute()
        val responseData = response.body?.string() ?: return@withContext "ERROR: Empty response"
        if (!response.isSuccessful) return@withContext "ERROR: Code ${response.code}\n$responseData"

        val json = JSONObject(responseData)
        if (isGoogle) {
            return@withContext json.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
        } else {
            return@withContext json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        }
    } catch (e: Exception) { return@withContext "NETWORK ERROR: ${e.message}" }
}

fun formatMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        val boldRegex = "\\*\\*(.*?)\\*\\*".toRegex()
        var lastIndex = 0
        boldRegex.findAll(text).forEach { matchResult ->
            append(text.substring(lastIndex, matchResult.range.first))
            withStyle(style = SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) { append(matchResult.groupValues[1]) }
            lastIndex = matchResult.range.last + 1
        }
        append(text.substring(lastIndex))
    }
}

@Composable
fun CyberpunkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(background = Color.Black, surface = Color(0xFF111111), primary = Color.Green, onPrimary = Color.Black, secondary = Color(0xFF00FFCC), tertiary = Color(0xFFFF00FF)),
        typography = Typography(bodyMedium = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, color = Color.Green), bodyLarge = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, color = Color.Green), headlineMedium = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, color = Color.Green)),
        content = content
    )
}

@Composable
fun SmartNotesScreen(apiKey: String, modelName: String, noteDao: NoteDao, settingsManager: SettingsManager, onOpenSettings: () -> Unit) {
    var note by rememberSaveable { mutableStateOf("") }
    var aiResponse by rememberSaveable { mutableStateOf("> AI Assistant standing by...") }
    var editingNoteId by rememberSaveable { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val savedNotes by noteDao.getAllNotes().map { notes -> notes.map { it.copy(originalText = NoteCrypto.decrypt(it.originalText), aiResponse = NoteCrypto.decrypt(it.aiResponse)) } }.collectAsState(initial = emptyList())
    val scrollState = rememberScrollState()


    val speechRecognizerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == ComponentActivity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.get(0) ?: ""
            note = if (note.isEmpty()) spokenText else "$note $spokenText"
        }
    }

    Column(modifier = Modifier.padding(16.dp).fillMaxSize().verticalScroll(scrollState)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("> SMART_NOTES_v2", style = MaterialTheme.typography.headlineMedium)
            Button(onClick = onOpenSettings, colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)) { Text("CONFIG", color = Color.Green, fontFamily = FontFamily.Monospace) }
        }
        
        Spacer(modifier = Modifier.height(16.dp))

        if (apiKey.isBlank()) {
            Box(modifier = Modifier.fillMaxWidth().background(Color(0xFF111111)).border(1.dp, Color.Yellow).padding(12.dp)) {
                Text("> NOTES WORK WITHOUT A KEY. Add your own API key in CONFIG only if you want the AI features.", color = Color.Yellow, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("INPUT DATA STREAM / QUERY...", color = Color.Green) },
            modifier = Modifier.fillMaxWidth().height(120.dp).shadow(10.dp, spotColor = Color.Green).border(1.dp, Color.Green, RoundedCornerShape(4.dp)),
            textStyle = androidx.compose.ui.text.TextStyle(color = Color.Green, fontFamily = FontFamily.Monospace),
            colors = TextFieldDefaults.colors(focusedContainerColor = Color(0xFF0A0A0A), unfocusedContainerColor = Color(0xFF0A0A0A), focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                try {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault()) }
                    // Do not pre-check with resolveActivity(): since
                    // Android 11 package visibility hides recognizers not
                    // declared in <queries>. Launch directly and let the
                    // ActivityNotFoundException catch below handle devices
                    // with no recognizer, preserving typed text.
                    speechRecognizerLauncher.launch(intent)
                } catch (e: ActivityNotFoundException) {
                    aiResponse = "> VOICE CAPTURE UNAVAILABLE: no speech recognizer is installed on this device. Your typed text is safe — keep typing instead."
                }
            },
            modifier = Modifier.fillMaxWidth().shadow(15.dp, spotColor = Color(0xFFFF00FF)),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF00FF))
        ) {
            Icon(Icons.Filled.Mic, contentDescription = "Voice", tint = Color.Black)
            Spacer(modifier = Modifier.width(8.dp))
            Text("INITIALIZE VOICE CAPTURE", color = Color.Black, fontFamily = FontFamily.Monospace)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            OutlinedButton(onClick = { if (apiKey.isBlank()) aiResponse = "> AI NEEDS YOUR OWN API KEY: add one in CONFIG. Notes, voice capture, save, export and backup work without it." else scope.launch { aiResponse = fetchAiResponse("Organize this:\n$note", apiKey, modelName) } }, border = BorderStroke(1.dp, Color.Green), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Green)) { Text("ORGANIZE", fontFamily = FontFamily.Monospace) }
            OutlinedButton(onClick = { if (apiKey.isBlank()) aiResponse = "> AI NEEDS YOUR OWN API KEY: add one in CONFIG. Notes, voice capture, save, export and backup work without it." else scope.launch { aiResponse = fetchAiResponse("Extract To-Dos:\n$note", apiKey, modelName) } }, border = BorderStroke(1.dp, Color.Green), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Green)) { Text("EXTRACT", fontFamily = FontFamily.Monospace) }
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        OutlinedButton(onClick = {
            if (apiKey.isBlank()) {
                aiResponse = "> AI NEEDS YOUR OWN API KEY: add one in CONFIG. Notes, voice capture, save, export and backup work without it."
            } else scope.launch {
                val archive = savedNotes.take(20).joinToString("\n\n---\n\n") { "Note: ${it.originalText}\nAI: ${it.aiResponse}" }.take(12000)
                val prompt = if (archive.isBlank()) {
                    "Act as an AI assistant. The user has no saved notes yet. Answer this query:\n$note"
                } else {
                    "Act as an AI assistant. Answer the query using the user's saved notes below where relevant, and say so if they do not cover it.\n\nSAVED NOTES:\n$archive\n\nQUERY:\n$note"
                }
                aiResponse = fetchAiResponse(prompt, apiKey, modelName)
            }
        }, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color.Green), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Green)) { 
            Icon(Icons.Filled.Search, contentDescription = "Query", tint = Color.Green)
            Spacer(modifier = Modifier.width(8.dp))
            Text("QUERY AI ARCHIVES", fontFamily = FontFamily.Monospace) 
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(modifier = Modifier.fillMaxWidth().background(Color(0xFF050505)).border(1.dp, Color(0xFF00FFCC)).padding(16.dp)) { Text(formatMarkdown(aiResponse), color = Color(0xFF00FFCC), fontFamily = FontFamily.Monospace) }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Button(onClick = { scope.launch { if (note.isNotBlank()) {
            if (editingNoteId != 0) noteDao.updateNote(Note(id = editingNoteId, originalText = NoteCrypto.encrypt(note), aiResponse = NoteCrypto.encrypt(aiResponse)))
            else noteDao.insertNote(Note(originalText = NoteCrypto.encrypt(note), aiResponse = NoteCrypto.encrypt(aiResponse)))
            note = ""; editingNoteId = 0; aiResponse = "> SAVED. Note text is AES-GCM encrypted on this device."
        } } }, modifier = Modifier.fillMaxWidth().shadow(10.dp, spotColor = Color(0xFF00FFCC)), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00FFCC))) { Text(if (editingNoteId != 0) "ENCRYPT & UPDATE NOTE" else "ENCRYPT & SAVE NOTE", color = Color.Black, fontFamily = FontFamily.Monospace) }

        Spacer(modifier = Modifier.height(24.dp))
        
        Text("> SAVED_NOTES (ENCRYPTED)", style = MaterialTheme.typography.headlineSmall, color = Color.Green)
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = {
            var exportText = "SMART NOTES EXPORT\n========================\n\n"
            savedNotes.forEach { savedNote -> exportText += "Original: ${savedNote.originalText}\nAI: ${savedNote.aiResponse}\n\n" }
            val sendIntent = Intent().apply { action = Intent.ACTION_SEND; putExtra(Intent.EXTRA_TEXT, exportText); type = "text/plain" }
            context.startActivity(Intent.createChooser(sendIntent, "Export notes to..."))
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)) {
            Icon(Icons.Filled.Share, contentDescription = "Export", tint = Color.Green)
            Spacer(modifier = Modifier.width(8.dp))
            Text("EXPORT NOTES", color = Color.Green, fontFamily = FontFamily.Monospace, maxLines = 1)
        }
        Spacer(modifier = Modifier.height(8.dp))
        savedNotes.forEach { savedNote ->
            NoteCard(savedNote,
                onEdit = { note = savedNote.originalText; aiResponse = savedNote.aiResponse; editingNoteId = savedNote.id },
                onDelete = { scope.launch { noteDao.deleteNoteById(savedNote.id) } })
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun NoteCard(savedNote: Note, onEdit: () -> Unit = {}, onDelete: () -> Unit = {}) {
    var expanded by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).border(1.dp, Color.DarkGray, RoundedCornerShape(4.dp)).clickable { expanded = !expanded }.animateContentSize(), colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0A0A))) {
        Column(modifier = Modifier.padding(16.dp)) {
            val dateString = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(savedNote.timestamp))
            Text("[$dateString]", color = Color.Gray, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
            Spacer(modifier = Modifier.height(4.dp))
            Text(savedNote.originalText, color = Color.White, fontFamily = FontFamily.Monospace, maxLines = if (expanded) Int.MAX_VALUE else 1)
            Spacer(modifier = Modifier.height(4.dp))
            if (expanded) { Text(formatMarkdown(savedNote.aiResponse), color = Color(0xFF00FFCC), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) } 
            else { Text("> TAP TO EXPAND DATABLOCK...", color = Color(0xFF00FFCC), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onEdit, border = BorderStroke(1.dp, Color.Green), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Green)) { Text("EDIT", fontFamily = FontFamily.Monospace) }
                    OutlinedButton(onClick = onDelete, border = BorderStroke(1.dp, Color.Red), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red)) { Text("DELETE", fontFamily = FontFamily.Monospace) }
                }
            }
        }
    }
}

package com.smartnotes

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Real Markdown backup of every saved note (decrypted for the user's own file). */
fun buildNotesBackup(notes: List<Note>): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    val sb = StringBuilder()
    sb.append("=== SMART NOTES BACKUP ===\n")
    sb.append("Exported: ").append(fmt.format(Date())).append("\n")
    sb.append("Notes: ").append(notes.size).append("\n\n")
    if (notes.isEmpty()) sb.append("(No saved notes yet.)\n")
    notes.forEach { note ->
        sb.append("## ").append(fmt.format(Date(note.timestamp))).append("\n\n")
        sb.append(note.originalText).append("\n\n")
        if (note.aiResponse.isNotBlank()) {
            sb.append("AI response:\n").append(note.aiResponse).append("\n\n")
        }
        sb.append("---\n\n")
    }
    return sb.toString()
}

@Composable
fun BackupVaultButton(allNotesText: String, noteCount: Int) {
    val context = LocalContext.current
    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri == null) {
            Toast.makeText(context, "Backup cancelled — no file written.", Toast.LENGTH_LONG).show()
        } else {
            try {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Could not open the chosen file")
                stream.use { it.write(allNotesText.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(context, "Backup saved: $noteCount note(s) written.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Backup failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
    Button(onClick = { fileLauncher.launch("SmartNotes_Backup.md") }) {
        Text("💾 BACKUP")
    }
}

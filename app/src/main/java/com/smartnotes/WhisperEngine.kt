package com.smartnotes

import android.content.Context
import java.io.File
import java.io.FileOutputStream

class WhisperEngine(private val context: Context) {
    
    init {
        System.loadLibrary("whisper_jni")
    }

    fun initializeBrain() {
        // The ggml model is not bundled in the F-Droid build (it is a large
        // binary asset, not source). Never crash on startup when it is
        // absent; offline transcription simply stays unavailable until a
        // model is provided.
        val brainFile = File(context.filesDir, "ggml-tiny.en.bin")
        if (!brainFile.exists()) {
            try {
                context.assets.open("ggml-tiny.en.bin").use { input ->
                    FileOutputStream(brainFile).use { output ->
                        input.copyTo(output)
                    }
                }
            } catch (e: Exception) {
                // No bundled model: leave brainFile absent.
            }
        }
    }

    external fun transcribeOffline(audioData: ByteArray): String
}

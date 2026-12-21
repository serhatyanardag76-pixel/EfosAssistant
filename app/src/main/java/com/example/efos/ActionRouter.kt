package com.example.efos

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import java.util.Locale

class ActionRouter(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("tr", "TR")
                ttsReady = true
            }
        }
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        if (ttsReady) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "efos_reply")
        }
    }

    fun execute(command: EfosCommand) {
        speak(command.reply)

        when (command.action) {
            "open_app" -> openApp(command.target)
            "call_number" -> dialOrCall(command.target)
        }
    }

    private fun openApp(packageName: String) {
        if (packageName.isBlank()) return
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            speak("Bu uygulama telefonda bulunamadı.")
        }
    }

    private fun dialOrCall(number: String) {
        val clean = number.filter { it.isDigit() || it == '+' }
        if (clean.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }
}

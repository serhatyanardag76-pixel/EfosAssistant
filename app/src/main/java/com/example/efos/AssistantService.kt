package com.example.efos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AssistantService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private lateinit var router: ActionRouter
    private lateinit var gemini: GeminiClient
    private var isListening = false

    override fun onCreate() {
        super.onCreate()
        router = ActionRouter(this)
        val prefs = getSharedPreferences("efos_prefs", MODE_PRIVATE)
val savedKey = prefs.getString("gemini_api_key", "") ?: ""
gemini = GeminiClient(savedKey)
        createChannel()
        startForeground(101, buildNotification("Efoş hazır, dinliyor..."))
        startListeningLoop()
    }

    private fun startListeningLoop() {
        if (isListening) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return

        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    isListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val heard = matches?.firstOrNull().orEmpty()
                    handleHeardText(heard)
                    scheduleNextListen(1200L)
                }

                override fun onError(error: Int) {
                    isListening = false
                    scheduleNextListen(2000L)
                }

                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        isListening = true
        recognizer?.startListening(intent)
    }

    private fun handleHeardText(text: String) {
        val lower = text.lowercase()
        if (!lower.contains("efoş") && !lower.contains("efos")) return

        val commandText = text.replace(Regex("(?i)\\befo[şs]\\b"), "").trim()
        val query = if (commandText.isBlank()) "Merhaba Efoş" else commandText

        serviceScope.launch {
            val cmd = gemini.ask(query)
            router.execute(cmd)
        }
    }

    private fun scheduleNextListen(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ startListeningLoop() }, delayMs)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "efos_channel",
                "Efoş Asistan",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(content: String): Notification {
        return NotificationCompat.Builder(this, "efos_channel")
            .setContentTitle("Efoş")
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        router.shutdown()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

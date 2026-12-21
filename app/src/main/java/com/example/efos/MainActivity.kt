package com.example.efos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var keyInput: EditText

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        startEfosService()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("efos_prefs", MODE_PRIVATE)

        keyInput = EditText(this).apply {
            hint = ""
            setText(prefs.getString("gemini_api_key", "") ?: "")
        }

        val saveBtn = Button(this).apply {
            text = "Anahtarı Kaydet"
            setOnClickListener {
                prefs.edit().putString("gemini_api_key", keyInput.text.toString().trim()).apply()
                statusText.text = "API anahtarı kaydedildi."
            }
        }

        statusText = TextView(this).apply {
            text = "Efoş hazır. Anahtarı kaydedip başlat."
            textSize = 18f
        }

        val startBtn = Button(this).apply {
            text = "Efoş'u Başlat"
            setOnClickListener { requestPermissionsAndStart() }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(keyInput)
            addView(saveBtn)
            addView(statusText)
            addView(startBtn)
        }

        setContentView(root)
    }

    private fun requestPermissionsAndStart() {
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            startEfosService()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun startEfosService() {
        val intent = Intent(this, AssistantService::class.java)
        ContextCompat.startForegroundService(this, intent)
        statusText.text = "Efoş arka planda çalışıyor. 'Efoş ...' diye seslen."
    }
}

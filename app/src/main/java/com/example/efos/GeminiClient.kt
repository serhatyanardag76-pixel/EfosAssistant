package com.example.efos

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class EfosCommand(
    val action: String,
    val target: String,
    val reply: String
)

class GeminiClient(private val apiKey: String) {

    suspend fun ask(userText: String): EfosCommand = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext EfosCommand("reply_only", "", "API anahtarı tanımlı değil.")
        }

        val url = URL(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            doOutput = true
            connectTimeout = 15000
            readTimeout = 20000
        }

        val systemPrompt = """
            Senin adın Efoş. Kısa, doğal ve Türkçe konuşan bir kişisel Android asistanısın.
            Kullanıcının sözüne göre YALNIZCA tek bir JSON nesnesi döndür, başka metin yazma:
            {"action":"open_app|call_number|reply_only","target":"paket_adi_veya_numara","reply":"kisa yanit"}
            Uygulama açma örnekleri: whatsapp -> com.whatsapp, youtube -> com.google.android.youtube.
            Arama için yalnızca telefon numarası varsa call_number kullan; yoksa reply_only ile bilgi ver.
        """.trimIndent()

        val body = JSONObject().apply {
            put("system_instruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            })
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", userText)))
            ))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
            })
        }

        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(body.toString())
            writer.flush()
        }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val raw = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        conn.disconnect()

        if (code !in 200..299) {
            return@withContext EfosCommand("reply_only", "", "Bağlantı hatası oluştu.")
        }

        return@withContext parseCommand(raw)
    }

    private fun parseCommand(rawJson: String): EfosCommand {
        return try {
            val root = JSONObject(rawJson)
            val text = root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text", "")
                .orEmpty()

            val cmd = JSONObject(text)
            EfosCommand(
                action = cmd.optString("action", "reply_only"),
                target = cmd.optString("target", ""),
                reply = cmd.optString("reply", "Tamam.")
            )
        } catch (_: Exception) {
            EfosCommand("reply_only", "", "Komutu anlayamadım.")
        }
    }
}

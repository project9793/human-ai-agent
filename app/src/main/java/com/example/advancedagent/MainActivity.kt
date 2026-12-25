package com.example.advancedagent

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {
    companion object {
        // Default is the emulator address. On a physical phone set your PC's LAN IP
        // in the Server URL field of the app (saved on the device).
        private const val DEFAULT_BASE_URL = "http://10.0.2.2:8000/"
        private const val PREFS_NAME = "human_ai_prefs"
        private const val KEY_BASE_URL = "base_url"
        private const val AUDIO_PERMISSION = 501
    }

    private lateinit var chatText: TextView
    private lateinit var inputText: EditText
    private lateinit var statusText: TextView
    private lateinit var chatScroll: ScrollView
    private lateinit var serverUrlInput: EditText
    private var baseUrl: String = DEFAULT_BASE_URL
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        chatText = findViewById(R.id.chatText)
        inputText = findViewById(R.id.inputText)
        statusText = findViewById(R.id.statusText)
        chatScroll = findViewById(R.id.chatScroll)
        serverUrlInput = findViewById(R.id.serverUrlInput)
        tts = TextToSpeech(this, this)

        baseUrl = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL
        serverUrlInput.setText(baseUrl)
        findViewById<Button>(R.id.saveUrlButton).setOnClickListener { saveBaseUrl() }

        findViewById<Button>(R.id.sendButton).setOnClickListener {
            val message = inputText.text.toString().trim()
            if (message.isNotEmpty()) sendMessage(message)
        }
        findViewById<Button>(R.id.voiceButton).setOnClickListener { requestMic() }
        findViewById<Button>(R.id.stopButton).setOnClickListener { tts?.stop() }

        auth.signInAnonymously()
            .addOnSuccessListener { statusText.text = "Gemini Agent • Firebase connected" }
            .addOnFailureListener { statusText.text = "Firebase login unavailable" }
    }

    private fun sendMessage(message: String) {
        append("\n\nआप: $message")
        inputText.text.clear()
        statusText.text = "AI सोच रहा है..."
        lifecycleScope.launch {
            try {
                val answer = withContext(Dispatchers.IO) { requestGemini(message) }
                append("\n\nAI: $answer")
                speak(answer)
                saveMessage("user", message)
                saveMessage("assistant", answer)
                statusText.text = "Gemini Agent • Ready"
            } catch (e: Exception) {
                append("\n\nत्रुटि: ${e.message ?: "Backend से संपर्क नहीं हुआ"}")
                statusText.text = "Connection error"
            }
        }
    }

    private fun requestGemini(message: String): String {
        val conn = (URL(baseUrl + "chat").openConnection() as HttpURLConnection)
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 20000
            conn.readTimeout = 60000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            val body = JSONObject().put("message", message).put("language", "auto").toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val response = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) throw IllegalStateException("HTTP $code: $response")
            return JSONObject(response).optString("reply", "जवाब नहीं मिला")
        } finally {
            conn.disconnect()
        }
    }

    private fun saveBaseUrl() {
        var url = serverUrlInput.text.toString().trim()
        if (url.isEmpty()) url = DEFAULT_BASE_URL
        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "http://$url"
        if (!url.endsWith("/")) url = "$url/"
        baseUrl = url
        serverUrlInput.setText(url)
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
            .putString(KEY_BASE_URL, url).apply()
        Toast.makeText(this, "Server URL saved", Toast.LENGTH_SHORT).show()
        statusText.text = "Server: $url"
    }

    private fun saveMessage(role: String, text: String) {
        val uid = auth.currentUser?.uid ?: return
        val data = hashMapOf("role" to role, "text" to text,
            "createdAt" to FieldValue.serverTimestamp())
        db.collection("users").document(uid).collection("messages").add(data)
    }

    private fun append(value: String) {
        chatText.append(value)
        chatScroll.post { chatScroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun requestMic() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), AUDIO_PERMISSION)
        } else startListening()
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Speech Recognition उपलब्ध नहीं है", Toast.LENGTH_LONG).show()
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { statusText.text = "सुन रहा हूँ..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { statusText.text = "आवाज़ समझ रहा हूँ..." }
            override fun onError(error: Int) { statusText.text = "Voice error: $error" }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) sendMessage(spoken)
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        }
        recognizer?.startListening(intent)
    }

    private fun speak(text: String) {
        if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "agent_reply")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            tts?.language = Locale("hi", "IN")
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == AUDIO_PERMISSION &&
            grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startListening()
    }

    override fun onDestroy() {
        recognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

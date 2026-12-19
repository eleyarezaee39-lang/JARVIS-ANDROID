package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var statusText: TextView
    private lateinit var answerText: TextView
    private lateinit var listenButton: Button
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        answerText = findViewById(R.id.answerText)
        listenButton = findViewById(R.id.listenButton)
        textToSpeech = TextToSpeech(this, this)

        listenButton.setOnClickListener { checkPermissionAndListen() }
    }

    private fun checkPermissionAndListen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO
            )
            return
        }
        startListening()
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showReply("تشخیص گفتار روی این دستگاه در دسترس نیست.")
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    statusText.text = "دارم گوش می‌دم..."
                }
                override fun onBeginningOfSpeech() { }
                override fun onRmsChanged(rmsdB: Float) { }
                override fun onBufferReceived(buffer: ByteArray?) { }
                override fun onEndOfSpeech() { statusText.text = "در حال پردازش..." }
                override fun onError(error: Int) {
                    statusText.text = "شنیدن انجام نشد؛ دوباره تلاش کن."
                    listenButton.isEnabled = true
                }
                override fun onResults(results: Bundle?) {
                    val spokenText = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (spokenText.isNullOrBlank()) {
                        showReply("متوجه نشدم. لطفاً دوباره بگو.")
                    } else {
                        answerText.text = "تو گفتی: $spokenText"
                        showReply(routeCommand(spokenText))
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) { }
                override fun onEvent(eventType: Int, params: Bundle?) { }
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "با JARVIS صحبت کن")
            }
            listenButton.isEnabled = false
            recognizer.startListening(intent)
        }
    }

    private fun routeCommand(text: String): String {
        val normalized = text.lowercase(Locale.ROOT)
        return when {
            "سلام" in normalized -> "سلام رفیق! من آماده‌ام. چه کاری برات انجام بدم؟"
            "اسمت" in normalized || "کی هستی" in normalized ->
                "من جارویس هستم؛ دستیار هوشمند فارسی تو."
            "ساعت" in normalized -> "برای اعلام ساعت دقیق، در نسخه بعدی قابلیت زمان را اضافه می‌کنیم."
            "کمک" in normalized -> "فعلاً می‌تونی سلام کنی یا درباره من بپرسی. قابلیت‌های بیشتری در راهه."
            else -> "صدات رو شنیدم. هنوز این دستور رو یاد نگرفتم، اما به‌زودی هوشمندتر می‌شم."
        }
    }

    private fun showReply(message: String) {
        statusText.text = "JARVIS آماده است"
        answerText.text = message
        listenButton.isEnabled = true
        if (ttsReady) textToSpeech?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) textToSpeech?.language = Locale("fa", "IR")
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_AUDIO && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startListening()
        } else if (requestCode == REQUEST_AUDIO) {
            statusText.text = "برای گفتگو باید اجازه میکروفون بدی."
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }

    companion object { private const val REQUEST_AUDIO = 1001 }
}

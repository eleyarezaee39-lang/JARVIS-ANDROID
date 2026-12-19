package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var statusText: TextView
    private lateinit var answerText: TextView
    private lateinit var listenButton: Button
    private lateinit var subtitleText: TextView
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusText = findViewById(R.id.statusText)
        answerText = findViewById(R.id.answerText)
        listenButton = findViewById(R.id.listenButton)
        subtitleText = findViewById(R.id.subtitleText)
        textToSpeech = TextToSpeech(this, this)
        listenButton.setOnClickListener { checkPermissionAndListen() }
    }

    private fun checkPermissionAndListen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_AUDIO)
            return
        }
        startListening()
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            reply("سرویس تشخیص گفتار روی این دستگاه در دسترس نیست.")
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { statusText.text = "در حال گوش دادن..." }
                override fun onBeginningOfSpeech() { statusText.text = "صدات رو دریافت می‌کنم" }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { statusText.text = "در حال تحلیل فرمان..." }
                override fun onError(error: Int) {
                    statusText.text = "ارتباط صوتی قطع شد؛ دوباره تلاش کن."
                    listenButton.isEnabled = true
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (spoken.isNullOrBlank()) reply("متوجه نشدم. دوباره بگو.")
                    else {
                        subtitleText.text = "فرمان تو: $spoken"
                        handleCommand(spoken)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "فرمانت را بگو")
            }
            listenButton.isEnabled = false
            recognizer.startListening(intent)
        }
    }

    private fun handleCommand(raw: String) {
        val text = raw.lowercase(Locale("fa", "IR")).trim()
        when {
            text.contains("سلام") -> reply("سلام! سیستم جارویس آنلاین است. چه کاری انجام بدم؟")
            text.contains("اسمت") || text.contains("کی هستی") -> reply("من جارویس هستم؛ دستیار هوشمند فارسی تو.")
            text.contains("ساعت") || text.contains("تاریخ") -> {
                val now = SimpleDateFormat("EEEE d MMMM، ساعت HH:mm", Locale("fa", "IR")).format(Date())
                reply("الان $now است.")
            }
            text.contains("باتری") -> {
                val battery = getSystemService(BATTERY_SERVICE) as BatteryManager
                val level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                reply("شارژ باتری $level درصد است.")
            }
            text.contains("وای فای") || text.contains("وای‌فای") -> openSettings("تنظیمات وای‌فای", Intent(android.provider.Settings.ACTION_WIFI_SETTINGS))
            text.contains("بلوتوث") -> openSettings("تنظیمات بلوتوث", Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
            text.contains("تنظیمات") -> openSettings("تنظیمات گوشی", Intent(android.provider.Settings.ACTION_SETTINGS))
            text.contains("دوربین") -> openSettings("دوربین", Intent("android.media.action.IMAGE_CAPTURE"))
            text.startsWith("جستجو ") || text.startsWith("بگرد ") -> {
                val query = raw.substringAfter(' ').trim()
                if (query.isBlank()) reply("عبارت جستجو را هم بگو.")
                else {
                    val url = "https://www.google.com/search?q=" + Uri.encode(query)
                    openSettings("جستجوی اینترنتی", Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
            text.contains("مرورگر") || text.contains("اینترنت") -> openSettings("مرورگر اینترنت", Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")))
            text.contains("کمک") || text.contains("چه کار") -> reply("می‌تونم ساعت و تاریخ و شارژ باتری رو بگم، جستجوی اینترنتی انجام بدم و تنظیمات وای‌فای، بلوتوث و گوشی رو باز کنم. قابلیت‌های هوشمندتر در حال توسعه‌اند.")
            else -> reply("فرمانت رو شنیدم، اما هنوز برای انجامش مهارت لازم رو ندارم. می‌تونی بگی: تنظیمات رو باز کن، وای‌فای، بلوتوث، دوربین، جستجو یا شارژ باتری.")
        }
    }

    private fun openSettings(label: String, intent: Intent) {
        try {
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
                reply("$label رو باز کردم.")
            } else reply("برنامه یا صفحه $label روی گوشی پیدا نشد.")
        } catch (_: Exception) {
            reply("نتونستم $label رو باز کنم.")
        }
    }

    private fun reply(message: String) {
        statusText.text = "JARVIS آماده است"
        answerText.text = message
        listenButton.isEnabled = true
        if (ttsReady) textToSpeech?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            val result = textToSpeech?.setLanguage(Locale("fa", "IR"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                subtitleText.text = "برای صدای فارسی، موتور گفتار فارسی گوشی را فعال کن."
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_AUDIO && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startListening()
        else if (requestCode == REQUEST_AUDIO) reply("برای گفتگو باید اجازه میکروفون بدی.")
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }

    companion object { private const val REQUEST_AUDIO = 1001 }
}
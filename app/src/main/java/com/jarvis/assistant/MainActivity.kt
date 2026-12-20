package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.provider.OpenableColumns
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import kotlin.concurrent.thread

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var statusText: TextView
    private lateinit var answerText: TextView
    private lateinit var listenButton: Button
    private lateinit var modelButton: Button
    private lateinit var modelText: TextView
    private lateinit var messageInput: EditText
    private lateinit var sendButton: Button
    private lateinit var subtitleText: TextView
    private lateinit var avatarText: TextView
    private lateinit var settingsButton: Button
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var localEngine: LocalLlamaEngine? = null
    private var modelReady = false
    private var speechLanguageTag = "fa-IR"
    private var aiBusy = false
    private val conversation = ArrayList<Pair<String, String>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusText = findViewById(R.id.statusText)
        answerText = findViewById(R.id.answerText)
        listenButton = findViewById(R.id.listenButton)
        modelButton = findViewById(R.id.modelButton)
        modelText = findViewById(R.id.modelText)
        subtitleText = findViewById(R.id.subtitleText)
        avatarText = findViewById(R.id.avatarText)
        settingsButton = findViewById(R.id.settingsButton)
        restoreAvatar()
        messageInput = findViewById(R.id.messageInput)
        sendButton = findViewById(R.id.sendButton)
        textToSpeech = TextToSpeech(this, this)

        try {
            localEngine = LocalLlamaEngine()
            statusText.text = "موتور هوش مصنوعی آماده است"
        } catch (e: UnsatisfiedLinkError) {
            statusText.text = "موتور محلی در این نسخه در دسترس نیست"
            answerText.text = "کتابخانه پردازش محلی بارگذاری نشد. نسخه بعدی Build را بررسی کن."
        } catch (e: Exception) {
            statusText.text = "راه‌اندازی موتور ناموفق بود"
        }

        settingsButton.setOnClickListener { showJarvisSettings() }
        listenButton.setOnClickListener { checkPermissionAndListen() }
        sendButton.setOnClickListener {
            val message = messageInput.text.toString().trim()
            if (message.isNotEmpty()) {
                messageInput.text.clear()
                subtitleText.text = "پیام متنی دریافت شد"
                handleCommand(message)
            }
        }
        modelButton.setOnClickListener { chooseLocalModel() }
        refreshModelStatus()
    }


    private fun restoreAvatar() {
        val prefs = getSharedPreferences("jarvis_settings", MODE_PRIVATE)
        val female = prefs.getBoolean("female_avatar", false)
        avatarText.text = if (female) "👩🏻‍🚀" else "👨🏻‍🚀"
        speechLanguageTag = prefs.getString("speech_language_tag", "fa-IR") ?: "fa-IR"
        restoreConversation()
    }

    private fun restoreConversation() {
        conversation.clear()
        val raw = getSharedPreferences("jarvis_settings", MODE_PRIVATE).getString("conversation_history", "[]") ?: "[]"
        try {
            val saved = JSONArray(raw)
            for (i in 0 until minOf(saved.length(), 8)) {
                val item = saved.optJSONObject(i) ?: continue
                conversation.add(item.optString("q") to item.optString("a"))
            }
        } catch (_: Exception) {
            conversation.clear()
        }
    }

    private fun saveConversation() {
        val saved = JSONArray()
        conversation.takeLast(8).forEach { (question, answer) ->
            saved.put(JSONObject().put("q", question).put("a", answer))
        }
        getSharedPreferences("jarvis_settings", MODE_PRIVATE).edit()
            .putString("conversation_history", saved.toString()).apply()
    }

    private fun showJarvisSettings() {
        val items = arrayOf("انتخاب آواتار زن یا مرد", "انتخاب زبان گفتار", "سرعت گفتار", "پاک‌کردن حافظه گفتگو", "توقف فوری صدا")
        AlertDialog.Builder(this).setTitle("تنظیمات JARVIS").setItems(items) { _, index ->
            when (index) {
                0 -> AlertDialog.Builder(this).setTitle("انتخاب ظاهر دستیار")
                    .setSingleChoiceItems(arrayOf("مرد", "زن"), if (avatarText.text.toString().contains("👩")) 1 else 0) { dialog, choice ->
                        val female = choice == 1
                        getSharedPreferences("jarvis_settings", MODE_PRIVATE).edit().putBoolean("female_avatar", female).apply()
                        avatarText.text = if (female) "👩🏻‍🚀" else "👨🏻‍🚀"
                        dialog.dismiss()
                    }.setNegativeButton("بستن", null).show()
                1 -> {
                    val languages = arrayOf(
                        "فارسی" to "fa-IR", "English" to "en-US", "العربية" to "ar-SA",
                        "Türkçe" to "tr-TR", "Deutsch" to "de-DE", "Français" to "fr-FR",
                        "Español" to "es-ES", "Русский" to "ru-RU", "中文" to "zh-CN",
                        "हिन्दी" to "hi-IN"
                    )
                    val selected = languages.indexOfFirst { it.second == speechLanguageTag }.coerceAtLeast(0)
                    AlertDialog.Builder(this).setTitle("زبان گفتار")
                        .setSingleChoiceItems(languages.map { it.first }.toTypedArray(), selected) { dialog, choice ->
                            speechLanguageTag = languages[choice].second
                            getSharedPreferences("jarvis_settings", MODE_PRIVATE).edit()
                                .putString("speech_language_tag", speechLanguageTag).apply()
                            applySpeechPreferences()
                            subtitleText.text = "زبان انتخاب شد؛ پشتیبانی نهایی به موتور گفتار گوشی بستگی دارد."
                            dialog.dismiss()
                        }.setNegativeButton("لغو", null).show()
                }
                2 -> AlertDialog.Builder(this).setTitle("سرعت گفتار")
                    .setItems(arrayOf("آهسته", "عادی", "سریع")) { _, choice ->
                        val rate = when (choice) { 0 -> 0.85f; 2 -> 1.2f; else -> 1.0f }
                        textToSpeech?.setSpeechRate(rate)
                        getSharedPreferences("jarvis_settings", MODE_PRIVATE).edit().putFloat("speech_rate", rate).apply()
                    }.setNegativeButton("لغو", null).show()
                3 -> AlertDialog.Builder(this).setMessage("تاریخچه گفتگوی فعلی پاک شود؟")
                    .setPositiveButton("پاک کن") { _, _ ->
                        conversation.clear()
                        saveConversation()
                        answerText.text = "حافظه گفتگوی فعلی پاک شد."
                    }
                    .setNegativeButton("لغو", null).show()
                4 -> { speechRecognizer?.cancel(); textToSpeech?.stop(); statusText.text = "⏹  صوت متوقف شد" }
            }
        }.setNegativeButton("بستن", null).show()
    }

    private fun chooseLocalModel() {
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        try {
            startActivityForResult(picker, REQUEST_MODEL)
        } catch (_: Exception) {
            reply("انتخاب‌گر فایل روی این گوشی در دسترس نیست.")
        }
    }

    @Deprecated("Handled for compatibility with the current Activity base class")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_MODEL || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        statusText.text = "در حال وارد کردن مدل..."
        modelButton.isEnabled = false
        modelReady = false

        thread(name = "jarvis-model-import") {
            var temp: File? = null
            var imported: File? = null
            var error: String? = null
            try {
                val displayName = queryDisplayName(uri) ?: "jarvis-model.gguf"
                require(displayName.lowercase(Locale.ROOT).endsWith(".gguf")) {
                    "فایل انتخاب‌شده پسوند GGUF ندارد."
                }
                val modelsDir = File(filesDir, "models").apply { mkdirs() }
                val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                var target = File(modelsDir, safeName)
                if (target.exists()) target = File(modelsDir, "${target.nameWithoutExtension}-${System.currentTimeMillis()}.gguf")
                temp = File(modelsDir, "${target.name}.part")

                contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "امکان خواندن فایل انتخاب‌شده وجود ندارد." }
                    FileOutputStream(temp!!).use { output ->
                        val header = ByteArray(4)
                        var read = 0
                        while (read < 4) {
                            val count = input.read(header, read, 4 - read)
                            if (count < 0) break
                            read += count
                        }
                        require(read == 4 && String(header, Charsets.US_ASCII) == "GGUF") {
                            "این فایل یک مدل معتبر GGUF نیست."
                        }
                        output.write(header)
                        input.copyTo(output)
                    }
                }
                if (!temp!!.renameTo(target)) {
                    temp!!.copyTo(target, overwrite = true)
                    temp!!.delete()
                }
                imported = target
            } catch (e: Exception) {
                temp?.delete()
                error = e.message ?: "وارد کردن مدل ناموفق بود."
            }

            val modelFile = imported
            if (modelFile != null) {
                val result = try {
                    localEngine?.loadModel(modelFile.absolutePath) ?: "کتابخانه موتور محلی بارگذاری نشده است."
                } catch (e: Exception) {
                    e.message ?: "بارگذاری مدل با خطا روبه‌رو شد."
                } catch (e: UnsatisfiedLinkError) {
                    "کتابخانه native موتور هوش مصنوعی در دسترس نیست."
                }
                runOnUiThread {
                    modelButton.isEnabled = true
                    if (result == "OK") {
                        modelReady = true
                        conversation.clear()
                        modelText.text = "مدل فعال: ${modelFile.name} (${formatBytes(modelFile.length())})"
                        statusText.text = "هوش مصنوعی محلی آماده است"
                        answerText.text = "مدل روی گوشی بارگذاری شد. حالا می‌تونی به فارسی با من گفتگو کنی؛ پاسخ‌ها روی خود گوشی تولید می‌شوند."
                        speak(answerText.text.toString())
                    } else {
                        modelText.text = "مدل ذخیره شد اما فعال نشد"
                        statusText.text = "بارگذاری مدل ناموفق بود"
                        answerText.text = result
                    }
                }
            } else {
                runOnUiThread {
                    modelButton.isEnabled = true
                    statusText.text = "ورود مدل انجام نشد"
                    answerText.text = error ?: "خطای ناشناخته"
                }
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        var cursor: Cursor? = null
        return try {
            cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            } else null
        } finally {
            cursor?.close()
        }
    }

    private fun refreshModelStatus() {
        val modelsDir = File(filesDir, "models")
        val model = modelsDir.listFiles()
            ?.filter { it.isFile && it.extension.equals("gguf", true) }
            ?.maxByOrNull { it.lastModified() }
        if (model == null) {
            modelText.text = "هنوز مدلی وارد نشده است؛ فایل GGUF را انتخاب کن."
            return
        }
        modelText.text = "مدل ذخیره‌شده: ${model.name} (${formatBytes(model.length())})"
        val engine = localEngine ?: return
        modelButton.isEnabled = false
        statusText.text = "در حال فعال‌سازی مدل ذخیره‌شده..."
        thread(name = "jarvis-model-restore") {
            val result = try {
                engine.loadModel(model.absolutePath)
            } catch (e: Exception) {
                e.message ?: "فعال‌سازی مدل ذخیره‌شده ناموفق بود."
            } catch (e: UnsatisfiedLinkError) {
                "کتابخانه موتور محلی در دسترس نیست."
            }
            runOnUiThread {
                modelButton.isEnabled = true
                if (result == "OK") {
                    modelReady = true
                    modelText.text = "مدل فعال: ${model.name} (${formatBytes(model.length())})"
                    statusText.text = "هوش مصنوعی محلی آماده است"
                    answerText.text = "مدل ذخیره‌شده به‌صورت خودکار فعال شد. آماده گفتگو هستم."
                } else {
                    modelReady = false
                    statusText.text = "فعال‌سازی خودکار مدل انجام نشد"
                    answerText.text = result
                }
            }
        }
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024 * 1024 -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
        bytes >= 1024L * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
        else -> "$bytes bytes"
    }

    private fun checkPermissionAndListen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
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
                    listenButton.isEnabled = true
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
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLanguageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, speechLanguageTag)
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
                reply("شارژ باتری ${battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)} درصد است.")
            }
            text.contains("وای فای") || text.contains("وای‌فای") -> openSettings("تنظیمات وای‌فای", Intent(android.provider.Settings.ACTION_WIFI_SETTINGS))
            text.contains("بلوتوث") -> openSettings("تنظیمات بلوتوث", Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
            text.contains("تنظیمات") -> openSettings("تنظیمات گوشی", Intent(android.provider.Settings.ACTION_SETTINGS))
            text.contains("دوربین") -> openSettings("دوربین", Intent("android.media.action.IMAGE_CAPTURE"))
            text.startsWith("جستجو ") || text.startsWith("بگرد ") -> {
                val query = raw.substringAfter(' ').trim()
                if (query.isBlank()) reply("عبارت جستجو را هم بگو.")
                else openSettings("جستجوی اینترنتی", Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
            }
            text.contains("مرورگر") || text.contains("اینترنت") -> openSettings("مرورگر اینترنت", Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")))
            text.contains("کمک") || text.contains("چه کار") -> reply("می‌تونم گفتگو کنم، ساعت و باتری رو بگم، جستجو کنم و تنظیمات وای‌فای و بلوتوث رو باز کنم.")
            else -> if (modelReady) askLocalModel(raw) else reply("برای پاسخ هوشمند، اول از دکمه افزودن مدل یک فایل GGUF سازگار وارد کن.")
        }
    }

    private fun askLocalModel(userText: String) {
        if (aiBusy) {
            reply("هنوز دارم پاسخ قبلی رو آماده می‌کنم؛ چند لحظه صبر کن.")
            return
        }
        val engine = localEngine ?: run {
            reply("موتور هوش مصنوعی در دسترس نیست.")
            return
        }
        aiBusy = true
        listenButton.isEnabled = false
        sendButton.isEnabled = false
        statusText.text = "جارویس در حال فکر کردن است..."
        answerText.text = "در حال تولید پاسخ روی گوشی..."
        thread(name = "jarvis-inference") {
            val prompt = buildString {
                append("JARVIS_CHAT_V1\n")
                append("system").append('\u001F')
                    .append("You are JARVIS, a capable multilingual personal AI assistant optimized for the user's Honor 90 Lite. Reply naturally in the same language as the latest user message. Support Persian, English, Arabic, Turkish, German, French, Spanish, Russian, Chinese and Hindi when the selected model supports them. Be thoughtful, accurate, conversational and useful. Explain uncertainty instead of inventing facts. Use the conversation history to maintain context. You can explain and plan actions, but never claim a phone action happened unless Android confirms it. Never request passwords or secrets. Ask for explicit confirmation before sensitive actions.")
                    .append('\u001E')
                conversation.takeLast(8).forEach { (question, answer) ->
                    append("user").append('\u001F').append(question).append('\u001E')
                    append("assistant").append('\u001F').append(answer).append('\u001E')
                }
                append("user").append('\u001F').append(userText).append('\u001E')
            }
            val result = try {
                engine.generate(prompt, 384).trim()
            } catch (e: Exception) {
                e.message ?: "در اجرای مدل خطایی رخ داد."
            }
            runOnUiThread {
                aiBusy = false
                listenButton.isEnabled = true
                sendButton.isEnabled = true
                if (result.isNotBlank()) {
                    conversation.add(userText to result)
                    if (conversation.size > 8) conversation.removeAt(0)
                    saveConversation()
                    reply(result)
                } else reply("مدل پاسخ خالی برگرداند. دوباره تلاش کن.")
            }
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

    private fun speak(message: String) {
        if (ttsReady) textToSpeech?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    private fun reply(message: String) {
        statusText.text = "JARVIS آماده است"
        answerText.text = message
        listenButton.isEnabled = true
        speak(message)
    }

    private fun applySpeechPreferences() {
        val prefs = getSharedPreferences("jarvis_settings", MODE_PRIVATE)
        val rate = prefs.getFloat("speech_rate", 1.0f)
        textToSpeech?.setSpeechRate(rate)
        val result = textToSpeech?.setLanguage(Locale.forLanguageTag(speechLanguageTag))
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            subtitleText.text = "صدای این زبان روی موتور گفتار گوشی نصب یا پشتیبانی نمی‌شود."
        }
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) applySpeechPreferences()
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
        try { localEngine?.release() } catch (_: Exception) {}
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_AUDIO = 1001
        private const val REQUEST_MODEL = 1002
    }
}

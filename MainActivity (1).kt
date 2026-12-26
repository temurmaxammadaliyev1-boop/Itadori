package com.example.itadori

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var screen: TextView
    private lateinit var tts: TextToSpeech
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var active = false
    private val listenTask = Runnable { listen() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screen = TextView(this).apply {
            textSize = 22f
            gravity = Gravity.CENTER
            setPadding(40, 40, 40, 40)
            text = "\"Itadori\" deng"
        }
        setContentView(screen)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // O'zbekcha ovoz bo'lmasa, turkcha ovoz ishlatiladi
                if (tts.setLanguage(Locale("uz", "UZ")) < TextToSpeech.LANG_AVAILABLE) {
                    tts.setLanguage(Locale("tr", "TR"))
                }
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) = listenLater()
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) = listenLater()
                })
            }
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        active = true
        listenLater()
    }

    override fun onPause() {
        active = false
        handler.removeCallbacks(listenTask)
        recognizer?.destroy()
        recognizer = null
        super.onPause()
    }

    override fun onDestroy() {
        tts.shutdown()
        super.onDestroy()
    }

    private fun listenLater() {
        handler.removeCallbacks(listenTask)
        handler.postDelayed(listenTask, 600)
    }

    private fun listen() {
        if (!active || tts.isSpeaking) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            screen.text = "Nutqni tanish xizmati topilmadi. Google ilovasini o'rnating."
            return
        }
        // Bor ulanish qayta ishlatiladi
        if (recognizer == null) recognizer = newRecognizer().apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle) {
                    val heard = results
                        .getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull() ?: ""
                    handle(heard)
                }
                override fun onError(error: Int) {
                    // 6 va 7: hech narsa eshitilmadi, bu odatiy holat
                    if (error != 6 && error != 7) {
                        screen.text = "Xato kodi: $error"
                        // Buzilgan ulanish yopiladi, keyingi safar yangisi ochiladi
                        recognizer?.destroy()
                        recognizer = null
                    }
                    listenLater()
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rms: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partial: Bundle?) {}
                override fun onEvent(type: Int, params: Bundle?) {}
            })
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uz-UZ")
        }
        recognizer?.startListening(intent)
    }

    // Google'ning nutqni tanish xizmati bo'lsa, o'shani tanlaydi
    private fun newRecognizer(): SpeechRecognizer {
        val google = packageManager
            .queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
            .map { it.serviceInfo }
            .filter { it.packageName.startsWith("com.google.") }
            .minByOrNull { if (it.packageName == "com.google.android.googlequicksearchbox") 0 else 1 }
        return if (google != null) {
            SpeechRecognizer.createSpeechRecognizer(this, ComponentName(google.packageName, google.name))
        } else {
            SpeechRecognizer.createSpeechRecognizer(this)
        }
    }

    private fun handle(heard: String) {
        screen.text = "Eshitdim: $heard"
        val command = heard.lowercase().replace(" ", "")
        when {
            command.contains("instagram") -> openInstagram()
            command.contains("itadori") -> say("Salom! Eshitaman.")
            else -> listenLater()
        }
    }

    private fun openInstagram() {
        val app = packageManager.getLaunchIntentForPackage("com.instagram.android")
        if (app != null) startActivity(app) else say("Instagram topilmadi.")
    }

    private fun say(text: String) {
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "javob") == TextToSpeech.ERROR) {
            listenLater()
        }
    }
}

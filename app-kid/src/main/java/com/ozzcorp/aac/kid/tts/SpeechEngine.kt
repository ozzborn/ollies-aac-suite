package com.ozzcorp.aac.kid.tts

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.io.File
import java.util.Locale

class SpeechEngine(private val context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var mediaPlayer: MediaPlayer? = null
    private var isReady = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setSpeechRate(0.95f)
            val bestVoice = tts?.voices
                ?.filter { it.locale == Locale.US && !it.isNetworkConnectionRequired }
                ?.maxByOrNull { it.quality }
            if (bestVoice != null && bestVoice.quality >= Voice.QUALITY_NORMAL) {
                tts?.voice = bestVoice
            }
            isReady = true
        }
    }

    fun speak(text: String) {
        val slug = text.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_') + ".mp3"

        val customFile = File(context.filesDir, "audio/$slug")
        if (customFile.exists()) {
            try {
                mediaPlayer?.release()
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(customFile.absolutePath)
                    prepare()
                    start()
                }
                return
            } catch (_: Exception) {}
        }

        try {
            val afd = context.assets.openFd("audio/$slug")
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                prepare()
                start()
            }
            return
        } catch (_: Exception) {}

        if (isReady) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "aac_${System.currentTimeMillis()}")
        }
    }

    fun shutdown() {
        mediaPlayer?.release()
        mediaPlayer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

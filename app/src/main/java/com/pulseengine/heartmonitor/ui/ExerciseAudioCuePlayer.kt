package com.pulseengine.heartmonitor.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import java.util.Locale

class ExerciseAudioCuePlayer(context: Context) {
    private val toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 72)
    private var textToSpeech: TextToSpeech? = null
    private var textToSpeechReady = false

    init {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val preferred = textToSpeech?.setLanguage(Locale.US) ?: TextToSpeech.LANG_NOT_SUPPORTED
                val fallback = if (preferred < TextToSpeech.LANG_AVAILABLE) {
                    textToSpeech?.setLanguage(Locale.UK) ?: TextToSpeech.LANG_NOT_SUPPORTED
                } else {
                    preferred
                }
                textToSpeechReady = fallback >= TextToSpeech.LANG_AVAILABLE
            }
        }
    }

    fun play(
        mode: CountdownAudioMode,
        voiceProfile: VoiceProfile,
        spokenText: String,
        tone: Int = ToneGenerator.TONE_PROP_BEEP
    ) {
        if (mode == CountdownAudioMode.BEEP) {
            toneGenerator.startTone(tone, 120)
        } else if (textToSpeechReady) {
            textToSpeech?.setPitch(voiceProfile.pitch)
            textToSpeech?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "exercise_audio_cue")
        } else {
            toneGenerator.startTone(tone, 120)
        }
    }

    fun stopSpeech() {
        textToSpeech?.stop()
    }

    fun release() {
        toneGenerator.release()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        textToSpeechReady = false
    }
}

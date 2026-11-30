package app.dailyencouragement

import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource

class WidgetSpeechActivity : ComponentActivity() {
    private var engine: TextToSpeech? = null
    private var state by mutableStateOf(SpeechState.Starting)
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val excerpt = intent.getStringExtra(ExcerptText)
        if (excerpt.isNullOrBlank() || excerpt.length > TextToSpeech.getMaxSpeechInputLength()) {
            finish()
            return
        }
        val preferences = EncouragementPreferences(this)
        setContent {
            DailyEncouragementTheme(preferences.themeSelection.palette(isSystemInDarkTheme())) {
                val active = state == SpeechState.Starting || state == SpeechState.Speaking
                AlertDialog(
                    onDismissRequest = ::finish,
                    title = { Text(stringResource(R.string.widget_read_aloud)) },
                    text = { Text(stringResource(state.message)) },
                    confirmButton = {
                        TextButton(onClick = ::finish) {
                            Text(stringResource(if (active) R.string.widget_speech_stop else R.string.widget_speech_close))
                        }
                    },
                )
            }
        }
        engine = TextToSpeech(this) { status ->
            // Initialization can fail before the constructor returns.
            main.post {
                if (isFinishing || isDestroyed) return@post
                val ready = engine
                if (status == TextToSpeech.SUCCESS && ready != null) {
                    speak(ready, excerpt)
                } else {
                    state = SpeechState.Unavailable
                }
            }
        }
    }

    private fun speak(ready: TextToSpeech, excerpt: String) {
        ready.setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build())
        ready.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = update(SpeechState.Speaking)
            override fun onDone(utteranceId: String?) = update(SpeechState.Finished)

            @Suppress("OVERRIDE_DEPRECATION") // The listener base class still requires this overload.
            override fun onError(utteranceId: String?) = update(SpeechState.Unavailable)

            override fun onError(utteranceId: String?, errorCode: Int) = update(SpeechState.Unavailable)
        })
        if (ready.speak(excerpt, TextToSpeech.QUEUE_FLUSH, null, "widget-excerpt") != TextToSpeech.SUCCESS) {
            state = SpeechState.Unavailable
        }
    }

    private fun update(next: SpeechState) {
        main.post {
            if (!isFinishing && !isDestroyed) state = next
        }
    }

    override fun onStop() {
        engine?.stop()
        if (!isChangingConfigurations) finish()
        super.onStop()
    }

    override fun onDestroy() {
        engine?.shutdown()
        engine = null
        super.onDestroy()
    }

    private enum class SpeechState(val message: Int) {
        Starting(R.string.widget_speech_starting),
        Speaking(R.string.widget_speech_speaking),
        Finished(R.string.widget_speech_finished),
        Unavailable(R.string.widget_speech_unavailable),
    }

    companion object {
        const val ExcerptText = "excerpt_text"
    }
}

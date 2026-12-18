package com.promenar.infinity.recording

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioRecordingConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper

internal class AndroidAudioInterruptCoordinator(
    context: Context,
    private val ownsAudioMode: () -> Boolean,
    private val onEvent: (RecordingAudioSystemEvent) -> Unit,
    private val onClientSilencedChanged: (Boolean) -> Unit = {},
) : AutoCloseable {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val executor = context.mainExecutor
    private val lock = Any()
    private var recorder: AudioRecord? = null
    private var modeListenerRegistered = false
    private var focusRequest: AudioFocusRequest? = null
    private var clientSilenced: Boolean? = null
    private var interrupted = false
    @Volatile private var closed = false

    private val recordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: List<AudioRecordingConfiguration>) {
            val silenced = synchronized(lock) {
                if (closed) return
                val sessionId = recorder?.audioSessionId ?: return
                val config = configs.firstOrNull { it.clientAudioSessionId == sessionId } ?: return
                val value = config.isClientSilenced
                if (clientSilenced == value) return
                clientSilenced = value
                value
            }
            if (!closed) {
                onClientSilencedChanged(silenced)
                emit(if (silenced) RecordingAudioSystemEvent.InputSilenced else RecordingAudioSystemEvent.InputUnsilenced)
            }
        }
    }

    private val modeListener = AudioManager.OnModeChangedListener { mode ->
        val event = synchronized(lock) { onModeChanged(mode) }
        event?.let(::emit)
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        val event = when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> RecordingAudioSystemEvent.PlaybackFocusLost
            AudioManager.AUDIOFOCUS_GAIN -> RecordingAudioSystemEvent.PlaybackFocusGained
            else -> null
        }
        event?.let(::emit)
    }

    fun registerBeforeStart(audioRecord: AudioRecord) {
        val initialEvents = synchronized(lock) {
            check(!closed)
            check(recorder == null)
            recorder = audioRecord
            try {
                audioRecord.registerAudioRecordingCallback(executor, recordingCallback)
                audioManager.addOnModeChangedListener(executor, modeListener)
                modeListenerRegistered = true
                val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    .setWillPauseWhenDucked(true)
                    .setOnAudioFocusChangeListener(focusListener, Handler(Looper.getMainLooper()))
                    .build()
                focusRequest = request
                val focusGranted = audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                // 注册时也检查当前模式和焦点申请结果，覆盖录音启动前已经存在的中断。
                listOfNotNull(
                    onModeChanged(audioManager.mode),
                    RecordingAudioSystemEvent.PlaybackFocusLost.takeUnless { focusGranted },
                )
            } catch (error: Exception) {
                close()
                throw error
            }
        }
        initialEvents.forEach(::emit)
    }

    private fun onModeChanged(mode: Int): RecordingAudioSystemEvent? {
        if (closed) return null
        val isInterruption = when (mode) {
            AudioManager.MODE_RINGTONE,
            AudioManager.MODE_IN_CALL,
            AudioManager.MODE_CALL_SCREENING -> true
            AudioManager.MODE_IN_COMMUNICATION -> !ownsAudioMode()
            else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                (mode == AudioManager.MODE_CALL_REDIRECT || mode == AudioManager.MODE_COMMUNICATION_REDIRECT)
        }
        if (isInterruption && !interrupted) {
            interrupted = true
            return RecordingAudioSystemEvent.InterruptionStarted
        }
        if (mode == AudioManager.MODE_NORMAL && interrupted) {
            interrupted = false
            return RecordingAudioSystemEvent.InterruptionEnded
        }
        return null
    }

    private fun emit(event: RecordingAudioSystemEvent) {
        if (!closed) onEvent(event)
    }

    override fun close(): Unit = synchronized(lock) {
        if (closed) return@synchronized
        closed = true
        recorder?.let { runCatching { it.unregisterAudioRecordingCallback(recordingCallback) } }
        recorder = null
        if (modeListenerRegistered) {
            modeListenerRegistered = false
            runCatching { audioManager.removeOnModeChangedListener(modeListener) }
        }
        focusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
        focusRequest = null
    }
}

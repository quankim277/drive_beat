package com.drivebeat.player.probe

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.PI
import kotlin.math.sin

/**
 * P3 + P4: plays a sine tone through a USAGE_MEDIA AudioTrack, holds audio focus,
 * and publishes a platform MediaSession so steering-wheel / media keys can reach us.
 * Next/Prev change the tone pitch so key presses are audible in the car.
 */
class AudioProbe(private val context: Context) {

    data class State(
        val playing: Boolean = false,
        val focus: String = "none",
        val outputs: String = "",
        val routed: String = "-",
        val freqHz: Int = FREQS[0],
        val lastKey: String = "-",
    )

    private val am = context.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(State(outputs = describeOutputs()))
    val state: StateFlow<State> = _state.asStateFlow()

    private var session: MediaSession? = null
    private var track: AudioTrack? = null
    private var thread: Thread? = null
    @Volatile private var running = false
    @Volatile private var gain = 1f
    @Volatile private var freqIndex = 0

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        ProbeLog.log("P3", "focus change: ${focusName(change)}")
        _state.update { it.copy(focus = focusName(change)) }
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> stop("focus LOSS")
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> gain = 0f
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> gain = 0.25f
            AudioManager.AUDIOFOCUS_GAIN -> gain = 1f
        }
    }

    // willPauseWhenDucked=true: the system does not auto-duck, so CAN_DUCK events
    // (e.g. Waze/Vietmap voice prompts) are delivered to us and become observable.
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attrs)
        .setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener(focusListener, main)
        .build()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            val outs = added.filter { it.isSink }
            if (outs.isNotEmpty()) ProbeLog.log("P3", "output added: ${outs.joinToString { deviceName(it) }}")
            _state.update { it.copy(outputs = describeOutputs()) }
        }

        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
            val outs = removed.filter { it.isSink }
            if (outs.isNotEmpty()) ProbeLog.log("P3", "output removed: ${outs.joinToString { deviceName(it) }}")
            _state.update { it.copy(outputs = describeOutputs()) }
        }
    }

    init {
        am.registerAudioDeviceCallback(deviceCallback, main)
        ProbeLog.log("P3", "outputs: ${describeOutputs()}")
    }

    fun start() {
        if (running) return
        val res = am.requestAudioFocus(focusRequest)
        ProbeLog.log("P3", "requestAudioFocus -> ${if (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) "GRANTED" else "result=$res"}")
        if (res != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        gain = 1f
        ensureSession()
        startTone()
        setSessionState(PlaybackState.STATE_PLAYING)
        _state.update { it.copy(playing = true, focus = "GAIN") }
        main.postDelayed({
            val routed = track?.routedDevice?.let { deviceName(it) } ?: "unknown"
            ProbeLog.log("P3", "tone routed to: $routed (stream vol ${am.getStreamVolume(AudioManager.STREAM_MUSIC)}/${am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)})")
            _state.update { it.copy(routed = routed) }
        }, 500)
    }

    fun stop(reason: String) {
        if (!running && track == null) return
        running = false
        thread?.join(500)
        thread = null
        track?.runCatching { stop(); release() }
        track = null
        am.abandonAudioFocusRequest(focusRequest)
        setSessionState(PlaybackState.STATE_PAUSED)
        ProbeLog.log("P3", "tone stopped ($reason)")
        _state.update { it.copy(playing = false, focus = "abandoned") }
    }

    fun release() {
        stop("release")
        session?.release()
        session = null
        am.unregisterAudioDeviceCallback(deviceCallback)
    }

    private fun startTone() {
        val rate = 44100
        val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(rate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuf * 4)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = t
        running = true
        t.play()
        thread = Thread {
            val buf = ShortArray(1024)
            var phase = 0.0
            while (running) {
                val step = 2 * PI * FREQS[freqIndex] / rate
                val amp = 0.2 * gain * Short.MAX_VALUE
                for (i in buf.indices) {
                    buf[i] = (sin(phase) * amp).toInt().toShort()
                    phase += step
                    if (phase > 2 * PI) phase -= 2 * PI
                }
                t.write(buf, 0, buf.size)
            }
        }.apply { name = "probe-tone"; start() }
    }

    private fun ensureSession(): MediaSession = session ?: MediaSession(context, "DriveBeatProbe").also { s ->
        s.setCallback(object : MediaSession.Callback() {
            override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                val ev = IntentCompat.getParcelableExtra(mediaButtonIntent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                if (ev != null) {
                    val desc = "${KeyEvent.keyCodeToString(ev.keyCode)} ${if (ev.action == KeyEvent.ACTION_DOWN) "DOWN" else "UP"}" +
                        if (ev.repeatCount > 0) " repeat=${ev.repeatCount}" else ""
                    ProbeLog.log("P4", "media button: $desc (deviceId=${ev.deviceId}, source=0x${Integer.toHexString(ev.source)})")
                    _state.update { it.copy(lastKey = desc) }
                }
                return super.onMediaButtonEvent(mediaButtonIntent)
            }

            override fun onPlay() { ProbeLog.log("P4", "session onPlay"); start() }
            override fun onPause() { ProbeLog.log("P4", "session onPause"); stop("session onPause") }
            override fun onStop() { ProbeLog.log("P4", "session onStop"); stop("session onStop") }
            override fun onSkipToNext() { ProbeLog.log("P4", "session onSkipToNext"); shiftFreq(+1) }
            override fun onSkipToPrevious() { ProbeLog.log("P4", "session onSkipToPrevious"); shiftFreq(-1) }
        }, main)
        s.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, "Probe tone")
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "DriveBeat")
                .build(),
        )
        s.isActive = true
        session = s
    }

    private fun shiftFreq(delta: Int) {
        freqIndex = (freqIndex + delta + FREQS.size) % FREQS.size
        _state.update { it.copy(freqHz = FREQS[freqIndex]) }
    }

    private fun setSessionState(state: Int) {
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP,
                )
                .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build(),
        )
    }

    private fun describeOutputs(): String =
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).joinToString(", ") { deviceName(it) }

    companion object {
        val FREQS = intArrayOf(440, 554, 659, 880)
    }
}

package com.drivebeat.player.probe

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.drivebeat.player.ui.theme.DriveBeatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.abs

/**
 * P1: draggable Compose bubble in a TYPE_APPLICATION_OVERLAY window, hosted by a
 * foreground service. Logs a heartbeat every minute so survival time can be measured,
 * plus trim-memory, screen on/off and shutdown broadcasts (P5).
 */
class OverlayProbeService : Service(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var wm: WindowManager
    private var view: ComposeView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val startedAt = SystemClock.elapsedRealtime()
    private val minutesAlive = MutableStateFlow(0L)
    private val expanded = MutableStateFlow(false)
    private var receiversRegistered = false

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = 24
        y = 120
    }

    // Drag state (raw screen coordinates, so moving the window does not feed back into deltas).
    private var downRawX = 0f
    private var downRawY = 0f
    private var downX = 0
    private var downY = 0
    private var dragging = false
    private var touchSlop = 0

    private val heartbeat = object : Runnable {
        override fun run() {
            val m = (SystemClock.elapsedRealtime() - startedAt) / 60_000
            minutesAlive.value = m
            ProbeLog.log("P1", "heartbeat alive=${m}m")
            handler.postDelayed(this, 60_000)
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            ProbeLog.log("P5", "broadcast ${intent.action} (overlay alive ${minutesAlive.value}m)")
        }
    }

    override fun onCreate() {
        super.onCreate()
        ProbeLog.init(this)
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        wm = getSystemService(WindowManager::class.java)
        touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        startInForeground()
        ProbeLog.log("P1", "overlay service created")

        if (!Settings.canDrawOverlays(this)) {
            ProbeLog.log("P1", "no overlay permission -> stopping")
            stopSelf()
            return
        }
        showBubble()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        handler.postDelayed(heartbeat, 60_000)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SHUTDOWN)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(this, systemReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiversRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // intent == null means the system restarted us after killing the process (START_STICKY).
        ProbeLog.log("P1", "onStartCommand startId=$startId flags=$flags intent=${if (intent == null) "null (system restart)" else "ok"}")
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) = ProbeLog.log("P1", "onTaskRemoved")

    override fun onTrimMemory(level: Int) = ProbeLog.log("P1", "onTrimMemory level=$level")

    override fun onDestroy() {
        ProbeLog.log("P1", "overlay service destroyed after ${(SystemClock.elapsedRealtime() - startedAt) / 1000}s")
        handler.removeCallbacksAndMessages(null)
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        if (receiversRegistered) unregisterReceiver(systemReceiver)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Probe overlay", NotificationManager.IMPORTANCE_LOW))
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("DriveBeat probe overlay")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, n)
        }
    }

    private fun showBubble() {
        val v = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayProbeService)
            setViewTreeSavedStateRegistryOwner(this@OverlayProbeService)
            setContent { DriveBeatTheme { OverlayContent() } }
        }
        wm.addView(v, params)
        view = v
        ProbeLog.log("P1", "bubble added at x=${params.x} y=${params.y}")
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @SuppressLint("ClickableViewAccessibility")
    @androidx.compose.runtime.Composable
    private fun OverlayContent() {
        val minutes by minutesAlive.collectAsState()
        val isExpanded by expanded.collectAsState()
        LaunchedEffect(isExpanded) {
            if (isExpanded) {
                delay(AUTO_COLLAPSE_MS)
                expanded.value = false
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .pointerInteropFilter { ev -> onBubbleTouch(ev) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "DB\n${minutes}m",
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 12.sp,
                    lineHeight = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }
            if (isExpanded) {
                Surface(
                    modifier = Modifier.padding(start = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Probe · alive ${minutes}m", style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = ::openProbe) { Text("Open") }
                        TextButton(onClick = { ProbeLog.log("P1", "stop tapped"); stopSelf() }) { Text("Stop") }
                    }
                }
            }
        }
    }

    private fun onBubbleTouch(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = ev.rawX; downRawY = ev.rawY
                downX = params.x; downY = params.y
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - downRawX
                val dy = ev.rawY - downRawY
                if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) dragging = true
                if (dragging) {
                    params.x = downX + dx.toInt()
                    params.y = downY + dy.toInt()
                    view?.let { wm.updateViewLayout(it, params) }
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) ProbeLog.log("P1", "bubble moved to x=${params.x} y=${params.y}")
                else expanded.value = !expanded.value
            }
        }
        return true
    }

    private fun openProbe() {
        runCatching {
            startActivity(Intent(this, ProbeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { ProbeLog.log("P1", "open activity from overlay FAILED: ${it.message}") }
    }

    companion object {
        private const val CHANNEL = "probe_overlay"
        private const val NOTIFICATION_ID = 1001
        private const val AUTO_COLLAPSE_MS = 7_000L
    }
}

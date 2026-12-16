package com.drivebeat.player.feature.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.drivebeat.player.DriveBeatApp
import com.drivebeat.player.MainActivity
import com.drivebeat.player.R
import com.drivebeat.player.core.locale.AppLocale
import com.drivebeat.player.domain.model.BubbleSize
import com.drivebeat.player.domain.model.Connectivity
import com.drivebeat.player.domain.model.PlaybackMode
import com.drivebeat.player.domain.model.SourceType
import com.drivebeat.player.feature.player.NowPlayingUi
import com.drivebeat.player.feature.player.toUi
import com.drivebeat.player.ui.components.LocalArtworkLoader
import com.drivebeat.player.ui.components.ResumeOfferButton
import com.drivebeat.player.ui.theme.DriveBeatTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Floating bubble / mini player drawn over other apps. Runs as its own foreground service so it
 * survives in the background, and hides itself while DriveBeat is on screen.
 */
class OverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as DriveBeatApp).container
    private val windows by lazy { getSystemService(WindowManager::class.java) }
    private val nowPlaying: StateFlow<NowPlayingUi?> by lazy {
        combine(container.coordinator.state, container.library.tracks, container.savedTracks.savedKeys) { state, tracks, savedKeys ->
            state.toUi(tracks, savedKeys, localPositionMs = 0)
        }.stateIn(scope, SharingStarted.Eagerly, null)
    }
    private val connectivity by lazy { container.connectivity.state.stateIn(scope, SharingStarted.Eagerly, Connectivity.OFFLINE) }

    private var root: DragFrame? = null
    private var expanded by mutableStateOf(false)
    private var collapseJob: Job? = null
    private var collapseAfterMs = 7_000L

    /** Where the user left the window; the real position may differ to keep it on screen. */
    private var wanted: OverlayPosition? = null
    private var bubbleSize = BubbleSize.LARGE
    private val bubblePx get() = px(MiniPlayerSize.bubble(bubbleSize))
    private var dragOrigin = OverlayPosition(0, 0)

    private val params = WindowManager.LayoutParams(
        0, 0,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        // Not focusable: the keyboard and everything outside the window keep working for the app below.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
    }

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLocale.wrap(newBase))

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        showNotification()
        container.localPlayback.connect()
        container.externalSessions.refreshAccess()
        // The bar has another width for other apps.
        scope.launch { nowPlaying.map { it?.sourceType }.distinctUntilChanged().collect { place() } }
        scope.launch { container.resume.offer.collect { place() } }
        scope.launch {
            // Size and position must be known before the first window is shown.
            bubbleSize = container.settings.settings.first().bubbleSize
            wanted = container.settings.overlayPosition.first()?.let { (x, y) -> OverlayPosition(x, y) }
            launch { container.appVisible.collect { visible -> if (visible) hide() else show() } }
            container.settings.settings.collect {
                collapseAfterMs = it.overlayCollapseSec * 1_000L
                if (it.bubbleSize != bubbleSize) resizeBubble(it.bubbleSize)
                if (!it.overlayEnabled) stopSelf()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Required again after every startForegroundService call.
        showNotification()
        if (intent?.action == ACTION_TURN_OFF) scope.launch { container.settings.setOverlayEnabled(false) }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        place()
    }

    override fun onDestroy() {
        hide()
        scope.cancel()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    private fun show() {
        if (root != null) return
        if (!Settings.canDrawOverlays(this)) return stopSelf()
        val frame = DragFrame(
            this,
            onTouch = ::restartCollapseTimer,
            onTouchOutside = { if (expanded) setExpandedState(false) },
            onDragStart = { dragOrigin = OverlayPosition(params.x, params.y) },
            onDrag = { dx, dy ->
                wanted = area().fit(OverlayPosition(dragOrigin.x + dx, dragOrigin.y + dy), params.width, params.height)
                place()
            },
            onDragEnd = { wanted?.let { scope.launch { container.settings.setOverlayPosition(it.x, it.y) } } },
        ).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            addView(ComposeView(context).apply { setContent { Overlay() } })
        }
        updateParams()
        // The permission can be revoked between the check and this call.
        runCatching { windows.addView(frame, params) }
            .onSuccess { root = frame }
            .onFailure {
                Log.w(TAG, "Overlay window refused", it)
                stopSelf()
            }
    }

    private fun hide() {
        collapseJob?.cancel()
        expanded = false
        root?.let { runCatching { windows.removeView(it) } }
        root = null
    }

    private fun setExpandedState(value: Boolean) {
        expanded = value
        place()
        restartCollapseTimer()
    }

    /** Any touch on the window keeps the bar open a while longer. */
    private fun restartCollapseTimer() {
        collapseJob?.cancel()
        if (expanded) {
            collapseJob = scope.launch {
                delay(collapseAfterMs)
                setExpandedState(false)
            }
        }
    }

    private fun resizeBubble(size: BubbleSize) {
        val oldPx = bubblePx
        bubbleSize = size
        wanted = wanted?.let { area().resized(it, oldPx, bubblePx) }
        wanted?.let { scope.launch { container.settings.setOverlayPosition(it.x, it.y) } }
        place()
    }

    private fun updateParams() {
        val area = area()
        params.width = (if (expanded) px(MiniPlayerSize.barWidth(nowPlaying.value?.sourceType == SourceType.EXTERNAL)) else bubblePx).coerceAtMost(area.right - area.left)
        val barHeight = MiniPlayerSize.BarHeight + if (container.resume.offer.value != null) MiniPlayerSize.OfferHeight else 0.dp
        params.height = if (expanded) px(barHeight) else bubblePx
        val fitted = area.fit(wanted ?: area.defaultPosition(bubblePx), params.width, params.height)
        params.x = fitted.x
        params.y = fitted.y
    }

    private fun place() {
        val view = root ?: return
        updateParams()
        windows.updateViewLayout(view, params)
    }

    private fun area(): OverlayArea {
        val size = if (Build.VERSION.SDK_INT >= 30) {
            windows.maximumWindowMetrics.bounds.let { Point(it.width(), it.height()) }
        } else {
            @Suppress("DEPRECATION")
            Point().also { windows.defaultDisplay.getRealSize(it) }
        }
        val density = resources.displayMetrics.density
        val margin = (MARGIN_DP * density).roundToInt()
        return OverlayArea(margin, (STATUS_BAR_DP * density).roundToInt() + margin, size.x - margin, size.y - margin)
    }

    private fun px(dp: Dp) = (dp.value * resources.displayMetrics.density).roundToInt()

    @Composable
    private fun Overlay() {
        val state by nowPlaying.collectAsStateWithLifecycle()
        val network by connectivity.collectAsStateWithLifecycle()
        val offer by container.resume.offer.collectAsStateWithLifecycle()
        DriveBeatTheme {
            CompositionLocalProvider(LocalArtworkLoader provides container.artwork) {
                if (expanded) Column(verticalArrangement = Arrangement.SpaceBetween) {
                    offer?.let { ResumeOfferButton(it, onAccept = ::acceptResume) }
                    MiniBar(
                        state = state,
                        connectivity = network,
                        onOpenApp = ::openApp,
                        onPrevious = container.coordinator::previous,
                        onPlayPause = ::playPause,
                        onNext = container.coordinator::next,
                        onSave = ::toggleSaved,
                        onPlayLocal = container.coordinator::playLocal,
                    )
                } else {
                    MiniBubble(state, hasOffer = offer != null, onExpand = { setExpandedState(true) })
                }
            }
        }
    }

    private fun playPause() {
        val state = container.coordinator.state.value
        if (!state.isEmpty) return container.coordinator.togglePlay()
        if (state.mode == PlaybackMode.EXTERNAL_CONTROL) return openApp()
        scope.launch {
            if (container.library.tracks.first().isEmpty()) openApp() else container.localPlayback.resume()
        }
    }

    private fun acceptResume() {
        setExpandedState(false)
        container.resume.accept()
    }

    private fun toggleSaved() {
        val playing = container.coordinator.state.value.external ?: return
        scope.launch { container.savedTracks.toggle(playing) }
    }

    private fun openApp() = startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    private fun showNotification() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.settings_overlay), NotificationManager.IMPORTANCE_MIN),
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val turnOff = PendingIntent.getService(
            this, 0, Intent(this, OverlayService::class.java).setAction(ACTION_TURN_OFF), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.overlay_notification))
            .setContentIntent(open)
            .addAction(0, getString(R.string.overlay_turn_off), turnOff)
            .setOngoing(true)
            .setSilent(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "OverlayService"
        private const val CHANNEL = "overlay"

        /** Media3 uses 1001 for the playback notification. */
        private const val NOTIFICATION_ID = 2001
        private const val ACTION_TURN_OFF = "com.drivebeat.player.overlay.TURN_OFF"
        private const val MARGIN_DP = 4f
        private const val STATUS_BAR_DP = 24f

        /** Does nothing until the user has granted the "display over other apps" permission. */
        fun start(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            runCatching { ContextCompat.startForegroundService(context, Intent(context, OverlayService::class.java)) }
                .onFailure { Log.w(TAG, "Overlay not started", it) }
        }
    }
}

package com.drivebeat.player.probe

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.drivebeat.player.ui.theme.DriveBeatTheme
import android.media.session.PlaybackState as PS

/** Phase 0b diagnostics screen. Debug builds only. */
class ProbeActivity : ComponentActivity() {
    private lateinit var sessions: SessionsProbe
    private lateinit var audio: AudioProbe
    private lateinit var network: NetworkProbe
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ProbeLog.init(this)
        ProbeLog.log("app", "ProbeActivity created (API ${Build.VERSION.SDK_INT}, ${Build.MANUFACTURER} ${Build.MODEL})")
        sessions = SessionsProbe(applicationContext)
        audio = AudioProbe(applicationContext)
        network = NetworkProbe(applicationContext).also { it.start() }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            DriveBeatTheme {
                ProbeScreen(resumeTick.intValue, sessions, audio, network)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
        ProbeLog.log("app", "resume: ${PermissionSnapshot.read(this).summary}")
        sessions.start()
    }

    override fun onDestroy() {
        sessions.stop()
        audio.release()
        network.stop()
        ProbeLog.log("app", "ProbeActivity destroyed")
        super.onDestroy()
    }
}

@Composable
private fun ProbeScreen(resumeTick: Int, sessions: SessionsProbe, audio: AudioProbe, network: NetworkProbe) {
    val context = LocalContext.current
    val logLines by ProbeLog.lines.collectAsState()
    val sessionList by sessions.sessions.collectAsState()
    val sessionsGranted by sessions.granted.collectAsState()
    val audioState by audio.state.collectAsState()
    val net by network.state.collectAsState()
    val perms = remember(resumeTick) { PermissionSnapshot.read(context) }
    var overlayOnBoot by remember { mutableStateOf(ProbePrefs.overlayOnBoot(context)) }

    val runtimePerms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        ProbeLog.log("app", "runtime permissions: ${res.entries.joinToString { "${it.key.substringAfterLast('.')}=${it.value}" }}")
    }
    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) ProbeLog.log("P6", "SAF picker cancelled") else StorageProbe.onTreePicked(context, uri)
    }

    Row(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(8.dp),
    ) {
        LazyColumn(
            modifier = Modifier.weight(0.58f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Section("Permissions") {
                    Text(perms.summary, style = MaterialTheme.typography.bodySmall)
                    ButtonRow {
                        ProbeButton("Overlay") { openOverlaySettings(context) }
                        ProbeButton("Notif access") { openListenerSettings(context) }
                        ProbeButton("Runtime perms") {
                            val list = buildList {
                                if (Build.VERSION.SDK_INT >= 33) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                    add(Manifest.permission.READ_MEDIA_AUDIO)
                                } else {
                                    add(Manifest.permission.READ_EXTERNAL_STORAGE)
                                }
                            }
                            runtimePerms.launch(list.toTypedArray())
                        }
                    }
                }
            }
            item {
                Section("P1 Overlay + service") {
                    ButtonRow {
                        ProbeButton("Start overlay") {
                            ContextCompat.startForegroundService(context, Intent(context, OverlayProbeService::class.java))
                        }
                        ProbeButton("Stop overlay") {
                            context.stopService(Intent(context, OverlayProbeService::class.java))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = overlayOnBoot, onCheckedChange = {
                            ProbePrefs.setOverlayOnBoot(context, it)
                            overlayOnBoot = it
                            ProbeLog.log("P5", "overlay-on-boot = $it")
                        })
                        Spacer(Modifier.width(8.dp))
                        Text("Start overlay on boot (P5)", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                Section("P2 External sessions") {
                    when {
                        !sessionsGranted -> Text("Need Notification Access", style = MaterialTheme.typography.bodyMedium)
                        sessionList.isEmpty() -> Text("No active sessions", style = MaterialTheme.typography.bodyMedium)
                    }
                    sessionList.forEach { SessionRow(it, sessions) }
                }
            }
            item {
                Section("P3/P4 Audio + media keys") {
                    Text(
                        "playing=${audioState.playing} · ${audioState.freqHz}Hz · focus=${audioState.focus}\n" +
                            "routed=${audioState.routed}\noutputs=${audioState.outputs}\nlast key=${audioState.lastKey}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    ButtonRow {
                        ProbeButton("Tone + focus") { audio.start() }
                        ProbeButton("Stop tone") { audio.stop("button") }
                    }
                }
            }
            item {
                Section("P7 Network") { Text(net, style = MaterialTheme.typography.bodyMedium) }
            }
            item {
                Section("P6 Storage") {
                    ButtonRow {
                        ProbeButton("Volumes") { StorageProbe.logVolumes(context) }
                        ProbeButton("Pick folder") { pickTree.launch(null) }
                        ProbeButton("Persisted") { StorageProbe.logPersisted(context) }
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        LogPanel(logLines, Modifier.weight(0.42f).fillMaxHeight())
    }
}

@Composable
private fun SessionRow(info: SessionsProbe.Info, probe: SessionsProbe) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text("${info.pkg} · ${stateName(info.state)}", style = MaterialTheme.typography.titleSmall)
        Text(
            "${info.title ?: "-"} — ${info.artist ?: "-"}",
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "actions: ${actionNames(info.actions)}\nart=${info.artSize ?: "none"} artUri=${info.hasArtUri} " +
                "dur=${info.durationMs / 1000}s pos=${info.positionMs / 1000}s",
            style = MaterialTheme.typography.bodySmall,
        )
        ButtonRow {
            ProbeButton("Prev", enabled = info.actions.has(PS.ACTION_SKIP_TO_PREVIOUS)) { probe.prev(info.token) }
            ProbeButton(
                if (info.state == PS.STATE_PLAYING) "Pause" else "Play",
                enabled = info.actions.has(PS.ACTION_PLAY or PS.ACTION_PAUSE or PS.ACTION_PLAY_PAUSE),
            ) { probe.playPause(info.token) }
            ProbeButton("Next", enabled = info.actions.has(PS.ACTION_SKIP_TO_NEXT)) { probe.next(info.token) }
            ProbeButton("Log") { probe.logDetails(info.token) }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun ButtonRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun ProbeButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 14.dp),
        modifier = Modifier.heightIn(min = 48.dp),
    ) { Text(label) }
}

@Composable
private fun LogPanel(lines: List<String>, modifier: Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(12.dp), color = androidx.compose.ui.graphics.Color.Black) {
        LazyColumn(Modifier.padding(8.dp), reverseLayout = true) {
            items(lines.asReversed()) { line ->
                Text(
                    line,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    color = androidx.compose.ui.graphics.Color(0xFFB8F5B0),
                )
            }
        }
    }
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
    tryStart(context, intent, "overlay settings")
}

private fun openListenerSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= 30) {
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(context, ProbeNotificationListener::class.java).flattenToString(),
        )
        if (tryStart(context, detail, "listener detail settings")) return
    }
    tryStart(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), "listener settings")
}

private fun tryStart(context: Context, intent: Intent, what: String): Boolean = try {
    context.startActivity(intent)
    ProbeLog.log("app", "opened $what")
    true
} catch (e: ActivityNotFoundException) {
    ProbeLog.log("app", "$what NOT available on this firmware")
    false
}

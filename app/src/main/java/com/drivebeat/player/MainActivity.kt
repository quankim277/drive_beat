package com.drivebeat.player

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.runtime.Composable
import com.drivebeat.player.core.locale.AppLocale
import com.drivebeat.player.ui.AppShell
import com.drivebeat.player.ui.AppState
import com.drivebeat.player.ui.theme.DriveBeatTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLocale.ensureDefault(this)
        // Dark-only app: force light system-bar icons regardless of system night mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val language = AppLocale.current(this)
        setContent {
            DriveBeatTheme {
                val state = remember { AppState() }
                AppShell(state, language) { tag -> AppLocale.set(this, tag) }
            }
        }
    }
}

@Preview(widthDp = 719, heightDp = 407, showBackground = true)
@Composable
private fun ShellPreview() {
    DriveBeatTheme { AppShell(AppState(), AppLocale.VI) {} }
}

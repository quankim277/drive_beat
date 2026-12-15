package com.drivebeat.player

import android.app.Application

class DriveBeatApp : Application() {
    val container by lazy { AppContainer(this) }
}

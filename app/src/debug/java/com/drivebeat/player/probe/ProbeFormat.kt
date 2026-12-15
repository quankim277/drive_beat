package com.drivebeat.player.probe

import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.session.PlaybackState

private val ACTION_NAMES = listOf(
    PlaybackState.ACTION_STOP to "STOP",
    PlaybackState.ACTION_PAUSE to "PAUSE",
    PlaybackState.ACTION_PLAY to "PLAY",
    PlaybackState.ACTION_PLAY_PAUSE to "PLAY_PAUSE",
    PlaybackState.ACTION_SKIP_TO_PREVIOUS to "PREV",
    PlaybackState.ACTION_SKIP_TO_NEXT to "NEXT",
    PlaybackState.ACTION_SEEK_TO to "SEEK",
    PlaybackState.ACTION_REWIND to "REW",
    PlaybackState.ACTION_FAST_FORWARD to "FF",
    PlaybackState.ACTION_SET_RATING to "RATING",
    PlaybackState.ACTION_PLAY_FROM_MEDIA_ID to "FROM_MEDIA_ID",
    PlaybackState.ACTION_PLAY_FROM_SEARCH to "FROM_SEARCH",
    PlaybackState.ACTION_PLAY_FROM_URI to "FROM_URI",
    PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM to "QUEUE_ITEM",
)

fun actionNames(actions: Long): String =
    ACTION_NAMES.filter { actions and it.first != 0L }.joinToString(",") { it.second }.ifEmpty { "none" }

fun Long.has(action: Long) = this and action != 0L

fun stateName(state: Int?): String = when (state) {
    null -> "NO_STATE"
    PlaybackState.STATE_NONE -> "NONE"
    PlaybackState.STATE_STOPPED -> "STOPPED"
    PlaybackState.STATE_PAUSED -> "PAUSED"
    PlaybackState.STATE_PLAYING -> "PLAYING"
    PlaybackState.STATE_FAST_FORWARDING -> "FF"
    PlaybackState.STATE_REWINDING -> "REW"
    PlaybackState.STATE_BUFFERING -> "BUFFERING"
    PlaybackState.STATE_ERROR -> "ERROR"
    PlaybackState.STATE_CONNECTING -> "CONNECTING"
    PlaybackState.STATE_SKIPPING_TO_PREVIOUS -> "SKIP_PREV"
    PlaybackState.STATE_SKIPPING_TO_NEXT -> "SKIP_NEXT"
    PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM -> "SKIP_QUEUE"
    else -> "STATE_$state"
}

fun focusName(change: Int): String = when (change) {
    AudioManager.AUDIOFOCUS_GAIN -> "GAIN"
    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT -> "GAIN_TRANSIENT"
    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> "GAIN_TRANSIENT_MAY_DUCK"
    AudioManager.AUDIOFOCUS_LOSS -> "LOSS"
    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> "LOSS_TRANSIENT"
    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> "LOSS_TRANSIENT_CAN_DUCK"
    else -> "FOCUS_$change"
}

fun deviceName(d: AudioDeviceInfo): String {
    val type = when (d.type) {
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "EARPIECE"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "SPEAKER"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "WIRED_HEADSET"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "WIRED_HEADPHONES"
        AudioDeviceInfo.TYPE_LINE_ANALOG -> "LINE_ANALOG"
        AudioDeviceInfo.TYPE_LINE_DIGITAL -> "LINE_DIGITAL"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "BT_SCO"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "BT_A2DP"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI_ARC"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB_DEVICE"
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB_ACCESSORY"
        AudioDeviceInfo.TYPE_DOCK -> "DOCK"
        AudioDeviceInfo.TYPE_FM -> "FM"
        AudioDeviceInfo.TYPE_TELEPHONY -> "TELEPHONY"
        AudioDeviceInfo.TYPE_AUX_LINE -> "AUX_LINE"
        AudioDeviceInfo.TYPE_IP -> "IP"
        AudioDeviceInfo.TYPE_BUS -> "BUS"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB_HEADSET"
        AudioDeviceInfo.TYPE_HEARING_AID -> "HEARING_AID"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> "SPEAKER_SAFE"
        AudioDeviceInfo.TYPE_REMOTE_SUBMIX -> "REMOTE_SUBMIX"
        26 -> "BLE_HEADSET"
        27 -> "BLE_SPEAKER"
        29 -> "HDMI_EARC"
        30 -> "BLE_BROADCAST"
        else -> "TYPE_${d.type}"
    }
    val name = d.productName?.toString().orEmpty()
    return if (name.isBlank()) type else "$type($name)"
}

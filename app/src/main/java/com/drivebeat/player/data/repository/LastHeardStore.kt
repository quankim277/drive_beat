package com.drivebeat.player.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.drivebeat.player.playback.external.LastHeard
import kotlinx.coroutines.flow.first

private val Context.lastHeardStore by preferencesDataStore("last_heard")

/** Remembers one song: the last one another app played. */
class LastHeardStore(private val context: Context) {
    suspend fun load(): LastHeard? {
        val p = context.lastHeardStore.data.first()
        return LastHeard(p[PACKAGE] ?: return null, p[APP].orEmpty(), p[TITLE] ?: return null, p[ARTIST])
    }

    suspend fun save(song: LastHeard) {
        context.lastHeardStore.edit {
            it[PACKAGE] = song.packageName
            it[APP] = song.appName
            it[TITLE] = song.title
            if (song.artist == null) it.remove(ARTIST) else it[ARTIST] = song.artist
        }
    }

    private companion object {
        val PACKAGE = stringPreferencesKey("package")
        val APP = stringPreferencesKey("app")
        val TITLE = stringPreferencesKey("title")
        val ARTIST = stringPreferencesKey("artist")
    }
}

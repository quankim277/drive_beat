package com.drivebeat.player.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TrackEntity::class, PlaylistEntity::class, PlaylistTrackEntity::class],
    version = 1,
)
abstract class DriveBeatDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        fun create(context: Context): DriveBeatDatabase =
            Room.databaseBuilder(context, DriveBeatDatabase::class.java, "drivebeat.db").build()
    }
}

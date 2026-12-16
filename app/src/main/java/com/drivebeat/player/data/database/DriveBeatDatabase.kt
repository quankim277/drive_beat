package com.drivebeat.player.data.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TrackEntity::class, PlaylistEntity::class, PlaylistTrackEntity::class, SavedTrackEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class DriveBeatDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun savedTrackDao(): SavedTrackDao

    companion object {
        fun create(context: Context): DriveBeatDatabase =
            Room.databaseBuilder(context, DriveBeatDatabase::class.java, "drivebeat.db").build()
    }
}

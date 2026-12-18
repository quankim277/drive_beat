package com.drivebeat.player.data.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.drivebeat.player.data.drive.DriveFileDao
import com.drivebeat.player.data.drive.DriveFileEntity

@Database(
    entities = [TrackEntity::class, PlaylistEntity::class, PlaylistTrackEntity::class, SavedTrackEntity::class, DriveFileEntity::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class DriveBeatDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun savedTrackDao(): SavedTrackDao
    abstract fun driveFileDao(): DriveFileDao

    companion object {
        fun create(context: Context): DriveBeatDatabase =
            Room.databaseBuilder(context, DriveBeatDatabase::class.java, "drivebeat.db").build()
    }
}

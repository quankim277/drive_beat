package com.drivebeat.player.data.drive

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/** A file the Drive sync downloaded completely and checked. Partial downloads are only `.part` files. */
@Entity(tableName = "drive_file")
data class DriveFileEntity(
    @PrimaryKey val driveId: String,
    val name: String,
    val folderId: String,
    val folderPath: String,
    val md5: String?,
    val sizeBytes: Long,
    /** File name inside the sync folder. */
    val localName: String,
    /** Tags read once, right after the download was checked. */
    val title: String,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
)

@Dao
interface DriveFileDao {
    @Query("SELECT * FROM drive_file")
    suspend fun all(): List<DriveFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(file: DriveFileEntity)

    @Query("DELETE FROM drive_file WHERE driveId = :driveId")
    suspend fun delete(driveId: String)
}

package com.drivebeat.player.data.database

data class LibraryChanges(val insert: List<TrackEntity>, val update: List<TrackEntity>)

/**
 * Compares stored rows with a fresh scan. Files that vanished become unavailable instead of being
 * deleted; files that return keep their id and favourite flag. Unchanged rows are not rewritten.
 */
fun diffLibrary(stored: List<TrackEntity>, scanned: List<TrackEntity>): LibraryChanges {
    val byUri = stored.associateBy { it.mediaUri }
    val scannedByUri = scanned.associateBy { it.mediaUri }
    val insert = scannedByUri.values.filter { it.mediaUri !in byUri }
    val update = stored.mapNotNull { old ->
        val fresh = scannedByUri[old.mediaUri]
        val next = fresh?.copy(id = old.id, favorite = old.favorite, available = true) ?: old.copy(available = false)
        next.takeIf { it != old }
    }
    return LibraryChanges(insert, update)
}

package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.NoteVersionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteVersionDao {
    @Query("SELECT * FROM note_versions WHERE noteSyncId = :syncId ORDER BY createdAt DESC, id DESC")
    fun getVersionsForSyncId(syncId: String): Flow<List<NoteVersionEntity>>

    @Query("SELECT * FROM note_versions WHERE noteSyncId = :syncId ORDER BY createdAt DESC, id DESC")
    suspend fun getVersionsForSyncIdOnce(syncId: String): List<NoteVersionEntity>

    @Query("SELECT * FROM note_versions WHERE noteSyncId = :syncId ORDER BY createdAt DESC, id DESC LIMIT 1")
    suspend fun getLatestVersionOnce(syncId: String): NoteVersionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(version: NoteVersionEntity): Long

    @Query(
        """
        DELETE FROM note_versions
        WHERE noteSyncId = :syncId
          AND id NOT IN (
              SELECT id FROM note_versions
              WHERE noteSyncId = :syncId
              ORDER BY createdAt DESC, id DESC
              LIMIT :keepCount
          )
        """
    )
    suspend fun trimOldVersions(syncId: String, keepCount: Int = 20)

    @Query("DELETE FROM note_versions WHERE noteSyncId = :syncId")
    suspend fun deleteVersionsForSyncId(syncId: String)

    @Query("DELETE FROM note_versions")
    suspend fun deleteAllVersions()
}

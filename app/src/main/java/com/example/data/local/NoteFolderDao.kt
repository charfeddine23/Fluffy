package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.NoteFolderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteFolderDao {
    @Query("SELECT * FROM note_folders ORDER BY name COLLATE NOCASE ASC, createdAt ASC")
    fun getAllFolders(): Flow<List<NoteFolderEntity>>

    @Query("SELECT * FROM note_folders ORDER BY name COLLATE NOCASE ASC, createdAt ASC")
    suspend fun getAllFoldersOnce(): List<NoteFolderEntity>

    @Query("SELECT * FROM note_folders WHERE id = :id LIMIT 1")
    suspend fun getFolderById(id: Long): NoteFolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: NoteFolderEntity): Long

    @Update
    suspend fun updateFolder(folder: NoteFolderEntity)

    @Query("UPDATE note_folders SET parentFolderId = :newParentId, updatedAt = :updatedAt WHERE parentFolderId = :oldParentId")
    suspend fun reparentChildren(oldParentId: Long, newParentId: Long?, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM note_folders WHERE id = :id")
    suspend fun deleteFolderById(id: Long)

    @Query("DELETE FROM note_folders")
    suspend fun deleteAllFolders()
}

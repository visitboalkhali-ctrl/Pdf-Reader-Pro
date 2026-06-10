package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PdfDao {

    // Favorites
    @Query("SELECT * FROM favorites ORDER BY addedTime DESC")
    fun getAllFavoritesFlow(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites ORDER BY addedTime DESC")
    suspend fun getAllFavorites(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE filePath = :filePath")
    suspend fun deleteFavoriteByPath(filePath: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE filePath = :filePath)")
    suspend fun isFavorite(filePath: String): Boolean

    // Bookmarks
    @Query("SELECT * FROM bookmarks ORDER BY pageNumber ASC")
    fun getAllBookmarksFlow(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE filePath = :filePath ORDER BY pageNumber ASC")
    fun getBookmarksForFileFlow(filePath: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Int)

    // Recent Files
    @Query("SELECT * FROM recent_files ORDER BY lastOpenedTime DESC")
    fun getRecentFilesFlow(): Flow<List<RecentFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentFile(recent: RecentFileEntity)

    @Query("DELETE FROM recent_files WHERE filePath = :filePath")
    suspend fun deleteRecentFile(filePath: String)

    @Query("SELECT * FROM recent_files WHERE filePath = :filePath LIMIT 1")
    suspend fun getRecentFile(filePath: String): RecentFileEntity?

    @Query("DELETE FROM recent_files")
    suspend fun clearRecentHistory()

    // Notes
    @Query("SELECT * FROM notes WHERE filePath = :filePath ORDER BY pageNumber ASC, createdTime DESC")
    fun getNotesForFileFlow(filePath: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY createdTime DESC")
    fun getAllNotesFlow(): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: Int)

    // Highlights
    @Query("SELECT * FROM highlights WHERE filePath = :filePath ORDER BY pageNumber ASC")
    fun getHighlightsForFileFlow(filePath: String): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights ORDER BY createdTime DESC")
    fun getAllHighlightsFlow(): Flow<List<HighlightEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHighlight(highlight: HighlightEntity)

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun deleteHighlight(id: Int)

    // Settings
    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    fun getSettingsFlow(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): SettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettings(settings: SettingsEntity)
}

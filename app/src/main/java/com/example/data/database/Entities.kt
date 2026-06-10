package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val filePath: String,
    val uriString: String,
    val name: String,
    val addedTime: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val filePath: String,
    val pageNumber: Int,
    val label: String,
    val createdTime: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_files")
data class RecentFileEntity(
    @PrimaryKey val filePath: String,
    val uriString: String,
    val name: String,
    val lastOpenedTime: Long = System.currentTimeMillis(),
    val lastReadPage: Int = 0
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val filePath: String,
    val pageNumber: Int,
    val noteText: String,
    val createdTime: Long = System.currentTimeMillis()
)

@Entity(tableName = "highlights")
data class HighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val filePath: String,
    val pageNumber: Int,
    val highlightText: String,
    val colorHex: String,
    val createdTime: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val darkTheme: Boolean = false,
    val defaultReadingModeHorizontal: Boolean = false,
    val keepScreenOn: Boolean = true,
    val defaultZoom: Float = 1.0f,
    val showRecentFiles: Boolean = true,
    val defaultSortType: String = "DATE_DESC"
)

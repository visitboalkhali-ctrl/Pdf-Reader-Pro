package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Environment
import android.util.Log
import com.example.data.database.*
import com.example.data.model.PdfFile
import com.example.data.scanner.PdfScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class PdfRepository(
    private val context: Context,
    private val pdfDao: PdfDao
) {

    private val scanner = PdfScanner(context)

    // Cached local scan of PDFs to prevent running recursive search on every single query
    private val _scannedFiles = MutableStateFlow<List<PdfFile>>(emptyList())
    val scannedFiles: StateFlow<List<PdfFile>> = _scannedFiles.asStateFlow()

    // Observe DB states
    val favoritesFlow: Flow<List<FavoriteEntity>> = pdfDao.getAllFavoritesFlow()
    val recentFilesFlow: Flow<List<RecentFileEntity>> = pdfDao.getRecentFilesFlow()
    val settingsFlow: Flow<SettingsEntity?> = pdfDao.getSettingsFlow()

    // Combined Flow containing all PDF files with live Favorite and Recent state
    val allPdfFilesFlow: Flow<List<PdfFile>> = combine(
        _scannedFiles,
        favoritesFlow,
        recentFilesFlow
    ) { scanned, favorites, recents ->
        val favMap = favorites.associateBy { it.filePath }
        val recentMap = recents.associateBy { it.filePath }

        scanned.map { file ->
            val fav = favMap[file.filePath]
            val rec = recentMap[file.filePath]
            file.copy(
                isFavorite = fav != null,
                isRecent = rec != null,
                lastReadPage = rec?.lastReadPage ?: 0,
                lastReadTime = rec?.lastOpenedTime ?: 0L
            )
        }
    }.flowOn(Dispatchers.Default)

    suspend fun refreshScan() = withContext(Dispatchers.IO) {
        try {
            val list = scanner.scanDeviceForPdfs()
            _scannedFiles.value = list
        } catch (e: Exception) {
            Log.e("PdfRepository", "Error scanning files", e)
        }
    }

    // Favorites
    suspend fun toggleFavorite(file: PdfFile) = withContext(Dispatchers.IO) {
        val isFav = pdfDao.isFavorite(file.filePath)
        if (isFav) {
            pdfDao.deleteFavoriteByPath(file.filePath)
        } else {
            pdfDao.insertFavorite(
                FavoriteEntity(
                    filePath = file.filePath,
                    uriString = file.uriString,
                    name = file.name
                )
            )
        }
    }

    suspend fun addFavorite(file: PdfFile) = withContext(Dispatchers.IO) {
        pdfDao.insertFavorite(
            FavoriteEntity(
                filePath = file.filePath,
                uriString = file.uriString,
                name = file.name
            )
        )
    }

    suspend fun removeFavorite(filePath: String) = withContext(Dispatchers.IO) {
        pdfDao.deleteFavoriteByPath(filePath)
    }

    // Recents
    suspend fun addToRecent(file: PdfFile, pageNumber: Int = 0) = withContext(Dispatchers.IO) {
        pdfDao.insertRecentFile(
            RecentFileEntity(
                filePath = file.filePath,
                uriString = file.uriString,
                name = file.name,
                lastOpenedTime = System.currentTimeMillis(),
                lastReadPage = pageNumber
            )
        )
    }

    suspend fun updateRecentPage(filePath: String, pageNumber: Int) = withContext(Dispatchers.IO) {
         val existing = pdfDao.getRecentFile(filePath)
         if (existing != null) {
              pdfDao.insertRecentFile(existing.copy(lastReadPage = pageNumber, lastOpenedTime = System.currentTimeMillis()))
         }
    }

    suspend fun removeFromRecent(filePath: String) = withContext(Dispatchers.IO) {
        pdfDao.deleteRecentFile(filePath)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        pdfDao.clearRecentHistory()
    }

    // Bookmarks
    fun getBookmarksForFile(filePath: String): Flow<List<BookmarkEntity>> = pdfDao.getBookmarksForFileFlow(filePath)
    
    fun getAllBookmarks(): Flow<List<BookmarkEntity>> = pdfDao.getAllBookmarksFlow()

    suspend fun addBookmark(filePath: String, pageNumber: Int, label: String) = withContext(Dispatchers.IO) {
        pdfDao.insertBookmark(
            BookmarkEntity(
                filePath = filePath,
                pageNumber = pageNumber,
                label = label
            )
        )
    }

    suspend fun removeBookmark(id: Int) = withContext(Dispatchers.IO) {
        pdfDao.deleteBookmark(id)
    }

    // Notes
    fun getNotesForFile(filePath: String): Flow<List<NoteEntity>> = pdfDao.getNotesForFileFlow(filePath)
    
    fun getAllNotes(): Flow<List<NoteEntity>> = pdfDao.getAllNotesFlow()

    suspend fun addNote(filePath: String, pageNumber: Int, text: String) = withContext(Dispatchers.IO) {
        pdfDao.insertNote(
            NoteEntity(
                filePath = filePath,
                pageNumber = pageNumber,
                noteText = text
            )
        )
    }

    suspend fun deleteNote(id: Int) = withContext(Dispatchers.IO) {
        pdfDao.deleteNote(id)
    }

    // Highlights
    fun getHighlightsForFile(filePath: String): Flow<List<HighlightEntity>> = pdfDao.getHighlightsForFileFlow(filePath)

    fun getAllHighlights(): Flow<List<HighlightEntity>> = pdfDao.getAllHighlightsFlow()

    suspend fun addHighlight(filePath: String, pageNumber: Int, text: String, colorHex: String) = withContext(Dispatchers.IO) {
        pdfDao.insertHighlight(
            HighlightEntity(
                filePath = filePath,
                pageNumber = pageNumber,
                highlightText = text,
                colorHex = colorHex
            )
        )
    }

    suspend fun deleteHighlight(id: Int) = withContext(Dispatchers.IO) {
        pdfDao.deleteHighlight(id)
    }

    // Settings
    suspend fun getSettings(): SettingsEntity = withContext(Dispatchers.IO) {
        pdfDao.getSettings() ?: SettingsEntity().also { pdfDao.insertSettings(it) }
    }

    suspend fun updateSettings(settings: SettingsEntity) = withContext(Dispatchers.IO) {
        pdfDao.insertSettings(settings)
    }

    // --- File Mutability Operations (Rename, Delete, Move, Copy) ---

    suspend fun deleteFile(filePath: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val file = File(filePath)
            if (file.exists() && file.isFile) {
                if (file.delete()) {
                    // Update database
                    pdfDao.deleteFavoriteByPath(filePath)
                    pdfDao.deleteRecentFile(filePath)
                    
                    // Refresh cache list
                    _scannedFiles.value = _scannedFiles.value.filterNot { it.filePath == filePath }
                    return@withContext true
                }
            }
        } catch (e: Exception) {
            Log.e("PdfRepository", "Error deleting file $filePath", e)
        }
        false
    }

    suspend fun renameFile(filePath: String, newNameWithoutExtension: String): PdfFile? = withContext(Dispatchers.IO) {
        try {
            val sourceFile = File(filePath)
            if (sourceFile.exists() && sourceFile.isFile) {
                val extension = "pdf"
                val finalName = "$newNameWithoutExtension.$extension"
                val destFile = File(sourceFile.parentFile, finalName)

                if (sourceFile.renameTo(destFile)) {
                    val updatedPath = destFile.absolutePath
                    val updatedUri = Uri.fromFile(destFile).toString()

                    // Update corresponding favorites & recents if they exist
                    val originalFav = pdfDao.isFavorite(filePath)
                    if (originalFav) {
                        pdfDao.deleteFavoriteByPath(filePath)
                        pdfDao.insertFavorite(FavoriteEntity(updatedPath, updatedUri, finalName))
                    }

                    val originalRecent = pdfDao.getRecentFile(filePath)
                    if (originalRecent != null) {
                        pdfDao.deleteRecentFile(filePath)
                        pdfDao.insertRecentFile(originalRecent.copy(filePath = updatedPath, uriString = updatedUri, name = finalName))
                    }

                    // Re-scan or manually update cache list to prevent lag
                    val updatedList = _scannedFiles.value.map { file ->
                        if (file.filePath == filePath) {
                            file.copy(filePath = updatedPath, uriString = updatedUri, name = finalName)
                        } else {
                            file
                        }
                    }
                    _scannedFiles.value = updatedList

                    return@withContext updatedList.firstOrNull { it.filePath == updatedPath }
                }
            }
        } catch (e: Exception) {
            Log.e("PdfRepository", "Error renaming file $filePath", e)
        }
        null
    }

    suspend fun copyFile(filePath: String): PdfFile? = withContext(Dispatchers.IO) {
        try {
            val sourceFile = File(filePath)
            if (sourceFile.exists() && sourceFile.isFile) {
                val parentDir = sourceFile.parentFile ?: return@withContext null
                val baseName = sourceFile.nameWithoutExtension
                val ext = sourceFile.extension
                
                // Find a non-conflicting copy name
                var index = 1
                var destFile = File(parentDir, "${baseName}_Copy.$ext")
                while (destFile.exists()) {
                    destFile = File(parentDir, "${baseName}_Copy_$index.$ext")
                    index++
                }

                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }

                // Add to internal cache list
                val newPdf = PdfFile(
                    uriString = Uri.fromFile(destFile).toString(),
                    filePath = destFile.absolutePath,
                    name = destFile.name,
                    size = destFile.length(),
                    lastModified = destFile.lastModified(),
                    totalPages = getPdfPageCount(destFile),
                    folderName = parentDir.name
                )

                _scannedFiles.value = _scannedFiles.value + newPdf
                return@withContext newPdf
            }
        } catch (e: Exception) {
            Log.e("PdfRepository", "Error copying file $filePath", e)
        }
        null
    }

    suspend fun moveFile(filePath: String, targetFolderName: String): PdfFile? = withContext(Dispatchers.IO) {
        try {
            val sourceFile = File(filePath)
            if (sourceFile.exists() && sourceFile.isFile) {
                val rootDir = Environment.getExternalStorageDirectory()
                val targetDir = File(rootDir, targetFolderName)
                
                if (!targetDir.exists()) {
                    targetDir.mkdirs()
                }

                val destFile = File(targetDir, sourceFile.name)
                if (sourceFile.renameTo(destFile)) {
                    val updatedPath = destFile.absolutePath
                    val updatedUri = Uri.fromFile(destFile).toString()

                    // Handle database sync
                    val originalFav = pdfDao.isFavorite(filePath)
                    if (originalFav) {
                        pdfDao.deleteFavoriteByPath(filePath)
                        pdfDao.insertFavorite(FavoriteEntity(updatedPath, updatedUri, destFile.name))
                    }

                    val originalRecent = pdfDao.getRecentFile(filePath)
                    if (originalRecent != null) {
                        pdfDao.deleteRecentFile(filePath)
                        pdfDao.insertRecentFile(originalRecent.copy(filePath = updatedPath, uriString = updatedUri, name = destFile.name))
                    }

                    // Update local cache
                    val updatedList = _scannedFiles.value.map { file ->
                        if (file.filePath == filePath) {
                            file.copy(filePath = updatedPath, uriString = updatedUri, folderName = targetFolderName)
                        } else {
                            file
                        }
                    }
                    _scannedFiles.value = updatedList
                    return@withContext updatedList.firstOrNull { it.filePath == updatedPath }
                }
            }
        } catch (e: Exception) {
            Log.e("PdfRepository", "Error moving file $filePath", e)
        }
        null
    }

    private fun getPdfPageCount(file: File): Int {
        var pageCount = 0
        try {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = android.graphics.pdf.PdfRenderer(pfd)
            pageCount = renderer.pageCount
            renderer.close()
            pfd.close()
        } catch (e: Exception) {
            // Ignored
        }
        return pageCount
    }
}

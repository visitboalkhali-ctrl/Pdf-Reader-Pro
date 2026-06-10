package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PdfApplication
import com.example.data.database.*
import com.example.data.model.PdfFile
import com.example.data.repository.PdfRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

class PdfViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PdfRepository = (application as PdfApplication).repository

    // UI state for screen switching
    sealed class UIState {
        object Splash : UIState()
        object Main : UIState()
        data class Reader(val pdfFile: PdfFile) : UIState()
    }

    private val _currentScreen = MutableStateFlow<UIState>(UIState.Splash)
    val currentScreen: StateFlow<UIState> = _currentScreen.asStateFlow()

    fun navigateTo(screen: UIState) {
        _currentScreen.value = screen
    }

    // Scanning progress
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    // Search and Sort options
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow("ALL") // ALL, RECENT, FAVORITE
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    // Sorting: AZ, ZA, NEWEST, OLDEST, LARGEST, SMALLEST
    private val _selectedSort = MutableStateFlow("NEWEST")
    val selectedSort: StateFlow<String> = _selectedSort.asStateFlow()

    // Multi-selection mode active state & set of selected paths
    private val _isMultiSelectMode = MutableStateFlow(false)
    val isMultiSelectMode: StateFlow<Boolean> = _isMultiSelectMode.asStateFlow()

    private val _selectedPaths = MutableStateFlow<Set<String>>(emptySet())
    val selectedPaths: StateFlow<Set<String>> = _selectedPaths.asStateFlow()

    // Load active settings
    private val _appSettings = MutableStateFlow(SettingsEntity())
    val appSettings: StateFlow<SettingsEntity> = _appSettings.asStateFlow()

    init {
        viewModelScope.launch {
            // Fetch initial settings
            val settings = repository.getSettings()
            _appSettings.value = settings
            _selectedSort.value = settings.defaultSortType
            
            // Auto scan at boot
            refreshScan()
        }
    }

    fun refreshScan() {
        viewModelScope.launch {
            _isScanning.value = true
            repository.refreshScan()
            _isScanning.value = false
        }
    }

    // Observe all matching sorted/filtered PDFs
    val filteredPdfs: StateFlow<List<PdfFile>> = combine(
        repository.allPdfFilesFlow,
        _searchQuery,
        _selectedFilter,
        _selectedSort
    ) { pdfs, query, filter, sort ->
        var list = pdfs

        // 1. Filter by Query
        if (query.isNotEmpty()) {
            list = list.filter { it.name.contains(query, ignoreCase = true) }
        }

        // 2. Filter by Category Tab
        list = when (filter) {
            "FAVORITE" -> list.filter { it.isFavorite }
            "RECENT" -> list.filter { it.isRecent }.sortedByDescending { it.lastReadTime }
            else -> list
        }

        // 3. Sort List
        list = when (sort) {
            "AZ" -> list.sortedBy { it.name.lowercase() }
            "ZA" -> list.sortedByDescending { it.name.lowercase() }
            "NEWEST" -> list.sortedByDescending { it.lastModified }
            "OLDEST" -> list.sortedBy { it.lastModified }
            "LARGEST" -> list.sortedByDescending { it.size }
            "SMALLEST" -> list.sortedBy { it.size }
            else -> list.sortedByDescending { it.lastModified }
        }
        list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Recent horizontal PDFs
    val recentPdfs: StateFlow<List<PdfFile>> = repository.allPdfFilesFlow
        .map { pdfs -> pdfs.filter { it.isRecent }.sortedByDescending { it.lastReadTime } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Folders View: Map of folderName -> List of PdfFiles
    val foldersMap: StateFlow<Map<String, List<PdfFile>>> = repository.allPdfFilesFlow
        .map { pdfs -> pdfs.groupBy { it.folderName } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // All active highlights and notes database flow
    val allBookmarks: StateFlow<List<BookmarkEntity>> = repository.getAllBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allNotes: StateFlow<List<NoteEntity>> = repository.getAllNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHighlights: StateFlow<List<HighlightEntity>> = repository.getAllHighlights()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Dashboard & Storage statistics
    data class DashboardStats(
        val totalCount: Int = 0,
        val totalSize: Long = 0L,
        val favoriteCount: Int = 0,
        val bookmarkCount: Int = 0,
        val recentCount: Int = 0,
        val largestFile: PdfFile? = null,
        val newestFile: PdfFile? = null,
        val oldestFile: PdfFile? = null
    )

    val dashboardStats: StateFlow<DashboardStats> = combine(
        repository.allPdfFilesFlow,
        favoritesFlow(),
        repository.getAllBookmarks(),
        repository.recentFilesFlow
    ) { pdfs, favorites, bookmarks, recents ->
        if (pdfs.isEmpty()) return@combine DashboardStats()

        val totalSize = pdfs.sumOf { it.size }
        val largest = pdfs.maxByOrNull { it.size }
        val newest = pdfs.maxByOrNull { it.lastModified }
        val oldest = pdfs.minByOrNull { it.lastModified }

        DashboardStats(
            totalCount = pdfs.size,
            totalSize = totalSize,
            favoriteCount = favorites.size,
            bookmarkCount = bookmarks.size,
            recentCount = recents.size,
            largestFile = largest,
            newestFile = newest,
            oldestFile = oldest
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    private fun favoritesFlow(): Flow<List<FavoriteEntity>> = repository.favoritesFlow

    // Update query / filter / sorted
    fun updateQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun updateSort(sort: String) {
        _selectedSort.value = sort
        viewModelScope.launch {
            repository.updateSettings(_appSettings.value.copy(defaultSortType = sort))
        }
    }

    // Toggle Favorite Action
    fun toggleFavorite(file: PdfFile) {
        viewModelScope.launch {
            repository.toggleFavorite(file)
        }
    }

    // Add to recent activity history
    fun addToRecent(file: PdfFile, lastReadPage: Int = 0) {
        viewModelScope.launch {
            repository.addToRecent(file, lastReadPage)
        }
    }

    fun updateRecentPage(filePath: String, pageNumber: Int) {
         viewModelScope.launch {
             repository.updateRecentPage(filePath, pageNumber)
         }
    }

    // Delete a single file
    fun deletePdf(file: PdfFile, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteFile(file.filePath)
            onComplete(result)
        }
    }

    // Rename file
    fun renamePdf(file: PdfFile, newName: String, onComplete: (PdfFile?) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.renameFile(file.filePath, newName)
            onComplete(result)
        }
    }

    // Duplicate File
    fun copyPdf(file: PdfFile, onComplete: (PdfFile?) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.copyFile(file.filePath)
            onComplete(result)
        }
    }

    // Move file
    fun movePdf(file: PdfFile, targetFolder: String, onComplete: (PdfFile?) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.moveFile(file.filePath, targetFolder)
            onComplete(result)
        }
    }

    // Multi-select actions
    fun toggleMultiSelectMode() {
        _isMultiSelectMode.value = !_isMultiSelectMode.value
        _selectedPaths.value = emptySet()
    }

    fun toggleSelectFile(filePath: String) {
        val currentSet = _selectedPaths.value
        if (currentSet.contains(filePath)) {
            _selectedPaths.value = currentSet - filePath
        } else {
            _selectedPaths.value = currentSet + filePath
        }
    }

    fun selectAllFiles(files: List<PdfFile>) {
        _selectedPaths.value = files.map { it.filePath }.toSet()
    }

    fun clearSelections() {
        _selectedPaths.value = emptySet()
    }

    fun deleteSelectedFiles(onComplete: (Int) -> Unit) {
        viewModelScope.launch {
            val paths = _selectedPaths.value
            var successCount = 0
            for (path in paths) {
                if (repository.deleteFile(path)) {
                    successCount++
                }
            }
            toggleMultiSelectMode()
            onComplete(successCount)
        }
    }

    fun favoriteSelectedFiles() {
        viewModelScope.launch {
            val paths = _selectedPaths.value
            val pdfs = filteredPdfs.value.associateBy { it.filePath }
            for (path in paths) {
                val file = pdfs[path]
                if (file != null && !file.isFavorite) {
                    repository.addFavorite(file)
                }
            }
            toggleMultiSelectMode()
        }
    }

    // Bookmarks, Notes, Highlights within individual PDFs
    fun getBookmarksForFile(filePath: String): Flow<List<BookmarkEntity>> = repository.getBookmarksForFile(filePath)
    fun getNotesForFile(filePath: String): Flow<List<NoteEntity>> = repository.getNotesForFile(filePath)
    fun getHighlightsForFile(filePath: String): Flow<List<HighlightEntity>> = repository.getHighlightsForFile(filePath)

    fun addBookmark(filePath: String, pageNumber: Int, label: String) {
        viewModelScope.launch {
            repository.addBookmark(filePath, pageNumber, label)
        }
    }

    fun deleteBookmark(id: Int) {
        viewModelScope.launch {
            repository.removeBookmark(id)
        }
    }

    fun addNote(filePath: String, pageNumber: Int, text: String) {
        viewModelScope.launch {
            repository.addNote(filePath, pageNumber, text)
        }
    }

    fun deleteNote(id: Int) {
        viewModelScope.launch {
            repository.deleteNote(id)
        }
    }

    fun addHighlight(filePath: String, pageNumber: Int, text: String, colorHex: String) {
        viewModelScope.launch {
            repository.addHighlight(filePath, pageNumber, text, colorHex)
        }
    }

    fun deleteHighlight(id: Int) {
        viewModelScope.launch {
            repository.deleteHighlight(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    // Save and load Settings
    fun updateThemeSetting(darkTheme: Boolean) {
        viewModelScope.launch {
            val updated = _appSettings.value.copy(darkTheme = darkTheme)
            _appSettings.value = updated
            repository.updateSettings(updated)
        }
    }

    fun updateReadingModeSetting(horizontal: Boolean) {
        viewModelScope.launch {
            val updated = _appSettings.value.copy(defaultReadingModeHorizontal = horizontal)
            _appSettings.value = updated
            repository.updateSettings(updated)
        }
    }

    fun updateKeepScreenOnSetting(keepOn: Boolean) {
        viewModelScope.launch {
            val updated = _appSettings.value.copy(keepScreenOn = keepOn)
            _appSettings.value = updated
            repository.updateSettings(updated)
        }
    }

    fun updateDefaultZoomSetting(zoom: Float) {
        viewModelScope.launch {
            val updated = _appSettings.value.copy(defaultZoom = zoom)
            _appSettings.value = updated
            repository.updateSettings(updated)
        }
    }

    fun updateShowRecentSetting(show: Boolean) {
        viewModelScope.launch {
            val updated = _appSettings.value.copy(showRecentFiles = show)
            _appSettings.value = updated
            repository.updateSettings(updated)
        }
    }
}

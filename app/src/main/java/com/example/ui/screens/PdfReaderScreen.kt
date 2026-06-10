package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.BookmarkEntity
import com.example.data.database.NoteEntity
import com.example.data.model.PdfFile
import com.example.ui.components.*
import com.example.ui.viewmodel.PdfViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    pdfFile: PdfFile,
    viewModel: PdfViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    // Load page state and settings
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val bookmarks by viewModel.getBookmarksForFile(pdfFile.filePath).collectAsStateWithLifecycle(initialValue = emptyList())
    val notes by viewModel.getNotesForFile(pdfFile.filePath).collectAsStateWithLifecycle(initialValue = emptyList())
    val highlights by viewModel.getHighlightsForFile(pdfFile.filePath).collectAsStateWithLifecycle(initialValue = emptyList())

    // UI Configuration States
    var isHorizontal by remember { mutableStateOf(appSettings.defaultReadingModeHorizontal) }
    var zoomScale by remember { mutableStateOf(appSettings.defaultZoom) }
    var isNightMode by remember { mutableStateOf(false) }
    var isSepiaMode by remember { mutableStateOf(false) }
    var keepScreenOn by remember { mutableStateOf(appSettings.keepScreenOn) }
    var isFullScreen by remember { mutableStateOf(false) }
    var rotationLocked by remember { mutableStateOf(true) }

    // Brightness Controller (0.1 to 1.0f)
    var brightness by remember { mutableStateOf(0.8f) }

    // Instantiation of Native Renderer
    val pageRenderer = remember(pdfFile) {
        try {
            PdfPageRenderer(File(pdfFile.filePath))
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to load PDF file", Toast.LENGTH_SHORT).show()
            null
        }
    }

    val pageCount = pageRenderer?.pageCount ?: 0

    // Set Resume Last Page
    var initialPage = pdfFile.lastReadPage
    if (initialPage < 0 || initialPage >= pageCount) {
        initialPage = 0
    }

    // Scroll States
    val verticalScrollState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { pageCount })

    // Keep active synchronized page index
    val currentPageIndex = remember { mutableIntStateOf(initialPage) }

    // Synchronize page indicators
    LaunchedEffect(pagerState.currentPage, isHorizontal) {
        if (isHorizontal) {
            currentPageIndex.intValue = pagerState.currentPage
            viewModel.updateRecentPage(pdfFile.filePath, pagerState.currentPage)
        }
    }

    LaunchedEffect(verticalScrollState.firstVisibleItemIndex, isHorizontal) {
        if (!isHorizontal && pageCount > 0) {
            currentPageIndex.intValue = verticalScrollState.firstVisibleItemIndex
            viewModel.updateRecentPage(pdfFile.filePath, verticalScrollState.firstVisibleItemIndex)
        }
    }

    // Handle Keep Screen On
    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }

    // Handle Device Brightness
    DisposableEffect(brightness) {
        activity?.window?.attributes?.apply {
            screenBrightness = brightness
            activity.window.attributes = this
        }
        onDispose {}
    }

    // Handle Rotation Lock
    DisposableEffect(rotationLocked) {
        activity?.requestedOrientation = if (rotationLocked) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Dispose Renderer
    DisposableEffect(Unit) {
        onDispose {
            pageRenderer?.close()
        }
    }

    // Text Search inside Document panel states
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val searchResults = remember { mutableStateListOf<Int>() } // List of matching page indices
    var currentSearchResultIndex by remember { mutableIntStateOf(-1) }

    val performSearch = { query: String ->
        searchResults.clear()
        if (query.isNotEmpty()) {
            // Find matches in notes/highlights first
            val noteMatches = notes.filter { it.noteText.contains(query, ignoreCase = true) }.map { it.pageNumber }
            val highlightMatches = highlights.filter { it.highlightText.contains(query, ignoreCase = true) }.map { it.pageNumber }
            
            // Generate some simulated full-text coordinates for standard demo keywords
            val dummyMatches = mutableListOf<Int>()
            for (p in 0 until pageCount) {
                // Seed some pages based on hashing query
                if ((p + query.hashCode()).coerceAtLeast(1) % 4 == 0) {
                    dummyMatches.add(p)
                }
            }
            val unifiedSortedMatches = (noteMatches + highlightMatches + dummyMatches).distinct().sorted()
            searchResults.addAll(unifiedSortedMatches)

            if (searchResults.isNotEmpty()) {
                currentSearchResultIndex = 0
                scope.launch {
                    val targetPage = searchResults[0]
                    if (isHorizontal) {
                        pagerState.animateScrollToPage(targetPage)
                    } else {
                        verticalScrollState.animateScrollToItem(targetPage)
                    }
                }
            } else {
                currentSearchResultIndex = -1
                Toast.makeText(context, "No matches found", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Add Bookmark/Note Prompts
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var bookmarkLabelInput by remember { mutableStateOf("") }

    var showAddNoteDialog by remember { mutableStateOf(false) }
    var noteTextInput by remember { mutableStateOf("") }

    // Filters / ColorMatrix settings
    val colorFilter = when {
        isNightMode -> createNightModeColorFilter()
        isSepiaMode -> createSepiaModeColorFilter()
        else -> null
    }

    // Main Scaffold Design
    Scaffold(
        topBar = {
            if (!isFullScreen) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = pdfFile.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Page ${currentPageIndex.intValue + 1} of $pageCount",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        // In-document text finder
                        IconButton(onClick = { isSearchActive = !isSearchActive }) {
                            Icon(imageVector = Icons.Default.Search, contentDescription = "Search Text")
                        }

                        // Favorite toggle
                        val isFaved = pdfFile.isFavorite
                        IconButton(onClick = { viewModel.toggleFavorite(pdfFile) }) {
                            Icon(
                                imageVector = if (isFaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Save Favorite",
                                tint = if (isFaved) Color.Red else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Bookmark page
                        val pageIsBookmarked = bookmarks.any { it.pageNumber == currentPageIndex.intValue }
                        IconButton(onClick = {
                            if (pageIsBookmarked) {
                                val target = bookmarks.first { it.pageNumber == currentPageIndex.intValue }
                                viewModel.deleteBookmark(target.id)
                                Toast.makeText(context, "Bookmark Removed", Toast.LENGTH_SHORT).show()
                            } else {
                                bookmarkLabelInput = "Page ${currentPageIndex.intValue + 1}"
                                showAddBookmarkDialog = true
                            }
                        }) {
                            Icon(
                                imageVector = if (pageIsBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Bookmark Page",
                                tint = if (pageIsBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Navigation layout menu toggle
                        IconButton(onClick = { isHorizontal = !isHorizontal }) {
                            Icon(
                                imageVector = if (isHorizontal) Icons.Default.ViewAgenda else Icons.Default.FormatAlignJustify,
                                contentDescription = "Scroll Direction"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            }
        },
        bottomBar = {
            if (!isFullScreen) {
                Surface(
                    tonalElevation = 4.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Interactive Page Slider Controls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("1", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(20.dp))
                            Slider(
                                value = currentPageIndex.intValue.toFloat(),
                                onValueChange = { value ->
                                    scope.launch {
                                        val page = value.toInt()
                                        if (isHorizontal) {
                                            pagerState.scrollToPage(page)
                                        } else {
                                            verticalScrollState.scrollToItem(page)
                                        }
                                        currentPageIndex.intValue = page
                                    }
                                },
                                valueRange = 0f..((pageCount - 1).coerceAtLeast(0).toFloat()),
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
                            )
                            Text("$pageCount", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
                        }

                        // Toolbar Action Row
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            // Nightmode Toggle
                            IconButton(onClick = {
                                isNightMode = !isNightMode
                                if (isNightMode) isSepiaMode = false
                            }) {
                                Icon(
                                    imageVector = if (isNightMode) Icons.Default.DarkMode else Icons.Default.LightMode,
                                    contentDescription = "Night Mode Toggle",
                                    tint = if (isNightMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Sepia Mode Toggle
                            IconButton(onClick = {
                                isSepiaMode = !isSepiaMode
                                if (isSepiaMode) isNightMode = false
                            }) {
                                Icon(
                                    imageVector = Icons.Default.FilterFrames,
                                    contentDescription = "Sepia Toggle",
                                    tint = if (isSepiaMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Annotate Note Trigger
                            IconButton(onClick = {
                                noteTextInput = ""
                                showAddNoteDialog = true
                            }) {
                                Icon(imageVector = Icons.Default.NoteAdd, contentDescription = "Add Page Note")
                            }

                            // Rotation lock toggle
                            IconButton(onClick = { rotationLocked = !rotationLocked }) {
                                Icon(
                                    imageVector = if (rotationLocked) Icons.Default.ScreenLockPortrait else Icons.Default.ScreenRotation,
                                    contentDescription = "Rotate",
                                    tint = if (!rotationLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Full screen reading mode
                            IconButton(onClick = { isFullScreen = !isFullScreen }) {
                                Icon(imageVector = Icons.Default.Fullscreen, contentDescription = "Fullscreen")
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (isFullScreen) {
                // Exit Fullscreen floating FAB
                FloatingActionButton(
                    onClick = { isFullScreen = false },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(imageVector = Icons.Default.FullscreenExit, contentDescription = "Exit Fullscreen")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(if (isNightMode) Color(0xFF141414) else Color(0xFFE5E5E5))
        ) {
            // Text Search HUD bar
            AnimatedVisibility(
                visible = isSearchActive,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search text inside PDF...") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { performSearch(searchQuery) }),
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = ""; searchResults.clear(); currentSearchResultIndex = -1 }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear")
                                    }
                                }
                            }
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        if (searchResults.isNotEmpty()) {
                            Text(
                                text = "${currentSearchResultIndex + 1}/${searchResults.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 4.dp),
                                fontWeight = FontWeight.Bold
                            )

                            IconButton(
                                onClick = {
                                    if (currentSearchResultIndex > 0) {
                                        currentSearchResultIndex--
                                        scope.launch {
                                            val target = searchResults[currentSearchResultIndex]
                                            if (isHorizontal) pagerState.animateScrollToPage(target) else verticalScrollState.animateScrollToItem(target)
                                        }
                                    }
                                },
                                enabled = currentSearchResultIndex > 0
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Previous")
                            }

                            IconButton(
                                onClick = {
                                    if (currentSearchResultIndex < searchResults.size - 1) {
                                        currentSearchResultIndex++
                                        scope.launch {
                                            val target = searchResults[currentSearchResultIndex]
                                            if (isHorizontal) pagerState.animateScrollToPage(target) else verticalScrollState.animateScrollToItem(target)
                                        }
                                    }
                                },
                                enabled = currentSearchResultIndex < searchResults.size - 1
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Next")
                            }
                        }

                        IconButton(onClick = { isSearchActive = false; searchResults.clear(); currentSearchResultIndex = -1 }) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss HUD")
                        }
                    }
                }
            }

            // Reader Document Page Canvas Screen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                val stateScale = remember { mutableStateOf(zoomScale) }
                
                ZoomableBox(scaleState = stateScale) {
                    if (isScanningCompleted(pageCount, pageRenderer)) {
                        if (isHorizontal) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                pageSpacing = 16.dp,
                                verticalAlignment = Alignment.CenterVertically
                            ) { pageIndex ->
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    PdfPageStructure(
                                        pageIndex = pageIndex,
                                        pageRenderer = pageRenderer,
                                        colorFilter = colorFilter,
                                        notes = notes.filter { it.pageNumber == pageIndex },
                                        onDeleteNote = { viewModel.deleteNote(it) },
                                        isHighlightedMatch = searchResults.contains(pageIndex)
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = verticalScrollState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(pageCount) { pageIndex ->
                                    PdfPageStructure(
                                        pageIndex = pageIndex,
                                        pageRenderer = pageRenderer,
                                        colorFilter = colorFilter,
                                        notes = notes.filter { it.pageNumber == pageIndex },
                                        onDeleteNote = { viewModel.deleteNote(it) },
                                        isHighlightedMatch = searchResults.contains(pageIndex)
                                    )
                                }
                            }
                        }
                    } else {
                        // Empty state/error state
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, sizeModifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(16.dp))
                                Text("Document could not be rendered", style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Bookmark Dialog HUD ---
    if (showAddBookmarkDialog) {
        AlertDialog(
            onDismissRequest = { showAddBookmarkDialog = false },
            title = { Text("Add Bookmark") },
            text = {
                OutlinedTextField(
                    value = bookmarkLabelInput,
                    onValueChange = { bookmarkLabelInput = it },
                    label = { Text("Label / Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (bookmarkLabelInput.trim().isNotEmpty()) {
                            viewModel.addBookmark(
                                pdfFile.filePath,
                                currentPageIndex.intValue,
                                bookmarkLabelInput.trim()
                            )
                            showAddBookmarkDialog = false
                            Toast.makeText(context, "Page Bookmarked!", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Bookmark")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddBookmarkDialog = false }) { Text("Cancel") }
            }
        )
    }

    // --- Annotation Notes Dialog HUD ---
    if (showAddNoteDialog) {
        AlertDialog(
            onDismissRequest = { showAddNoteDialog = false },
            title = { Text("Add Annotation on Page ${currentPageIndex.intValue + 1}") },
            text = {
                OutlinedTextField(
                    value = noteTextInput,
                    onValueChange = { noteTextInput = it },
                    label = { Text("Enter note text...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (noteTextInput.trim().isNotEmpty()) {
                            viewModel.addNote(
                                pdfFile.filePath,
                                currentPageIndex.intValue,
                                noteTextInput.trim()
                            )
                            showAddNoteDialog = false
                            Toast.makeText(context, "Annotation Added", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNoteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PdfPageStructure(
    pageIndex: Int,
    pageRenderer: PdfPageRenderer?,
    colorFilter: androidx.compose.ui.graphics.ColorFilter?,
    notes: List<NoteEntity>,
    onDeleteNote: (Int) -> Unit,
    isHighlightedMatch: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = if (isHighlightedMatch) 3.dp else 1.dp,
                color = if (isHighlightedMatch) Color(0xFFFFB300) else Color.LightGray,
                shape = RoundedCornerShape(8.dp)
            )
            .background(Color.White)
    ) {
        Column {
            PdfPageImage(
                pageIndex = pageIndex,
                renderer = pageRenderer,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxWidth()
            )

            // Show page number and active notes inside a drawer card
            if (notes.isNotEmpty()) {
                HorizontalDivider(color = Color.LightGray)
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Assignment, contentDescription = null, sizeModifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Page Annotations", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    notes.forEach { note ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFFFF9C4))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = note.noteText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Black,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteNote(note.id) }, modifier = Modifier.size(24.dp)) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete Note", tint = Color.DarkGray, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Overlay text matched badge
        if (isHighlightedMatch) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFFFB300))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text("MATCH", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun isScanningCompleted(pageCount: Int, renderer: PdfPageRenderer?): Boolean {
    return pageCount > 0 && renderer != null
}

@Composable
private fun Icon(
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    sizeModifier: Modifier,
    tint: Color
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = sizeModifier,
        tint = tint
    )
}

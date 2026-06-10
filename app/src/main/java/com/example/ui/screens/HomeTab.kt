package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PdfFile
import com.example.ui.viewmodel.PdfViewModel
import com.example.ui.theme.*
import java.io.File

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeTab(
    viewModel: PdfViewModel,
    onOpenPdf: (PdfFile) -> Unit,
    onNavigateToDashboard: () -> Unit
) {
    val context = LocalContext.current
    
    // ViewModel states
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedSort by viewModel.selectedSort.collectAsStateWithLifecycle()
    
    val allPdfs by viewModel.filteredPdfs.collectAsStateWithLifecycle()
    val recentPdfs by viewModel.recentPdfs.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    // Multi select state
    val isMultiSelect by viewModel.isMultiSelectMode.collectAsStateWithLifecycle()
    val selectedPaths by viewModel.selectedPaths.collectAsStateWithLifecycle()

    // File operation sheet/dialog states
    var activeActionFile by remember { mutableStateOf<PdfFile?>(null) }
    var showActionMenu by remember { mutableStateOf(false) }
    
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInputName by remember { mutableStateOf("") }

    var showMoveDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    val openActionMenu = { file: PdfFile ->
        activeActionFile = file
        showActionMenu = true
    }

    Scaffold(
        topBar = {
            Column {
                if (isMultiSelect) {
                    // Multi-selection Contextual Action Bar
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        ) {
                            IconButton(onClick = { viewModel.toggleMultiSelectMode() }) {
                                Icon(Icons.Default.Close, contentDescription = "Close selection")
                            }
                            Text(
                                text = "${selectedPaths.size} selected",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.selectAllFiles(allPdfs) }) {
                                Icon(Icons.Default.SelectAll, contentDescription = "Select All")
                            }
                            IconButton(
                                onClick = {
                                    viewModel.favoriteSelectedFiles()
                                    Toast.makeText(context, "Added to Favorites", Toast.LENGTH_SHORT).show()
                                },
                                enabled = selectedPaths.isNotEmpty()
                            ) {
                                Icon(Icons.Default.Favorite, contentDescription = "Favorite selected")
                            }
                            IconButton(
                                onClick = {
                                    shareMultipleFiles(context, allPdfs.filter { selectedPaths.contains(it.filePath) })
                                    viewModel.toggleMultiSelectMode()
                                },
                                enabled = selectedPaths.isNotEmpty()
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share selected")
                            }
                            IconButton(
                                onClick = {
                                    if (selectedPaths.isNotEmpty()) {
                                        viewModel.deleteSelectedFiles { count ->
                                            Toast.makeText(context, "Deleted $count files", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                enabled = selectedPaths.isNotEmpty()
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                } else {
                    // Standard Home Header
                    val darkTheme = isSystemInDarkTheme()
                    TopAppBar(
                        title = {
                            Text(
                                "PDF Reader Pro",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        actions = {
                            IconButton(onClick = { viewModel.refreshScan() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Force scan storage")
                            }
                            Box {
                                IconButton(onClick = { showSortMenu = true }) {
                                    Icon(Icons.Default.Sort, contentDescription = "Sort Options")
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Sort A-Z", fontWeight = if (selectedSort == "AZ") FontWeight.Bold else FontWeight.Normal) },
                                        onClick = { viewModel.updateSort("AZ"); showSortMenu = false },
                                        leadingIcon = { Icon(Icons.Default.SortByAlpha, null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Sort Z-A", fontWeight = if (selectedSort == "ZA") FontWeight.Bold else FontWeight.Normal) },
                                        onClick = { viewModel.updateSort("ZA"); showSortMenu = false },
                                        leadingIcon = { Icon(Icons.Default.SortByAlpha, null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Newest Modified", fontWeight = if (selectedSort == "NEWEST") FontWeight.Bold else FontWeight.Normal) },
                                        onClick = { viewModel.updateSort("NEWEST"); showSortMenu = false },
                                        leadingIcon = { Icon(Icons.Default.CalendarToday, null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Oldest Modified", fontWeight = if (selectedSort == "OLDEST") FontWeight.Bold else FontWeight.Normal) },
                                        onClick = { viewModel.updateSort("OLDEST"); showSortMenu = false },
                                        leadingIcon = { Icon(Icons.Default.CalendarToday, null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Largest Size", fontWeight = if (selectedSort == "LARGEST") FontWeight.Bold else FontWeight.Normal) },
                                        onClick = { viewModel.updateSort("LARGEST"); showSortMenu = false },
                                        leadingIcon = { Icon(Icons.Default.DataUsage, null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Smallest Size", fontWeight = if (selectedSort == "SMALLEST") FontWeight.Bold else FontWeight.Normal) },
                                        onClick = { viewModel.updateSort("SMALLEST"); showSortMenu = false },
                                        leadingIcon = { Icon(Icons.Default.DataUsage, null) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (darkTheme) BentoBlueLightDark else BentoBlueLight)
                                    .clickable { onNavigateToDashboard() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Dashboard,
                                    contentDescription = "Workspace Dashboard",
                                    tint = if (darkTheme) Color.White else BentoBlueDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                    )
                }

                // Inline Search Bar styled as Bento
                val darkTheme = isSystemInDarkTheme()
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.updateQuery(it) },
                    placeholder = { Text("Search your documents...", style = MaterialTheme.typography.bodyMedium, color = if (darkTheme) BentoTextSecondaryDark else BentoTextSecondary) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = if (darkTheme) BentoTextSecondaryDark else BentoTextSecondary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search query")
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = if (darkTheme) BentoBluePrimaryDark else BentoBluePrimary,
                        unfocusedBorderColor = if (darkTheme) BentoBorderDark else BentoBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(24.dp)
                )

                // Navigation Filter Chips Room (All, Recent, Favorite)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == "ALL",
                        onClick = { viewModel.updateFilter("ALL") },
                        label = { Text("All PDFs") }
                    )
                    FilterChip(
                        selected = selectedFilter == "RECENT",
                        onClick = { viewModel.updateFilter("RECENT") },
                        label = { Text("Recents") }
                    )
                    FilterChip(
                        selected = selectedFilter == "FAVORITE",
                        onClick = { viewModel.updateFilter("FAVORITE") },
                        label = { Text("Favorites") }
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // Under-scanner notification loader
            if (isScanning && allPdfs.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Scanning memory folders for PDFs...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            } else if (allPdfs.isEmpty() && searchQuery.isNotEmpty()) {
                // Empty search outcome
                item {
                    EmptyBoxUI(title = "No search results", desc = "We couldn't find any PDF matching '$searchQuery'. Try checking spelling.")
                }
            } else if (allPdfs.isEmpty() && !isScanning) {
                // Empty database scanner outcome
                item {
                    EmptyBoxUI(
                        title = "No PDFs Found",
                        desc = "No PDF documents were found in storage. Enable 'All Files Access' in settings or drop some files in the Documents directory."
                    )
                }
            } else {
                // Display Horizontal "Recent Files" drawer
                if (appSettings.showRecentFiles && recentPdfs.isNotEmpty() && !isMultiSelect && searchQuery.isEmpty() && selectedFilter == "ALL") {
                    item {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Text(
                                text = "Recently Opened",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recentPdfs) { file ->
                                    RecentPdfCard(
                                        file = file,
                                        onClick = { onOpenPdf(file); viewModel.addToRecent(file) },
                                        onMoreClick = { openActionMenu(file) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Display Vertical List Header
                if (selectedFilter == "ALL" && searchQuery.isEmpty()) {
                    item {
                        Text(
                            text = "All PDF files",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Render matching PDFs
                items(allPdfs, key = { it.filePath }) { file ->
                    val isSelected = selectedPaths.contains(file.filePath)
                    
                    PdfListItemCard(
                        file = file,
                        isSelected = isSelected,
                        isMultiSelectMode = isMultiSelect,
                        onClick = {
                            if (isMultiSelect) {
                                viewModel.toggleSelectFile(file.filePath)
                            } else {
                                viewModel.addToRecent(file)
                                onOpenPdf(file)
                            }
                        },
                        onLongClick = {
                            if (!isMultiSelect) {
                                viewModel.toggleMultiSelectMode()
                            }
                            viewModel.toggleSelectFile(file.filePath)
                        },
                        onMoreClick = { openActionMenu(file) }
                    )
                }
            }
        }
    }

    // --- Bottom Sheet Actions Drawer ---
    if (showActionMenu && activeActionFile != null) {
        val file = activeActionFile!!
        ModalBottomSheet(
            onDismissRequest = { showActionMenu = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                // Header Details
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${file.formattedSize}  •  Page count: ${file.totalPages}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                
                HorizontalDivider()

                // Operations Row
                DropdownMenuItem(
                    text = { Text("Open & Read Viewer") },
                    onClick = { showActionMenu = false; viewModel.addToRecent(file); onOpenPdf(file) },
                    leadingIcon = { Icon(Icons.Default.Book, null) }
                )

                val favText = if (file.isFavorite) "Delete from Favorites" else "Add to Favorites"
                DropdownMenuItem(
                    text = { Text(favText) },
                    onClick = {
                        viewModel.toggleFavorite(file)
                        showActionMenu = false
                        Toast.makeText(context, if (file.isFavorite) "Removed Favorite" else "Added Favorite", Toast.LENGTH_SHORT).show()
                    },
                    leadingIcon = { Icon(if (file.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if (file.isFavorite) Color.Red else LocalContentColor.current) }
                )

                DropdownMenuItem(
                    text = { Text("Share PDF File") },
                    onClick = {
                        showActionMenu = false
                        shareSingleFile(context, file)
                    },
                    leadingIcon = { Icon(Icons.Default.Share, null) }
                )

                DropdownMenuItem(
                    text = { Text("Rename PDF File") },
                    onClick = {
                        showActionMenu = false
                        renameInputName = file.name.substringBeforeLast(".pdf")
                        showRenameDialog = true
                    },
                    leadingIcon = { Icon(Icons.Default.Edit, null) }
                )

                DropdownMenuItem(
                    text = { Text("Move PDF File") },
                    onClick = {
                        showActionMenu = false
                        showMoveDialog = true
                    },
                    leadingIcon = { Icon(Icons.Default.DriveFileMove, null) }
                )

                DropdownMenuItem(
                    text = { Text("Duplicate File Copy") },
                    onClick = {
                        showActionMenu = false
                        viewModel.copyPdf(file) { copied ->
                            if (copied != null) Toast.makeText(context, "Copied file!", Toast.LENGTH_SHORT).show()
                            else Toast.makeText(context, "Failed to copy file", Toast.LENGTH_SHORT).show()
                        }
                    },
                    leadingIcon = { Icon(Icons.Default.ContentCopy, null) }
                )

                DropdownMenuItem(
                    text = { Text("Delete PDF Document", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        showActionMenu = false
                        showDeleteDialog = true
                    },
                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }
                )
            }
        }
    }

    // --- Rename Dialog Box ---
    if (showRenameDialog && activeActionFile != null) {
        val file = activeActionFile!!
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename PDF Document") },
            text = {
                OutlinedTextField(
                    value = renameInputName,
                    onValueChange = { renameInputName = it },
                    label = { Text("Document name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = renameInputName.trim()
                        if (trimmed.isNotEmpty()) {
                            viewModel.renamePdf(file, trimmed) { renamed ->
                                if (renamed != null) {
                                    Toast.makeText(context, "Successful rename!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Failed to rename block", Toast.LENGTH_SHORT).show()
                                }
                            }
                            showRenameDialog = false
                        }
                    }
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    // --- Move File Target Dialogue ---
    if (showMoveDialog && activeActionFile != null) {
        val file = activeActionFile!!
        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            title = { Text("Move PDF File to Folder") },
            text = {
                Column {
                    Text("Select storage destination folder:")
                    Spacer(modifier = Modifier.height(12.dp))
                    listOf("Downloads", "Documents", "Books", "Study Materials", "WhatsApp Documents").forEach { folder ->
                        TextButton(
                            onClick = {
                                viewModel.movePdf(file, folder) { moved ->
                                    if (moved != null) {
                                        Toast.makeText(context, "Moved to $folder successfully!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Failed to move file", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                showMoveDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(folder, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMoveDialog = false }) { Text("Cancel") }
            }
        )
    }

    // --- Delete Confirmation Dialog Box ---
    if (showDeleteDialog && activeActionFile != null) {
        val file = activeActionFile!!
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete PDF File?") },
            text = { Text("Are you sure you want to permanently delete '${file.name}'? This action cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        viewModel.deletePdf(file) { success ->
                            if (success) {
                                Toast.makeText(context, "File deleted", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Permission error deleting file", Toast.LENGTH_SHORT).show()
                            }
                        }
                        showDeleteDialog = false
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun RecentPdfCard(
    file: PdfFile,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val darkTheme = isSystemInDarkTheme()
    Card(
        modifier = Modifier
            .width(168.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, if (darkTheme) BentoBorderDark else BentoBorder),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (darkTheme) Color(0xFF251A1A) else Color(0xFFFFF1F1)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = if (darkTheme) Color(0xFFFFB4AB) else Color(0xFFBA1A1A),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "PDF",
                        color = if (darkTheme) Color(0xFFFFB4AB) else Color(0xFFBA1A1A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                
                // Overlay Page progress
                if (file.lastReadPage > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (darkTheme) BentoBluePrimaryDark else BentoBluePrimary)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "P. ${file.lastReadPage + 1}",
                            color = if (darkTheme) Color.Black else Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = file.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onMoreClick, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Default.MoreVert, 
                        contentDescription = "Menu options", 
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = "${file.formattedSize} • ${file.totalPages} p.", 
                fontSize = 10.sp, 
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PdfListItemCard(
    file: PdfFile,
    isSelected: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val darkTheme = isSystemInDarkTheme()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            if (isSelected) (if (darkTheme) BentoBluePrimaryDark else BentoBluePrimary)
            else (if (darkTheme) BentoBorderDark else BentoBorder)
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                (if (darkTheme) BentoBluePrimaryDark else BentoBluePrimary).copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox or PDF custom render icon
            if (isMultiSelectMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() }
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (darkTheme) Color(0xFF251A1A) else Color(0xFFFFF1F1))
                        .border(
                            1.dp, 
                            if (darkTheme) Color(0xFF452222) else Color(0xFFFFDAD6), 
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "PDF",
                        color = if (darkTheme) Color(0xFFFFB4AB) else Color(0xFFBA1A1A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${file.formattedSize}  •  ${file.folderName}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    if (file.lastReadPage > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (darkTheme) Color(0xFF1E2F1E) else Color(0xFFE8F5E9))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Page ${file.lastReadPage + 1}/${file.totalPages}",
                                color = if (darkTheme) Color(0xFF81C784) else Color(0xFF2E7D32),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (!isMultiSelectMode) {
                IconButton(onClick = onMoreClick) {
                    Icon(
                        imageVector = Icons.Default.MoreVert, 
                        contentDescription = "Menu options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyBoxUI(title: String, desc: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Default.FindInPage, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(16.dp))
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Text(desc, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// Intent sharing helpers
private fun shareSingleFile(context: Context, file: PdfFile) {
    try {
        val sharedFile = File(file.filePath)
        if (sharedFile.exists()) {
            val fileUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                sharedFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, fileUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share PDF File"))
        } else {
            Toast.makeText(context, "File path not shared or not exists", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Error sharing file path: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun shareMultipleFiles(context: Context, files: List<PdfFile>) {
    try {
        val uris = ArrayList<Uri>()
        for (file in files) {
            val f = File(file.filePath)
            if (f.exists()) {
                val u = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    f
                )
                uris.add(u)
            }
        }
        if (uris.isNotEmpty()) {
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "application/pdf"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Multiple PDF Files"))
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Sharing failed: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

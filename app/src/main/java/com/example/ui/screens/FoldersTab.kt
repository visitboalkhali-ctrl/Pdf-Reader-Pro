package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PdfFile
import com.example.ui.viewmodel.PdfViewModel
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersTab(
    viewModel: PdfViewModel,
    onOpenPdf: (PdfFile) -> Unit
) {
    val foldersMap by viewModel.foldersMap.collectAsStateWithLifecycle()
    var selectedFolderName by remember { mutableStateOf<String?>(null) }

    AnimatedContent(
        targetState = selectedFolderName,
        transitionSpec = {
            if (targetState != null) {
                // Drilling down: slide in from right to left
                slideInHorizontally { width -> width } + fadeIn() togetherWith
                        slideOutHorizontally { width -> -width } + fadeOut()
            } else {
                // Going back: slide in from left to right
                slideInHorizontally { width -> -width } + fadeIn() togetherWith
                        slideOutHorizontally { width -> width } + fadeOut()
            }
        }
    ) { folderName ->
        if (folderName == null) {
            // Folder Grid Overview Screen
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("Document Folders", fontWeight = FontWeight.Bold) },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                    )
                }
            ) { innerPadding ->
                if (foldersMap.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyBoxUI(
                            title = "No folders found",
                            desc = "No PDF folders are registered yet. Background scans will populate these folders automatically."
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 140.dp),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        items(foldersMap.keys.toList()) { key ->
                            val files = foldersMap[key] ?: emptyList()
                            FolderGridItem(
                                folderName = key,
                                fileCount = files.size,
                                onClick = { selectedFolderName = key }
                            )
                        }
                    }
                }
            }
        } else {
            // Directory Drill-down List Screen
            val filesInFolder = foldersMap[folderName] ?: emptyList()
            Scaffold(
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { selectedFolderName = null }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Grid")
                            }
                        },
                        title = {
                            Column {
                                Text(folderName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("${filesInFolder.size} PDFs", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                    )
                }
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(MaterialTheme.colorScheme.background),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(filesInFolder, key = { it.filePath }) { file ->
                        PdfListItemCard(
                            file = file,
                            isSelected = false,
                            isMultiSelectMode = false,
                            onClick = {
                                viewModel.addToRecent(file)
                                onOpenPdf(file)
                            },
                            onLongClick = {},
                            onMoreClick = {
                                // HomeTab sheet handles the detail overlays. Let's use simple toaster or support quick actions there.
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FolderGridItem(
    folderName: String,
    fileCount: Int,
    onClick: () -> Unit
) {
    val darkTheme = isSystemInDarkTheme()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            1.dp,
            if (darkTheme) BentoBorderDark else BentoBorder
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background((if (darkTheme) BentoBluePrimaryDark else BentoBluePrimary).copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = if (darkTheme) BentoBluePrimaryDark else BentoBluePrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = folderName,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "$fileCount files",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.viewmodel.PdfViewModel
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTab(viewModel: PdfViewModel) {
    val context = LocalContext.current
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    var showDeleteHistoryDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Personalized Settings", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Group 1: UI Styles Theme Settings
            SettingsSectionHeader(title = "Theme Settings")
            SettingsToggleItem(
                title = "Force System Dark Mode",
                subtitle = "Apply dark eye-safe skin for night parsing",
                icon = Icons.Default.DarkMode,
                checked = appSettings.darkTheme,
                onCheckedChange = { viewModel.updateThemeSetting(it) }
            )

            // Group 2: Swipe reading gestures
            SettingsSectionHeader(title = "Default Reading Layout")
            SettingsToggleItem(
                title = "Horizontal Page Swipe",
                subtitle = "Slide horizontally between pages instead of scrolling vertically",
                icon = Icons.Default.SwapHoriz,
                checked = appSettings.defaultReadingModeHorizontal,
                onCheckedChange = { viewModel.updateReadingModeSetting(it) }
            )
            
            // Group 3: Default Zoom Slider
            SettingsSectionHeader(title = "Zooming & Focus Presets")
            SettingsToggleItem(
                title = "Aesthetic Keep Screen On",
                subtitle = "Prevent display sleep lock during reading logs",
                icon = Icons.Default.BrightnessMedium,
                checked = appSettings.keepScreenOn,
                onCheckedChange = { viewModel.updateKeepScreenOnSetting(it) }
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ZoomIn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Default Workspace Page Zoom", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Set standard document width scale ratio: ${String.format("%.1f", appSettings.defaultZoom)}x", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Slider(
                        value = appSettings.defaultZoom,
                        onValueChange = { viewModel.updateDefaultZoomSetting(it) },
                        valueRange = 1.0f..3.0f,
                        steps = 4,
                        colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
                    )
                }
            }

            // Group 4: Interface visibility toggles
            SettingsSectionHeader(title = "Desktop Workspace Lists")
            SettingsToggleItem(
                title = "Display 'Recently Opened' Row",
                subtitle = "Show horizontal reading history list on main home dashboard",
                icon = Icons.Default.RecentActors,
                checked = appSettings.showRecentFiles,
                onCheckedChange = { viewModel.updateShowRecentSetting(it) }
            )

            // Group 5: Clear Workspace databases
            SettingsSectionHeader(title = "Workspace Database & Index maintenance")
            
            SettingsActionItem(
                title = "Clear Recent Reading History",
                subtitle = "Reset database and purge opened history logs",
                icon = Icons.Default.HistoryToggleOff,
                onClick = { showDeleteHistoryDialog = true }
            )

            SettingsActionItem(
                title = "Full Disk Re-Scan Database",
                subtitle = "Force background scan index to catch new local files",
                icon = Icons.Default.Refresh,
                onClick = {
                    viewModel.refreshScan()
                    Toast.makeText(context, "Full re-scan started!", Toast.LENGTH_SHORT).show()
                }
            )

            // Developer Info Section
            Spacer(modifier = Modifier.height(24.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_sharwar_simon),
                    contentDescription = "Sharwar Simon",
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Developed By",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Sharwar Simon",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Lead Android Developer",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(60.dp))
        }
    }

    // --- Delete History dialogue ---
    if (showDeleteHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteHistoryDialog = false },
            title = { Text("Clear Open History?") },
            text = { Text("Are you sure you want to clear the entire record of recently read PDFs? Your notes and highlights will not be affected.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearHistory()
                        showDeleteHistoryDialog = false
                        Toast.makeText(context, "Reading history completely cleared", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteHistoryDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
    )
}

@Composable
fun SettingsToggleItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
fun SettingsActionItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PdfFile
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.PdfViewModel
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: PdfViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
            
            MyApplicationTheme(darkTheme = appSettings.darkTheme) {
                val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (val screen = currentScreen) {
                        is PdfViewModel.UIState.Splash -> {
                            SplashScreen(onTimeout = { viewModel.navigateTo(PdfViewModel.UIState.Main) })
                        }
                        is PdfViewModel.UIState.Main -> {
                            OnboardingPermissionWrapper(viewModel = viewModel) {
                                MainNavigationScreen(viewModel = viewModel)
                            }
                        }
                        is PdfViewModel.UIState.Reader -> {
                            PdfReaderScreen(
                                pdfFile = screen.pdfFile,
                                viewModel = viewModel,
                                onBack = { viewModel.navigateTo(PdfViewModel.UIState.Main) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OnboardingPermissionWrapper(
    viewModel: PdfViewModel,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(hasStoragePermission(context)) }

    // Observe application resume to auto-detect if permission was granted in settings
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val currentStatus = hasStoragePermission(context)
                if (currentStatus != hasPermission) {
                    hasPermission = currentStatus
                    if (currentStatus) {
                        viewModel.refreshScan()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (hasPermission) {
        content()
    } else {
        PermissionRequestScreen(
            onGrantStateChange = {
                hasPermission = true
                viewModel.refreshScan()
            }
        )
    }
}

@Composable
fun PermissionRequestScreen(onGrantStateChange: () -> Unit) {
    val context = LocalContext.current
    val apiVersion = Build.VERSION.SDK_INT

    // Activity launchers for permissions
    val legacyStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onGrantStateChange()
        } else {
            Toast.makeText(context, "Storage read permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    val manageStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (hasStoragePermission(context)) {
            onGrantStateChange()
        } else {
            Toast.makeText(context, "All Files Access not enabled", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestPermissions() {
        if (apiVersion >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                manageStorageLauncher.launch(intent)
            } catch (e: Exception) {
                // Fallback for custom ROMs or virtual environments
                val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                manageStorageLauncher.launch(intent)
            }
        } else {
            legacyStorageLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Storage Permission Required",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "PDF Reader Pro automatically catalogs all PDF files on your device. We require Storage permission to scan directories and render documents seamlessly.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(48.dp))

            Button(
                onClick = { requestPermissions() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Security, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Grant Storage Access", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            if (apiVersion >= Build.VERSION_CODES.R) {
                Spacer(modifier = Modifier.height(16.dp))
                
                TextButton(
                    onClick = {
                        // MediaStore fallback request (Standard Android Read Permission fallback)
                        legacyStorageLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                ) {
                    Text("Scan Indexed Media Folders Only", fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun MainNavigationScreen(viewModel: PdfViewModel) {
    var activeTab by remember { mutableIntStateOf(0) }
    val darkTheme = isSystemInDarkTheme()

    // Handle back button to return to Home (activeTab = 0) if on any other tab
    BackHandler(enabled = activeTab != 0) {
        activeTab = 0
    }

    Scaffold(
        bottomBar = {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(if (darkTheme) BentoBorderDark else BentoBorder)
                )
                NavigationBar(
                    tonalElevation = 0.dp,
                    containerColor = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val navItemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = if (darkTheme) BentoBluePrimaryDark else BentoBluePrimary,
                        selectedTextColor = if (darkTheme) BentoBluePrimaryDark else BentoBluePrimary,
                        indicatorColor = (if (darkTheme) BentoBluePrimaryDark else BentoBluePrimary).copy(alpha = 0.12f),
                        unselectedIconColor = if (darkTheme) BentoTextSecondaryDark else BentoTextSecondary,
                        unselectedTextColor = if (darkTheme) BentoTextSecondaryDark else BentoTextSecondary
                    )

                    NavigationBarItem(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Files") },
                        label = { Text("Home", fontSize = 10.sp, fontWeight = if (activeTab == 0) FontWeight.Bold else FontWeight.Normal) },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        icon = { Icon(Icons.Default.Folder, contentDescription = "Folders") },
                        label = { Text("Folders", fontSize = 10.sp, fontWeight = if (activeTab == 1) FontWeight.Bold else FontWeight.Normal) },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        icon = { Icon(Icons.Default.Bookmark, contentDescription = "Bookmarks") },
                        label = { Text("Bookmarks", fontSize = 10.sp, fontWeight = if (activeTab == 2) FontWeight.Bold else FontWeight.Normal) },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = activeTab == 3,
                        onClick = { activeTab = 3 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                        label = { Text("Settings", fontSize = 10.sp, fontWeight = if (activeTab == 3) FontWeight.Bold else FontWeight.Normal) },
                        colors = navItemColors
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                0 -> HomeTab(
                    viewModel = viewModel,
                    onOpenPdf = { file -> viewModel.navigateTo(PdfViewModel.UIState.Reader(file)) },
                    onNavigateToDashboard = { activeTab = 4 }
                )
                1 -> FoldersTab(
                    viewModel = viewModel,
                    onOpenPdf = { file -> viewModel.navigateTo(PdfViewModel.UIState.Reader(file)) }
                )
                2 -> CommunityTab(
                    viewModel = viewModel,
                    onOpenPdfAtPage = { file, _ -> viewModel.navigateTo(PdfViewModel.UIState.Reader(file)) }
                )
                3 -> SettingsTab(
                    viewModel = viewModel
                )
                4 -> DashboardTab(
                    viewModel = viewModel,
                    onOpenPdf = { file -> viewModel.navigateTo(PdfViewModel.UIState.Reader(file)) },
                    onBack = { activeTab = 0 }
                )
            }
        }
    }
}

fun hasStoragePermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager() || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }
}

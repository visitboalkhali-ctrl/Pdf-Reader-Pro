package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class PdfPageRenderer(private val file: File) {
    private var pfd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null

    init {
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd!!)
        } catch (e: Exception) {
            Log.e("PdfPageRenderer", "Error opening file: ${file.name}", e)
        }
    }

    val pageCount: Int
        get() = renderer?.pageCount ?: 0

    fun renderPage(pageIndex: Int, scale: Float = 2.0f): Bitmap? {
        val r = renderer ?: return null
        if (pageIndex < 0 || pageIndex >= r.pageCount) return null
        return synchronized(r) {
            try {
                val page = r.openPage(pageIndex)
                val width = (page.width * scale).toInt()
                val height = (page.height * scale).toInt()
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                bitmap
            } catch (e: Exception) {
                Log.e("PdfPageRenderer", "Error rendering page $pageIndex", e)
                null
            }
        }
    }

    fun close() {
        try {
            renderer?.close()
            pfd?.close()
        } catch (e: Exception) {
            Log.e("PdfPageRenderer", "Error closing renderer", e)
        }
    }
}

@Composable
fun ZoomableBox(
    modifier: Modifier = Modifier,
    scaleState: MutableState<Float>,
    content: @Composable () -> Unit
) {
    var scale by scaleState
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformableState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 5f)
        offset = if (scale > 1f) offset + panChange else Offset.Zero
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        scale = if (scale > 1f) 1f else 2.5f
                        offset = Offset.Zero
                    }
                )
            }
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x * scale,
                translationY = offset.y * scale
            )
            .transformable(state = transformableState)
    ) {
        content()
    }
}

@Composable
fun PdfPageImage(
    pageIndex: Int,
    renderer: PdfPageRenderer?,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null
) {
    var bitmap by remember(pageIndex, renderer) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(pageIndex, renderer) { mutableStateOf(true) }

    LaunchedEffect(pageIndex, renderer) {
        if (renderer != null) {
            isLoading = true
            val rendered = withContext(Dispatchers.IO) {
                renderer.renderPage(pageIndex)
            }
            bitmap = rendered
            isLoading = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.7072f) // Standard aspect ratio for ISO 216 paper sizes
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        } else if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                modifier = Modifier.fillMaxSize(),
                colorFilter = colorFilter
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Error,
                    contentDescription = "Page Render Error",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text("Error Loading Page", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// Generates an inverted high-contrast color matrix for professional reading Night Mode
fun createNightModeColorFilter(): ColorFilter {
    val matrix = ColorMatrix(
        floatArrayOf(
            -1.0f,  0.0f,  0.0f,  0.0f, 255f, // Red
             0.0f, -1.0f,  0.0f,  0.0f, 255f, // Green
             0.0f,  0.0f, -1.0f,  0.0f, 255f, // Blue
             0.0f,  0.0f,  0.0f,  1.0f,   0f  // Alpha
        )
    )
    return ColorFilter.colorMatrix(matrix)
}

// Generates a soft, eye-safe Sepia color filter for evening reading Comfort Mode
fun createSepiaModeColorFilter(): ColorFilter {
    val matrix = ColorMatrix(
        floatArrayOf(
            0.393f, 0.769f, 0.189f, 0.0f, 0.0f,
            0.349f, 0.686f, 0.168f, 0.0f, 0.0f,
            0.272f, 0.534f, 0.131f, 0.0f, 0.0f,
            0.0f,   0.0f,   0.0f,   1.0f, 0.0f
        )
    )
    return ColorFilter.colorMatrix(matrix)
}

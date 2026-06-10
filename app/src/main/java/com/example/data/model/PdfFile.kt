package com.example.data.model

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfFile(
    val uriString: String,
    val filePath: String,
    val name: String,
    val size: Long,
    val lastModified: Long,
    val totalPages: Int,
    val folderName: String,
    var isFavorite: Boolean = false,
    var isRecent: Boolean = false,
    var lastReadPage: Int = 0,
    var lastReadTime: Long = 0L
) {
    val formattedSize: String
        get() {
            if (size <= 0) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB")
            val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
            return String.format(Locale.US, "%.1f %s", size / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
        }

    val formattedDate: String
        get() {
            return try {
                val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                sdf.format(Date(lastModified))
            } catch (e: Exception) {
                "Unknown Date"
            }
        }
}

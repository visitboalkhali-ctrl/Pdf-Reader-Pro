package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import com.example.data.model.PdfFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class PdfScanner(private val context: Context) {

    suspend fun scanDeviceForPdfs(): List<PdfFile> = withContext(Dispatchers.IO) {
        val pdfList = mutableMapOf<String, PdfFile>() // Map by unique absolute path to avoid duplicates

        // 1. Scan via MediaStore (Standard, extremely fast, works out of the box)
        try {
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.DATE_MODIFIED
            )

            val queryUri = MediaStore.Files.getContentUri("external")
            val selection = MediaStore.Files.FileColumns.MIME_TYPE + " = ?"
            val selectionArgs = arrayOf("application/pdf")
            val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

            context.contentResolver.query(
                queryUri,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val filePath = cursor.getString(dataColumn) ?: continue
                    val name = cursor.getString(nameColumn) ?: File(filePath).name
                    val size = cursor.getLong(sizeColumn)
                    val dateModified = cursor.getLong(dateColumn) * 1000 // Convert sec to ms

                    val uri = ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), id)
                    val file = File(filePath)

                    // Ensure the file actually exists and is readable
                    if (file.exists() && file.isFile) {
                        val folderName = file.parentFile?.name ?: "Documents"
                        val pageCount = getPdfPageCount(file)
                        
                        pdfList[filePath] = PdfFile(
                            uriString = uri.toString(),
                            filePath = filePath,
                            name = name,
                            size = size,
                            lastModified = dateModified,
                            totalPages = pageCount,
                            folderName = folderName
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("PdfScanner", "Error scanning MediaStore", e)
        }

        // 2. Direct folder-based search if the app has MANAGE_EXTERNAL_STORAGE (All Files) permission
        if (hasAllFilesPermission()) {
            val rootDirectory = Environment.getExternalStorageDirectory()
            val foldersToScan = listOf(
                rootDirectory,
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                File(rootDirectory, "WhatsApp/Media/WhatsApp Documents"),
                File(rootDirectory, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents"),
                File(rootDirectory, "Telegram/Telegram Documents")
            )

            for (folder in foldersToScan) {
                if (folder.exists() && folder.isDirectory) {
                    scanDirectory(folder, pdfList)
                }
            }
        }

        pdfList.values.toList()
    }

    private fun scanDirectory(dir: File, pdfList: MutableMap<String, PdfFile>) {
        val files = dir.listFiles() ?: return
        for (file in files) {
            if (file.isDirectory) {
                // Avoid scanning system or Android-sensitive app directories repeatedly unless specified
                if (!file.name.equals("Android", ignoreCase = true) || dir == Environment.getExternalStorageDirectory()) {
                    scanDirectory(file, pdfList)
                }
            } else if (file.name.endsWith(".pdf", ignoreCase = true)) {
                val path = file.absolutePath
                if (!pdfList.containsKey(path)) {
                    val pageCount = getPdfPageCount(file)
                    pdfList[path] = PdfFile(
                        uriString = Uri.fromFile(file).toString(),
                        filePath = path,
                        name = file.name,
                        size = file.length(),
                        lastModified = file.lastModified(),
                        totalPages = pageCount,
                        folderName = file.parentFile?.name ?: "Documents"
                    )
                }
            }
        }
    }

    private fun getPdfPageCount(file: File): Int {
        var pageCount = 0
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            pageCount = renderer.pageCount
        } catch (e: Exception) {
            // Corrupt file, or security restriction
            Log.d("PdfScanner", "Could not read page count for: ${file.name}", e)
        } finally {
            try {
                renderer?.close()
                pfd?.close()
            } catch (e: Exception) {
                // Ignored
            }
        }
        return pageCount
    }

    private fun hasAllFilesPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            // Under Android 11, handled by standard read/write permissions
            true
        }
    }
}

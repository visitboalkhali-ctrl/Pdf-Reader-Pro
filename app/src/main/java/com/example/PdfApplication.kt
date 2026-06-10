package com.example

import android.app.Application
import com.example.data.database.AppDatabase
import com.example.data.repository.PdfRepository

class PdfApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }
    val repository: PdfRepository by lazy { PdfRepository(this, database.pdfDao()) }

    override fun onCreate() {
        super.onCreate()
    }
}

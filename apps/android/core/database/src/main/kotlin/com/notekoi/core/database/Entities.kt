package com.notekoi.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloaded_files")
data class DownloadedFileEntity(
    @PrimaryKey val resourceId: String,
    val title: String,
    val courseName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val versionNo: Int,
    val latestKnownVersionNo: Int = versionNo,
    val isProtected: Boolean,
    val encryptedPath: String? = null,
    val mediaStoreUri: String? = null,
    val savedAtEpochMs: Long,
)

@Entity(
    tableName = "reading_progress",
    primaryKeys = ["userId", "resourceId"],
)
data class ReadingProgressEntity(
    val userId: String,
    val resourceId: String,
    val title: String,
    val courseName: String,
    val mimeType: String,
    val isProtected: Boolean,
    val lastPage: Int = 0,
    val totalPages: Int = 1,
    val lastOpenedEpochMs: Long,
)

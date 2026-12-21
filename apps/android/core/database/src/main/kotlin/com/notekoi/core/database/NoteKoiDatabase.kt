package com.notekoi.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadedFileDao {
    @Query("SELECT * FROM downloaded_files ORDER BY savedAtEpochMs DESC")
    fun observeAll(): Flow<List<DownloadedFileEntity>>

    @Query("SELECT * FROM downloaded_files WHERE resourceId = :resourceId")
    suspend fun getById(resourceId: String): DownloadedFileEntity?

    @Query("SELECT * FROM downloaded_files WHERE resourceId = :resourceId")
    fun observeById(resourceId: String): Flow<DownloadedFileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadedFileEntity)

    @Query("DELETE FROM downloaded_files WHERE resourceId = :resourceId")
    suspend fun deleteById(resourceId: String)

    @Query("DELETE FROM downloaded_files WHERE isProtected = 1")
    suspend fun deleteAllProtected()

    @Query("UPDATE downloaded_files SET latestKnownVersionNo = :latestVersion WHERE resourceId = :resourceId")
    suspend fun updateLatestKnownVersion(resourceId: String, latestVersion: Int)
}

@Dao
interface ReadingProgressDao {
    @Query("SELECT * FROM reading_progress WHERE userId = :userId ORDER BY lastOpenedEpochMs DESC LIMIT 10")
    fun observeRecent(userId: String): Flow<List<ReadingProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReadingProgressEntity)

    @Query("DELETE FROM reading_progress WHERE isProtected = 1")
    suspend fun deleteAllProtected()

    @Query("DELETE FROM reading_progress WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Database(
    entities = [DownloadedFileEntity::class, ReadingProgressEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class NoteKoiDatabase : RoomDatabase() {
    abstract fun downloadedFileDao(): DownloadedFileDao
    abstract fun readingProgressDao(): ReadingProgressDao

    companion object {
        /**
         * v1 -> v2: Scope reading_progress to (userId, resourceId).
         * Unscoped v1 rows have no userId attribution and must not be attributed
         * to any future authenticated user, so the table is recreated cleanly.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `reading_progress`")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reading_progress` (
                        `userId` TEXT NOT NULL,
                        `resourceId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `courseName` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `isProtected` INTEGER NOT NULL,
                        `lastPage` INTEGER NOT NULL,
                        `totalPages` INTEGER NOT NULL,
                        `lastOpenedEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`, `resourceId`)
                    )
                    """.trimIndent(),
                )
            }
        }
    }
}

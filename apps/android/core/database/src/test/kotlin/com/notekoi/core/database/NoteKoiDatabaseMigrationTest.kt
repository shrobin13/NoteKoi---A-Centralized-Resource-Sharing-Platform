package com.notekoi.core.database

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class NoteKoiDatabaseMigrationTest {

    @Test
    fun `MIGRATION_1_2 drops unscoped reading_progress and recreates with composite key`() {
        val executedSql = mutableListOf<String>()
        val fakeDb = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                executedSql += args[0] as String
            }
            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                else -> null
            }
        } as SupportSQLiteDatabase

        assertEquals(1, NoteKoiDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, NoteKoiDatabase.MIGRATION_1_2.endVersion)

        NoteKoiDatabase.MIGRATION_1_2.migrate(fakeDb)

        assertEquals(2, executedSql.size)
        assertTrue(executedSql[0].contains("DROP TABLE IF EXISTS `reading_progress`"))
        assertTrue(executedSql[1].contains("CREATE TABLE IF NOT EXISTS `reading_progress`"))
        assertTrue(executedSql[1].contains("`userId` TEXT NOT NULL"))
        assertTrue(executedSql[1].contains("PRIMARY KEY(`userId`, `resourceId`)"))
        assertFalse(executedSql.any { it.contains("downloaded_files") })
    }

    @Test
    fun `ReadingProgressEntity scopes records by userId and resourceId`() {
        val crEntry = ReadingProgressEntity(
            userId = "user-cr",
            resourceId = "res-math",
            title = "math",
            courseName = "CSE",
            mimeType = "application/pdf",
            isProtected = false,
            lastPage = 3,
            totalPages = 22,
            lastOpenedEpochMs = 1000L,
        )
        val studentEntry = crEntry.copy(userId = "user-student", lastPage = 0)

        assertEquals("user-cr", crEntry.userId)
        assertEquals("user-student", studentEntry.userId)
        assertEquals("res-math", studentEntry.resourceId)
    }
}

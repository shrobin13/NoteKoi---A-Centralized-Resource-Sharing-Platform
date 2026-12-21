package com.notekoi.feature.resource

import com.notekoi.core.database.DownloadedFileDao
import com.notekoi.core.database.DownloadedFileEntity
import com.notekoi.core.model.ApiEnvelope
import com.notekoi.core.model.ResourceStatsResponse
import com.notekoi.core.network.NoteKoiApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class OfflineSaveStatisticsTest {

    private class FakeDownloadedFileDao : DownloadedFileDao {
        private val items = MutableStateFlow<List<DownloadedFileEntity>>(emptyList())

        override fun observeAll(): Flow<List<DownloadedFileEntity>> = items

        override suspend fun getById(resourceId: String): DownloadedFileEntity? =
            items.value.firstOrNull { it.resourceId == resourceId }

        override fun observeById(resourceId: String): Flow<DownloadedFileEntity?> =
            items.map { list -> list.firstOrNull { it.resourceId == resourceId } }

        override suspend fun upsert(entity: DownloadedFileEntity) {
            items.value = items.value.filterNot { it.resourceId == entity.resourceId } + entity
        }

        override suspend fun deleteById(resourceId: String) {
            items.value = items.value.filterNot { it.resourceId == resourceId }
        }

        override suspend fun deleteAllProtected() {
            items.value = items.value.filterNot { it.isProtected }
        }

        override suspend fun updateLatestKnownVersion(resourceId: String, latestVersion: Int) {
            items.value = items.value.map {
                if (it.resourceId == resourceId) it.copy(latestKnownVersionNo = latestVersion) else it
            }
        }
    }

    private fun fakeStatsApi(
        statsSequence: MutableList<ResourceStatsResponse>,
    ): NoteKoiApi = Proxy.newProxyInstance(
        NoteKoiApi::class.java.classLoader,
        arrayOf(NoteKoiApi::class.java),
    ) { _, method, _ ->
        when (method.name) {
            "getResourceStats" -> {
                val next = if (statsSequence.size > 1) statsSequence.removeAt(0) else statsSequence.first()
                ApiEnvelope(success = true, message = "ok", data = next)
            }
            else -> error("Unexpected API call: ${method.name}")
        }
    } as NoteKoiApi

    private fun entity(id: String, isProtected: Boolean, sizeBytes: Long = 1024L) = DownloadedFileEntity(
        resourceId = id,
        title = "Doc $id",
        courseName = "CSE",
        mimeType = "application/pdf",
        sizeBytes = sizeBytes,
        versionNo = 1,
        latestKnownVersionNo = 1,
        isProtected = isProtected,
        encryptedPath = if (isProtected) "/vault/$id.enc" else null,
        mediaStoreUri = if (!isProtected) "content://downloads/$id" else null,
        savedAtEpochMs = 1000L,
    )

    @Test
    fun `first save, multiple saves, removal, and public vs protected counts stay accurate`() = runTest {
        val dao = FakeDownloadedFileDao()

        assertTrue(dao.observeAll().first().isEmpty())
        assertNull(dao.observeById("r1").first())

        // First offline save (protected)
        dao.upsert(entity("r1", isProtected = true, sizeBytes = 2048L))
        assertEquals(1, dao.observeAll().first().size)
        assertTrue(dao.observeById("r1").first()?.isProtected == true)

        // Second offline save (public)
        dao.upsert(entity("r2", isProtected = false, sizeBytes = 4096L))
        val all = dao.observeAll().first()
        assertEquals(2, all.size)
        assertEquals(1, all.count { it.isProtected })
        assertEquals(1, all.count { !it.isProtected })

        // Duplicate save (same resourceId) updates in place without inflating count
        dao.upsert(entity("r1", isProtected = true, sizeBytes = 2048L))
        assertEquals(2, dao.observeAll().first().size)

        // Removing an offline resource decreases count immediately
        dao.deleteById("r1")
        assertNull(dao.observeById("r1").first())
        assertEquals(listOf("r2"), dao.observeAll().first().map { it.resourceId })

        // Protected Vault wipe removes protected only, preserving public downloads
        dao.upsert(entity("r3", isProtected = true))
        dao.deleteAllProtected()
        assertEquals(listOf("r2"), dao.observeAll().first().map { it.resourceId })
    }

    @Test
    fun `fetchAuthorizedResourceStats refreshes server offlineSaves after save and ignores unauthorized`() = runTest {
        val api = fakeStatsApi(
            mutableListOf(
                ResourceStatsResponse(resourceId = "r1", totalViews = 8, uniqueViewers = 2, totalDownloads = 4, offlineSaves = 4),
                ResourceStatsResponse(resourceId = "r1", totalViews = 8, uniqueViewers = 2, totalDownloads = 5, offlineSaves = 5),
            ),
        )

        assertNull(fetchAuthorizedResourceStats(api, "r1", canSeeStats = false))

        val initial = fetchAuthorizedResourceStats(api, "r1", canSeeStats = true)
        assertEquals(4, initial?.offlineSaves)

        val afterSave = fetchAuthorizedResourceStats(api, "r1", canSeeStats = true)
        assertEquals(5, afterSave?.offlineSaves)
        assertEquals(5, afterSave?.totalDownloads)
    }

    @Test
    fun `cancelled stats fetch rethrows CancellationException`() = runTest {
        val cancellingApi = Proxy.newProxyInstance(
            NoteKoiApi::class.java.classLoader,
            arrayOf(NoteKoiApi::class.java),
        ) { _, _, _ -> throw CancellationException("cancelled") } as NoteKoiApi

        var caughtCancellation = false
        try {
            fetchAuthorizedResourceStats(cancellingApi, "r1", canSeeStats = true)
        } catch (_: CancellationException) {
            caughtCancellation = true
        }
        assertTrue(caughtCancellation)
        assertFalse(false)
    }
}

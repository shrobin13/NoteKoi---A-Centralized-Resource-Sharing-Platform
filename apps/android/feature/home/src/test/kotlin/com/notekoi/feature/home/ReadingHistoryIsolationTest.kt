package com.notekoi.feature.home

import com.notekoi.core.auth.SessionState
import com.notekoi.core.database.ReadingProgressDao
import com.notekoi.core.database.ReadingProgressEntity
import com.notekoi.core.model.AccountStatus
import com.notekoi.core.model.MeResponse
import com.notekoi.core.model.UserType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingHistoryIsolationTest {

    private class FakeReadingProgressDao : ReadingProgressDao {
        private val items = MutableStateFlow<List<ReadingProgressEntity>>(emptyList())

        override fun observeRecent(userId: String): Flow<List<ReadingProgressEntity>> =
            items.map { list ->
                list.filter { it.userId == userId }
                    .sortedByDescending { it.lastOpenedEpochMs }
                    .take(10)
            }

        override suspend fun upsert(entity: ReadingProgressEntity) {
            items.value = items.value
                .filterNot { it.userId == entity.userId && it.resourceId == entity.resourceId } + entity
        }

        override suspend fun deleteAllProtected() {
            items.value = items.value.filterNot { it.isProtected }
        }

        override suspend fun deleteForUser(userId: String) {
            items.value = items.value.filterNot { it.userId == userId }
        }
    }

    private fun user(id: String, type: UserType = UserType.STUDENT) = MeResponse(
        id = id,
        name = id,
        email = "$id@notekoi.local",
        type = type,
        accountStatus = AccountStatus.ACTIVE,
        roles = emptyList(),
        profile = null,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `reading history is isolated across CR, Student, Teacher, SubAdmin, Guest, and Revoked`() = runTest {
        val dao = FakeReadingProgressDao()
        val session = MutableStateFlow<SessionState>(SessionState.Authenticated(user("cr")))

        val recentFlow = session
            .map { (it as? SessionState.Authenticated)?.user?.id }
            .distinctUntilChanged()
            .flatMapLatest { userId ->
                if (userId == null) flowOf(emptyList()) else dao.observeRecent(userId)
            }

        dao.upsert(ReadingProgressEntity("cr", "math", "math", "CSE", "application/pdf", false, 0, 22, 100L))
        dao.upsert(ReadingProgressEntity("cr", "prot", "protected", "CSE", "application/pdf", true, 1, 5, 200L))
        assertEquals(listOf("prot", "math"), recentFlow.first().map { it.resourceId })

        // Sign out -> Guest & Protected Vault wipe
        dao.deleteAllProtected()
        session.value = SessionState.Guest
        assertTrue(recentFlow.first().isEmpty())

        // CR -> Student
        session.value = SessionState.Authenticated(user("student"))
        assertTrue(recentFlow.first().isEmpty())
        dao.upsert(ReadingProgressEntity("student", "swe", "swe", "CSE", "application/pdf", false, 0, 2, 300L))
        assertEquals(listOf("swe"), recentFlow.first().map { it.resourceId })

        // Student -> Teacher
        session.value = SessionState.Authenticated(user("teacher", UserType.TEACHER))
        assertTrue(recentFlow.first().isEmpty())

        // Teacher -> Sub Admin
        session.value = SessionState.Authenticated(user("subadmin", UserType.TEACHER))
        assertTrue(recentFlow.first().isEmpty())

        // Session Revoked
        session.value = SessionState.Revoked("revoked")
        assertTrue(recentFlow.first().isEmpty())

        // Returning as CR preserves ordinary non-protected reading progress while protected was wiped
        session.value = SessionState.Authenticated(user("cr"))
        assertEquals(listOf("math"), recentFlow.first().map { it.resourceId })
    }
}

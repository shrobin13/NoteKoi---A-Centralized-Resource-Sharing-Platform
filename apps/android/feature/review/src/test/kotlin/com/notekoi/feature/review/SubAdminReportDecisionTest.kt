package com.notekoi.feature.review

import com.notekoi.core.model.ApiEnvelope
import com.notekoi.core.model.SimpleMessageResponse
import com.notekoi.core.network.NoteKoiApi
import com.notekoi.core.network.ReportDecisionRequest
import com.notekoi.core.network.ReportItem
import com.notekoi.core.network.ReportResourceRef
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class SubAdminReportDecisionTest {

    private fun sampleReport(id: String = "rep-1") = ReportItem(
        id = id,
        resourceId = "res-1",
        reason = "Unreadable / blurry scan",
        status = "PENDING",
        createdAt = "2026-12-13T10:00:00Z",
        resource = ReportResourceRef(id = "res-1", title = "swe"),
    )

    private fun fakeApi(
        onResolve: (String, ReportDecisionRequest) -> ApiEnvelope<SimpleMessageResponse> = { _, _ ->
            ApiEnvelope(success = true, message = "Report resolved", data = SimpleMessageResponse("ok"))
        },
        onDismiss: (String, ReportDecisionRequest) -> ApiEnvelope<SimpleMessageResponse> = { _, _ ->
            ApiEnvelope(success = true, message = "Report dismissed", data = SimpleMessageResponse("ok"))
        },
    ): NoteKoiApi = Proxy.newProxyInstance(
        NoteKoiApi::class.java.classLoader,
        arrayOf(NoteKoiApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "resolveReport" -> onResolve(args[0] as String, args[1] as ReportDecisionRequest)
            "dismissReport" -> onDismiss(args[0] as String, args[1] as ReportDecisionRequest)
            else -> error("Unexpected API call: ${method.name}")
        }
    } as NoteKoiApi

    @Test
    fun `validateReportDecisionNote rejects empty, whitespace, and fewer than 5 non-whitespace chars`() {
        assertNotNull(validateReportDecisionNote(""))
        assertNotNull(validateReportDecisionNote("     "))
        assertNotNull(validateReportDecisionNote("  abcd  "))
        assertNull(validateReportDecisionNote("  abcde  "))
        assertNull(validateReportDecisionNote("Reviewed and verified"))
        assertNotNull(validateReportDecisionNote("a".repeat(501)))
    }

    @Test
    fun `resolve and dismiss prompts capture action and resource title`() {
        val rep = sampleReport("rep-99")
        val resolvePrompt = ReportDecisionPrompt(rep.id, rep.resource!!.title, ReportDecisionAction.RESOLVE)
        val dismissPrompt = ReportDecisionPrompt(rep.id, rep.resource!!.title, ReportDecisionAction.DISMISS)

        assertEquals(ReportDecisionAction.RESOLVE, resolvePrompt.action)
        assertEquals(ReportDecisionAction.DISMISS, dismissPrompt.action)
        assertEquals("swe", resolvePrompt.resourceTitle)
    }

    @Test
    fun `submitReportDecision sends trimmed note for resolve and dismiss`() = runTest {
        val calls = mutableListOf<Triple<String, String, String?>>()
        val api = fakeApi(
            onResolve = { id, body ->
                calls += Triple("RESOLVE", id, body.note)
                ApiEnvelope(success = true, message = "Report resolved", data = SimpleMessageResponse("ok"))
            },
            onDismiss = { id, body ->
                calls += Triple("DISMISS", id, body.note)
                ApiEnvelope(success = true, message = "Report dismissed", data = SimpleMessageResponse("ok"))
            },
        )

        val resolveResult = submitReportDecision(
            api,
            ReportDecisionPrompt("rep-1", "swe", ReportDecisionAction.RESOLVE),
            "  Fixed in v2  ".trim(),
        )
        assertTrue(resolveResult.isSuccess)

        val dismissResult = submitReportDecision(
            api,
            ReportDecisionPrompt("rep-2", "swe", ReportDecisionAction.DISMISS),
            "  Duplicate report  ".trim(),
        )
        assertTrue(dismissResult.isSuccess)

        assertEquals(
            listOf(
                Triple("RESOLVE", "rep-1", "Fixed in v2"),
                Triple("DISMISS", "rep-2", "Duplicate report"),
            ),
            calls,
        )
    }

    @Test
    fun `failed API request returns failure so caller can display error and retry`() = runTest {
        var attempts = 0
        val api = fakeApi(
            onDismiss = { _, body ->
                attempts++
                if (attempts == 1) throw IllegalStateException("Network timeout")
                ApiEnvelope(success = true, message = "Dismissed: ${body.note}", data = SimpleMessageResponse("ok"))
            },
        )

        val prompt = ReportDecisionPrompt("rep-1", "swe", ReportDecisionAction.DISMISS)
        val first = submitReportDecision(api, prompt, "Valid retry note")
        assertTrue(first.isFailure)

        val retry = submitReportDecision(api, prompt, "Valid retry note")
        assertTrue(retry.isSuccess)
        assertEquals(2, attempts)
    }
}

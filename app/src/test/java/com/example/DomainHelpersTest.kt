package com.example

import com.example.data.AppConstants
import com.example.data.EventEntity
import com.example.data.PostEntity
import com.example.data.ReportStatus
import com.example.data.ValidationResult
import com.example.data.buildAgentSystemPrompt
import com.example.data.constantTimePasswordEquals
import com.example.data.escapeIcsText
import com.example.data.eventToIcs
import com.example.data.isReportTransitionAllowed
import com.example.data.sanitizeAgentInput
import com.example.data.searchDiscussions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainHelpersTest {

    @Test
    fun searchDiscussions_filtersByCategoryAndTerms_andKeepsPinnedFirst() {
        val posts = listOf(
            PostEntity(id = "1", title = "Older mutual aid", text = "Rides needed", category = "mutual-aid", pinned = false, createdAt = 100),
            PostEntity(id = "2", title = "Pinned update", text = "Rides check-in", category = "mutual-aid", pinned = true, createdAt = 50),
            PostEntity(id = "3", title = "Rally notice", text = "Bring water", category = "events", pinned = false, createdAt = 200),
        )
        val result = searchDiscussions(posts, "rides", "mutual-aid")
        assertEquals(listOf("2", "1"), result.map { it.id })
    }

    @Test
    fun escapeIcsText_escapesSpecialCharacters() {
        assertEquals("a\\;b\\,c\\nd\\\\e", escapeIcsText("a;b,c\nd\\e"))
    }

    @Test
    fun eventToIcs_containsRequiredFieldsAndDenverTimeZone() {
        val event = EventEntity(id = "evt-1", title = "Planning Meeting", date = "2026-07-04", location = "Denver, CO", description = "Line 1\nLine 2")
        val ics = eventToIcs(event)
        assertTrue(ics.contains("X-WR-TIMEZONE:America/Denver"))
        assertTrue(ics.contains("DTSTART;VALUE=DATE:20260704"))
        assertTrue(ics.contains("LOCATION:Denver\\, CO"))
    }

    @Test
    fun constantTimePasswordEquals_rejectsEmptyExpectedAndMismatches() {
        assertFalse(constantTimePasswordEquals("", ""))
        assertFalse(constantTimePasswordEquals("wrong", "secret"))
        assertTrue(constantTimePasswordEquals("secret", "secret"))
    }

    @Test
    fun agentPromptGuardrails_areAlwaysPrependedWithoutDuplication() {
        val custom = buildAgentSystemPrompt("Be warm and concise.")
        assertTrue(custom.startsWith(AppConstants.AGENT_GUARDRAILS))
        assertTrue(custom.contains("Be warm and concise."))
        assertEquals(AppConstants.AGENT_GUARDRAILS, buildAgentSystemPrompt(AppConstants.AGENT_GUARDRAILS))
    }

    @Test
    fun sanitizeAgentInput_rejectsControlCharsAndBlankFields() {
        assertTrue(sanitizeAgentInput("", "desc", "prompt") is ValidationResult.Error)
        assertTrue(sanitizeAgentInput("name\u0007", "desc", "prompt") is ValidationResult.Error)
        assertTrue(sanitizeAgentInput("Support", "Peer help", "Listen carefully") is ValidationResult.Ok)
    }

    @Test
    fun reportTransitions_matchServerWorkflow() {
        assertTrue(isReportTransitionAllowed(ReportStatus.OPEN, ReportStatus.REVIEWING))
        assertTrue(isReportTransitionAllowed(ReportStatus.OPEN, ReportStatus.RESOLVED))
        assertTrue(isReportTransitionAllowed(ReportStatus.REVIEWING, ReportStatus.DISMISSED))
        assertFalse(isReportTransitionAllowed(ReportStatus.RESOLVED, ReportStatus.OPEN))
        assertFalse(isReportTransitionAllowed(ReportStatus.DISMISSED, ReportStatus.REVIEWING))
    }
}

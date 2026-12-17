package com.example

import com.example.core.DateTimeUtils
import com.example.core.PdfAndFileExtractor
import com.example.data.model.ActionSuggestion
import com.example.data.model.LifeCircle
import com.example.data.model.LifeDocument
import com.example.data.model.LifeNote
import com.example.data.model.LifeReminder
import com.example.data.model.LifeTask
import com.example.data.model.OrivelleCategories
import com.example.data.model.UserProfile
import com.example.data.repository.AiIntelligenceService
import com.example.ui.viewmodel.OrivelleViewModel
import java.io.ByteArrayInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `formatPhoneIndia formats 10-digit and 91-prefixed numbers`() {
        assertEquals("+91 98765 43210", DateTimeUtils.formatPhoneIndia("9876543210"))
        assertEquals("+91 98765 43210", DateTimeUtils.formatPhoneIndia("+91 98765-43210"))
        assertEquals("+1 415 555 0100", DateTimeUtils.formatPhoneIndia("+1 415 555 0100"))
    }

    @Test
    fun `formatIndianNumber uses lakh grouping`() {
        assertEquals("1,00,000", DateTimeUtils.formatIndianNumber(100_000L))
        assertEquals("12,34,567", DateTimeUtils.formatIndianNumber(1_234_567L))
    }

    @Test
    fun `formatBytes formats bytes, kilobytes, and megabytes`() {
        assertEquals("512 B", DateTimeUtils.formatBytes(512L))
        assertEquals("4 KB", DateTimeUtils.formatBytes(4096L))
        assertEquals("2.00 MB", DateTimeUtils.formatBytes(2L * 1024L * 1024L))
    }

    @Test
    fun `parseFlexibleDateMillis parses supported formats and rejects blank`() {
        assertNotNull(DateTimeUtils.parseFlexibleDateMillis("25 Dec 2026", "Asia/Kolkata"))
        assertNotNull(DateTimeUtils.parseFlexibleDateMillis("25/12/2026", "Asia/Kolkata"))
        assertNotNull(DateTimeUtils.parseFlexibleDateMillis("2026-12-25", "Asia/Kolkata"))
        assertNull(DateTimeUtils.parseFlexibleDateMillis("", "Asia/Kolkata"))
        assertNull(DateTimeUtils.parseFlexibleDateMillis("not-a-date", "Asia/Kolkata"))
    }

    @Test
    fun `default categories and domain models satisfy approval-first defaults`() {
        assertTrue(OrivelleCategories.defaultCategories.containsAll(listOf("Education", "Work", "Finance", "Travel", "Personal", "Household", "Other")))
        val profile = UserProfile()
        assertEquals("en-IN", profile.language)
        assertEquals("Asia/Kolkata", profile.timeZone)
        assertFalse(profile.onboardingDone)

        val suggestion = ActionSuggestion(title = "Submit project report")
        assertEquals("pending", suggestion.status)
        assertEquals("task", suggestion.actionType)

        val doc = LifeDocument(title = "Notice.pdf")
        assertFalse(doc.favorite)
        assertFalse(doc.archived)

        val task = LifeTask(title = "Pay bill")
        assertEquals("pending", task.status)
        assertEquals("none", task.recurrence)

        val circle = LifeCircle(name = "Home")
        assertTrue(circle.memberUids.isEmpty())
    }

    @Test
    fun `ai normalizers sanitize casing, hyphens, and unknown enums`() {
        assertEquals("Education", AiIntelligenceService.normalizeCategory("  education "))
        assertEquals("Personal", AiIntelligenceService.normalizeCategory("   "))
        assertEquals("calendar_event", AiIntelligenceService.normalizeActionType("Calendar-Event"))
        assertEquals("follow_up", AiIntelligenceService.normalizeActionType("follow up"))
        assertEquals("task", AiIntelligenceService.normalizeActionType("unknown_action"))
        assertEquals("urgent", AiIntelligenceService.normalizePriority("URGENT"))
        assertEquals("medium", AiIntelligenceService.normalizePriority("critical"))
    }

    @Test
    fun `rankRelevantDocuments filters archived and boosts title matches`() {
        val docs = listOf(
            LifeDocument(id = "arch", title = "Passport Old", archived = true),
            LifeDocument(id = "body", title = "Checklist", aiSummary = "Includes passport renewal steps"),
            LifeDocument(id = "title", title = "Passport Renewal Receipt", favorite = false),
            LifeDocument(id = "other", title = "Electricity Bill", aiSummary = "BESCOM monthly bill")
        )
        val ranked = AiIntelligenceService.rankRelevantDocuments("passport renewal", docs, maxDocs = 10)
        assertEquals(listOf("title", "body", "other"), ranked.map { it.id })
        assertFalse(ranked.any { it.id == "arch" })
    }

    @Test
    fun `readBytesBounded enforces size limit without OOM`() {
        val small = byteArrayOf(1, 2, 3, 4, 5)
        val readSmall = PdfAndFileExtractor.readBytesBounded(ByteArrayInputStream(small), maxBytes = 10)
        assertNotNull(readSmall)
        assertArrayEquals(small, readSmall)

        val oversized = ByteArray(25) { 7 }
        val readOversized = PdfAndFileExtractor.readBytesBounded(ByteArrayInputStream(oversized), maxBytes = 20)
        assertNull(readOversized)
    }

    @Test
    fun `filterSearchHits searches across documents, tasks, notes, and reminders`() {
        val docs = listOf(
            LifeDocument(id = "d1", title = "College Fee Notice", category = "Education", tags = listOf("semester")),
            LifeDocument(id = "d2", title = "Flight Ticket", category = "Travel")
        )
        val tasks = listOf(
            LifeTask(id = "t1", title = "Pay semester fee", category = "Education", dueDateLabel = "30 Dec 2026")
        )
        val notes = listOf(
            LifeNote(id = "n1", title = "Semester syllabus", content = "Unit 1 and 2", category = "Education")
        )
        val reminders = listOf(
            LifeReminder(id = "r1", title = "Semester deadline", category = "Education", triggerDateLabel = "29 Dec 2026")
        )

        val hits = OrivelleViewModel.filterSearchHits(
            query = "semester",
            categoryFilter = "Education",
            documents = docs,
            tasks = tasks,
            notes = notes,
            reminders = reminders
        )
        assertEquals(4, hits.size)
        assertEquals(setOf("Document", "Task", "Note", "Reminder"), hits.map { it.kind }.toSet())

        val travelOnly = OrivelleViewModel.filterSearchHits(
            query = "",
            categoryFilter = "Travel",
            documents = docs,
            tasks = tasks,
            notes = notes,
            reminders = reminders
        )
        assertEquals(listOf("d2"), travelOnly.map { it.id })
    }
}

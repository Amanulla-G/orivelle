package com.example

import com.example.core.DateTimeUtils
import com.example.data.model.ActionSuggestion
import com.example.data.model.LifeCircle
import com.example.data.model.LifeDocument
import com.example.data.model.LifeTask
import com.example.data.model.OrivelleCategories
import com.example.data.model.UserProfile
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
}

package com.example.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateTimeUtils {
    val supportedTimeZones = listOf(
        "Asia/Kolkata" to "India Standard Time (IST, +05:30)",
        "Asia/Dubai" to "Gulf Standard Time (+04:00)",
        "Asia/Singapore" to "Singapore Time (+08:00)",
        "Europe/London" to "London (GMT/BST)",
        "America/New_York" to "New York (EST/EDT)",
        "America/Los_Angeles" to "Los Angeles (PST/PDT)",
        "UTC" to "Coordinated Universal Time (UTC)"
    )

    val supportedLanguages = listOf(
        "en-IN" to "English (India)",
        "en" to "English (Global)",
        "hi" to "हिन्दी (Hindi)",
        "te" to "తెలుగు (Telugu)",
        "ta" to "தமிழ் (Tamil)",
        "kn" to "ಕನ್ನಡ (Kannada)",
        "ml" to "മലയാളം (Malayalam)"
    )

    private val indiaLocale: Locale = Locale.Builder().setLanguage("en").setRegion("IN").build()

    fun languageDisplayName(code: String): String =
        supportedLanguages.firstOrNull { it.first == code }?.second ?: "English (India)"

    fun formatDateTime(millis: Long, timeZoneId: String = "Asia/Kolkata"): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", indiaLocale)
        sdf.timeZone = TimeZone.getTimeZone(timeZoneId)
        return sdf.format(Date(millis))
    }

    fun formatDateOnly(millis: Long, timeZoneId: String = "Asia/Kolkata"): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", indiaLocale)
        sdf.timeZone = TimeZone.getTimeZone(timeZoneId)
        return sdf.format(Date(millis))
    }

    fun formatTodayHeader(timeZoneId: String = "Asia/Kolkata"): String {
        val sdf = SimpleDateFormat("EEEE, dd MMM yyyy", indiaLocale)
        sdf.timeZone = TimeZone.getTimeZone(timeZoneId)
        return sdf.format(Date())
    }

    fun greetingForHour(timeZoneId: String = "Asia/Kolkata"): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId))
        return when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Good night"
        }
    }

    fun formatIndianNumber(value: Long): String {
        val negative = value < 0
        val digits = kotlin.math.abs(value).toString()
        if (digits.length <= 3) return if (negative) "-$digits" else digits
        val lastThree = digits.takeLast(3)
        val rest = digits.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        val formatted = "$groupedRest,$lastThree"
        return if (negative) "-$formatted" else formatted
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    fun formatPhoneIndia(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "+91 ${digits.substring(0, 5)} ${digits.substring(5)}"
            digits.length == 12 && digits.startsWith("91") ->
                "+91 ${digits.substring(2, 7)} ${digits.substring(7)}"
            else -> raw
        }
    }

    fun parseFlexibleDateMillis(label: String, timeZoneId: String = "Asia/Kolkata"): Long? {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return null
        val patterns = listOf(
            "dd MMM yyyy",
            "dd/MM/yyyy",
            "yyyy-MM-dd",
            "MMM dd, yyyy",
            "dd MMMM yyyy",
            "dd-MM-yyyy"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH)
                sdf.timeZone = TimeZone.getTimeZone(timeZoneId)
                sdf.isLenient = false
                val parsed = sdf.parse(trimmed)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }
}

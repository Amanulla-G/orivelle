package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val language: String = "en-IN",
    val timeZone: String = "Asia/Kolkata",
    val themeMode: String = "system",
    val planTier: String = "free",
    val onboardingDone: Boolean = false,
    val notifyTaskReminders: Boolean = true,
    val notifyDeadlines: Boolean = true,
    val notifyProcessing: Boolean = true,
    val storageUsedBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LifeDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Personal",
    val sourceType: String = "text",
    val mimeType: String = "text/plain",
    val fileSizeBytes: Long = 0L,
    val rawText: String = "",
    val sourceUrl: String = "",
    val localFileUri: String = "",
    val aiSummary: String = "",
    val detectedLanguage: String = "en",
    val aiConfidence: Double = 0.0,
    val processingStatus: String = "completed",
    val tags: List<String> = emptyList(),
    val favorite: Boolean = false,
    val archived: Boolean = false,
    val extractedDates: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActionSuggestion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentId: String = "",
    val documentTitle: String = "",
    val title: String = "",
    val description: String = "",
    val actionType: String = "task",
    val proposedDateLabel: String = "",
    val proposedDueAtMillis: Long? = null,
    val priority: String = "medium",
    val confidence: Double = 0.85,
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LifeTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Personal",
    val priority: String = "medium",
    val status: String = "pending",
    val dueDateMillis: Long? = null,
    val dueDateLabel: String = "",
    val recurrence: String = "none",
    val sourceDocumentId: String = "",
    val checklist: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LifeReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val triggerAtMillis: Long = 0L,
    val triggerDateLabel: String = "",
    val category: String = "Personal",
    val delivered: Boolean = false,
    val enabled: Boolean = true,
    val sourceDocumentId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LifeNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "Personal",
    val pinned: Boolean = false,
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiConversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val sourceDocTitles: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val kind: String = "system",
    val read: Boolean = false,
    val relatedId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LifeCircle(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val description: String = "",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    val memberLabels: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CircleItem(
    @DocumentId val id: String = "",
    val circleId: String = "",
    val ownerId: String = "",
    val createdByUid: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val assignedToLabel: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object OrivelleCategories {
    val defaultCategories = listOf(
        "Education",
        "Work",
        "Finance",
        "Travel",
        "Personal",
        "Household",
        "Other"
    )
}

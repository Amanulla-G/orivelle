package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.NotificationHelper
import com.example.core.OperationType
import com.example.core.PdfAndFileExtractor
import com.example.core.PreferencesStore
import com.example.core.handleFirestoreError
import com.example.data.model.ActionSuggestion
import com.example.data.model.AiConversation
import com.example.data.model.AiMessage
import com.example.data.model.AppNotification
import com.example.data.model.CircleItem
import com.example.data.model.LifeCircle
import com.example.data.model.LifeDocument
import com.example.data.model.LifeNote
import com.example.data.model.LifeReminder
import com.example.data.model.LifeTask
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

sealed interface AccountDeletionOutcome {
    data object Success : AccountDeletionOutcome
    data object RequiresRecentLogin : AccountDeletionOutcome
    data class Failure(val message: String) : AccountDeletionOutcome
}

class OrivelleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        private const val RECENT_LOGIN_MAX_AGE_MS = 240_000L // 4 minutes (safely inside Firebase 5-min window)
        private const val BATCH_DELETE_CHUNK_SIZE = 450

        private fun nonNullMap(vararg entries: Pair<String, Any?>): Map<String, Any> = buildMap {
            for ((k, v) in entries) {
                if (v != null) put(k, v)
            }
        }
    }

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private suspend fun deleteInChunks(refs: List<DocumentReference>) {
        if (refs.isEmpty()) return
        refs.chunked(BATCH_DELETE_CHUNK_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    private fun <T> observeUserSubcollection(
        subcollection: String,
        clazz: Class<T>,
        orderByField: String = "createdAt",
        descending: Boolean = true
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$subcollection"
        emitAll(
            userDoc(uid).collection(subcollection)
                .orderBy(orderByField, if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- USER PROFILE ---
    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "ORIVELLE User" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email.take(150),
                    "phoneNumber" to "",
                    "language" to "en-IN",
                    "timeZone" to "Asia/Kolkata",
                    "themeMode" to "system",
                    "planTier" to "free",
                    "onboardingDone" to false,
                    "notifyTaskReminders" to true,
                    "notifyDeadlines" to true,
                    "notifyProcessing" to true,
                    "storageUsedBytes" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDoc(uid).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String? = null,
        phoneNumber: String? = null,
        language: String? = null,
        timeZone: String? = null,
        themeMode: String? = null,
        onboardingDone: Boolean? = null,
        notifyTaskReminders: Boolean? = null,
        notifyDeadlines: Boolean? = null,
        notifyProcessing: Boolean? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.let { updates["displayName"] = it.trim().ifBlank { "ORIVELLE User" }.take(80) }
            phoneNumber?.let { updates["phoneNumber"] = it.trim().take(20) }
            language?.let { updates["language"] = it }
            timeZone?.let { updates["timeZone"] = it.take(64) }
            themeMode?.let { updates["themeMode"] = it }
            onboardingDone?.let { updates["onboardingDone"] = it }
            notifyTaskReminders?.let { updates["notifyTaskReminders"] = it }
            notifyDeadlines?.let { updates["notifyDeadlines"] = it }
            notifyProcessing?.let { updates["notifyProcessing"] = it }

            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- LIFE VAULT DOCUMENTS ---
    fun observeDocuments(): Flow<List<LifeDocument>> =
        observeUserSubcollection("documents", LifeDocument::class.java)

    suspend fun saveDocument(doc: LifeDocument): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val col = userDoc(uid).collection("documents")
        val ref = if (doc.id.isNotBlank()) col.document(doc.id) else col.document()
        return try {
            val cleanSize = doc.fileSizeBytes.coerceAtLeast(0L)
            val payload = nonNullMap(
                "userId" to uid,
                "title" to doc.title.trim().ifBlank { "Untitled Document" }.take(160),
                "category" to doc.category.trim().ifBlank { "Personal" }.take(40),
                "sourceType" to doc.sourceType,
                "mimeType" to doc.mimeType.take(80),
                "fileSizeBytes" to cleanSize,
                "rawText" to doc.rawText.take(50000),
                "sourceUrl" to doc.sourceUrl.take(1000).ifBlank { null },
                "localFileUri" to doc.localFileUri.take(500).ifBlank { null },
                "aiSummary" to doc.aiSummary.take(4000).ifBlank { null },
                "detectedLanguage" to doc.detectedLanguage.take(20).ifBlank { null },
                "aiConfidence" to doc.aiConfidence.coerceIn(0.0, 1.0),
                "processingStatus" to doc.processingStatus,
                "tags" to doc.tags.take(10).map { it.trim().take(32) }.filter { it.isNotEmpty() },
                "favorite" to doc.favorite,
                "archived" to doc.archived,
                "extractedDates" to doc.extractedDates.take(20).map { it.take(60) },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            ref.set(payload).await()
            userDoc(uid).update(
                mapOf(
                    "storageUsedBytes" to FieldValue.increment(cleanSize),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateDocument(
        docId: String,
        title: String? = null,
        category: String? = null,
        favorite: Boolean? = null,
        archived: Boolean? = null,
        aiSummary: String? = null,
        processingStatus: String? = null,
        extractedDates: List<String>? = null,
        tags: List<String>? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("documents").document(docId)
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            title?.let { updates["title"] = it.trim().ifBlank { "Untitled Document" }.take(160) }
            category?.let { updates["category"] = it.trim().ifBlank { "Personal" }.take(40) }
            favorite?.let { updates["favorite"] = it }
            archived?.let { updates["archived"] = it }
            aiSummary?.let { updates["aiSummary"] = it.take(4000) }
            processingStatus?.let { updates["processingStatus"] = it }
            extractedDates?.let { updates["extractedDates"] = it.take(20).map { d -> d.take(60) } }
            tags?.let { updates["tags"] = it.map { t -> t.trim().take(32) }.filter { t -> t.isNotEmpty() }.take(10) }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(docId: String, fileSizeBytes: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = userDoc(uid).collection("documents").document(docId)
        val uRef = userDoc(uid)
        return try {
            docRef.delete().await()
            if (fileSizeBytes > 0L) {
                // Transactionally clamp storageUsedBytes >= 0 so Firestore security rule (>= 0) never rejects
                db.runTransaction { tx ->
                    val snap = tx.get(uRef)
                    val current = snap.getLong("storageUsedBytes") ?: 0L
                    val clamped = (current - fileSizeBytes).coerceAtLeast(0L)
                    tx.update(
                        uRef,
                        mapOf(
                            "storageUsedBytes" to clamped,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    null
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- ACTION SUGGESTIONS (HUMAN-IN-THE-LOOP APPROVAL) ---
    fun observeSuggestions(): Flow<List<ActionSuggestion>> =
        observeUserSubcollection("suggestions", ActionSuggestion::class.java)

    suspend fun createSuggestions(suggestions: List<ActionSuggestion>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val col = userDoc(uid).collection("suggestions")
        return try {
            val batch = db.batch()
            suggestions.forEach { s ->
                val ref = col.document()
                val payload = nonNullMap(
                    "userId" to uid,
                    "documentId" to s.documentId.take(128).ifBlank { null },
                    "documentTitle" to s.documentTitle.take(160),
                    "title" to s.title.trim().ifBlank { "Suggested Action" }.take(160),
                    "description" to s.description.take(1000),
                    "actionType" to AiIntelligenceService.normalizeActionType(s.actionType),
                    "proposedDateLabel" to s.proposedDateLabel.take(60),
                    "proposedDueAtMillis" to s.proposedDueAtMillis,
                    "priority" to AiIntelligenceService.normalizePriority(s.priority),
                    "confidence" to s.confidence.coerceIn(0.0, 1.0),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(ref, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, col.path)
            Result.failure(e)
        }
    }

    suspend fun approveSuggestion(
        suggestion: ActionSuggestion,
        editedTitle: String,
        editedDescription: String,
        editedDateLabel: String,
        editedDueAtMillis: Long?,
        editedPriority: String
    ): Result<String?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sugRef = userDoc(uid).collection("suggestions").document(suggestion.id)
        return try {
            val sourceCategory = if (suggestion.documentId.isNotBlank()) {
                runCatching {
                    userDoc(uid).collection("documents")
                        .document(suggestion.documentId)
                        .get()
                        .await()
                        .getString("category")
                        ?.trim()
                        ?.ifBlank { null }
                }.getOrNull() ?: "Personal"
            } else {
                "Personal"
            }

            val cleanPriority = AiIntelligenceService.normalizePriority(editedPriority)
            val batch = db.batch()
            batch.update(
                sugRef,
                mapOf(
                    "title" to editedTitle.trim().ifBlank { suggestion.title }.take(160),
                    "description" to editedDescription.take(1000),
                    "proposedDateLabel" to editedDateLabel.take(60),
                    "priority" to cleanPriority,
                    "status" to "approved",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            var createdReminderId: String? = null
            if (suggestion.actionType == "reminder") {
                val remRef = userDoc(uid).collection("reminders").document()
                createdReminderId = remRef.id
                val triggerMillis = editedDueAtMillis ?: (System.currentTimeMillis() + 86_400_000L)
                val remPayload = nonNullMap(
                    "userId" to uid,
                    "title" to editedTitle.trim().ifBlank { suggestion.title }.take(160),
                    "message" to editedDescription.take(500),
                    "triggerAtMillis" to triggerMillis,
                    "triggerDateLabel" to editedDateLabel.ifBlank { "Upcoming" }.take(60),
                    "category" to sourceCategory.take(40),
                    "delivered" to false,
                    "enabled" to true,
                    "sourceDocumentId" to suggestion.documentId.take(128).ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(remRef, remPayload)
            } else {
                val taskRef = userDoc(uid).collection("tasks").document()
                val taskPayload = nonNullMap(
                    "userId" to uid,
                    "title" to editedTitle.trim().ifBlank { suggestion.title }.take(160),
                    "description" to editedDescription.take(2000),
                    "category" to sourceCategory.take(40),
                    "priority" to cleanPriority,
                    "status" to "pending",
                    "dueDateMillis" to editedDueAtMillis,
                    "dueDateLabel" to editedDateLabel.take(60).ifBlank { null },
                    "recurrence" to "none",
                    "sourceDocumentId" to suggestion.documentId.take(128).ifBlank { null },
                    "checklist" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(taskRef, taskPayload)
            }
            batch.commit().await()
            Result.success(createdReminderId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, sugRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateSuggestionStatus(suggestionId: String, status: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("suggestions").document(suggestionId)
        return try {
            ref.update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    // --- TASKS ---
    fun observeTasks(): Flow<List<LifeTask>> =
        observeUserSubcollection("tasks", LifeTask::class.java)

    suspend fun saveTask(task: LifeTask): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val col = userDoc(uid).collection("tasks")
        val ref = if (task.id.isNotBlank()) col.document(task.id) else col.document()
        return try {
            val payload = nonNullMap(
                "userId" to uid,
                "title" to task.title.trim().ifBlank { "Untitled Task" }.take(160),
                "description" to task.description.take(2000),
                "category" to task.category.trim().ifBlank { "Personal" }.take(40),
                "priority" to AiIntelligenceService.normalizePriority(task.priority),
                "status" to task.status,
                "dueDateMillis" to task.dueDateMillis,
                "dueDateLabel" to task.dueDateLabel.take(60).ifBlank { null },
                "recurrence" to task.recurrence,
                "sourceDocumentId" to task.sourceDocumentId.take(128).ifBlank { null },
                "checklist" to task.checklist.take(20).map { it.take(120) },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        taskId: String,
        title: String? = null,
        description: String? = null,
        category: String? = null,
        priority: String? = null,
        status: String? = null,
        dueDateMillis: Long? = null,
        dueDateLabel: String? = null,
        recurrence: String? = null,
        checklist: List<String>? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("tasks").document(taskId)
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            title?.let { updates["title"] = it.trim().ifBlank { "Untitled Task" }.take(160) }
            description?.let { updates["description"] = it.take(2000) }
            category?.let { updates["category"] = it.trim().ifBlank { "Personal" }.take(40) }
            priority?.let { updates["priority"] = AiIntelligenceService.normalizePriority(it) }
            status?.let { updates["status"] = it }
            dueDateMillis?.let { updates["dueDateMillis"] = it }
            dueDateLabel?.let { updates["dueDateLabel"] = it.take(60) }
            recurrence?.let { updates["recurrence"] = it }
            checklist?.let { updates["checklist"] = it.take(20).map { item -> item.take(120) } }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("tasks").document(taskId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    // --- REMINDERS ---
    fun observeReminders(): Flow<List<LifeReminder>> =
        observeUserSubcollection("reminders", LifeReminder::class.java)

    suspend fun saveReminder(reminder: LifeReminder): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("reminders").document()
        return try {
            val payload = nonNullMap(
                "userId" to uid,
                "title" to reminder.title.trim().ifBlank { "Reminder" }.take(160),
                "message" to reminder.message.take(500),
                "triggerAtMillis" to reminder.triggerAtMillis.coerceAtLeast(0L),
                "triggerDateLabel" to reminder.triggerDateLabel.take(60),
                "category" to reminder.category.trim().ifBlank { "Personal" }.take(40),
                "delivered" to reminder.delivered,
                "enabled" to reminder.enabled,
                "sourceDocumentId" to reminder.sourceDocumentId.take(128).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateReminder(
        reminderId: String,
        title: String,
        message: String,
        triggerAtMillis: Long,
        triggerDateLabel: String,
        category: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("reminders").document(reminderId)
        return try {
            ref.update(
                mapOf(
                    "title" to title.trim().ifBlank { "Reminder" }.take(160),
                    "message" to message.trim().take(500),
                    "triggerAtMillis" to triggerAtMillis.coerceAtLeast(0L),
                    "triggerDateLabel" to triggerDateLabel.take(60),
                    "category" to category.trim().ifBlank { "Personal" }.take(40),
                    "delivered" to false,
                    "enabled" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleReminder(reminderId: String, enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("reminders").document(reminderId)
        return try {
            ref.update(mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteReminder(reminderId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("reminders").document(reminderId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    // --- NOTES ---
    fun observeNotes(): Flow<List<LifeNote>> =
        observeUserSubcollection("notes", LifeNote::class.java)

    suspend fun saveNote(note: LifeNote): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val col = userDoc(uid).collection("notes")
        val ref = if (note.id.isNotBlank()) col.document(note.id) else col.document()
        return try {
            if (note.id.isNotBlank()) {
                ref.update(
                    mapOf(
                        "title" to note.title.trim().ifBlank { "Untitled Note" }.take(160),
                        "content" to note.content.take(20000),
                        "category" to note.category.trim().ifBlank { "Personal" }.take(40),
                        "pinned" to note.pinned,
                        "tags" to note.tags.take(10).map { it.take(32) },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to note.title.trim().ifBlank { "Untitled Note" }.take(160),
                        "content" to note.content.take(20000),
                        "category" to note.category.trim().ifBlank { "Personal" }.take(40),
                        "pinned" to note.pinned,
                        "tags" to note.tags.take(10).map { it.take(32) },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("notes").document(noteId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    // --- AI CONVERSATIONS & MESSAGES ---
    fun observeConversations(): Flow<List<AiConversation>> =
        observeUserSubcollection("conversations", AiConversation::class.java, orderByField = "updatedAt")

    fun observeMessages(conversationId: String): Flow<List<AiMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            userDoc(uid).collection("conversations").document(conversationId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(AiMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createConversation(title: String, firstPreview: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("conversations").document()
        return try {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "New Conversation" }.take(120),
                    "lastMessagePreview" to firstPreview.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        conversationId: String,
        role: String,
        text: String,
        sourceDocTitles: List<String> = emptyList()
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val convRef = userDoc(uid).collection("conversations").document(conversationId)
        val msgRef = convRef.collection("messages").document()
        return try {
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "userId" to uid,
                    "role" to role,
                    "text" to text.trim().ifBlank { "..." }.take(20000),
                    "sourceDocTitles" to sourceDocTitles.take(10),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                convRef,
                mapOf(
                    "lastMessagePreview" to text.take(280),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val convRef = userDoc(uid).collection("conversations").document(conversationId)
        return try {
            val msgs = convRef.collection("messages").get().await()
            deleteInChunks(msgs.documents.map { it.reference } + convRef)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, convRef.path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---
    fun observeNotifications(): Flow<List<AppNotification>> =
        observeUserSubcollection("notifications", AppNotification::class.java)

    suspend fun addNotification(title: String, body: String, kind: String, relatedId: String = ""): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("notifications").document()
        return try {
            val payload = nonNullMap(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Update" }.take(160),
                "body" to body.take(500),
                "kind" to kind,
                "read" to false,
                "relatedId" to relatedId.take(128).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = userDoc(uid).collection("notifications").document(notificationId)
        return try {
            ref.update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (unreadIds.isEmpty()) return Result.success(Unit)
        val col = userDoc(uid).collection("notifications")
        return try {
            unreadIds.chunked(BATCH_DELETE_CHUNK_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.update(col.document(id), "read", true) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, col.path)
            Result.failure(e)
        }
    }

    // --- LIFE CIRCLES ---
    fun observeCircles(): Flow<List<LifeCircle>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("circles")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { it.toObjects(LifeCircle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "circles")
                    }
                    throw error
                }
        )
    }

    fun observeCircleItems(circleId: String): Flow<List<CircleItem>> = flow {
        val uid = requireUserId()
        val path = "circles/$circleId/items"
        emitAll(
            db.collection("circles").document(circleId).collection("items")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { it.toObjects(CircleItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createCircle(name: String, description: String, ownerLabel: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("circles").document()
        return try {
            val code = "ORV-" + (1000..9999).random()
            ref.set(
                mapOf(
                    "ownerId" to uid,
                    "name" to name.trim().ifBlank { "My Circle" }.take(80),
                    "description" to description.take(300),
                    "inviteCode" to code,
                    "memberUids" to listOf(uid),
                    "memberLabels" to listOf("${ownerLabel.ifBlank { "You" }} (Owner)".take(60)),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    private suspend fun syncCircleItemsMembership(circleId: String, memberUids: List<String>) {
        val itemsSnap = db.collection("circles").document(circleId).collection("items").get().await()
        itemsSnap.documents.chunked(BATCH_DELETE_CHUNK_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { itemDoc ->
                batch.update(
                    itemDoc.reference,
                    mapOf(
                        "memberUids" to memberUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        }
    }

    suspend fun addCircleMemberLabel(circle: LifeCircle, memberUidOrTag: String, memberLabel: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (circle.ownerId != uid) {
            return Result.failure(IllegalStateException("Only the circle owner can add members."))
        }
        val cleanUid = memberUidOrTag.trim()
        val cleanLabel = memberLabel.trim().take(60)
        if (cleanUid.isBlank() || cleanLabel.isBlank()) {
            return Result.failure(IllegalArgumentException("Both member name and User ID are required."))
        }
        val ref = db.collection("circles").document(circle.id)
        return try {
            val updatedUids = (circle.memberUids + cleanUid).distinct().take(20)
            val updatedLabels = if (cleanUid in circle.memberUids) {
                circle.memberLabels
            } else {
                (circle.memberLabels + cleanLabel).take(20)
            }
            ref.update(
                mapOf(
                    "memberUids" to updatedUids,
                    "memberLabels" to updatedLabels,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncCircleItemsMembership(circle.id, updatedUids)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun revokeCircleMember(circle: LifeCircle, memberIndex: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (circle.ownerId != uid) {
            return Result.failure(IllegalStateException("Only the circle owner can revoke members."))
        }
        val targetUid = circle.memberUids.getOrNull(memberIndex)
            ?: return Result.failure(IllegalArgumentException("Invalid member selection."))
        if (targetUid == circle.ownerId) {
            return Result.failure(IllegalArgumentException("The circle owner cannot be removed."))
        }
        val ref = db.collection("circles").document(circle.id)
        return try {
            val newLabels = circle.memberLabels.filterIndexed { idx, _ -> idx != memberIndex }
            val newUids = circle.memberUids.filterIndexed { idx, mUid ->
                !(idx == memberIndex && mUid != circle.ownerId)
            }
            ref.update(
                mapOf(
                    "memberUids" to newUids,
                    "memberLabels" to newLabels,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncCircleItemsMembership(circle.id, newUids)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun leaveCircle(circle: LifeCircle): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid == circle.ownerId) {
            return Result.failure(IllegalStateException("Circle owners cannot leave their own circle."))
        }
        val ref = db.collection("circles").document(circle.id)
        return try {
            val updatedUids = circle.memberUids.filter { it != uid }.ifEmpty { listOf(circle.ownerId) }
            ref.update(
                mapOf(
                    "memberUids" to updatedUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun addCircleItem(circle: LifeCircle, title: String, assignedToLabel: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("circles").document(circle.id).collection("items").document()
        return try {
            ref.set(
                mapOf(
                    "circleId" to circle.id,
                    "ownerId" to circle.ownerId,
                    "createdByUid" to uid,
                    "memberUids" to circle.memberUids.take(20),
                    "title" to title.trim().ifBlank { "Shared Task" }.take(160),
                    "assignedToLabel" to assignedToLabel.take(80),
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleCircleItem(circleId: String, itemId: String, completed: Boolean): Result<Unit> {
        val ref = db.collection("circles").document(circleId).collection("items").document(itemId)
        return try {
            ref.update(mapOf("completed" to completed, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    // --- DATA EXPORT & ACCOUNT DELETION ---
    suspend fun exportAllUserDataJson(): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val root = JSONObject()
            root.put("exportedAtMillis", System.currentTimeMillis())
            root.put("userId", uid)

            val profileSnap = userDoc(uid).get().await()
            if (profileSnap.exists()) {
                val profileObj = JSONObject()
                profileSnap.data?.forEach { (k, v) -> profileObj.put(k, v?.toString() ?: "") }
                root.put("profile", profileObj)
            }

            val subcollections = listOf(
                "documents", "tasks", "reminders", "notes", "suggestions", "notifications", "conversations"
            )
            for (sub in subcollections) {
                val snap = userDoc(uid).collection(sub).get().await()
                val arr = JSONArray()
                snap.documents.forEach { d ->
                    val obj = JSONObject()
                    obj.put("id", d.id)
                    d.data?.forEach { (k, v) -> obj.put(k, v?.toString() ?: "") }
                    arr.put(obj)
                }
                root.put(sub, arr)
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun deleteAccountAndData(context: Context): AccountDeletionOutcome {
        val user = auth.currentUser ?: return AccountDeletionOutcome.Failure("No signed-in user session.")
        val uid = user.uid

        // Pre-flight check: ensure login is recent BEFORE wiping cloud records so we never
        // leave orphaned data deleted while the Firebase Auth account remains active.
        val lastSignIn = user.metadata?.lastSignInTimestamp ?: 0L
        if (lastSignIn > 0L && (System.currentTimeMillis() - lastSignIn) > RECENT_LOGIN_MAX_AGE_MS) {
            return AccountDeletionOutcome.RequiresRecentLogin
        }

        return try {
            val refsToDelete = mutableListOf<DocumentReference>()

            val convSnap = userDoc(uid).collection("conversations").get().await()
            for (conv in convSnap.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                msgs.documents.forEach { refsToDelete.add(it.reference) }
                refsToDelete.add(conv.reference)
            }

            val subcollections = listOf("documents", "tasks", "reminders", "notes", "suggestions", "notifications")
            for (sub in subcollections) {
                val snap = userDoc(uid).collection(sub).get().await()
                snap.documents.forEach { refsToDelete.add(it.reference) }
            }

            val memberCircles = db.collection("circles")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            for (circleDoc in memberCircles.documents) {
                val ownerId = circleDoc.getString("ownerId").orEmpty()
                if (ownerId == uid) {
                    val items = circleDoc.reference.collection("items").get().await()
                    items.documents.forEach { refsToDelete.add(it.reference) }
                    refsToDelete.add(circleDoc.reference)
                } else {
                    val currentUids = (circleDoc.get("memberUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it != uid }
                        ?.ifEmpty { listOf(ownerId) }
                        ?: listOf(ownerId)
                    circleDoc.reference.update(
                        mapOf(
                            "memberUids" to currentUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            refsToDelete.add(userDoc(uid))
            deleteInChunks(refsToDelete)

            try {
                user.delete().await()
            } catch (recentErr: FirebaseAuthRecentLoginRequiredException) {
                return AccountDeletionOutcome.RequiresRecentLogin
            }

            // Clear device-local state strictly after confirmed remote deletion
            PreferencesStore(context.applicationContext).clearAll()
            NotificationHelper.cancelAllScheduledReminders(context)
            PdfAndFileExtractor.cleanupTempFiles(context)
            auth.signOut()

            AccountDeletionOutcome.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            AccountDeletionOutcome.RequiresRecentLogin
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            AccountDeletionOutcome.Failure(e.localizedMessage ?: "Failed to complete account deletion.")
        }
    }
}

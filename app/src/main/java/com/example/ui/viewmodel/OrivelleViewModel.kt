package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.DateTimeUtils
import com.example.core.ExtractedFilePayload
import com.example.core.LocalAppPreferences
import com.example.core.NetworkMonitor
import com.example.core.NotificationHelper
import com.example.core.PreferencesStore
import com.example.core.ReauthResult
import com.example.core.reauthenticateWithGoogle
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
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.AccountDeletionOutcome
import com.example.data.repository.AiIntelligenceService
import com.example.data.repository.DocumentIntelligenceResult
import com.example.data.repository.OrivelleRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CaptureProcessingState {
    data object Idle : CaptureProcessingState
    data class Staged(
        val title: String,
        val sourceType: String,
        val mimeType: String,
        val sizeBytes: Long,
        val rawText: String,
        val sourceUrl: String,
        val localFileUri: String,
        val bitmaps: List<Bitmap>,
        val duplicateWarning: String? = null
    ) : CaptureProcessingState
    data class Processing(val stepLabel: String, val progress: Float) : CaptureProcessingState
    data class ReviewReady(
        val savedDocumentId: String,
        val result: DocumentIntelligenceResult
    ) : CaptureProcessingState
    data class Error(val message: String) : CaptureProcessingState
}

sealed interface DeleteAccountUiState {
    data object Idle : DeleteAccountUiState
    data object Deleting : DeleteAccountUiState
    data object RequiresReauth : DeleteAccountUiState
    data class Error(val message: String) : DeleteAccountUiState
}

data class SearchHit(
    val id: String,
    val title: String,
    val excerpt: String,
    val kind: String, // "Document", "Task", "Note", "Reminder"
    val category: String
)

data class ChatUiState(
    val activeConversationId: String? = null,
    val isStreaming: Boolean = false,
    val streamingText: String = "",
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class OrivelleViewModel(
    private val repo: OrivelleRepository,
    private val aiService: AiIntelligenceService,
    private val prefsStore: PreferencesStore,
    val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String
) : ViewModel() {

    companion object {
        private const val TAG = "OrivelleVM"
        private const val STOP_TIMEOUT_MS = 5000L

        fun filterSearchHits(
            query: String,
            categoryFilter: String,
            documents: List<LifeDocument>,
            tasks: List<LifeTask>,
            notes: List<LifeNote>,
            reminders: List<LifeReminder>
        ): List<SearchHit> {
            val q = query.trim().lowercase()
            val tokens = q.split(" ", ",", ".").filter { it.length >= 2 }
            val hits = mutableListOf<SearchHit>()

            documents.forEach { d ->
                if (categoryFilter != "All" && !d.category.equals(categoryFilter, ignoreCase = true)) return@forEach
                val hay = "${d.title} ${d.aiSummary} ${d.rawText} ${d.category} ${d.tags.joinToString(" ")}".lowercase()
                if (q.isBlank() || tokens.any { hay.contains(it) } || hay.contains(q)) {
                    hits.add(
                        SearchHit(
                            id = d.id,
                            title = d.title,
                            excerpt = d.aiSummary.ifBlank { d.rawText.take(140) },
                            kind = "Document",
                            category = d.category
                        )
                    )
                }
            }

            tasks.forEach { t ->
                if (categoryFilter != "All" && !t.category.equals(categoryFilter, ignoreCase = true)) return@forEach
                val hay = "${t.title} ${t.description} ${t.category} ${t.dueDateLabel}".lowercase()
                if (q.isBlank() || tokens.any { hay.contains(it) } || hay.contains(q)) {
                    hits.add(
                        SearchHit(
                            id = t.id,
                            title = t.title,
                            excerpt = "${t.status.uppercase()} • ${t.dueDateLabel.ifBlank { t.description.take(100) }}",
                            kind = "Task",
                            category = t.category
                        )
                    )
                }
            }

            notes.forEach { n ->
                if (categoryFilter != "All" && !n.category.equals(categoryFilter, ignoreCase = true)) return@forEach
                val hay = "${n.title} ${n.content} ${n.category}".lowercase()
                if (q.isBlank() || tokens.any { hay.contains(it) } || hay.contains(q)) {
                    hits.add(
                        SearchHit(
                            id = n.id,
                            title = n.title,
                            excerpt = n.content.take(140),
                            kind = "Note",
                            category = n.category
                        )
                    )
                }
            }

            reminders.forEach { r ->
                if (categoryFilter != "All" && !r.category.equals(categoryFilter, ignoreCase = true)) return@forEach
                val hay = "${r.title} ${r.message} ${r.triggerDateLabel}".lowercase()
                if (q.isBlank() || tokens.any { hay.contains(it) } || hay.contains(q)) {
                    hits.add(
                        SearchHit(
                            id = r.id,
                            title = r.title,
                            excerpt = "Reminder • ${r.triggerDateLabel}",
                            kind = "Reminder",
                            category = r.category
                        )
                    )
                }
            }

            return hits
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(initial: UiState<T> = UiState.Loading): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error", root)
                emit(UiState.Error(root.message ?: "Unable to sync data"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    val localPrefs: StateFlow<LocalAppPreferences> = prefsStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LocalAppPreferences())

    val profileState: StateFlow<UiState<UserProfile?>> = repo.observeProfile().toUiStateFlow()
    val documentsState: StateFlow<UiState<List<LifeDocument>>> = repo.observeDocuments().toUiStateFlow()
    val suggestionsState: StateFlow<UiState<List<ActionSuggestion>>> = repo.observeSuggestions().toUiStateFlow()
    val tasksState: StateFlow<UiState<List<LifeTask>>> = repo.observeTasks().toUiStateFlow()
    val remindersState: StateFlow<UiState<List<LifeReminder>>> = repo.observeReminders().toUiStateFlow()
    val notesState: StateFlow<UiState<List<LifeNote>>> = repo.observeNotes().toUiStateFlow()
    val conversationsState: StateFlow<UiState<List<AiConversation>>> = repo.observeConversations().toUiStateFlow()
    val notificationsState: StateFlow<UiState<List<AppNotification>>> = repo.observeNotifications().toUiStateFlow()
    val circlesState: StateFlow<UiState<List<LifeCircle>>> = repo.observeCircles().toUiStateFlow()

    private val _selectedCircleId = MutableStateFlow<String?>(null)
    val selectedCircleId: StateFlow<String?> = _selectedCircleId.asStateFlow()

    val circleItemsState: StateFlow<UiState<List<CircleItem>>> = _selectedCircleId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) flowOf(emptyList()) else repo.observeCircleItems(cid)
        }
        .toUiStateFlow()

    private val _captureState = MutableStateFlow<CaptureProcessingState>(CaptureProcessingState.Idle)
    val captureState: StateFlow<CaptureProcessingState> = _captureState.asStateFlow()

    private val _chatState = MutableStateFlow(ChatUiState())
    val chatState: StateFlow<ChatUiState> = _chatState.asStateFlow()

    val activeMessagesState: StateFlow<UiState<List<AiMessage>>> = _chatState
        .map { it.activeConversationId }
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList()) else repo.observeMessages(convId)
        }
        .toUiStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _exportedJson = MutableStateFlow<String?>(null)
    val exportedJson: StateFlow<String?> = _exportedJson.asStateFlow()

    private val _deleteAccountState = MutableStateFlow<DeleteAccountUiState>(DeleteAccountUiState.Idle)
    val deleteAccountState: StateFlow<DeleteAccountUiState> = _deleteAccountState.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureUserProfile(displayName = userDisplayName, email = userEmail)
        }
    }

    fun retryEnsureProfile() {
        viewModelScope.launch {
            val res = repo.ensureUserProfile(displayName = userDisplayName, email = userEmail)
            if (res.isFailure) {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to load profile"
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearExportedJson() {
        _exportedJson.value = null
    }

    fun resetDeleteAccountState() {
        _deleteAccountState.value = DeleteAccountUiState.Idle
    }

    // --- ONBOARDING & SETTINGS ---
    fun completeOnboarding(
        displayName: String,
        phoneNumber: String,
        language: String,
        timeZone: String
    ) {
        viewModelScope.launch {
            prefsStore.setLanguage(language)
            prefsStore.setTimeZone(timeZone)
            val res = repo.updateProfile(
                displayName = displayName,
                phoneNumber = DateTimeUtils.formatPhoneIndia(phoneNumber),
                language = language,
                timeZone = timeZone,
                onboardingDone = true
            )
            if (res.isFailure) {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save profile"
            } else {
                _snackbarMessage.value = "Welcome to ORIVELLE"
            }
        }
    }

    fun updateSettings(
        displayName: String? = null,
        phoneNumber: String? = null,
        language: String? = null,
        timeZone: String? = null,
        themeMode: String? = null,
        notifyTaskReminders: Boolean? = null,
        notifyDeadlines: Boolean? = null,
        notifyProcessing: Boolean? = null
    ) {
        viewModelScope.launch {
            themeMode?.let { prefsStore.setThemeMode(it) }
            language?.let { prefsStore.setLanguage(it) }
            timeZone?.let { prefsStore.setTimeZone(it) }
            val res = repo.updateProfile(
                displayName = displayName,
                phoneNumber = phoneNumber?.let { DateTimeUtils.formatPhoneIndia(it) },
                language = language,
                timeZone = timeZone,
                themeMode = themeMode,
                notifyTaskReminders = notifyTaskReminders,
                notifyDeadlines = notifyDeadlines,
                notifyProcessing = notifyProcessing
            )
            if (res.isSuccess) {
                _snackbarMessage.value = "Preferences updated"
            } else {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Update failed"
            }
        }
    }

    fun updateDashboardWidgets(showQuickNotes: Boolean, showWeekly: Boolean, showRecentVault: Boolean) {
        viewModelScope.launch {
            prefsStore.updateDashboardWidgets(showQuickNotes, showWeekly, showRecentVault)
            _snackbarMessage.value = "Dashboard layout saved"
        }
    }

    // --- CAPTURE & AI INTELLIGENCE ---
    fun stageExtractedPayload(payload: ExtractedFilePayload, localUriString: String) {
        val existingDocs = (documentsState.value as? UiState.Success)?.data.orEmpty()
        val duplicate = existingDocs.firstOrNull { doc ->
            doc.title.equals(payload.displayName, ignoreCase = true) ||
                (payload.extractedText.isNotBlank() && doc.rawText.trim() == payload.extractedText.trim())
        }
        val warning = duplicate?.let { "Similar item already in Vault: \"${it.title}\"" }
        _captureState.value = CaptureProcessingState.Staged(
            title = payload.displayName,
            sourceType = payload.sourceType,
            mimeType = payload.mimeType,
            sizeBytes = payload.sizeBytes,
            rawText = payload.extractedText,
            sourceUrl = "",
            localFileUri = localUriString,
            bitmaps = payload.previewBitmaps,
            duplicateWarning = warning
        )
    }

    fun stageManualOrUrlCapture(
        title: String,
        text: String,
        sourceUrl: String,
        sourceType: String
    ) {
        val trimmedText = text.trim()
        val trimmedUrl = sourceUrl.trim()
        if (trimmedText.isBlank() && trimmedUrl.isBlank()) {
            _captureState.value = CaptureProcessingState.Error("Please enter text or a valid URL to capture.")
            return
        }
        if (trimmedUrl.isNotBlank() &&
            !trimmedUrl.startsWith("http://", ignoreCase = true) &&
            !trimmedUrl.startsWith("https://", ignoreCase = true)
        ) {
            _captureState.value = CaptureProcessingState.Error("Please enter a valid web link starting with http:// or https://.")
            return
        }
        val existingDocs = (documentsState.value as? UiState.Success)?.data.orEmpty()
        val duplicate = existingDocs.firstOrNull { doc ->
            (title.isNotBlank() && doc.title.equals(title.trim(), ignoreCase = true)) ||
                (trimmedUrl.isNotBlank() && doc.sourceUrl == trimmedUrl)
        }
        _captureState.value = CaptureProcessingState.Staged(
            title = title.trim().ifBlank { if (trimmedUrl.isNotBlank()) "Saved Link" else "Captured Note" },
            sourceType = sourceType,
            mimeType = if (trimmedUrl.isNotBlank()) "text/uri-list" else "text/plain",
            sizeBytes = (trimmedText.toByteArray().size + trimmedUrl.toByteArray().size).toLong(),
            rawText = trimmedText,
            sourceUrl = trimmedUrl,
            localFileUri = "",
            bitmaps = emptyList(),
            duplicateWarning = duplicate?.let { "Duplicate detected: \"${it.title}\"" }
        )
    }

    fun resetCapture() {
        _captureState.value = CaptureProcessingState.Idle
    }

    fun processStagedCaptureWithAi(
        context: Context,
        customTitle: String,
        customCategory: String
    ) {
        val staged = _captureState.value as? CaptureProcessingState.Staged ?: return
        if (!NetworkMonitor.isNetworkAvailable(context)) {
            _captureState.value = CaptureProcessingState.Error(
                "You are currently offline. Connect to the internet to run AI document analysis."
            )
            return
        }
        val langCode = (profileState.value as? UiState.Success)?.data?.language ?: localPrefs.value.language
        val tz = (profileState.value as? UiState.Success)?.data?.timeZone ?: localPrefs.value.timeZone

        viewModelScope.launch {
            _captureState.value = CaptureProcessingState.Processing("Extracting & normalizing content...", 0.30f)

            val combinedInput = buildString {
                if (staged.rawText.isNotBlank()) append(staged.rawText)
                if (staged.sourceUrl.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append("Saved URL: ${staged.sourceUrl}")
                }
            }

            _captureState.value = CaptureProcessingState.Processing("Running Life Intelligence analysis...", 0.65f)
            val aiResult = aiService.analyzeCapture(
                titleHint = customTitle.ifBlank { staged.title },
                rawText = combinedInput,
                bitmaps = staged.bitmaps,
                preferredLanguageCode = langCode
            )

            if (aiResult.isFailure) {
                val errMsg = aiResult.exceptionOrNull()?.localizedMessage ?: "AI analysis failed."
                _captureState.value = CaptureProcessingState.Error(errMsg)
                return@launch
            }

            val parsed = aiResult.getOrThrow()
            _captureState.value = CaptureProcessingState.Processing("Saving to Life Vault...", 0.90f)

            val finalTitle = customTitle.trim().ifBlank { parsed.documentTitle }
            val finalCategory = if (customCategory.isNotBlank() && customCategory != "Auto") {
                AiIntelligenceService.normalizeCategory(customCategory)
            } else {
                parsed.category
            }
            val finalRawText = parsed.extractedText.ifBlank { combinedInput }

            val saveDocRes = repo.saveDocument(
                LifeDocument(
                    title = finalTitle,
                    category = finalCategory,
                    sourceType = staged.sourceType,
                    mimeType = staged.mimeType,
                    fileSizeBytes = maxOf(staged.sizeBytes, finalRawText.toByteArray().size.toLong()),
                    rawText = finalRawText,
                    sourceUrl = staged.sourceUrl,
                    localFileUri = staged.localFileUri,
                    aiSummary = parsed.summary,
                    detectedLanguage = parsed.language,
                    aiConfidence = parsed.confidence,
                    processingStatus = "completed",
                    tags = listOf(finalCategory.lowercase(), staged.sourceType),
                    extractedDates = parsed.importantDates
                )
            )

            if (saveDocRes.isFailure) {
                _captureState.value = CaptureProcessingState.Error(
                    saveDocRes.exceptionOrNull()?.localizedMessage ?: "Failed to save document to Vault."
                )
                return@launch
            }

            val savedDocId = saveDocRes.getOrThrow()
            val suggestionModels = parsed.possibleActions.map { act ->
                ActionSuggestion(
                    documentId = savedDocId,
                    documentTitle = finalTitle,
                    title = act.title,
                    description = act.description,
                    actionType = act.actionType,
                    proposedDateLabel = act.proposedDateLabel,
                    proposedDueAtMillis = DateTimeUtils.parseFlexibleDateMillis(act.proposedDateLabel, tz),
                    priority = act.priority,
                    confidence = act.confidence,
                    status = "pending"
                )
            }
            if (suggestionModels.isNotEmpty()) {
                repo.createSuggestions(suggestionModels)
            }

            val notifyProcessing = (profileState.value as? UiState.Success)?.data?.notifyProcessing ?: true
            if (notifyProcessing) {
                repo.addNotification(
                    title = "Document processed: $finalTitle",
                    body = "${parsed.importantDates.size} date(s) and ${suggestionModels.size} suggested action(s) await your approval.",
                    kind = "processing",
                    relatedId = savedDocId
                )
                NotificationHelper.postLocalNotification(
                    context = context,
                    id = NotificationHelper.stableNotificationId(savedDocId),
                    title = "ORIVELLE: $finalTitle ready",
                    body = "Review summary & ${suggestionModels.size} suggested action(s).",
                    targetRoute = NotificationHelper.ROUTE_PLANNER
                )
            }

            _captureState.value = CaptureProcessingState.ReviewReady(savedDocId, parsed)
        }
    }

    // --- VAULT ACTIONS ---
    fun toggleDocumentFavorite(doc: LifeDocument) {
        viewModelScope.launch {
            repo.updateDocument(docId = doc.id, favorite = !doc.favorite)
        }
    }

    fun toggleDocumentArchive(doc: LifeDocument) {
        viewModelScope.launch {
            val res = repo.updateDocument(docId = doc.id, archived = !doc.archived)
            if (res.isSuccess) {
                _snackbarMessage.value = if (!doc.archived) "Moved to Archive" else "Restored from Archive"
            }
        }
    }

    fun updateDocumentDetails(
        docId: String,
        title: String,
        category: String,
        summary: String,
        tags: List<String>
    ) {
        viewModelScope.launch {
            val res = repo.updateDocument(
                docId = docId,
                title = title,
                category = category,
                aiSummary = summary,
                tags = tags
            )
            if (res.isSuccess) {
                _snackbarMessage.value = "Document details updated"
            } else {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update document"
            }
        }
    }

    fun deleteDocument(doc: LifeDocument) {
        viewModelScope.launch {
            val res = repo.deleteDocument(doc.id, doc.fileSizeBytes)
            if (res.isSuccess) _snackbarMessage.value = "Document deleted"
        }
    }

    // --- SUGGESTIONS APPROVAL (HUMAN-IN-THE-LOOP) ---
    fun approveSuggestion(
        context: Context,
        suggestion: ActionSuggestion,
        editedTitle: String,
        editedDescription: String,
        editedDateLabel: String,
        editedPriority: String
    ) {
        val tz = (profileState.value as? UiState.Success)?.data?.timeZone ?: localPrefs.value.timeZone
        val dueMillis = DateTimeUtils.parseFlexibleDateMillis(editedDateLabel, tz) ?: suggestion.proposedDueAtMillis
        viewModelScope.launch {
            val res = repo.approveSuggestion(
                suggestion = suggestion,
                editedTitle = editedTitle,
                editedDescription = editedDescription,
                editedDateLabel = editedDateLabel,
                editedDueAtMillis = dueMillis,
                editedPriority = editedPriority
            )
            if (res.isSuccess) {
                val remId = res.getOrNull()
                if (!remId.isNullOrBlank()) {
                    val notifyEnabled = (profileState.value as? UiState.Success)?.data?.notifyTaskReminders ?: true
                    if (notifyEnabled) {
                        NotificationHelper.scheduleReminder(
                            context = context,
                            reminderId = remId,
                            title = editedTitle.trim().ifBlank { suggestion.title },
                            body = editedDescription.ifBlank { "Approved ORIVELLE reminder" },
                            triggerAtMillis = dueMillis ?: (System.currentTimeMillis() + 86_400_000L)
                        )
                    }
                }
                _snackbarMessage.value = "Approved and added to Life Planner"
            } else {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Approval failed"
            }
        }
    }

    fun rejectSuggestion(suggestionId: String) {
        viewModelScope.launch {
            val res = repo.updateSuggestionStatus(suggestionId, "rejected")
            if (res.isSuccess) _snackbarMessage.value = "Suggestion dismissed"
        }
    }

    fun saveSuggestionForLater(suggestionId: String) {
        viewModelScope.launch {
            val res = repo.updateSuggestionStatus(suggestionId, "saved")
            if (res.isSuccess) _snackbarMessage.value = "Saved for later"
        }
    }

    // --- TASKS & PLANNER ---
    fun createTask(
        title: String,
        description: String,
        category: String,
        priority: String,
        dueDateMillis: Long?,
        dueDateLabel: String,
        recurrence: String,
        checklist: List<String>
    ) {
        viewModelScope.launch {
            val res = repo.saveTask(
                LifeTask(
                    title = title,
                    description = description,
                    category = category,
                    priority = priority,
                    status = "pending",
                    dueDateMillis = dueDateMillis,
                    dueDateLabel = dueDateLabel,
                    recurrence = recurrence,
                    checklist = checklist
                )
            )
            if (res.isSuccess) _snackbarMessage.value = "Task created"
            else _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to create task"
        }
    }

    fun updateTaskStatus(task: LifeTask, newStatus: String) {
        viewModelScope.launch {
            repo.updateTask(taskId = task.id, status = newStatus)
        }
    }

    fun toggleTaskChecklistItem(task: LifeTask, index: Int) {
        val updated = task.checklist.mapIndexed { idx, entry ->
            if (idx == index) {
                if (entry.startsWith("1|")) "0|" + entry.removePrefix("1|")
                else "1|" + entry.removePrefix("0|")
            } else entry
        }
        viewModelScope.launch {
            repo.updateTask(taskId = task.id, checklist = updated)
        }
    }

    fun addChecklistItem(task: LifeTask, label: String) {
        val clean = label.trim()
        if (clean.isBlank() || task.checklist.size >= 20) return
        val updated = task.checklist + "0|$clean"
        viewModelScope.launch {
            repo.updateTask(taskId = task.id, checklist = updated)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            val res = repo.deleteTask(taskId)
            if (res.isSuccess) _snackbarMessage.value = "Task deleted"
        }
    }

    // --- REMINDERS ---
    fun createReminder(
        context: Context,
        title: String,
        message: String,
        triggerAtMillis: Long,
        category: String
    ) {
        val tz = (profileState.value as? UiState.Success)?.data?.timeZone ?: localPrefs.value.timeZone
        val label = DateTimeUtils.formatDateTime(triggerAtMillis, tz)
        val notifyEnabled = (profileState.value as? UiState.Success)?.data?.notifyTaskReminders ?: true
        viewModelScope.launch {
            val res = repo.saveReminder(
                LifeReminder(
                    title = title,
                    message = message,
                    triggerAtMillis = triggerAtMillis,
                    triggerDateLabel = label,
                    category = category,
                    delivered = false,
                    enabled = true
                )
            )
            if (res.isSuccess) {
                val reminderId = res.getOrThrow()
                repo.addNotification(
                    title = "Reminder scheduled: $title",
                    body = "Scheduled for $label",
                    kind = "reminder",
                    relatedId = reminderId
                )
                if (notifyEnabled) {
                    NotificationHelper.scheduleReminder(
                        context = context,
                        reminderId = reminderId,
                        title = title,
                        body = message.ifBlank { "Scheduled for $label" },
                        triggerAtMillis = triggerAtMillis
                    )
                }
                _snackbarMessage.value = "Reminder scheduled for $label"
            } else {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to set reminder"
            }
        }
    }

    fun updateReminder(
        context: Context,
        reminderId: String,
        title: String,
        message: String,
        triggerAtMillis: Long,
        category: String
    ) {
        val tz = (profileState.value as? UiState.Success)?.data?.timeZone ?: localPrefs.value.timeZone
        val label = DateTimeUtils.formatDateTime(triggerAtMillis, tz)
        val notifyEnabled = (profileState.value as? UiState.Success)?.data?.notifyTaskReminders ?: true
        viewModelScope.launch {
            val res = repo.updateReminder(
                reminderId = reminderId,
                title = title,
                message = message,
                triggerAtMillis = triggerAtMillis,
                triggerDateLabel = label,
                category = category
            )
            if (res.isSuccess) {
                if (notifyEnabled) {
                    NotificationHelper.scheduleReminder(
                        context = context,
                        reminderId = reminderId,
                        title = title,
                        body = message.ifBlank { "Scheduled for $label" },
                        triggerAtMillis = triggerAtMillis,
                        forceReschedule = true
                    )
                } else {
                    NotificationHelper.cancelReminder(context, reminderId)
                }
                _snackbarMessage.value = "Reminder updated for $label"
            } else {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update reminder"
            }
        }
    }

    fun reconcileDeviceReminders(context: Context) {
        val rems = (remindersState.value as? UiState.Success)?.data ?: return
        val notifyEnabled = (profileState.value as? UiState.Success)?.data?.notifyTaskReminders ?: true
        NotificationHelper.reconcileReminders(context, rems, notifyEnabled)
    }

    fun toggleReminder(context: Context, reminder: LifeReminder) {
        val nextEnabled = !reminder.enabled
        viewModelScope.launch {
            val res = repo.toggleReminder(reminder.id, nextEnabled)
            if (res.isSuccess) {
                if (nextEnabled) {
                    NotificationHelper.scheduleReminder(
                        context = context,
                        reminderId = reminder.id,
                        title = reminder.title,
                        body = reminder.message.ifBlank { "Scheduled for ${reminder.triggerDateLabel}" },
                        triggerAtMillis = reminder.triggerAtMillis,
                        forceReschedule = true
                    )
                } else {
                    NotificationHelper.cancelReminder(context, reminder.id)
                }
            }
        }
    }

    fun deleteReminder(context: Context, reminderId: String) {
        viewModelScope.launch {
            NotificationHelper.cancelReminder(context, reminderId)
            repo.deleteReminder(reminderId)
        }
    }

    // --- NOTES ---
    fun saveNote(noteId: String, title: String, content: String, category: String, pinned: Boolean) {
        viewModelScope.launch {
            val res = repo.saveNote(
                LifeNote(
                    id = noteId,
                    title = title,
                    content = content,
                    category = category,
                    pinned = pinned
                )
            )
            if (res.isSuccess) _snackbarMessage.value = "Note saved"
            else _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save note"
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val res = repo.deleteNote(noteId)
            if (res.isSuccess) _snackbarMessage.value = "Note deleted"
        }
    }

    // --- AI ASSISTANT ---
    fun selectConversation(conversationId: String?) {
        _chatState.value = _chatState.value.copy(activeConversationId = conversationId, error = null)
    }

    fun startNewConversation() {
        _chatState.value = ChatUiState(activeConversationId = null)
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            val res = repo.deleteConversation(conversationId)
            if (res.isSuccess && _chatState.value.activeConversationId == conversationId) {
                _chatState.value = ChatUiState()
            }
        }
    }

    fun sendAssistantMessage(query: String, isOnline: Boolean = true) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank() || _chatState.value.isStreaming) return
        if (!isOnline) {
            _chatState.value = _chatState.value.copy(
                error = "You are offline. ORIVELLE Assistant requires an internet connection to answer from your Vault."
            )
            return
        }

        val docs = (documentsState.value as? UiState.Success)?.data.orEmpty()
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val reminders = (remindersState.value as? UiState.Success)?.data.orEmpty()
        val notes = (notesState.value as? UiState.Success)?.data.orEmpty()
        val existingMsgs = (activeMessagesState.value as? UiState.Success)?.data.orEmpty()
        val langCode = (profileState.value as? UiState.Success)?.data?.language ?: localPrefs.value.language

        viewModelScope.launch {
            _chatState.value = _chatState.value.copy(isStreaming = true, streamingText = "", error = null)

            var convId = _chatState.value.activeConversationId
            if (convId.isNullOrBlank()) {
                val created = repo.createConversation(
                    title = cleanQuery.take(50),
                    firstPreview = cleanQuery
                )
                if (created.isFailure) {
                    _chatState.value = _chatState.value.copy(
                        isStreaming = false,
                        error = created.exceptionOrNull()?.localizedMessage ?: "Could not start conversation"
                    )
                    return@launch
                }
                convId = created.getOrThrow()
                _chatState.value = _chatState.value.copy(activeConversationId = convId)
            }

            repo.appendMessage(convId, "user", cleanQuery)

            val historyPairs = existingMsgs.map { it.role to it.text }
            val aiReply = aiService.streamAssistantReply(
                userQuery = cleanQuery,
                historyPairs = historyPairs,
                documents = docs,
                tasks = tasks,
                reminders = reminders,
                notes = notes,
                preferredLanguageCode = langCode,
                onToken = { partial ->
                    _chatState.value = _chatState.value.copy(streamingText = partial)
                }
            )

            if (aiReply.isSuccess) {
                val (replyText, sources) = aiReply.getOrThrow()
                repo.appendMessage(convId, "assistant", replyText, sources)
                _chatState.value = _chatState.value.copy(isStreaming = false, streamingText = "")
            } else {
                _chatState.value = _chatState.value.copy(
                    isStreaming = false,
                    streamingText = "",
                    error = aiReply.exceptionOrNull()?.localizedMessage ?: "Assistant failed to respond."
                )
            }
        }
    }

    // --- PERSONAL SEARCH ---
    fun runPersonalSearch(query: String, categoryFilter: String): List<SearchHit> {
        return filterSearchHits(
            query = query,
            categoryFilter = categoryFilter,
            documents = (documentsState.value as? UiState.Success)?.data.orEmpty(),
            tasks = (tasksState.value as? UiState.Success)?.data.orEmpty(),
            notes = (notesState.value as? UiState.Success)?.data.orEmpty(),
            reminders = (remindersState.value as? UiState.Success)?.data.orEmpty()
        )
    }

    // --- NOTIFICATIONS ---
    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { repo.markNotificationRead(notificationId) }
    }

    fun markAllNotificationsRead(notifications: List<AppNotification>) {
        val unreadIds = notifications.filter { !it.read && it.id.isNotBlank() }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            val res = repo.markAllNotificationsRead(unreadIds)
            if (res.isSuccess) _snackbarMessage.value = "All notifications marked read"
        }
    }

    // --- LIFE CIRCLES ---
    fun selectCircle(circleId: String?) {
        _selectedCircleId.value = circleId
    }

    fun createCircle(name: String, description: String) {
        val ownerName = (profileState.value as? UiState.Success)?.data?.displayName ?: userDisplayName
        viewModelScope.launch {
            val res = repo.createCircle(name, description, ownerName)
            if (res.isSuccess) {
                _selectedCircleId.value = res.getOrThrow()
                _snackbarMessage.value = "Circle created"
            } else {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to create circle"
            }
        }
    }

    fun addMemberToCircle(circle: LifeCircle, memberUid: String, memberLabel: String) {
        viewModelScope.launch {
            val res = repo.addCircleMemberLabel(circle, memberUid, memberLabel)
            if (res.isSuccess) _snackbarMessage.value = "Member added to ${circle.name}"
            else _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to add member"
        }
    }

    fun revokeCircleMember(circle: LifeCircle, index: Int) {
        viewModelScope.launch {
            val res = repo.revokeCircleMember(circle, index)
            if (res.isSuccess) _snackbarMessage.value = "Member access revoked"
            else _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Could not revoke member"
        }
    }

    fun leaveCircle(circle: LifeCircle) {
        viewModelScope.launch {
            val res = repo.leaveCircle(circle)
            if (res.isSuccess) {
                _selectedCircleId.value = null
                _snackbarMessage.value = "Left ${circle.name}"
            } else {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to leave circle"
            }
        }
    }

    fun addCircleItem(circle: LifeCircle, title: String, assignedTo: String) {
        viewModelScope.launch {
            val res = repo.addCircleItem(circle, title, assignedTo)
            if (res.isSuccess) _snackbarMessage.value = "Shared task added"
        }
    }

    fun toggleCircleItem(circleId: String, item: CircleItem) {
        viewModelScope.launch {
            repo.toggleCircleItem(circleId, item.id, !item.completed)
        }
    }

    // --- EXPORT & ACCOUNT DELETION ---
    fun exportDataJson() {
        viewModelScope.launch {
            val res = repo.exportAllUserDataJson()
            if (res.isSuccess) {
                _exportedJson.value = res.getOrThrow()
            } else {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Export failed"
            }
        }
    }

    fun deleteAccount(context: Context, onDeleted: () -> Unit) {
        if (_deleteAccountState.value is DeleteAccountUiState.Deleting) return
        viewModelScope.launch {
            _deleteAccountState.value = DeleteAccountUiState.Deleting
            when (val outcome = repo.deleteAccountAndData(context)) {
                is AccountDeletionOutcome.Success -> {
                    _deleteAccountState.value = DeleteAccountUiState.Idle
                    onDeleted()
                }
                is AccountDeletionOutcome.RequiresRecentLogin -> {
                    _deleteAccountState.value = DeleteAccountUiState.RequiresReauth
                }
                is AccountDeletionOutcome.Failure -> {
                    _deleteAccountState.value = DeleteAccountUiState.Error(outcome.message)
                }
            }
        }
    }

    fun reauthenticateAndDeleteAccount(
        context: Context,
        credentialManager: CredentialManager,
        onDeleted: () -> Unit
    ) {
        if (_deleteAccountState.value is DeleteAccountUiState.Deleting) return
        viewModelScope.launch {
            _deleteAccountState.value = DeleteAccountUiState.Deleting
            when (val reauth = reauthenticateWithGoogle(context, credentialManager)) {
                is ReauthResult.Success -> {
                    when (val outcome = repo.deleteAccountAndData(context)) {
                        is AccountDeletionOutcome.Success -> {
                            _deleteAccountState.value = DeleteAccountUiState.Idle
                            onDeleted()
                        }
                        is AccountDeletionOutcome.RequiresRecentLogin -> {
                            _deleteAccountState.value = DeleteAccountUiState.RequiresReauth
                        }
                        is AccountDeletionOutcome.Failure -> {
                            _deleteAccountState.value = DeleteAccountUiState.Error(outcome.message)
                        }
                    }
                }
                is ReauthResult.Cancelled -> {
                    _deleteAccountState.value = DeleteAccountUiState.RequiresReauth
                }
                is ReauthResult.Error -> {
                    _deleteAccountState.value = DeleteAccountUiState.Error(reauth.message)
                }
            }
        }
    }
}

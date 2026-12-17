package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExtractedFilePayload
import com.example.core.PdfAndFileExtractor
import com.example.data.model.ActionSuggestion
import com.example.data.model.OrivelleCategories
import com.example.ui.components.OrivelleCard
import com.example.ui.components.OrivelleEmptyState
import com.example.ui.components.OrivellePillBadge
import com.example.ui.components.OrivelleSubpageTopBar
import com.example.ui.components.PriorityDot
import com.example.ui.viewmodel.CaptureProcessingState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaptureAndProcessingScreen(
    captureState: CaptureProcessingState,
    suggestions: List<ActionSuggestion>,
    onFileExtracted: (ExtractedFilePayload, String) -> Unit,
    onStageManual: (title: String, text: String, url: String, sourceType: String) -> Unit,
    onProcessWithAi: (title: String, category: String) -> Unit,
    onResetCapture: () -> Unit,
    onApproveSuggestion: (ActionSuggestion, String, String, String, String) -> Unit,
    onRejectSuggestion: (String) -> Unit,
    onSaveSuggestionForLater: (String) -> Unit,
    onOpenDocument: (String) -> Unit,
    onShowError: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val res = PdfAndFileExtractor.readUriMetadataAndExtract(context, uri)
            if (res.isSuccess) onFileExtracted(res.getOrThrow(), uri.toString())
            else onShowError(res.exceptionOrNull()?.localizedMessage ?: "Unsupported file")
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val res = PdfAndFileExtractor.readUriMetadataAndExtract(context, uri, forceSourceType = "image")
            if (res.isSuccess) onFileExtracted(res.getOrThrow(), uri.toString())
            else onShowError(res.exceptionOrNull()?.localizedMessage ?: "Could not load photo")
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriStr = pendingCameraUriString
        pendingCameraUriString = null
        val uri = uriStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (success && uri != null) {
            val res = PdfAndFileExtractor.readUriMetadataAndExtract(context, uri, forceSourceType = "camera")
            if (res.isSuccess) onFileExtracted(res.getOrThrow(), uri.toString())
            else onShowError(res.exceptionOrNull()?.localizedMessage ?: "Camera capture failed")
        }
    }

    Scaffold(
        topBar = {
            OrivelleSubpageTopBar(
                title = when (captureState) {
                    is CaptureProcessingState.Idle -> "Universal Capture"
                    is CaptureProcessingState.Staged -> "Upload Preview"
                    is CaptureProcessingState.Processing -> "Processing..."
                    is CaptureProcessingState.ReviewReady -> "Review & Approve"
                    is CaptureProcessingState.Error -> "Capture Issue"
                },
                onBack = onBack
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (captureState) {
                is CaptureProcessingState.Idle -> {
                    item {
                        Text(
                            text = "Capture once. Understand clearly.",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Upload a college notice, bill, receipt, photo, link, or pasted text. ORIVELLE extracts dates and proposes actions for your approval.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CaptureTile(
                                icon = Icons.Filled.PictureAsPdf,
                                title = "PDF / Text",
                                subtitle = "Notices, bills",
                                onClick = {
                                    filePicker.launch(arrayOf("application/pdf", "text/plain", "image/*"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("capture_pdf_button")
                            )
                            CaptureTile(
                                icon = Icons.Filled.PhotoLibrary,
                                title = "Photo / Shot",
                                subtitle = "Screenshots",
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("capture_photo_button")
                            )
                            CaptureTile(
                                icon = Icons.Filled.CameraAlt,
                                title = "Camera",
                                subtitle = "Scan paper",
                                onClick = {
                                    val uri = PdfAndFileExtractor.createCameraCaptureUri(context)
                                    pendingCameraUriString = uri.toString()
                                    cameraLauncher.launch(uri)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("capture_camera_button")
                            )
                        }
                    }

                    item {
                        var manualTitle by rememberSaveable { mutableStateOf("") }
                        var manualText by rememberSaveable { mutableStateOf("") }
                        var manualUrl by rememberSaveable { mutableStateOf("") }

                        OrivelleCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.TextFields, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Paste Text, Announcement, or URL", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = manualTitle,
                                onValueChange = { manualTitle = it },
                                label = { Text("Title (optional)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("capture_manual_title")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = manualText,
                                onValueChange = { manualText = it },
                                label = { Text("Paste announcement, SMS, email, or notes") },
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("capture_manual_text")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = manualUrl,
                                onValueChange = { manualUrl = it },
                                label = { Text("Reference URL (optional)") },
                                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    val type = if (manualUrl.isNotBlank() && manualText.isBlank()) "url" else "text"
                                    onStageManual(manualTitle, manualText, manualUrl, type)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("capture_stage_manual_button")
                            ) {
                                Text("Preview Capture")
                            }
                        }
                    }
                }

                is CaptureProcessingState.Staged -> {
                    item {
                        var title by rememberSaveable(captureState.title) { mutableStateOf(captureState.title) }
                        var selectedCategory by rememberSaveable { mutableStateOf("Auto") }

                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (captureState.duplicateWarning != null) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(captureState.duplicateWarning, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }

                            if (captureState.bitmaps.isNotEmpty()) {
                                OrivelleCard {
                                    Text("Document Preview (${captureState.bitmaps.size} page/image)", style = MaterialTheme.typography.labelMedium)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Image(
                                        bitmap = captureState.bitmaps.first().asImageBitmap(),
                                        contentDescription = "Uploaded document preview",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(220.dp)
                                            .clip(MaterialTheme.shapes.small),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }

                            OrivelleCard {
                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = { Text("Document Title") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Category", style = MaterialTheme.typography.labelMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    (listOf("Auto") + OrivelleCategories.defaultCategories).forEach { cat ->
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { selectedCategory = cat },
                                            label = { Text(cat) }
                                        )
                                    }
                                }
                                if (captureState.rawText.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = captureState.rawText.take(300),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onResetCapture,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Discard")
                                }
                                Button(
                                    onClick = { onProcessWithAi(title, selectedCategory) },
                                    modifier = Modifier
                                        .weight(2f)
                                        .testTag("capture_analyze_ai_button")
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Analyze with AI")
                                }
                            }
                        }
                    }
                }

                is CaptureProcessingState.Processing -> {
                    item {
                        OrivelleCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(captureState.stepLabel, style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(14.dp))
                                LinearProgressIndicator(
                                    progress = { captureState.progress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                is CaptureProcessingState.ReviewReady -> {
                    val res = captureState.result
                    val docSuggestions = suggestions.filter { it.documentId == captureState.savedDocumentId }

                    item {
                        OrivelleCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OrivellePillBadge(text = "AI SUMMARY • ${(res.confidence * 100).toInt()}% CONFIDENCE")
                                OrivellePillBadge(text = res.category)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(res.documentTitle, style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(res.summary, style = MaterialTheme.typography.bodyMedium)
                            if (res.verificationNote.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Please verify: ${res.verificationNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(onClick = { onOpenDocument(captureState.savedDocumentId) }) {
                                Text("View Full Source Document in Vault")
                            }
                        }
                    }

                    if (res.importantDates.isNotEmpty()) {
                        item {
                            OrivelleCard {
                                Text("Extracted Dates & Deadlines (Facts)", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    res.importantDates.forEach { d ->
                                        OrivellePillBadge(text = d)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Suggested Actions (Awaiting Your Approval)",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (docSuggestions.isEmpty()) {
                        item {
                            OrivelleCard {
                                Text(
                                    text = "No action items detected, or all actions have been processed.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(docSuggestions, key = { it.id }) { sug ->
                            SuggestionApprovalCard(
                                suggestion = sug,
                                onApprove = onApproveSuggestion,
                                onReject = { onRejectSuggestion(sug.id) },
                                onSaveForLater = { onSaveSuggestionForLater(sug.id) }
                            )
                        }
                    }

                    item {
                        Button(
                            onClick = onResetCapture,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Capture Another Item")
                        }
                    }
                }

                is CaptureProcessingState.Error -> {
                    item {
                        OrivelleCard {
                            Text("Could not process capture", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(captureState.message, style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onResetCapture) {
                                Text("Try Again")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptureTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OrivelleCard(onClick = onClick, modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ActionsDashboardScreen(
    suggestions: List<ActionSuggestion>,
    onApprove: (ActionSuggestion, String, String, String, String) -> Unit,
    onReject: (String) -> Unit,
    onSaveForLater: (String) -> Unit,
    onOpenDocument: (String) -> Unit,
    onBack: () -> Unit
) {
    val active = suggestions.filter { it.status == "pending" || it.status == "saved" }
    val history = suggestions.filter { it.status == "approved" || it.status == "rejected" }

    Scaffold(
        topBar = { OrivelleSubpageTopBar(title = "Life Actions", onBack = onBack) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "ORIVELLE never creates tasks or reminders automatically. Review, edit, or approve suggested actions below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (active.isEmpty()) {
                item {
                    OrivelleCard {
                        OrivelleEmptyState(
                            icon = Icons.Filled.AutoAwesome,
                            title = "No pending actions",
                            subtitle = "Upload a notice, bill, or note in Capture to generate smart action suggestions."
                        )
                    }
                }
            } else {
                items(active, key = { it.id }) { sug ->
                    SuggestionApprovalCard(
                        suggestion = sug,
                        onApprove = onApprove,
                        onReject = { onReject(sug.id) },
                        onSaveForLater = { onSaveForLater(sug.id) },
                        onSourceClick = if (sug.documentId.isNotBlank()) ({ onOpenDocument(sug.documentId) }) else null
                    )
                }
            }

            if (history.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Reviewed History", style = MaterialTheme.typography.titleMedium)
                }
                items(history.take(10), key = { it.id }) { sug ->
                    OrivelleCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sug.title, style = MaterialTheme.typography.titleSmall)
                                Text("From: ${sug.documentTitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OrivellePillBadge(text = sug.status.replaceFirstChar { it.uppercase() })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SuggestionApprovalCard(
    suggestion: ActionSuggestion,
    onApprove: (ActionSuggestion, String, String, String, String) -> Unit,
    onReject: () -> Unit,
    onSaveForLater: () -> Unit,
    onSourceClick: (() -> Unit)? = null
) {
    var showEditDialog by remember { mutableStateOf(false) }

    OrivelleCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrivellePillBadge(text = "${suggestion.actionType.replace("_", " ").uppercase()} • ${(suggestion.confidence * 100).toInt()}%")
            PriorityDot(suggestion.priority)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(suggestion.title, style = MaterialTheme.typography.titleMedium)
        if (suggestion.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = suggestion.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (suggestion.proposedDateLabel.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Event, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(suggestion.proposedDateLabel, style = MaterialTheme.typography.labelSmall)
                }
            }
            if (suggestion.documentTitle.isNotBlank()) {
                Text(
                    text = "Source: ${suggestion.documentTitle}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (onSourceClick != null) {
            TextButton(onClick = onSourceClick, contentPadding = PaddingValues(0.dp)) {
                Text("Open Source Document")
            }
        }

        if (suggestion.status == "pending" || suggestion.status == "saved") {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onApprove(
                            suggestion,
                            suggestion.title,
                            suggestion.description,
                            suggestion.proposedDateLabel,
                            suggestion.priority
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Approve")
                }
                OutlinedButton(onClick = { showEditDialog = true }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit suggestion", modifier = Modifier.size(16.dp))
                }
                if (suggestion.status == "pending") {
                    OutlinedButton(onClick = onSaveForLater) {
                        Icon(Icons.Filled.Bookmark, contentDescription = "Save for later", modifier = Modifier.size(16.dp))
                    }
                }
                OutlinedButton(onClick = onReject) {
                    Icon(Icons.Filled.Close, contentDescription = "Reject suggestion", modifier = Modifier.size(16.dp))
                }
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            OrivellePillBadge(text = suggestion.status.uppercase())
        }
    }

    if (showEditDialog) {
        var title by remember { mutableStateOf(suggestion.title) }
        var desc by remember { mutableStateOf(suggestion.description) }
        var dateLabel by remember { mutableStateOf(suggestion.proposedDateLabel) }
        var priority by remember { mutableStateOf(suggestion.priority) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit & Approve Action") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                    OutlinedTextField(value = dateLabel, onValueChange = { dateLabel = it }, label = { Text("Date (e.g. 25 Dec 2026)") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("low", "medium", "high", "urgent").forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onApprove(suggestion, title, desc, dateLabel, priority)
                    showEditDialog = false
                }) {
                    Text("Approve")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }
}

package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DateTimeUtils
import com.example.data.model.LifeDocument
import com.example.data.model.OrivelleCategories
import com.example.ui.components.OrivelleCard
import com.example.ui.components.OrivellePillBadge
import com.example.ui.components.OrivelleSubpageTopBar

@Composable
fun VaultHomeScreen(
    documents: List<LifeDocument>,
    timeZoneId: String,
    onOpenCapture: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onToggleFavorite: (LifeDocument) -> Unit,
    onToggleArchive: (LifeDocument) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=All, 1=Favorites, 2=Archived
    var selectedCategory by remember { mutableStateOf("All") }

    val allCategories = remember(documents) {
        (listOf("All") + OrivelleCategories.defaultCategories + documents.map { it.category })
            .distinct()
    }

    val filteredDocs = remember(documents, searchQuery, selectedTab, selectedCategory) {
        documents.filter { doc ->
            val tabMatches = when (selectedTab) {
                1 -> doc.favorite && !doc.archived
                2 -> doc.archived
                else -> !doc.archived
            }
            val catMatches = selectedCategory == "All" || doc.category.equals(selectedCategory, ignoreCase = true)
            val q = searchQuery.trim().lowercase()
            val queryMatches = q.isBlank() ||
                doc.title.lowercase().contains(q) ||
                doc.aiSummary.lowercase().contains(q) ||
                doc.rawText.lowercase().contains(q) ||
                doc.tags.any { it.lowercase().contains(q) }
            tabMatches && catMatches && queryMatches
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenCapture,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("vault_fab_capture")
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_capture))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Life Vault", style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Private document library with AI summaries and extracted facts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search documents, tags, or excerpts") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_search_input")
                )
            }

            item {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Library") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Favorites") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Archived") })
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(allCategories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            if (filteredDocs.isEmpty()) {
                item {
                    OrivelleCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_vault_empty_1797516510044),
                                contentDescription = stringResource(R.string.cd_vault_empty),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(MaterialTheme.shapes.small),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text("No matching documents", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap + to capture a PDF, photo, link, or text note.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onOpenCapture) {
                                Text("Capture Document")
                            }
                        }
                    }
                }
            } else {
                items(filteredDocs, key = { it.id }) { doc ->
                    OrivelleCard(onClick = { onOpenDocument(doc.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onToggleFavorite(doc) }) {
                                    Icon(
                                        imageVector = if (doc.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = "Toggle favorite",
                                        tint = if (doc.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onToggleArchive(doc) }) {
                                    Icon(
                                        imageVector = if (doc.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                        contentDescription = if (doc.archived) "Restore" else "Archive",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (doc.aiSummary.isNotBlank()) {
                            Text(
                                text = doc.aiSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OrivellePillBadge(text = doc.category)
                            OrivellePillBadge(text = doc.sourceType.uppercase())
                            val millis = doc.createdAt?.toDate()?.time
                            if (millis != null) {
                                Text(
                                    text = DateTimeUtils.formatDateOnly(millis, timeZoneId),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentDetailScreen(
    document: LifeDocument?,
    timeZoneId: String,
    onToggleFavorite: (LifeDocument) -> Unit,
    onToggleArchive: (LifeDocument) -> Unit,
    onEditDocument: (docId: String, title: String, category: String, summary: String, tags: List<String>) -> Unit,
    onExportMessage: (String) -> Unit,
    onDelete: (LifeDocument) -> Unit,
    onAskAiAboutDoc: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null && document != null) {
            runCatching {
                val content = buildString {
                    appendLine("ORIVELLE Life Vault Document")
                    appendLine("Title: ${document.title}")
                    appendLine("Category: ${document.category}")
                    appendLine("Source Type: ${document.sourceType.uppercase()}")
                    if (document.sourceUrl.isNotBlank()) appendLine("Source URL: ${document.sourceUrl}")
                    if (document.tags.isNotEmpty()) appendLine("Tags: ${document.tags.joinToString(", ")}")
                    appendLine()
                    if (document.aiSummary.isNotBlank()) {
                        appendLine("=== AI Summary ===")
                        appendLine(document.aiSummary)
                        appendLine()
                    }
                    if (document.extractedDates.isNotEmpty()) {
                        appendLine("=== Extracted Dates ===")
                        document.extractedDates.forEach { appendLine("- $it") }
                        appendLine()
                    }
                    if (document.rawText.isNotBlank()) {
                        appendLine("=== Extracted Content ===")
                        appendLine(document.rawText)
                    }
                }
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open destination file")
            }.onSuccess {
                onExportMessage("Document saved to device storage")
            }.onFailure { err ->
                onExportMessage(err.localizedMessage ?: "Failed to save document")
            }
        }
    }

    Scaffold(
        topBar = {
            OrivelleSubpageTopBar(
                title = document?.title ?: "Document Detail",
                onBack = onBack,
                actions = {
                    if (document != null) {
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("doc_edit_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit document details")
                        }
                        IconButton(
                            onClick = {
                                val safeName = document.title
                                    .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                    .take(48)
                                    .ifBlank { "orivelle_document" }
                                exportLauncher.launch("$safeName.txt")
                            },
                            modifier = Modifier.testTag("doc_export_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Save document copy")
                        }
                        IconButton(onClick = { onToggleFavorite(document) }) {
                            Icon(
                                imageVector = if (document.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "Toggle favorite"
                            )
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete document")
                        }
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        if (document == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Document not found", style = MaterialTheme.typography.titleMedium)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                OrivelleCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OrivellePillBadge(text = document.category)
                        OrivellePillBadge(text = document.sourceType.uppercase())
                        OrivellePillBadge(text = DateTimeUtils.formatBytes(document.fileSizeBytes))
                        if (document.detectedLanguage.isNotBlank()) {
                            OrivellePillBadge(text = "Lang: ${document.detectedLanguage}")
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(document.title, style = MaterialTheme.typography.headlineSmall)
                    val millis = document.createdAt?.toDate()?.time
                    if (millis != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Captured ${DateTimeUtils.formatDateTime(millis, timeZoneId)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (document.tags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            document.tags.forEach { tag -> OrivellePillBadge(text = "#$tag") }
                        }
                    }
                    if (document.sourceUrl.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Source URL: ${document.sourceUrl}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (document.aiSummary.isNotBlank()) {
                item {
                    OrivelleCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("AI-Generated Summary", style = MaterialTheme.typography.titleMedium)
                            OrivellePillBadge(text = "${(document.aiConfidence * 100).toInt()}% confidence")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(document.aiSummary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (document.extractedDates.isNotEmpty()) {
                item {
                    OrivelleCard {
                        Text("Extracted Dates & Deadlines (Source Facts)", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            document.extractedDates.forEach { d -> OrivellePillBadge(text = d) }
                        }
                    }
                }
            }

            item {
                OrivelleCard {
                    Text("Source Content / Extracted Text", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = document.rawText.ifBlank { "No text preview available for this media item." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onToggleArchive(document) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (document.archived) "Restore" else "Archive")
                    }
                    Button(
                        onClick = { onAskAiAboutDoc("Summarize \"${document.title}\" and list any deadlines or action items.") },
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ask AI")
                    }
                }
            }
        }
    }

    if (showEditDialog && document != null) {
        var titleInput by remember(document) { mutableStateOf(document.title) }
        var categoryInput by remember(document) { mutableStateOf(document.category) }
        var tagsInput by remember(document) { mutableStateOf(document.tags.joinToString(", ")) }
        var summaryInput by remember(document) { mutableStateOf(document.aiSummary) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Document Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OrivelleCategories.defaultCategories.forEach { cat ->
                            FilterChip(
                                selected = categoryInput.equals(cat, ignoreCase = true),
                                onClick = { categoryInput = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = tagsInput,
                        onValueChange = { tagsInput = it },
                        label = { Text("Tags (comma separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = summaryInput,
                        onValueChange = { summaryInput = it },
                        label = { Text("Summary") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsedTags = tagsInput.split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                            .take(10)
                        onEditDocument(
                            document.id,
                            titleInput,
                            categoryInput.ifBlank { "Personal" },
                            summaryInput,
                            parsedTags
                        )
                        showEditDialog = false
                    },
                    enabled = titleInput.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm && document != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Document?") },
            text = { Text("This permanently removes \"${document.title}\" from your Life Vault.") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDelete(document)
                    onBack()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

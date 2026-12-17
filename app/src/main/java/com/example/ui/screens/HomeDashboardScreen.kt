package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DateTimeUtils
import com.example.core.LocalAppPreferences
import com.example.data.model.ActionSuggestion
import com.example.data.model.AppNotification
import com.example.data.model.LifeDocument
import com.example.data.model.LifeNote
import com.example.data.model.LifeReminder
import com.example.data.model.LifeTask
import com.example.data.model.UserProfile
import com.example.ui.components.OrivelleCard
import com.example.ui.components.OrivelleEmptyState
import com.example.ui.components.OrivellePillBadge
import com.example.ui.components.OrivelleSectionHeader
import com.example.ui.components.PriorityDot

@Composable
fun HomeDashboardScreen(
    profile: UserProfile?,
    localPrefs: LocalAppPreferences,
    documents: List<LifeDocument>,
    tasks: List<LifeTask>,
    reminders: List<LifeReminder>,
    notes: List<LifeNote>,
    suggestions: List<ActionSuggestion>,
    notifications: List<AppNotification>,
    onOpenCapture: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenActionsDashboard: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleTaskDone: (LifeTask) -> Unit,
    onOpenNotes: () -> Unit,
    onOpenNoteEditor: (String) -> Unit,
    onSaveDashboardLayout: (Boolean, Boolean, Boolean) -> Unit
) {
    val tz = profile?.timeZone ?: localPrefs.timeZone
    val displayName = profile?.displayName?.ifBlank { "there" } ?: "there"
    val firstName = displayName.substringBefore(" ")
    val unreadNotifs = notifications.count { !it.read }
    val pendingSuggestions = suggestions.filter { it.status == "pending" || it.status == "saved" }
    val activeTasks = tasks.filter { it.status == "pending" || it.status == "in_progress" }
    val upcomingDeadlines = activeTasks.filter { it.dueDateLabel.isNotBlank() }.take(4)
    val enabledReminders = reminders.filter { it.enabled }.take(3)
    val recentDocs = documents.filter { !it.archived }.take(4)

    var showCustomizeDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Header with Greeting, Date, Search, Notifications, Profile
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DateTimeUtils.formatTodayHeader(tz),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${DateTimeUtils.greetingForHour(tz)}, $firstName",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("home_search_button")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.cd_search))
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifs > 0) {
                                    Badge { Text("$unreadNotifs") }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = stringResource(R.string.cd_notifications))
                        }
                    }
                    IconButton(
                        onClick = { showCustomizeDialog = true },
                        modifier = Modifier.testTag("home_customize_button")
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = "Customize dashboard")
                    }
                    Surface(
                        onClick = onOpenProfile,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .size(48.dp)
                            .padding(6.dp)
                            .testTag("home_profile_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = firstName.trim().take(1).uppercase().ifBlank { "O" },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Personalized Hero Card: "Your day, organized."
        item {
            OrivelleCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OrivellePillBadge(text = "LIFE HOME")
                    Text(
                        text = "${activeTasks.size} open • ${recentDocs.size} docs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Your day, organized.",
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (pendingSuggestions.isNotEmpty()) {
                        "${pendingSuggestions.size} AI-proposed action(s) are waiting for your approval."
                    } else {
                        "Capture documents, notes, or links—ORIVELLE turns them into clear priorities you approve."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenCapture,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_quick_capture_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Quick Capture", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onOpenAssistant,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_ai_assistant_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ask ORIVELLE", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Pending Actions Banner (Approval-first)
        if (pendingSuggestions.isNotEmpty()) {
            item {
                OrivelleCard(
                    onClick = onOpenActionsDashboard,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pending Approvals (${pendingSuggestions.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Review AI-suggested tasks & deadlines before creating them.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OrivellePillBadge(text = "Review")
                    }
                }
            }
        }

        // Today's Priorities
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OrivelleSectionHeader(
                    title = "Today's Priorities",
                    actionLabel = "All Tasks",
                    onActionClick = { onOpenTask("all") }
                )
                if (activeTasks.isEmpty()) {
                    OrivelleCard {
                        OrivelleEmptyState(
                            icon = Icons.Filled.CheckCircle,
                            title = "All clear for today",
                            subtitle = "Capture a notice or add a task in Life Planner to see priorities here."
                        )
                    }
                } else {
                    activeTasks.take(4).forEach { task ->
                        OrivelleCard(onClick = { onOpenTask(task.id) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { onToggleTaskDone(task) }) {
                                    Icon(
                                        imageVector = if (task.status == "completed") Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                        contentDescription = "Toggle task completion",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PriorityDot(task.priority)
                                        if (task.dueDateLabel.isNotBlank()) {
                                            Text(
                                                text = task.dueDateLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                OrivellePillBadge(text = task.category)
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Deadlines & Reminders
        if (upcomingDeadlines.isNotEmpty() || enabledReminders.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OrivelleSectionHeader(title = "Deadlines & Reminders")
                    enabledReminders.forEach { rem ->
                        OrivelleCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Alarm,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rem.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        rem.triggerDateLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OrivellePillBadge(text = "Reminder")
                            }
                        }
                    }
                }
            }
        }

        // Weekly Activity Overview Chart (Custom Canvas)
        if (localPrefs.showWeeklyOverviewCard) {
            item {
                OrivelleCard {
                    Text(
                        text = "Weekly Activity Overview",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Documents captured, tasks active, and notes saved",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    WeeklyActivityCanvas(
                        docsCount = documents.size,
                        completedTasksCount = tasks.count { it.status == "completed" },
                        openTasksCount = activeTasks.size,
                        notesCount = notes.size,
                        approvedCount = suggestions.count { it.status == "approved" }
                    )
                }
            }
        }

        // Recent Vault Documents
        if (localPrefs.showRecentVaultCard) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OrivelleSectionHeader(
                        title = "Recently Captured",
                        actionLabel = "Capture",
                        onActionClick = onOpenCapture
                    )
                    if (recentDocs.isEmpty()) {
                        OrivelleCard {
                            Text(
                                text = "No documents captured yet. Upload a PDF, photo, or note to start building your Life Vault.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recentDocs, key = { it.id }) { doc ->
                                Surface(
                                    onClick = { onOpenDocument(doc.id) },
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.width(220.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Filled.Description,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            OrivellePillBadge(text = doc.category)
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = doc.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = doc.aiSummary.ifBlank { doc.rawText.ifBlank { "Captured item" } },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Notes
        if (localPrefs.showQuickNotesCard) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OrivelleSectionHeader(
                        title = "Quick Notes",
                        actionLabel = "All Notes",
                        onActionClick = onOpenNotes
                    )
                    OrivelleCard(onClick = { onOpenNoteEditor("new") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (notes.isEmpty()) "Write a quick note..." else "Latest: ${notes.first().title}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showCustomizeDialog) {
        var showNotes by remember { mutableStateOf(localPrefs.showQuickNotesCard) }
        var showWeekly by remember { mutableStateOf(localPrefs.showWeeklyOverviewCard) }
        var showRecent by remember { mutableStateOf(localPrefs.showRecentVaultCard) }

        AlertDialog(
            onDismissRequest = { showCustomizeDialog = false },
            title = { Text("Customize Life Home") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showWeekly = !showWeekly }
                    ) {
                        Checkbox(checked = showWeekly, onCheckedChange = { showWeekly = it })
                        Text("Weekly Activity Overview")
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRecent = !showRecent }
                    ) {
                        Checkbox(checked = showRecent, onCheckedChange = { showRecent = it })
                        Text("Recently Captured Vault Cards")
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showNotes = !showNotes }
                    ) {
                        Checkbox(checked = showNotes, onCheckedChange = { showNotes = it })
                        Text("Quick Notes Shortcut")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveDashboardLayout(showNotes, showWeekly, showRecent)
                    showCustomizeDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomizeDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun WeeklyActivityCanvas(
    docsCount: Int,
    completedTasksCount: Int,
    openTasksCount: Int,
    notesCount: Int,
    approvedCount: Int
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val labels = listOf("Docs", "Open", "Done", "Notes", "Approved")
    val values = listOf(docsCount, openTasksCount, completedTasksCount, notesCount, approvedCount)
    val maxVal = (values.maxOrNull() ?: 1).coerceAtLeast(1)

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
        ) {
            val count = values.size
            val slotWidth = size.width / count
            val barWidth = slotWidth * 0.42f
            values.forEachIndexed { idx, value ->
                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val barHeight = (value.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 1f) * size.height
                drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(left, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            labels.forEachIndexed { idx, lbl ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${values[idx]}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

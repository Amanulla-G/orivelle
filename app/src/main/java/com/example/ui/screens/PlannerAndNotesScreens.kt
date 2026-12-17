package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DateTimeUtils
import com.example.data.model.LifeNote
import com.example.data.model.LifeReminder
import com.example.data.model.LifeTask
import com.example.data.model.OrivelleCategories
import com.example.ui.components.OrivelleCard
import com.example.ui.components.OrivelleEmptyState
import com.example.ui.components.OrivellePillBadge
import com.example.ui.components.OrivelleSectionHeader
import com.example.ui.components.OrivelleSubpageTopBar
import com.example.ui.components.PriorityDot
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(
    tasks: List<LifeTask>,
    reminders: List<LifeReminder>,
    timeZoneId: String,
    onCreateTask: () -> Unit,
    onCreateReminder: () -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleTaskStatus: (LifeTask, String) -> Unit,
    onUpdateReminder: (reminderId: String, title: String, message: String, triggerAtMillis: Long, category: String) -> Unit = { _, _, _, _, _ -> },
    onToggleReminder: (LifeReminder) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onOpenNotes: () -> Unit
) {
    var viewTab by rememberSaveable { mutableIntStateOf(0) } // 0=List, 1=Calendar, 2=Reminders
    var statusFilter by rememberSaveable { mutableStateOf("Active") }
    var editingReminder by remember { mutableStateOf<LifeReminder?>(null) }

    val filteredTasks = remember(tasks, statusFilter) {
        when (statusFilter) {
            "Pending" -> tasks.filter { it.status == "pending" }
            "In Progress" -> tasks.filter { it.status == "in_progress" }
            "Completed" -> tasks.filter { it.status == "completed" }
            "Archived" -> tasks.filter { it.status == "archived" }
            else -> tasks.filter { it.status == "pending" || it.status == "in_progress" }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = if (viewTab == 2) onCreateReminder else onCreateTask,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("planner_fab_add")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create task or reminder")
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Life Planner", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "Tasks, deadlines, calendar, and reminders",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onOpenNotes) {
                        Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Notes")
                    }
                }
            }

            item {
                TabRow(selectedTabIndex = viewTab) {
                    Tab(selected = viewTab == 0, onClick = { viewTab = 0 }, text = { Text("Tasks") })
                    Tab(selected = viewTab == 1, onClick = { viewTab = 1 }, text = { Text("Calendar") })
                    Tab(selected = viewTab == 2, onClick = { viewTab = 2 }, text = { Text("Reminders") })
                }
            }

            when (viewTab) {
                0 -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Active", "Pending", "In Progress", "Completed", "Archived")) { st ->
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = { statusFilter = st },
                                    label = { Text(st) }
                                )
                            }
                        }
                    }

                    if (filteredTasks.isEmpty()) {
                        item {
                            OrivelleCard {
                                OrivelleEmptyState(
                                    icon = Icons.Filled.TaskAlt,
                                    title = "No $statusFilter tasks",
                                    subtitle = "Tap + to add a task with checklists, priority, and recurrence."
                                )
                            }
                        }
                    } else {
                        items(filteredTasks, key = { it.id }) { task ->
                            TaskRowCard(
                                task = task,
                                onOpen = { onOpenTask(task.id) },
                                onToggle = {
                                    val next = if (task.status == "completed") "pending" else "completed"
                                    onToggleTaskStatus(task, next)
                                }
                            )
                        }
                    }
                }

                1 -> {
                    item {
                        MonthlyCalendarCard(
                            tasks = tasks,
                            reminders = reminders,
                            timeZoneId = timeZoneId,
                            onOpenTask = onOpenTask,
                            onToggleTaskStatus = onToggleTaskStatus
                        )
                    }
                }

                2 -> {
                    item {
                        OrivelleSectionHeader(
                            title = "Scheduled Reminders",
                            actionLabel = "+ New",
                            onActionClick = onCreateReminder
                        )
                    }
                    if (reminders.isEmpty()) {
                        item {
                            OrivelleCard {
                                OrivelleEmptyState(
                                    icon = Icons.Filled.Alarm,
                                    title = "No reminders scheduled",
                                    subtitle = "Create a reminder for bills, exams, appointments, or renewals."
                                )
                            }
                        }
                    } else {
                        items(reminders, key = { it.id }) { rem ->
                            OrivelleCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rem.title, style = MaterialTheme.typography.titleSmall)
                                        Text(rem.triggerDateLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(
                                        onClick = { editingReminder = rem },
                                        modifier = Modifier.testTag("edit_reminder_${rem.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit reminder")
                                    }
                                    Switch(
                                        checked = rem.enabled,
                                        onCheckedChange = { onToggleReminder(rem) }
                                    )
                                    IconButton(onClick = { onDeleteReminder(rem.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete reminder")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    val remToEdit = editingReminder
    if (remToEdit != null) {
        var titleInput by remember(remToEdit.id) { mutableStateOf(remToEdit.title) }
        var messageInput by remember(remToEdit.id) { mutableStateOf(remToEdit.message) }
        var categoryInput by remember(remToEdit.id) { mutableStateOf(remToEdit.category.ifBlank { "Personal" }) }
        var offsetHours by remember(remToEdit.id) { mutableIntStateOf(0) } // 0 = keep current schedule

        AlertDialog(
            onDismissRequest = { editingReminder = null },
            title = { Text("Edit Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Reminder Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_reminder_title_input")
                    )
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it },
                        label = { Text("Notes / Details") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Reschedule", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Keep current", 1 to "In 1 hour", 24 to "Tomorrow", 72 to "In 3 days", 168 to "Next week").forEach { (hrs, lbl) ->
                            FilterChip(
                                selected = offsetHours == hrs,
                                onClick = { offsetHours = hrs },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Text("Category", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OrivelleCategories.defaultCategories.forEach { cat ->
                            FilterChip(
                                selected = categoryInput == cat,
                                onClick = { categoryInput = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nextTrigger = if (offsetHours == 0) {
                            remToEdit.triggerAtMillis
                        } else {
                            System.currentTimeMillis() + offsetHours * 3_600_000L
                        }
                        onUpdateReminder(remToEdit.id, titleInput, messageInput, nextTrigger, categoryInput)
                        editingReminder = null
                    },
                    enabled = titleInput.isNotBlank(),
                    modifier = Modifier.testTag("edit_reminder_save_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingReminder = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TaskRowCard(
    task: LifeTask,
    onOpen: () -> Unit,
    onToggle: () -> Unit
) {
    val done = task.status == "completed"
    OrivelleCard(onClick = onOpen) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = "Toggle task completion",
                    tint = if (done) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PriorityDot(task.priority)
                    if (task.dueDateLabel.isNotBlank()) {
                        Text(task.dueDateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (task.checklist.isNotEmpty()) {
                        val completedChecks = task.checklist.count { it.startsWith("1|") }
                        Text(
                            "$completedChecks/${task.checklist.size} steps",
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

@Composable
private fun MonthlyCalendarCard(
    tasks: List<LifeTask>,
    reminders: List<LifeReminder>,
    timeZoneId: String,
    onOpenTask: (String) -> Unit,
    onToggleTaskStatus: (LifeTask, String) -> Unit
) {
    var monthOffset by remember { mutableIntStateOf(0) }
    val cal = remember(monthOffset, timeZoneId) {
        Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDow = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0..6
    val defaultDay = remember(monthOffset, daysInMonth, timeZoneId) {
        if (monthOffset == 0) {
            Calendar.getInstance(TimeZone.getTimeZone(timeZoneId))
                .get(Calendar.DAY_OF_MONTH)
                .coerceIn(1, daysInMonth)
        } else {
            1
        }
    }
    var selectedDay by remember(monthOffset) { mutableIntStateOf(defaultDay) }

    val monthTitle = remember(year, month) {
        val names = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        "${names[month]} $year"
    }

    val dayTasks = remember(tasks, year, month, selectedDay, timeZoneId) {
        tasks.filter { t ->
            val millis = t.dueDateMillis ?: return@filter false
            val tc = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply { timeInMillis = millis }
            tc.get(Calendar.YEAR) == year && tc.get(Calendar.MONTH) == month && tc.get(Calendar.DAY_OF_MONTH) == selectedDay
        }
    }

    val dayReminders = remember(reminders, year, month, selectedDay, timeZoneId) {
        reminders.filter { r ->
            val rc = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply { timeInMillis = r.triggerAtMillis }
            rc.get(Calendar.YEAR) == year && rc.get(Calendar.MONTH) == month && rc.get(Calendar.DAY_OF_MONTH) == selectedDay
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OrivelleCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { monthOffset-- }) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(monthTitle, style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = { monthOffset++ }) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Next month")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                    Text(d, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            val totalCells = firstDow + daysInMonth
            val rows = (totalCells + 6) / 7
            for (r in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val cellIndex = r * 7 + c
                        val dayNum = cellIndex - firstDow + 1
                        if (dayNum in 1..daysInMonth) {
                            val hasEvent = tasks.any { t ->
                                val m = t.dueDateMillis ?: return@any false
                                val tc = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply { timeInMillis = m }
                                tc.get(Calendar.YEAR) == year && tc.get(Calendar.MONTH) == month && tc.get(Calendar.DAY_OF_MONTH) == dayNum
                            } || reminders.any { rem ->
                                val rc = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId)).apply { timeInMillis = rem.triggerAtMillis }
                                rc.get(Calendar.YEAR) == year && rc.get(Calendar.MONTH) == month && rc.get(Calendar.DAY_OF_MONTH) == dayNum
                            }
                            val isSelected = dayNum == selectedDay
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                    .semantics {
                                        contentDescription = "Day $dayNum${if (hasEvent) ", has scheduled items" else ""}"
                                    }
                                    .clickable { selectedDay = dayNum },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (hasEvent) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Text(
            text = "Agenda for $selectedDay $monthTitle",
            style = MaterialTheme.typography.titleMedium
        )
        if (dayTasks.isEmpty() && dayReminders.isEmpty()) {
            OrivelleCard {
                Text(
                    text = "No dated tasks or reminders on this date.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            dayTasks.forEach { t ->
                TaskRowCard(
                    task = t,
                    onOpen = { onOpenTask(t.id) },
                    onToggle = {
                        val next = if (t.status == "completed") "pending" else "completed"
                        onToggleTaskStatus(t, next)
                    }
                )
            }
            dayReminders.forEach { rem ->
                OrivelleCard {
                    Text(rem.title, style = MaterialTheme.typography.titleSmall)
                    Text(rem.triggerDateLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskCreateScreen(
    timeZoneId: String,
    onSave: (title: String, desc: String, category: String, priority: String, dueMillis: Long?, dueLabel: String, recurrence: String, checklist: List<String>) -> Unit,
    onBack: () -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("Personal") }
    var priority by rememberSaveable { mutableStateOf("medium") }
    var recurrence by rememberSaveable { mutableStateOf("none") }
    var dueLabel by rememberSaveable { mutableStateOf("") }
    var checklistInput by rememberSaveable { mutableStateOf("") }
    var checklist by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }

    Scaffold(
        topBar = { OrivelleSubpageTopBar(title = "New Task", onBack = onBack) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_create_title")
                )
            }
            item {
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = dueLabel,
                    onValueChange = { dueLabel = it },
                    label = { Text("Due Date (e.g. 25 Dec 2026 or leave blank)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Text("Priority", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("low", "medium", "high", "urgent").forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
            item {
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrivelleCategories.defaultCategories.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
            }
            item {
                Text("Recurrence", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("none", "daily", "weekly", "monthly").forEach { r ->
                        FilterChip(selected = recurrence == r, onClick = { recurrence = r }, label = { Text(r.replaceFirstChar { it.uppercase() }) })
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = checklistInput,
                        onValueChange = { checklistInput = it },
                        label = { Text("Add checklist step") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        if (checklistInput.isNotBlank() && checklist.size < 20) {
                            checklist = checklist + "0|${checklistInput.trim()}"
                            checklistInput = ""
                        }
                    }) { Text("Add") }
                }
                checklist.forEach { entry ->
                    Text("• ${entry.removePrefix("0|")}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
            item {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            val millis = DateTimeUtils.parseFlexibleDateMillis(dueLabel, timeZoneId)
                            onSave(title, desc, category, priority, millis, dueLabel, recurrence, checklist)
                            onBack()
                        }
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("task_create_save")
                ) {
                    Text("Create Task")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskDetailScreen(
    task: LifeTask?,
    onUpdateStatus: (LifeTask, String) -> Unit,
    onToggleChecklist: (LifeTask, Int) -> Unit,
    onAddChecklist: (LifeTask, String) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    var newStep by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            OrivelleSubpageTopBar(
                title = "Task Detail",
                onBack = onBack,
                actions = {
                    if (task != null) {
                        IconButton(onClick = {
                            onDelete(task.id)
                            onBack()
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete task")
                        }
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        if (task == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Task not found")
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                OrivelleCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OrivellePillBadge(text = task.category)
                        PriorityDot(task.priority)
                        if (task.recurrence != "none") OrivellePillBadge(text = "Repeats ${task.recurrence}")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(task.title, style = MaterialTheme.typography.headlineSmall)
                    if (task.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(task.description, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (task.dueDateLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Due: ${task.dueDateLabel}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            item {
                Text("Task State", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("pending" to "Pending", "in_progress" to "In Progress", "completed" to "Completed", "archived" to "Archived").forEach { (key, label) ->
                        FilterChip(
                            selected = task.status == key,
                            onClick = { onUpdateStatus(task, key) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            item {
                Text("Checklist", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                task.checklist.forEachIndexed { idx, raw ->
                    val checked = raw.startsWith("1|")
                    val text = raw.removePrefix("1|").removePrefix("0|")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleChecklist(task, idx) }
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { onToggleChecklist(task, idx) })
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                            )
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newStep,
                        onValueChange = { newStep = it },
                        label = { Text("Add step") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        if (newStep.isNotBlank()) {
                            onAddChecklist(task, newStep)
                            newStep = ""
                        }
                    }) { Text("Add") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderCreateScreen(
    onSave: (title: String, message: String, triggerAtMillis: Long, category: String) -> Unit,
    onBack: () -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("Personal") }
    var offsetHours by rememberSaveable { mutableIntStateOf(24) }

    Scaffold(
        topBar = { OrivelleSubpageTopBar(title = "New Reminder", onBack = onBack) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Reminder Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text("Notes / Details") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Text("When to remind", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "In 1 hour", 3 to "In 3 hours", 24 to "Tomorrow", 72 to "In 3 days", 168 to "Next week").forEach { (hrs, lbl) ->
                    FilterChip(selected = offsetHours == hrs, onClick = { offsetHours = hrs }, label = { Text(lbl) })
                }
            }
            Text("Category", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OrivelleCategories.defaultCategories.forEach { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    val trigger = System.currentTimeMillis() + offsetHours * 3_600_000L
                    onSave(title, message, trigger, category)
                    onBack()
                },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Schedule Reminder")
            }
        }
    }
}

@Composable
fun NotesListScreen(
    notes: List<LifeNote>,
    onOpenNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = { OrivelleSubpageTopBar(title = "Notes", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onOpenNote("new") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New note")
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        val sorted = remember(notes) { notes.sortedByDescending { it.pinned } }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (sorted.isEmpty()) {
                item {
                    OrivelleCard {
                        OrivelleEmptyState(
                            icon = Icons.Filled.EditNote,
                            title = "No notes yet",
                            subtitle = "Jot down quick ideas, meeting notes, or reminders."
                        )
                    }
                }
            } else {
                items(sorted, key = { it.id }) { note ->
                    OrivelleCard(onClick = { onOpenNote(note.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                if (note.pinned) {
                                    Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete note")
                            }
                        }
                        if (note.content.isNotBlank()) {
                            Text(
                                note.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OrivellePillBadge(text = note.category)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    existingNote: LifeNote?,
    onSave: (noteId: String, title: String, content: String, category: String, pinned: Boolean) -> Unit,
    onBack: () -> Unit
) {
    var title by rememberSaveable(existingNote?.id) { mutableStateOf(existingNote?.title ?: "") }
    var content by rememberSaveable(existingNote?.id) { mutableStateOf(existingNote?.content ?: "") }
    var category by rememberSaveable(existingNote?.id) { mutableStateOf(existingNote?.category ?: "Personal") }
    var pinned by rememberSaveable(existingNote?.id) { mutableStateOf(existingNote?.pinned ?: false) }

    Scaffold(
        topBar = {
            OrivelleSubpageTopBar(
                title = if (existingNote == null) "New Note" else "Edit Note",
                onBack = onBack,
                actions = {
                    TextButton(
                        onClick = {
                            if (title.isNotBlank() || content.isNotBlank()) {
                                onSave(
                                    existingNote?.id ?: "",
                                    title.ifBlank { content.lines().firstOrNull()?.take(40) ?: "Untitled Note" },
                                    content,
                                    category,
                                    pinned
                                )
                                onBack()
                            }
                        }
                    ) { Text("Save", fontWeight = FontWeight.SemiBold) }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pin to top", style = MaterialTheme.typography.titleSmall)
                Switch(checked = pinned, onCheckedChange = { pinned = it })
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Note Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OrivelleCategories.defaultCategories.forEach { cat ->
                    FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                }
            }
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Write your note...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

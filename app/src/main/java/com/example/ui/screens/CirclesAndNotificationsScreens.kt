package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.DateTimeUtils
import com.example.data.model.AppNotification
import com.example.data.model.CircleItem
import com.example.data.model.LifeCircle
import com.example.ui.components.OrivelleCard
import com.example.ui.components.OrivelleEmptyState
import com.example.ui.components.OrivellePillBadge
import com.example.ui.components.OrivelleSubpageTopBar

@Composable
fun CirclesScreen(
    currentUserId: String,
    circles: List<LifeCircle>,
    selectedCircleId: String?,
    circleItems: List<CircleItem>,
    onSelectCircle: (String) -> Unit,
    onCreateCircle: (name: String, desc: String) -> Unit,
    onAddMember: (LifeCircle, memberUid: String, memberLabel: String) -> Unit,
    onRevokeMember: (LifeCircle, index: Int) -> Unit,
    onLeaveCircle: (LifeCircle) -> Unit,
    onAddCircleItem: (LifeCircle, title: String, assignedTo: String) -> Unit,
    onToggleCircleItem: (String, CircleItem) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf<LifeCircle?>(null) }
    var newItemTitle by remember { mutableStateOf("") }
    var newItemAssignee by remember { mutableStateOf("") }

    LaunchedEffect(circles, selectedCircleId) {
        if (selectedCircleId == null && circles.isNotEmpty()) {
            onSelectCircle(circles.first().id)
        }
    }

    val activeCircle = circles.firstOrNull { it.id == selectedCircleId } ?: circles.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("circles_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Life Circles", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Role-based shared family lists and responsibilities",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("circles_create_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        if (circles.isEmpty()) {
            item {
                OrivelleCard {
                    OrivelleEmptyState(
                        icon = Icons.Filled.Group,
                        title = "No shared circles yet",
                        subtitle = "Create a family or household circle to share bills, grocery lists, and responsibilities with member-only access control."
                    )
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(circles, key = { it.id }) { circle ->
                        FilterChip(
                            selected = circle.id == activeCircle?.id,
                            onClick = { onSelectCircle(circle.id) },
                            label = { Text(circle.name) }
                        )
                    }
                }
            }

            if (activeCircle != null) {
                val isOwner = activeCircle.ownerId == currentUserId

                item {
                    OrivelleCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(activeCircle.name, style = MaterialTheme.typography.titleLarge)
                                if (activeCircle.description.isNotBlank()) {
                                    Text(activeCircle.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            OrivellePillBadge(text = if (isOwner) "OWNER" else "MEMBER")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Invite Code: ${activeCircle.inviteCode}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (isOwner) {
                                OutlinedButton(onClick = { showInviteDialog = true }) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Member")
                                }
                            } else {
                                OutlinedButton(onClick = { showLeaveConfirm = activeCircle }) {
                                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Leave Circle")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Members (${activeCircle.memberLabels.size})", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        activeCircle.memberLabels.forEachIndexed { idx, label ->
                            val memberUid = activeCircle.memberUids.getOrNull(idx)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("• $label", style = MaterialTheme.typography.bodySmall)
                                if (isOwner && memberUid != null && memberUid != activeCircle.ownerId) {
                                    IconButton(onClick = { onRevokeMember(activeCircle, idx) }) {
                                        Icon(
                                            Icons.Filled.RemoveCircleOutline,
                                            contentDescription = "Revoke sharing",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    OrivelleCard {
                        Text("Add Shared Task", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newItemTitle,
                            onValueChange = { newItemTitle = it },
                            label = { Text("Task or list item") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newItemAssignee,
                                onValueChange = { newItemAssignee = it },
                                label = { Text("Assign to (optional)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (newItemTitle.isNotBlank()) {
                                        onAddCircleItem(activeCircle, newItemTitle, newItemAssignee)
                                        newItemTitle = ""
                                        newItemAssignee = ""
                                    }
                                },
                                enabled = newItemTitle.isNotBlank()
                            ) {
                                Text("Add")
                            }
                        }
                    }
                }

                items(circleItems, key = { it.id }) { item ->
                    OrivelleCard(onClick = { onToggleCircleItem(activeCircle.id, item) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (item.completed) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = "Toggle shared task",
                                tint = if (item.completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                )
                                if (item.assignedToLabel.isNotBlank()) {
                                    Text("Assigned: ${item.assignedToLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Life Circle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Circle Name (e.g. Family Home)") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Purpose (optional)") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreateCircle(name, desc)
                            showCreateDialog = false
                        }
                    },
                    enabled = name.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    if (showInviteDialog && activeCircle != null) {
        var memberUid by remember { mutableStateOf("") }
        var memberLabel by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text("Add Member to ${activeCircle.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter the family member's name and ORIVELLE User ID (found in their Profile screen) to grant role-scoped access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(value = memberLabel, onValueChange = { memberLabel = it }, label = { Text("Member Name") })
                    OutlinedTextField(value = memberUid, onValueChange = { memberUid = it }, label = { Text("Member User ID") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (memberLabel.isNotBlank() && memberUid.isNotBlank()) {
                            onAddMember(activeCircle, memberUid, memberLabel)
                            showInviteDialog = false
                        }
                    },
                    enabled = memberLabel.isNotBlank() && memberUid.isNotBlank()
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showInviteDialog = false }) { Text("Cancel") } }
        )
    }

    if (showLeaveConfirm != null) {
        val circle = showLeaveConfirm!!
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = null },
            title = { Text("Leave ${circle.name}?") },
            text = { Text("You will lose access to shared tasks inside this Life Circle until invited again.") },
            confirmButton = {
                Button(onClick = {
                    onLeaveCircle(circle)
                    showLeaveConfirm = null
                }) { Text("Leave") }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirm = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    timeZoneId: String,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onBack: () -> Unit
) {
    val hasUnread = notifications.any { !it.read }
    Scaffold(
        topBar = {
            OrivelleSubpageTopBar(
                title = "Notifications",
                onBack = onBack,
                actions = {
                    if (hasUnread) {
                        TextButton(onClick = onMarkAllRead) {
                            Text("Mark all read")
                        }
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (notifications.isEmpty()) {
                item {
                    OrivelleCard {
                        OrivelleEmptyState(
                            icon = Icons.Filled.Notifications,
                            title = "All caught up",
                            subtitle = "Task reminders, deadline alerts, and document processing updates appear here."
                        )
                    }
                }
            } else {
                items(notifications, key = { it.id }) { notif ->
                    OrivelleCard(
                        onClick = { if (!notif.read) onMarkRead(notif.id) },
                        containerColor = if (notif.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OrivellePillBadge(text = notif.kind.uppercase())
                            if (!notif.read) {
                                OrivellePillBadge(text = "UNREAD")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(notif.title, style = MaterialTheme.typography.titleSmall)
                        if (notif.body.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val millis = notif.createdAt?.toDate()?.time
                        if (millis != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = DateTimeUtils.formatDateTime(millis, timeZoneId),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

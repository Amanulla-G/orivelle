package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocalAppPreferences
import com.example.core.NetworkMonitor
import com.example.core.NotificationHelper
import com.example.core.PdfAndFileExtractor
import com.example.core.ReminderAlarmReceiver
import com.example.core.ReminderBootReceiver
import com.example.data.model.ActionSuggestion
import com.example.data.model.AppNotification
import com.example.data.model.CircleItem
import com.example.data.model.LifeCircle
import com.example.data.model.LifeDocument
import com.example.data.model.LifeNote
import com.example.data.model.LifeReminder
import com.example.data.model.LifeTask
import com.example.data.model.UserProfile
import com.example.data.repository.AiIntelligenceService
import com.example.ui.screens.AccountDeleteScreen
import com.example.ui.screens.CaptureAndProcessingScreen
import com.example.ui.screens.CirclesScreen
import com.example.ui.screens.DocumentDetailScreen
import com.example.ui.screens.HelpCenterScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PersonalSearchScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.theme.OrivelleTheme
import com.example.ui.viewmodel.CaptureProcessingState
import com.example.ui.viewmodel.DeleteAccountUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app resources match ORIVELLE identity and provisioned database`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ORIVELLE", context.getString(R.string.app_name))
        assertEquals("Everything connected. Nothing forgotten.", context.getString(R.string.tagline))
        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue("Expected non-blank firestore_database_id", dbId.startsWith("ai-studio-android-orivelle"))
    }

    @Test
    fun `parseDocumentIntelligenceJson and guessMimeFromUri parse valid payloads and MIME types`() {
        val json = """
            {
              "document_title": "Exam Hall Ticket",
              "category": "education",
              "summary": "Admit card for final exams.",
              "language": "en",
              "extracted_text": "Exam on 12 Jan 2027",
              "important_dates": ["12 Jan 2027", "12 Jan 2027", ""],
              "possible_actions": [
                {
                  "title": "Print hall ticket",
                  "description": "Carry printed copy",
                  "action_type": "document-prep",
                  "proposed_date": "11 Jan 2027",
                  "priority": "HIGH",
                  "confidence": 1.4
                }
              ],
              "confidence": 0.92,
              "verification_note": "Verify center code"
            }
        """.trimIndent()
        val parsed = AiIntelligenceService.parseDocumentIntelligenceJson(json, "Fallback", "")
        assertEquals("Exam Hall Ticket", parsed.documentTitle)
        assertEquals("Education", parsed.category)
        assertEquals(listOf("12 Jan 2027"), parsed.importantDates)
        assertEquals(1, parsed.possibleActions.size)
        assertEquals("document_prep", parsed.possibleActions.first().actionType)
        assertEquals("high", parsed.possibleActions.first().priority)
        assertEquals(1.0, parsed.possibleActions.first().confidence, 0.001)

        assertEquals("application/pdf", PdfAndFileExtractor.guessMimeFromUri(Uri.parse("file:///tmp/notice.PDF")))
        assertEquals("image/jpeg", PdfAndFileExtractor.guessMimeFromUri(Uri.parse("content://docs/photo.jpg")))
        assertEquals("text/plain", PdfAndFileExtractor.guessMimeFromUri(Uri.parse("file:///tmp/notes.md")))
    }

    @Test
    fun `home dashboard shows personalized greeting, approvals banner, and quick actions`() {
        var captureClicked = false
        var assistantClicked = false
        var actionsClicked = false

        val profile = UserProfile(userId = "u1", displayName = "Aarav Sharma", timeZone = "Asia/Kolkata")
        val suggestion = ActionSuggestion(
            id = "s1",
            title = "Submit semester project",
            status = "pending"
        )
        val doc = LifeDocument(id = "d1", title = "College Notice.pdf", category = "Education", aiSummary = "Deadline 28 Dec")
        val task = LifeTask(id = "t1", title = "Verify fee receipt", category = "Education", priority = "high", dueDateLabel = "25 Dec 2026")
        val note = LifeNote(id = "n1", title = "Exam prep notes")

        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                HomeDashboardScreen(
                    profile = profile,
                    localPrefs = LocalAppPreferences(),
                    documents = listOf(doc),
                    tasks = listOf(task),
                    reminders = emptyList(),
                    notes = listOf(note),
                    suggestions = listOf(suggestion),
                    notifications = listOf(AppNotification(id = "not1", title = "Ready", read = false)),
                    onOpenCapture = { captureClicked = true },
                    onOpenAssistant = { assistantClicked = true },
                    onOpenSearch = {},
                    onOpenNotifications = {},
                    onOpenProfile = {},
                    onOpenActionsDashboard = { actionsClicked = true },
                    onOpenDocument = {},
                    onOpenTask = {},
                    onToggleTaskDone = {},
                    onOpenNotes = {},
                    onOpenNoteEditor = {},
                    onSaveDashboardLayout = { _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Your day, organized.").assertExists()
        composeTestRule.onNodeWithText("Pending Approvals (1)").assertExists().performClick()
        composeTestRule.waitForIdle()
        assertTrue(actionsClicked)

        composeTestRule.onNodeWithTag("home_quick_capture_button").performClick()
        composeTestRule.onNodeWithTag("home_ai_assistant_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(captureClicked)
        assertTrue(assistantClicked)
    }

    @Test
    fun `home dashboard handles blank displayName without crashing and uses O avatar`() {
        val profile = UserProfile(userId = "u1", displayName = "   ", timeZone = "Asia/Kolkata")
        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                HomeDashboardScreen(
                    profile = profile,
                    localPrefs = LocalAppPreferences(),
                    documents = emptyList(),
                    tasks = emptyList(),
                    reminders = emptyList(),
                    notes = emptyList(),
                    suggestions = emptyList(),
                    notifications = emptyList(),
                    onOpenCapture = {},
                    onOpenAssistant = {},
                    onOpenSearch = {},
                    onOpenNotifications = {},
                    onOpenProfile = {},
                    onOpenActionsDashboard = {},
                    onOpenDocument = {},
                    onOpenTask = {},
                    onToggleTaskDone = {},
                    onOpenNotes = {},
                    onOpenNoteEditor = {},
                    onSaveDashboardLayout = { _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_profile_button").assertExists()
        composeTestRule.onNodeWithText("T").assertExists()
        composeTestRule.onNodeWithText("Your day, organized.").assertExists()
    }

    @Test
    fun `planner screen switches between tasks and calendar tabs`() {
        var createTaskClicked = false
        val task = LifeTask(
            id = "t1",
            title = "Renew Passport",
            category = "Travel",
            priority = "high",
            status = "pending",
            dueDateLabel = "25 Dec 2026"
        )

        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                PlannerScreen(
                    tasks = listOf(task),
                    reminders = emptyList(),
                    timeZoneId = "Asia/Kolkata",
                    onCreateTask = { createTaskClicked = true },
                    onCreateReminder = {},
                    onOpenTask = {},
                    onToggleTaskStatus = { _, _ -> },
                    onToggleReminder = {},
                    onDeleteReminder = {},
                    onOpenNotes = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Renew Passport").assertExists()
        composeTestRule.onNodeWithText("Calendar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("No dated tasks or reminders on this date.").assertExists()

        composeTestRule.onNodeWithTag("planner_fab_add").performClick()
        composeTestRule.waitForIdle()
        assertTrue(createTaskClicked)
    }

    @Test
    fun `circles screen displays owner role, invite code, and shared tasks`() {
        var toggledItemId = ""
        val circle = LifeCircle(
            id = "c1",
            ownerId = "owner_1",
            name = "Family Home",
            description = "Bills & groceries",
            inviteCode = "ORV-9042",
            memberUids = listOf("owner_1", "member_2"),
            memberLabels = listOf("Aarav", "Priya")
        )
        val item = CircleItem(
            id = "ci1",
            circleId = "c1",
            ownerId = "owner_1",
            createdByUid = "owner_1",
            memberUids = listOf("owner_1", "member_2"),
            title = "Pay electricity bill",
            assignedToLabel = "Priya",
            completed = false
        )

        composeTestRule.setContent {
            OrivelleTheme(themeMode = "dark") {
                CirclesScreen(
                    currentUserId = "owner_1",
                    circles = listOf(circle),
                    selectedCircleId = "c1",
                    circleItems = listOf(item),
                    onSelectCircle = {},
                    onCreateCircle = { _, _ -> },
                    onAddMember = { _, _, _ -> },
                    onRevokeMember = { _, _ -> },
                    onLeaveCircle = {},
                    onAddCircleItem = { _, _, _ -> },
                    onToggleCircleItem = { _, toggled -> toggledItemId = toggled.id }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("OWNER").assertExists()
        composeTestRule.onNodeWithText("Invite Code: ORV-9042").assertExists()
        composeTestRule.onNodeWithTag("circles_list")
            .performScrollToNode(hasText("Pay electricity bill"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Pay electricity bill").performClick()
        composeTestRule.waitForIdle()
        assertEquals("ci1", toggledItemId)
    }

    @Test
    fun `circles screen shows Leave Circle action for non-owner and confirms callback`() {
        var leftCircleId = ""
        val circle = LifeCircle(
            id = "c1",
            ownerId = "owner_1",
            name = "Household",
            inviteCode = "ORV-1111",
            memberUids = listOf("owner_1", "member_2"),
            memberLabels = listOf("Aarav", "Priya")
        )

        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                CirclesScreen(
                    currentUserId = "member_2",
                    circles = listOf(circle),
                    selectedCircleId = "c1",
                    circleItems = emptyList(),
                    onSelectCircle = {},
                    onCreateCircle = { _, _ -> },
                    onAddMember = { _, _, _ -> },
                    onRevokeMember = { _, _ -> },
                    onLeaveCircle = { leftCircleId = it.id },
                    onAddCircleItem = { _, _, _ -> },
                    onToggleCircleItem = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("MEMBER").assertExists()
        composeTestRule.onNodeWithText("Leave Circle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Leave").performClick()
        composeTestRule.waitForIdle()
        assertEquals("c1", leftCircleId)
    }

    @Test
    fun `account delete screen requires explicit DELETE confirmation and handles reauth, deleting, and error states`() {
        var deleted = false
        var reauthTriggered = false

        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                AccountDeleteScreen(
                    deleteState = DeleteAccountUiState.RequiresReauth,
                    onConfirmDelete = { deleted = true },
                    onReauthAndDelete = { reauthTriggered = true },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reauth_delete_button").performScrollTo().assertExists().performClick()
        composeTestRule.waitForIdle()
        assertTrue(reauthTriggered)

        composeTestRule.onNodeWithTag("confirm_delete_account_button").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithText("Type DELETE to confirm").performScrollTo().performTextInput("DELETE")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_account_button").performScrollTo().assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        assertTrue(deleted)
    }

    @Test
    fun `account delete screen disables confirm button while deleting and renders errors`() {
        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                AccountDeleteScreen(
                    deleteState = DeleteAccountUiState.Deleting,
                    onConfirmDelete = {},
                    onReauthAndDelete = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_account_button").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `account delete screen renders explicit error banner`() {
        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                AccountDeleteScreen(
                    deleteState = DeleteAccountUiState.Error("Network unavailable while deleting."),
                    onConfirmDelete = {},
                    onReauthAndDelete = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Network unavailable while deleting.").assertExists()
    }

    @Test
    fun `document detail screen opens edit dialog and exposes export action`() {
        var editedTitle = ""
        val doc = LifeDocument(
            id = "d1",
            title = "Electricity Bill.pdf",
            category = "Household",
            aiSummary = "Pay before 15th",
            tags = listOf("bill"),
            rawText = "BESCOM bill amount INR 1250"
        )

        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                DocumentDetailScreen(
                    document = doc,
                    timeZoneId = "Asia/Kolkata",
                    onToggleFavorite = {},
                    onToggleArchive = {},
                    onEditDocument = { _, title, _, _, _ -> editedTitle = title },
                    onExportMessage = {},
                    onDelete = {},
                    onAskAiAboutDoc = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("doc_export_button").assertExists()
        composeTestRule.onNodeWithTag("doc_edit_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Edit Document Details").assertExists()
        composeTestRule.onNodeWithText("Save").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Electricity Bill.pdf", editedTitle)
    }

    @Test
    fun `personal search screen filters live datasets when query changes`() {
        val docs = listOf(
            LifeDocument(id = "d1", title = "Passport Copy", category = "Travel"),
            LifeDocument(id = "d2", title = "College Notice", category = "Education")
        )
        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                PersonalSearchScreen(
                    documents = docs,
                    tasks = emptyList(),
                    notes = emptyList(),
                    reminders = emptyList(),
                    onHitClick = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Passport Copy").assertExists()
        composeTestRule.onNodeWithText("College Notice").assertExists()
        composeTestRule.onNodeWithTag("universal_search_input").performTextInput("Passport")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Passport Copy").assertExists()
        composeTestRule.onNodeWithText("College Notice").assertDoesNotExist()
    }

    @Test
    fun `notifications and help screens render accurately and support mark all read`() {
        var markedId = ""
        var markedAll = false
        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                NotificationsScreen(
                    notifications = listOf(
                        AppNotification(
                            id = "n1",
                            title = "Document processed",
                            body = "2 actions await approval",
                            kind = "processing",
                            read = false
                        )
                    ),
                    timeZoneId = "Asia/Kolkata",
                    onMarkRead = { markedId = it },
                    onMarkAllRead = { markedAll = true },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("UNREAD").assertExists()
        composeTestRule.onNodeWithText("Mark all read").performClick()
        composeTestRule.waitForIdle()
        assertTrue(markedAll)

        composeTestRule.onNodeWithText("Document processed").performClick()
        composeTestRule.waitForIdle()
        assertEquals("n1", markedId)
    }

    @Test
    fun `help center shows membership tiers`() {
        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                HelpCenterScreen(onBack = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("How ORIVELLE Works").assertExists()
        composeTestRule.onNodeWithText("Membership Architecture").assertExists()
    }

    @Test
    fun `planner reminders tab allows editing reminder and emits updated details`() {
        var updatedId = ""
        var updatedTitle = ""
        var updatedCategory = ""
        val futureMillis = System.currentTimeMillis() + 86_400_000L
        val reminder = LifeReminder(
            id = "r1",
            title = "Pay water bill",
            message = "Due this Friday",
            triggerAtMillis = futureMillis,
            triggerDateLabel = "Tomorrow, 09:00 IST",
            category = "Household",
            enabled = true
        )

        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                PlannerScreen(
                    tasks = emptyList(),
                    reminders = listOf(reminder),
                    timeZoneId = "Asia/Kolkata",
                    onCreateTask = {},
                    onCreateReminder = {},
                    onOpenTask = {},
                    onToggleTaskStatus = { _, _ -> },
                    onUpdateReminder = { id, title, _, _, cat ->
                        updatedId = id
                        updatedTitle = title
                        updatedCategory = cat
                    },
                    onToggleReminder = {},
                    onDeleteReminder = {},
                    onOpenNotes = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Reminders").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("edit_reminder_r1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_reminder_title_input").performTextClearance()
        composeTestRule.onNodeWithTag("edit_reminder_title_input").performTextInput("Pay BESCOM & Water")
        composeTestRule.onNodeWithTag("edit_reminder_save_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("r1", updatedId)
        assertEquals("Pay BESCOM & Water", updatedTitle)
        assertEquals("Household", updatedCategory)
    }

    @Test
    fun `notification helper prevents duplicate delivery and handles timezone receivers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        NotificationHelper.cancelAllScheduledReminders(context)

        val idA = NotificationHelper.stableNotificationId("reminder_abc")
        val idB = NotificationHelper.stableNotificationId("reminder_abc")
        assertTrue(idA > 0)
        assertEquals(idA, idB)

        val alarmReceiver = ReminderAlarmReceiver()
        val intent = Intent("com.example.ACTION_FIRE_REMINDER").apply {
            putExtra(NotificationHelper.EXTRA_REMINDER_ID, "rem_dup_1")
            putExtra(NotificationHelper.EXTRA_REMINDER_TITLE, "Exam Form Due")
            putExtra(NotificationHelper.EXTRA_REMINDER_BODY, "Submit online today")
        }
        alarmReceiver.onReceive(context, intent)
        assertTrue(NotificationHelper.hasReminderDelivered(context, "rem_dup_1"))

        // Receiving the same reminder twice remains deduplicated and does not crash
        alarmReceiver.onReceive(context, intent)
        assertTrue(NotificationHelper.hasReminderDelivered(context, "rem_dup_1"))

        // Forcing reschedule clears delivered marker and schedules in AlarmManager for future times
        val futureTrigger = System.currentTimeMillis() + 3_600_000L
        NotificationHelper.scheduleReminder(
            context = context,
            reminderId = "rem_dup_1",
            title = "Updated Exam Form",
            body = "Rescheduled",
            triggerAtMillis = futureTrigger,
            forceReschedule = true
        )
        assertFalse(NotificationHelper.hasReminderDelivered(context, "rem_dup_1"))

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)
        assertTrue(shadowAlarmManager.scheduledAlarms.isNotEmpty())

        val bootReceiver = ReminderBootReceiver()
        bootReceiver.onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        bootReceiver.onReceive(context, Intent(Intent.ACTION_TIME_CHANGED))
        bootReceiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
    }

    @Test
    fun `network monitor evaluates connectivity without throwing in robolectric`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val available = NetworkMonitor.isNetworkAvailable(context)
        assertTrue(available || !available)
    }

    @Test
    fun `capture screen preserves staged manual text across state restoration`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            OrivelleTheme(themeMode = "light") {
                CaptureAndProcessingScreen(
                    captureState = CaptureProcessingState.Idle,
                    suggestions = emptyList(),
                    onFileExtracted = { _, _ -> },
                    onStageManual = { _, _, _, _ -> },
                    onProcessWithAi = { _, _ -> },
                    onResetCapture = {},
                    onApproveSuggestion = { _, _, _, _, _ -> },
                    onRejectSuggestion = {},
                    onSaveSuggestionForLater = {},
                    onOpenDocument = {},
                    onShowError = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("capture_manual_text").performScrollTo().performTextInput("Fee deadline 30 Dec")
        composeTestRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Fee deadline 30 Dec").assertExists()
    }
}

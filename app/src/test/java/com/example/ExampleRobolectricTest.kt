package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocalAppPreferences
import com.example.data.model.ActionSuggestion
import com.example.data.model.AppNotification
import com.example.data.model.CircleItem
import com.example.data.model.LifeCircle
import com.example.data.model.LifeDocument
import com.example.data.model.LifeNote
import com.example.data.model.LifeTask
import com.example.data.model.UserProfile
import com.example.ui.screens.AccountDeleteScreen
import com.example.ui.screens.CirclesScreen
import com.example.ui.screens.HelpCenterScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.theme.OrivelleTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
                    onAddCircleItem = { _, _, _ -> },
                    onToggleCircleItem = { _, toggled -> toggledItemId = toggled.id }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("OWNER").assertExists()
        composeTestRule.onNodeWithText("Invite Code: ORV-9042").assertExists()
        composeTestRule.onNodeWithTag("circles_list")
            .performScrollToNode(androidx.compose.ui.test.hasText("Pay electricity bill"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Pay electricity bill").performClick()
        composeTestRule.waitForIdle()
        assertEquals("ci1", toggledItemId)
    }

    @Test
    fun `account delete screen requires explicit DELETE confirmation`() {
        var deleted = false

        composeTestRule.setContent {
            OrivelleTheme(themeMode = "light") {
                AccountDeleteScreen(
                    onConfirmDelete = { deleted = true },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Permanently Delete My Account").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Type DELETE to confirm").performTextInput("DELETE")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Permanently Delete My Account").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        assertTrue(deleted)
    }

    @Test
    fun `notifications and help screens render accurately`() {
        var markedId = ""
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
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("UNREAD").assertExists()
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
}

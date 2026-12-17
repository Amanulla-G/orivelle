package com.example.ui.navigation

object OrivelleRoutes {
    // Primary Tabs
    const val HOME = "home"
    const val VAULT = "vault"
    const val PLANNER = "planner"
    const val ASSISTANT = "assistant"
    const val CIRCLES = "circles"

    // Sub-screens
    const val ONBOARDING = "onboarding"
    const val PERMISSIONS = "permissions"
    const val CAPTURE = "capture"
    const val ACTIONS_DASHBOARD = "actions_dashboard"
    const val DOCUMENT_DETAIL = "document_detail/{docId}"
    const val TASK_DETAIL = "task_detail/{taskId}"
    const val TASK_CREATE = "task_create"
    const val REMINDER_CREATE = "reminder_create"
    const val NOTES = "notes"
    const val NOTE_EDITOR = "note_editor/{noteId}"
    const val SEARCH = "search"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE_SETTINGS = "profile_settings"
    const val PRIVACY_STORAGE = "privacy_storage"
    const val HELP_CENTER = "help_center"
    const val ACCOUNT_DELETE = "account_delete"

    fun documentDetail(docId: String) = "document_detail/$docId"
    fun taskDetail(taskId: String) = "task_detail/$taskId"
    fun noteEditor(noteId: String = "new") = "note_editor/$noteId"
}

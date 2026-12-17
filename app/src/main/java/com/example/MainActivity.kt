package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.core.NotificationHelper
import com.example.core.configureAppCheck
import com.example.ui.navigation.OrivelleApp

class MainActivity : ComponentActivity() {
    private var sharedText by mutableStateOf<String?>(null)
    private var sharedUriString by mutableStateOf<String?>(null)
    private var notificationRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check before UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        extractShareIntent(intent)
        extractNotificationIntent(intent)

        setContent {
            OrivelleApp(
                sharedIntentText = sharedText,
                sharedIntentUriString = sharedUriString,
                notificationTargetRoute = notificationRoute,
                onConsumeSharedIntent = {
                    sharedText = null
                    sharedUriString = null
                },
                onConsumeNotificationRoute = {
                    notificationRoute = null
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractShareIntent(intent)
        extractNotificationIntent(intent)
    }

    private fun extractNotificationIntent(intent: Intent?) {
        val route = intent?.getStringExtra(NotificationHelper.EXTRA_NAV_ROUTE)
        if (!route.isNullOrBlank()) {
            notificationRoute = route
        }
    }

    private fun extractShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
        if (!text.isNullOrBlank()) {
            sharedText = text
            return
        }
        val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (streamUri != null) {
            sharedUriString = streamUri.toString()
        }
    }
}

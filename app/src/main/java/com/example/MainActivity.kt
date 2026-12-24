package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.DemoData
import com.example.ui.AppRoot
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.BaccalaureateTheme
import com.example.utils.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkMode by remember { mutableStateOf(systemDark) }

            BaccalaureateTheme(darkTheme = isDarkMode) {
                AppContent(
                    isDarkMode = isDarkMode,
                    onDarkModeChanged = { isDarkMode = it },
                )
            }
        }
    }
}

@Composable
private fun AppContent(
    isDarkMode: Boolean,
    onDarkModeChanged: (Boolean) -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isDemoMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isDemoMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null && !isDemoMode) {
        AuthScreen(
            onAuthSuccess = {
                isDemoMode = false
                currentUser = Firebase.auth.currentUser
            },
            onEnterDemoMode = {
                isDemoMode = true
            },
        )
    } else {
        val activeUserId = user?.uid ?: DemoData.DEMO_USER_ID
        val activeDisplayName = user?.displayName ?: DemoData.DEMO_DISPLAY_NAME
        val activeDemoMode = user == null && isDemoMode
        key("$activeUserId-$activeDemoMode") {
            AppRoot(
                currentUserId = activeUserId,
                defaultDisplayName = activeDisplayName,
                isDarkMode = isDarkMode,
                isDemoMode = activeDemoMode,
                onDarkModeChanged = onDarkModeChanged,
                onSignedOut = {
                    isDemoMode = false
                    currentUser = null
                },
            )
        }
    }
}

package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.core.PronunciationSpeaker
import com.example.core.configureAppCheck
import com.example.ui.SmartReaderApp
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.SmartEnglishReaderTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private lateinit var speaker: PronunciationSpeaker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        speaker = PronunciationSpeaker(this)

        setContent {
            SmartEnglishReaderTheme {
                AppContent(speaker = speaker)
            }
        }
    }

    override fun onDestroy() {
        if (::speaker.isInitialized) {
            speaker.release()
        }
        super.onDestroy()
    }
}

@Composable
private fun AppContent(speaker: PronunciationSpeaker) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            SmartReaderApp(
                currentUserId = user.uid,
                speaker = speaker,
                onSignedOut = { currentUser = Firebase.auth.currentUser }
            )
        }
    }
}

package com.example

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.GoogleAuthManager
import com.example.data.repository.OpsRepository
import com.example.ui.OpsAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.OpsPulseTheme
import com.example.ui.viewmodel.OpsViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            OpsPulseTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = FirebaseAuth.getInstance()) {
    val context = LocalContext.current
    var currentUser by remember(auth) { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            GoogleAuthManager.attemptAutoSignIn(context, {}, {})
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        val uid = user.uid
        key(uid) {
            val opsViewModel: OpsViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        val prefs = app.getSharedPreferences("opspulse_prefs", Context.MODE_PRIVATE)
                        OpsViewModel(
                            OpsRepository(db, auth),
                            uid,
                            user.email ?: "",
                            user.displayName ?: "",
                            object : OpsViewModel.WorkspaceSeedStore {
                                override fun isSeeded(workspaceId: String): Boolean =
                                    prefs.getBoolean("seeded_grocery_v2_$workspaceId", false)

                                override fun markSeeded(workspaceId: String) {
                                    prefs.edit().putBoolean("seeded_grocery_v2_$workspaceId", true).apply()
                                }
                            },
                        )
                    }
                },
            )
            OpsAppShell(
                viewModel = opsViewModel,
                onSignedOut = {},
            )
        }
    }
}

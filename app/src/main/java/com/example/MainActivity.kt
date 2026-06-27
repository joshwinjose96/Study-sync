package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.repository.StudyRepository
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NotesSyncScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.screens.TrackerScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.StudyViewModel

class MainActivity : ComponentActivity() {

    private lateinit var studyViewModel: StudyViewModel

    // Request notification permissions for Android 13+
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            Toast.makeText(this, "Notifications enabled for active tracking status.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Get repository from Application class
        val app = application as StudyTrackerApplication
        val factory = StudyViewModelFactory(applicationContext, app.repository)
        studyViewModel = ViewModelProvider(this, factory)[StudyViewModel::class.java]

        // Handle initial Google OAuth intent if launched via redirection url
        intent?.let { handleOAuthIntent(it) }

        // Request notification permission
        checkNotificationPermission()

        setContent {
            MyApplicationTheme {
                MainAppContainer(viewModel = studyViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent) {
        val data = intent.data
        if (data != null && data.toString().startsWith("com.example://oauth2redirect")) {
            studyViewModel.handleSyncRedirect(intent)
            Toast.makeText(this, "Google Drive Authorized! Ready to Sync.", Toast.LENGTH_LONG).show()
        }
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

// ViewModel Factory
class StudyViewModelFactory(
    private val context: Context,
    private val repository: StudyRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StudyViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return StudyViewModel(context, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

// Navigation Screens Routing
sealed class Screen(val route: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Dashboard : Screen("dashboard", "Dashboard", Icons.Default.Dashboard)
    object Timeline : Screen("timeline", "Timeline", Icons.Default.Timeline)
    object Tracker : Screen("tracker", "Tracker", Icons.Default.HourglassTop)
    object Notes : Screen("notes", "Notes & Sync", Icons.Default.Book)
}

@Composable
fun MainAppContainer(viewModel: StudyViewModel) {
    val navController = rememberNavController()
    val items = listOf(
        Screen.Dashboard,
        Screen.Timeline,
        Screen.Tracker,
        Screen.Notes
    )

    var currentScreenRoute by remember { mutableStateOf(Screen.Dashboard.route) }

    // Collect states from ViewModel
    val studyLogs by viewModel.allStudyLogs.collectAsState()
    val timelineSetting by viewModel.timelineSetting.collectAsState()
    val allStudyNotes by viewModel.allStudyNotes.collectAsState()
    val syncState by viewModel.syncState.collectAsState()

    val isTracking by viewModel.isTracking.collectAsState()
    val isPaused by viewModel.isPaused.collectAsState()
    val activeSubject by viewModel.activeSubject.collectAsState()
    val activePage by viewModel.activePage.collectAsState()
    val elapsedSeconds by viewModel.elapsedSeconds.collectAsState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                items.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.title) },
                        label = { Text(screen.title) },
                        selected = currentScreenRoute == screen.route,
                        onClick = {
                            currentScreenRoute = screen.route
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.startDestinationId) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    studyLogs = studyLogs,
                    onDeleteLog = { viewModel.deleteStudyLog(it) }
                )
            }

            composable(Screen.Timeline.route) {
                TimelineScreen(
                    setting = timelineSetting,
                    studyLogs = studyLogs,
                    onSaveSetting = { start, end -> viewModel.saveTimelineSetting(start, end) }
                )
            }

            composable(Screen.Tracker.route) {
                val currentPageSeconds by viewModel.currentPageSeconds.collectAsState()
                val allStudyBooks by viewModel.allStudyBooks.collectAsState()
                val allPageRevisions by viewModel.allPageRevisions.collectAsState()

                TrackerScreen(
                    isTracking = isTracking,
                    isPaused = isPaused,
                    activeSubject = activeSubject,
                    activePage = activePage,
                    elapsedSeconds = elapsedSeconds,
                    currentPageSeconds = currentPageSeconds,
                    allStudyBooks = allStudyBooks,
                    allPageRevisions = allPageRevisions,
                    onStartSession = { subject, page -> viewModel.startSession(subject, page) },
                    onPauseSession = { viewModel.pauseSession() },
                    onResumeSession = { viewModel.resumeSession() },
                    onIncrementPage = { viewModel.incrementPage() },
                    onDecrementPage = { viewModel.decrementPage() },
                    onStopSession = { viewModel.stopSession() },
                    onFinishSession = { viewModel.finishSession() },
                    onLogManual = { subject, pages, duration, notes ->
                        viewModel.logManualSession(subject, pages, duration, notes)
                    },
                    onSwitchBookAndPage = { newBook, newPage ->
                        viewModel.switchActiveBookAndPage(newBook, newPage)
                    },
                    onDeleteBook = { viewModel.deleteStudyBook(it) }
                )
            }

            composable(Screen.Notes.route) {
                NotesSyncScreen(
                    notes = allStudyNotes,
                    syncState = syncState,
                    onAddNote = { title, content -> viewModel.addNote(title, content) },
                    onDeleteNote = { viewModel.deleteNote(it) },
                    onLoginDrive = { viewModel.googleDriveSyncManager.startAuthorization() },
                    onLogoutDrive = { viewModel.googleLogout() },
                    onSyncDrive = { viewModel.triggerDriveBackup() }
                )
            }
        }
    }
}

package com.example.ui.viewmodel

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.StudyLog
import com.example.data.model.StudyNote
import com.example.data.model.TimelineSetting
import com.example.data.model.StudyBook
import com.example.data.model.PageRevision
import com.example.data.repository.StudyRepository
import com.example.notification.StudyNotificationManager
import com.example.sync.GoogleDriveSyncManager
import com.example.widget.StudyWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudyViewModel(
    private val context: Context,
    private val repository: StudyRepository
) : ViewModel() {

    // Database Flows
    val allStudyLogs: StateFlow<List<StudyLog>> = repository.allStudyLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val timelineSetting: StateFlow<TimelineSetting> = repository.timelineSetting
        .map { it ?: TimelineSetting() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TimelineSetting())

    val allStudyNotes: StateFlow<List<StudyNote>> = repository.allStudyNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStudyBooks: StateFlow<List<StudyBook>> = repository.allStudyBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPageRevisions: StateFlow<List<PageRevision>> = repository.allPageRevisions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active Study Session States
    private val _isTracking = MutableStateFlow(false)
    val isTracking: StateFlow<Boolean> = _isTracking.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _activeSubject = MutableStateFlow("General Study")
    val activeSubject: StateFlow<String> = _activeSubject.asStateFlow()

    private val _activePage = MutableStateFlow(1)
    val activePage: StateFlow<Int> = _activePage.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

    private val _currentPageSeconds = MutableStateFlow(0L)
    val currentPageSeconds: StateFlow<Long> = _currentPageSeconds.asStateFlow()

    private var timerJob: Job? = null
    private var sessionStartTime: Long = 0L

    private val notificationManager = StudyNotificationManager(context)
    val googleDriveSyncManager = GoogleDriveSyncManager(context, repository)

    // Sync State exposed to UI
    val syncState: StateFlow<GoogleDriveSyncManager.SyncState> = googleDriveSyncManager.syncState

    // Broadcast receiver to handle notification actions
    private val actionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.getStringExtra("action") ?: return
            handleNotificationAction(action)
        }
    }

    init {
        // Register receiver for notification click events
        val filter = IntentFilter("com.example.STUDY_ACTION_UPDATE")
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(actionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(actionReceiver, filter)
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            context.unregisterReceiver(actionReceiver)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        stopTimer()
        notificationManager.cancelNotification()
    }

    private fun handleNotificationAction(action: String) {
        when (action) {
            StudyNotificationManager.ACTION_PAUSE -> pauseSession()
            StudyNotificationManager.ACTION_RESUME -> resumeSession()
            StudyNotificationManager.ACTION_ADD_PAGE -> incrementPage()
            StudyNotificationManager.ACTION_FINISH -> finishSession()
        }
    }

    // Controls
    fun startSession(subject: String, initialPage: Int) {
        val cleanSubject = subject.ifBlank { "General Study" }
        _activeSubject.value = cleanSubject
        _activePage.value = initialPage
        _elapsedSeconds.value = 0L
        _currentPageSeconds.value = 0L
        _isTracking.value = true
        _isPaused.value = false
        sessionStartTime = System.currentTimeMillis()

        viewModelScope.launch {
            val existing = repository.allStudyBooks.first().find { it.title.equals(cleanSubject, ignoreCase = true) }
            if (existing == null) {
                repository.insertStudyBook(
                    StudyBook(
                        title = cleanSubject,
                        lastPageRead = initialPage,
                        lastReadTimestamp = System.currentTimeMillis()
                    )
                )
            } else {
                repository.insertStudyBook(
                    existing.copy(
                        lastPageRead = initialPage,
                        lastReadTimestamp = System.currentTimeMillis()
                    )
                )
            }
        }

        startTimer()
    }

    fun pauseSession() {
        if (!_isTracking.value || _isPaused.value) return
        _isPaused.value = true
        stopTimer()
        updateNotification()
    }

    fun resumeSession() {
        if (!_isTracking.value || !_isPaused.value) return
        _isPaused.value = false
        startTimer()
    }

    fun incrementPage() {
        val book = _activeSubject.value
        val page = _activePage.value
        val seconds = _currentPageSeconds.value

        if (seconds > 0) {
            viewModelScope.launch {
                recordPageRevision(book, page, seconds)
            }
        }

        _activePage.value += 1
        _currentPageSeconds.value = 0L
        updateNotification()
    }

    fun decrementPage() {
        if (_activePage.value > 1) {
            val book = _activeSubject.value
            val page = _activePage.value
            val seconds = _currentPageSeconds.value

            if (seconds > 0) {
                viewModelScope.launch {
                    recordPageRevision(book, page, seconds)
                }
            }

            _activePage.value -= 1
            _currentPageSeconds.value = 0L
            updateNotification()
        }
    }

    fun switchActiveBookAndPage(newBook: String, newPage: Int) {
        val oldBook = _activeSubject.value
        val oldPage = _activePage.value
        val seconds = _currentPageSeconds.value

        viewModelScope.launch {
            if (seconds > 0) {
                recordPageRevision(oldBook, oldPage, seconds)
            }

            // Save old book progress
            if (oldBook.isNotBlank()) {
                val existingOld = repository.allStudyBooks.first().find { it.title.equals(oldBook, ignoreCase = true) }
                repository.insertStudyBook(
                    StudyBook(
                        title = oldBook,
                        lastPageRead = oldPage,
                        totalTimeSpentSeconds = (existingOld?.totalTimeSpentSeconds ?: 0L) + seconds,
                        lastReadTimestamp = System.currentTimeMillis()
                    )
                )
            }

            val cleanNewBook = newBook.ifBlank { "General Study" }
            val existingNew = repository.allStudyBooks.first().find { it.title.equals(cleanNewBook, ignoreCase = true) }
            repository.insertStudyBook(
                StudyBook(
                    title = cleanNewBook,
                    lastPageRead = newPage,
                    totalTimeSpentSeconds = existingNew?.totalTimeSpentSeconds ?: 0L,
                    lastReadTimestamp = System.currentTimeMillis()
                )
            )

            _activeSubject.value = cleanNewBook
            _activePage.value = newPage
            _currentPageSeconds.value = 0L
            updateNotification()
        }
    }

    private suspend fun recordPageRevision(book: String, page: Int, seconds: Long) {
        val existing = repository.getRevisionsForPage(book, page)
        val revisionNum = existing.size + 1
        val revision = PageRevision(
            bookTitle = book,
            pageNumber = page,
            durationSeconds = seconds,
            revisionNumber = revisionNum,
            timestamp = System.currentTimeMillis()
        )
        repository.insertPageRevision(revision)

        val existingBook = repository.allStudyBooks.first().find { it.title.equals(book, ignoreCase = true) }
        repository.insertStudyBook(
            StudyBook(
                title = book,
                lastPageRead = page,
                totalTimeSpentSeconds = (existingBook?.totalTimeSpentSeconds ?: 0L) + seconds,
                lastReadTimestamp = System.currentTimeMillis()
            )
        )
    }

    fun stopSession() {
        stopTimer()
        _isTracking.value = false
        _isPaused.value = false
        _elapsedSeconds.value = 0L
        _currentPageSeconds.value = 0L
        notificationManager.cancelNotification()
    }

    fun finishSession() {
        if (!_isTracking.value) return
        val pages = _activePage.value
        val seconds = _elapsedSeconds.value
        val lastPageSeconds = _currentPageSeconds.value
        val book = _activeSubject.value
        val durationMinutes = seconds.toDouble() / 60.0

        val avgPace = if (pages > 0) durationMinutes / pages else durationMinutes

        val log = StudyLog(
            date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()),
            startTime = sessionStartTime,
            endTime = System.currentTimeMillis(),
            pagesStudied = pages,
            durationMinutes = durationMinutes,
            paceMinutesPerPage = avgPace,
            subject = book,
            notes = "Studied $pages pages in ${String.format(Locale.getDefault(), "%.1f", durationMinutes)} mins."
        )

        viewModelScope.launch {
            if (lastPageSeconds > 0) {
                recordPageRevision(book, pages, lastPageSeconds)
            }
            repository.insertStudyLog(log)
            StudyWidgetProvider.triggerUpdate(context)
            stopSession()
        }
    }

    fun deleteStudyBook(title: String) {
        viewModelScope.launch {
            repository.deleteStudyBook(title)
        }
    }

    // Quick Manual Add Session
    fun logManualSession(subject: String, pages: Int, durationMins: Double, notes: String) {
        val avgPace = if (pages > 0) durationMins / pages else durationMins
        val currentTimestamp = System.currentTimeMillis()
        val log = StudyLog(
            date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()),
            startTime = currentTimestamp - (durationMins * 60 * 1000).toLong(),
            endTime = currentTimestamp,
            pagesStudied = pages,
            durationMinutes = durationMins,
            paceMinutesPerPage = avgPace,
            subject = subject.ifBlank { "General Study" },
            notes = notes
        )
        viewModelScope.launch {
            repository.insertStudyLog(log)
            StudyWidgetProvider.triggerUpdate(context)
        }
    }

    // Delete Log
    fun deleteStudyLog(log: StudyLog) {
        viewModelScope.launch {
            repository.deleteStudyLogById(log.id)
            StudyWidgetProvider.triggerUpdate(context)
        }
    }

    // Update Timeline Config
    fun saveTimelineSetting(startHour: Int, endHour: Int) {
        viewModelScope.launch {
            repository.updateTimelineSetting(TimelineSetting(id = 1, startHour = startHour, endHour = endHour))
        }
    }

    // Notes
    fun addNote(title: String, content: String) {
        viewModelScope.launch {
            repository.insertStudyNote(StudyNote(title = title, content = content))
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            repository.deleteStudyNoteById(noteId)
        }
    }

    // Sync Actions
    fun triggerDriveBackup() {
        viewModelScope.launch {
            googleDriveSyncManager.syncBackup()
        }
    }

    fun handleSyncRedirect(intent: Intent) {
        viewModelScope.launch {
            googleDriveSyncManager.handleRedirectIntent(intent)
        }
    }

    fun googleLogout() {
        googleDriveSyncManager.logout()
    }

    // Internals
    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                delay(1000)
                _elapsedSeconds.value += 1
                _currentPageSeconds.value += 1
                updateNotification()
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun updateNotification() {
        notificationManager.showActiveSessionNotification(
            subject = _activeSubject.value,
            elapsedSeconds = _elapsedSeconds.value,
            currentPage = _activePage.value,
            isPaused = _isPaused.value
        )
    }
}

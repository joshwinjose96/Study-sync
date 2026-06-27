package com.example.data.repository

import com.example.data.dao.StudyDao
import com.example.data.model.StudyLog
import com.example.data.model.StudyNote
import com.example.data.model.TimelineSetting
import com.example.data.model.StudyBook
import com.example.data.model.PageRevision
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

class StudyRepository(private val studyDao: StudyDao) {

    val allStudyLogs: Flow<List<StudyLog>> = studyDao.getAllStudyLogs()
    val timelineSetting: Flow<TimelineSetting?> = studyDao.getTimelineSetting()
    val allStudyNotes: Flow<List<StudyNote>> = studyDao.getAllStudyNotes()
    val allStudyBooks: Flow<List<StudyBook>> = studyDao.getAllStudyBooks()
    val allPageRevisions: Flow<List<PageRevision>> = studyDao.getAllPageRevisions()

    suspend fun insertStudyLog(log: StudyLog) {
        studyDao.insertStudyLog(log)
    }

    suspend fun deleteStudyLogById(id: Long) {
        studyDao.deleteStudyLogById(id)
    }

    suspend fun updateTimelineSetting(setting: TimelineSetting) {
        studyDao.insertTimelineSetting(setting)
    }

    suspend fun insertStudyNote(note: StudyNote) {
        studyDao.insertStudyNote(note)
    }

    suspend fun deleteStudyNoteById(id: Long) {
        studyDao.deleteStudyNoteById(id)
    }

    suspend fun insertStudyBook(book: StudyBook) {
        studyDao.insertStudyBook(book)
    }

    suspend fun deleteStudyBook(title: String) {
        studyDao.deleteStudyBook(title)
    }

    suspend fun insertPageRevision(revision: PageRevision) {
        studyDao.insertPageRevision(revision)
    }

    suspend fun getRevisionsForPage(bookTitle: String, pageNumber: Int): List<PageRevision> {
        return studyDao.getRevisionsForPage(bookTitle, pageNumber)
    }

    // Export entire database to a JSON string
    suspend fun exportToJson(): String {
        val logs = allStudyLogs.first()
        val setting = timelineSetting.first() ?: TimelineSetting()
        val notes = allStudyNotes.first()
        val books = allStudyBooks.first()
        val revisions = allPageRevisions.first()

        val json = JSONObject()

        // Serialize Study Logs
        val logsArray = JSONArray()
        for (log in logs) {
            val logObj = JSONObject().apply {
                put("id", log.id)
                put("date", log.date)
                put("startTime", log.startTime)
                put("endTime", log.endTime)
                put("pagesStudied", log.pagesStudied)
                put("durationMinutes", log.durationMinutes)
                put("paceMinutesPerPage", log.paceMinutesPerPage)
                put("subject", log.subject)
                put("notes", log.notes)
            }
            logsArray.put(logObj)
        }
        json.put("studyLogs", logsArray)

        // Serialize Settings
        val settingObj = JSONObject().apply {
            put("startHour", setting.startHour)
            put("endHour", setting.endHour)
        }
        json.put("settings", settingObj)

        // Serialize Study Notes
        val notesArray = JSONArray()
        for (note in notes) {
            val noteObj = JSONObject().apply {
                put("id", note.id)
                put("title", note.title)
                put("content", note.content)
                put("timestamp", note.timestamp)
            }
            notesArray.put(noteObj)
        }
        json.put("studyNotes", notesArray)

        // Serialize Study Books
        val booksArray = JSONArray()
        for (book in books) {
            val bookObj = JSONObject().apply {
                put("title", book.title)
                put("totalPages", book.totalPages)
                put("lastPageRead", book.lastPageRead)
                put("totalTimeSpentSeconds", book.totalTimeSpentSeconds)
                put("lastReadTimestamp", book.lastReadTimestamp)
            }
            booksArray.put(bookObj)
        }
        json.put("studyBooks", booksArray)

        // Serialize Page Revisions
        val revisionsArray = JSONArray()
        for (rev in revisions) {
            val revObj = JSONObject().apply {
                put("id", rev.id)
                put("bookTitle", rev.bookTitle)
                put("pageNumber", rev.pageNumber)
                put("durationSeconds", rev.durationSeconds)
                put("revisionNumber", rev.revisionNumber)
                put("timestamp", rev.timestamp)
            }
            revisionsArray.put(revObj)
        }
        json.put("pageRevisions", revisionsArray)

        return json.toString(4)
    }

    // Import and merge / replace from JSON string
    suspend fun importFromJson(jsonString: String): Boolean {
        return try {
            val json = JSONObject(jsonString)

            // Import Settings
            if (json.has("settings")) {
                val settingObj = json.getJSONObject("settings")
                val setting = TimelineSetting(
                    id = 1,
                    startHour = settingObj.optInt("startHour", 8),
                    endHour = settingObj.optInt("endHour", 20)
                )
                studyDao.insertTimelineSetting(setting)
            }

            // Import Study Logs
            if (json.has("studyLogs")) {
                val logsArray = json.getJSONArray("studyLogs")
                for (i in 0 until logsArray.length()) {
                    val logObj = logsArray.getJSONObject(i)
                    val log = StudyLog(
                        date = logObj.optString("date", ""),
                        startTime = logObj.optLong("startTime", 0L),
                        endTime = logObj.optLong("endTime", 0L),
                        pagesStudied = logObj.optInt("pagesStudied", 0),
                        durationMinutes = logObj.optDouble("durationMinutes", 0.0),
                        paceMinutesPerPage = logObj.optDouble("paceMinutesPerPage", 0.0),
                        subject = logObj.optString("subject", "General"),
                        notes = logObj.optString("notes", "")
                    )
                    studyDao.insertStudyLog(log)
                }
            }

            // Import Study Notes
            if (json.has("studyNotes")) {
                val notesArray = json.getJSONArray("studyNotes")
                for (i in 0 until notesArray.length()) {
                    val noteObj = notesArray.getJSONObject(i)
                    val note = StudyNote(
                        title = noteObj.optString("title", "Untitled"),
                        content = noteObj.optString("content", ""),
                        timestamp = noteObj.optLong("timestamp", System.currentTimeMillis())
                    )
                    studyDao.insertStudyNote(note)
                }
            }

            // Import Study Books
            if (json.has("studyBooks")) {
                val booksArray = json.getJSONArray("studyBooks")
                for (i in 0 until booksArray.length()) {
                    val bookObj = booksArray.getJSONObject(i)
                    val book = StudyBook(
                        title = bookObj.optString("title", ""),
                        totalPages = bookObj.optInt("totalPages", 0),
                        lastPageRead = bookObj.optInt("lastPageRead", 0),
                        totalTimeSpentSeconds = bookObj.optLong("totalTimeSpentSeconds", 0L),
                        lastReadTimestamp = bookObj.optLong("lastReadTimestamp", System.currentTimeMillis())
                    )
                    if (book.title.isNotEmpty()) {
                        studyDao.insertStudyBook(book)
                    }
                }
            }

            // Import Page Revisions
            if (json.has("pageRevisions")) {
                val revsArray = json.getJSONArray("pageRevisions")
                for (i in 0 until revsArray.length()) {
                    val revObj = revsArray.getJSONObject(i)
                    val rev = PageRevision(
                        bookTitle = revObj.optString("bookTitle", ""),
                        pageNumber = revObj.optInt("pageNumber", 0),
                        durationSeconds = revObj.optLong("durationSeconds", 0L),
                        revisionNumber = revObj.optInt("revisionNumber", 1),
                        timestamp = revObj.optLong("timestamp", System.currentTimeMillis())
                    )
                    if (rev.bookTitle.isNotEmpty()) {
                        studyDao.insertPageRevision(rev)
                    }
                }
            }

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}

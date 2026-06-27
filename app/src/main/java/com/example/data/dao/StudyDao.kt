package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.StudyLog
import com.example.data.model.StudyNote
import com.example.data.model.TimelineSetting
import com.example.data.model.StudyBook
import com.example.data.model.PageRevision
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    @Query("SELECT * FROM study_logs ORDER BY startTime DESC")
    fun getAllStudyLogs(): Flow<List<StudyLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyLog(log: StudyLog)

    @Query("DELETE FROM study_logs WHERE id = :id")
    suspend fun deleteStudyLogById(id: Long)

    @Query("SELECT * FROM timeline_settings WHERE id = 1 LIMIT 1")
    fun getTimelineSetting(): Flow<TimelineSetting?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimelineSetting(setting: TimelineSetting)

    @Query("SELECT * FROM study_notes ORDER BY timestamp DESC")
    fun getAllStudyNotes(): Flow<List<StudyNote>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyNote(note: StudyNote)

    @Query("DELETE FROM study_notes WHERE id = :id")
    suspend fun deleteStudyNoteById(id: Long)

    @Query("SELECT * FROM study_books ORDER BY lastReadTimestamp DESC")
    fun getAllStudyBooks(): Flow<List<StudyBook>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyBook(book: StudyBook)

    @Query("DELETE FROM study_books WHERE title = :title")
    suspend fun deleteStudyBook(title: String)

    @Query("SELECT * FROM page_revisions ORDER BY timestamp DESC")
    fun getAllPageRevisions(): Flow<List<PageRevision>>

    @Query("SELECT * FROM page_revisions WHERE bookTitle = :bookTitle AND pageNumber = :pageNumber")
    suspend fun getRevisionsForPage(bookTitle: String, pageNumber: Int): List<PageRevision>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPageRevision(revision: PageRevision)
}

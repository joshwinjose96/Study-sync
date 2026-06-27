package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_logs")
data class StudyLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val startTime: Long, // timestamp
    val endTime: Long, // timestamp
    val pagesStudied: Int,
    val durationMinutes: Double,
    val paceMinutesPerPage: Double,
    val subject: String,
    val notes: String = ""
)

@Entity(tableName = "timeline_settings")
data class TimelineSetting(
    @PrimaryKey val id: Int = 1, // Single row for settings
    val startHour: Int = 8, // 8 AM
    val endHour: Int = 20 // 8 PM
)

@Entity(tableName = "study_notes")
data class StudyNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_books")
data class StudyBook(
    @PrimaryKey val title: String,
    val totalPages: Int = 0,
    val lastPageRead: Int = 0,
    val totalTimeSpentSeconds: Long = 0,
    val lastReadTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "page_revisions")
data class PageRevision(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookTitle: String,
    val pageNumber: Int,
    val durationSeconds: Long,
    val revisionNumber: Int,
    val timestamp: Long = System.currentTimeMillis()
)


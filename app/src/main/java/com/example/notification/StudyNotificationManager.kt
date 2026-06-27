package com.example.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

class StudyNotificationManager(private val context: Context) {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val CHANNEL_ID = "study_session_channel"
        const val NOTIFICATION_ID = 4004
        const val ACTION_PAUSE = "com.example.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.ACTION_RESUME"
        const val ACTION_ADD_PAGE = "com.example.ACTION_ADD_PAGE"
        const val ACTION_FINISH = "com.example.ACTION_FINISH"
    }

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Active Study Session"
            val descriptionText = "Displays status and quick controls for ongoing study sessions."
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun showActiveSessionNotification(
        subject: String,
        elapsedSeconds: Long,
        currentPage: Int,
        isPaused: Boolean
    ) {
        val minutes = elapsedSeconds / 60
        val seconds = elapsedSeconds % 60
        val timeString = String.format("%02d:%02d", minutes, seconds)

        // Intent to open Main App
        val contentIntent = Intent(context, MainActivity::class.java).let { intent ->
            PendingIntent.getActivity(
                context, 
                0, 
                intent, 
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        // Action Intents
        val pauseResumeIntent = Intent(context, StudyActionReceiver::class.java).apply {
            action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
        }
        val pauseResumePendingIntent = PendingIntent.getBroadcast(
            context,
            1,
            pauseResumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val addPageIntent = Intent(context, StudyActionReceiver::class.java).apply {
            action = ACTION_ADD_PAGE
        }
        val addPagePendingIntent = PendingIntent.getBroadcast(
            context,
            2,
            addPageIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val finishIntent = Intent(context, StudyActionReceiver::class.java).apply {
            action = ACTION_FINISH
        }
        val finishPendingIntent = PendingIntent.getBroadcast(
            context,
            3,
            finishIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseResumeLabel = if (isPaused) "Resume" else "Pause"
        val statusText = if (isPaused) "Paused • $timeString" else "Studying • $timeString"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground) // Use default launcher icon foreground for notification
            .setContentTitle("Session: $subject")
            .setContentText("Page $currentPage • $statusText")
            .setOngoing(!isPaused)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .addAction(
                if (isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                pauseResumeLabel,
                pauseResumePendingIntent
            )
            .addAction(
                android.R.drawable.ic_input_add,
                "+1 Page",
                addPagePendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_save,
                "Finish",
                finishPendingIntent
            )
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    fun cancelNotification() {
        notificationManager.cancel(NOTIFICATION_ID)
    }
}

class StudyActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Broadcast local intents that our StudyViewModel or Service will listen to
        val localIntent = Intent("com.example.STUDY_ACTION_UPDATE").apply {
            putExtra("action", intent.action)
        }
        context.sendBroadcast(localIntent)
    }
}

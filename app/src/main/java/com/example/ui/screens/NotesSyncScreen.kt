package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StudyNote
import com.example.sync.GoogleDriveSyncManager
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun NotesSyncScreen(
    notes: List<StudyNote>,
    syncState: GoogleDriveSyncManager.SyncState,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onLoginDrive: () -> Unit,
    onLogoutDrive: () -> Unit,
    onSyncDrive: () -> Unit
) {
    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }
    var showAddNoteSection by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Title & Description
        item {
            Column {
                Text(
                    text = "Sync & Study Notes",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Store study journals, key formulas, and backup your logs securely to your Google Drive account.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Google Drive Sync Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Google Drive Sync",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Cloud",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Display State-specific views
                    when (syncState) {
                        is GoogleDriveSyncManager.SyncState.Idle -> {
                            Text(
                                text = "Keep your study logs and notes consistent across all your devices by backing them up to Google Drive.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onLoginDrive,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("google_drive_login_btn")
                            ) {
                                Icon(imageVector = Icons.Default.Login, contentDescription = "Login")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Connect Google Drive")
                            }
                        }
                        is GoogleDriveSyncManager.SyncState.Authorizing -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Authorizing in browser...", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        is GoogleDriveSyncManager.SyncState.Authorized -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Connected as: ${syncState.email}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onSyncDrive,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("google_drive_sync_now_btn"),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(imageVector = Icons.Default.Sync, contentDescription = "Sync")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Sync Now")
                                    }

                                    OutlinedButton(
                                        onClick = onLogoutDrive,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("google_drive_logout_btn")
                                    ) {
                                        Icon(imageVector = Icons.Default.Logout, contentDescription = "Logout")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Disconnect")
                                    }
                                }
                            }
                        }
                        is GoogleDriveSyncManager.SyncState.Syncing -> {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Syncing logs and notes to Drive...", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        is GoogleDriveSyncManager.SyncState.Success -> {
                            Text(
                                text = "Success: ${syncState.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF4CAF50),
                                fontWeight = FontWeight.Bold
                            )
                            Button(
                                onClick = onSyncDrive,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Sync Again")
                            }
                        }
                        is GoogleDriveSyncManager.SyncState.Error -> {
                            Text(
                                text = "Error: ${syncState.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                            Button(
                                onClick = onSyncDrive,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Retry Sync")
                            }
                        }
                    }
                }
            }
        }

        // Notes Section Title
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Study Notes & Journals",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = { showAddNoteSection = !showAddNoteSection }
                ) {
                    Icon(
                        imageVector = if (showAddNoteSection) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "Toggle note section"
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showAddNoteSection) "Close" else "Add Note")
                }
            }
        }

        // Add Note collapsible form
        item {
            AnimatedVisibility(visible = showAddNoteSection) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = noteTitle,
                            onValueChange = { noteTitle = it },
                            label = { Text("Note Title") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("note_title_input"),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = noteContent,
                            onValueChange = { noteContent = it },
                            label = { Text("Note Content / Summary / Formula") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp)
                                .testTag("note_content_input")
                        )

                        Button(
                            onClick = {
                                if (noteTitle.isNotBlank() && noteContent.isNotBlank()) {
                                    onAddNote(noteTitle, noteContent)
                                    noteTitle = ""
                                    noteContent = ""
                                    showAddNoteSection = false
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_note_btn")
                        ) {
                            Text("Save Note")
                        }
                    }
                }
            }
        }

        if (notes.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No study notes written yet.\nTap 'Add Note' to jot down key concepts!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(notes) { note ->
                StudyNoteItem(
                    note = note,
                    onDelete = { onDeleteNote(note.id) }
                )
            }
        }
    }
}

@Composable
fun StudyNoteItem(
    note: StudyNote,
    onDelete: () -> Unit
) {
    val dateStr = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()).format(Date(note.timestamp))
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(24.dp)
                        .testTag("delete_note_${note.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Note",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = note.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = dateStr,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

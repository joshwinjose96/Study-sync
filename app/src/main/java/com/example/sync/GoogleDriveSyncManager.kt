package com.example.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.data.repository.StudyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

class GoogleDriveSyncManager(
    private val context: Context,
    private val repository: StudyRepository
) {
    private val sharedPrefs = context.getSharedPreferences("google_drive_sync_prefs", Context.MODE_PRIVATE)
    private val client = OkHttpClient()

    // Replace with standard client ID or let user use standard credential
    // For local dev, a client id is typically configured or resolved.
    private val CLIENT_ID = "101428891211-dummy-android-client-id.apps.googleusercontent.com" 
    private val REDIRECT_URI = "com.example://oauth2redirect"

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState

    sealed interface SyncState {
        object Idle : SyncState
        object Authorizing : SyncState
        data class Authorized(val email: String) : SyncState
        object Syncing : SyncState
        data class Success(val message: String) : SyncState
        data class Error(val message: String) : SyncState
    }

    init {
        val email = sharedPrefs.getString("user_email", null)
        val token = getAccessToken()
        if (token != null && email != null) {
            _syncState.value = SyncState.Authorized(email)
        }
    }

    fun getAccessToken(): String? = sharedPrefs.getString("access_token", null)
    private fun getRefreshToken(): String? = sharedPrefs.getString("refresh_token", null)

    fun isAuthorized(): Boolean = getAccessToken() != null

    // Launch authorization flow
    fun startAuthorization() {
        _syncState.value = SyncState.Authorizing
        val authUrl = Uri.parse("https://accounts.google.com/o/oauth2/v2/auth").buildUpon()
            .appendQueryParameter("client_id", CLIENT_ID)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", "https://www.googleapis.com/auth/drive.file https://www.googleapis.com/auth/userinfo.email")
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .build()

        val intent = Intent(Intent.ACTION_VIEW, authUrl).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    // Process redirect intent
    suspend fun handleRedirectIntent(intent: Intent): Boolean = withContext(Dispatchers.IO) {
        val data: Uri? = intent.data
        if (data != null && data.toString().startsWith(REDIRECT_URI)) {
            val code = data.getQueryParameter("code")
            if (code != null) {
                return@withContext exchangeCodeForTokens(code)
            }
        }
        return@withContext false
    }

    private suspend fun exchangeCodeForTokens(code: String): Boolean = withContext(Dispatchers.IO) {
        val formBody = ("code=$code" +
                "&client_id=$CLIENT_ID" +
                "&redirect_uri=$REDIRECT_URI" +
                "&grant_type=authorization_code").toRequestBody("application/x-www-form-urlencoded".toMediaType())

        val request = Request.Builder()
            .url("https://oauth2.googleapis.com/token")
            .post(formBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext false
                    val json = JSONObject(body)
                    val accessToken = json.getString("access_token")
                    val refreshToken = json.optString("refresh_token")

                    sharedPrefs.edit().apply {
                        putString("access_token", accessToken)
                        if (refreshToken.isNotEmpty()) {
                            putString("refresh_token", refreshToken)
                        }
                    }.apply()

                    fetchUserProfile(accessToken)
                    return@withContext true
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        _syncState.value = SyncState.Error("Failed to authenticate.")
        false
    }

    private fun fetchUserProfile(accessToken: String) {
        val request = Request.Builder()
            .url("https://www.googleapis.com/oauth2/v3/userinfo")
            .header("Authorization", "Bearer $accessToken")
            .build()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string() ?: return@launch
                        val json = JSONObject(body)
                        val email = json.optString("email", "Google Drive User")
                        sharedPrefs.edit().putString("user_email", email).apply()
                        _syncState.value = SyncState.Authorized(email)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Refresh token if expired
    private suspend fun refreshAccessToken(): String? = withContext(Dispatchers.IO) {
        val refreshToken = getRefreshToken() ?: return@withContext null
        val formBody = ("refresh_token=$refreshToken" +
                "&client_id=$CLIENT_ID" +
                "&grant_type=refresh_token").toRequestBody("application/x-www-form-urlencoded".toMediaType())

        val request = Request.Builder()
            .url("https://oauth2.googleapis.com/token")
            .post(formBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return@withContext null
                    val json = JSONObject(body)
                    val newAccessToken = json.getString("access_token")
                    sharedPrefs.edit().putString("access_token", newAccessToken).apply()
                    return@withContext newAccessToken
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        null
    }

    // Sync backup to Google Drive
    suspend fun syncBackup(): Boolean = withContext(Dispatchers.IO) {
        _syncState.value = SyncState.Syncing
        var token = getAccessToken() ?: return@withContext false

        // Attempt sync. If 401, refresh token and try once more.
        var success = performDriveSync(token)
        if (!success) {
            val refreshedToken = refreshAccessToken()
            if (refreshedToken != null) {
                success = performDriveSync(refreshedToken)
            }
        }

        if (success) {
            val email = sharedPrefs.getString("user_email", "Google Drive User") ?: ""
            _syncState.value = SyncState.Authorized(email)
        } else {
            _syncState.value = SyncState.Error("Sync failed. Check connection or authorization.")
        }
        success
    }

    private suspend fun performDriveSync(accessToken: String): Boolean {
        try {
            val localJson = repository.exportToJson()

            // 1. Search for existing backup file
            val searchRequest = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?q=name='StudyTracker_Backup.json' and trashed=false&fields=files(id)")
                .header("Authorization", "Bearer $accessToken")
                .build()

            var fileId: String? = null
            client.newCall(searchRequest).execute().use { response ->
                if (response.code == 401) return false
                if (response.isSuccessful) {
                    val body = response.body?.string()
                    val files = JSONObject(body ?: "").optJSONArray("files")
                    if (files != null && files.length() > 0) {
                        fileId = files.getJSONObject(0).getString("id")
                    }
                }
            }

            if (fileId != null) {
                // 2. File exists: Download current remote backup and merge
                val downloadRequest = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                    .header("Authorization", "Bearer $accessToken")
                    .build()

                var remoteJson: String? = null
                client.newCall(downloadRequest).execute().use { response ->
                    if (response.isSuccessful) {
                        remoteJson = response.body?.string()
                    }
                }

                if (remoteJson != null) {
                    // Import/merge remote to local database
                    repository.importFromJson(remoteJson!!)
                }

                // 3. Upload updated consolidated state back to Drive
                val updatedJson = repository.exportToJson()
                val uploadRequest = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files/$fileId?uploadType=media")
                    .patch(updatedJson.toRequestBody("application/json".toMediaType()))
                    .header("Authorization", "Bearer $accessToken")
                    .build()

                client.newCall(uploadRequest).execute().use { response ->
                    return response.isSuccessful
                }
            } else {
                // 4. File does not exist: Create a new file
                val metadata = JSONObject().apply {
                    put("name", "StudyTracker_Backup.json")
                    put("mimeType", "application/json")
                }.toString()

                val createRequest = Request.Builder()
                    .url("https://www.googleapis.com/drive/v3/files")
                    .post(metadata.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                    .header("Authorization", "Bearer $accessToken")
                    .build()

                client.newCall(createRequest).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string()
                        fileId = JSONObject(body ?: "").getString("id")
                    }
                }

                if (fileId != null) {
                    // Upload the JSON data to the newly created file
                    val uploadRequest = Request.Builder()
                        .url("https://www.googleapis.com/upload/drive/v3/files/$fileId?uploadType=media")
                        .patch(localJson.toRequestBody("application/json".toMediaType()))
                        .header("Authorization", "Bearer $accessToken")
                        .build()

                    client.newCall(uploadRequest).execute().use { response ->
                        return response.isSuccessful
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return false
    }

    fun logout() {
        sharedPrefs.edit().clear().apply()
        _syncState.value = SyncState.Idle
    }
}

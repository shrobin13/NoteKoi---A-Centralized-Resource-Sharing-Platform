package com.notekoi.feature.upload

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.notekoi.core.network.CompleteUploadRequest
import com.notekoi.core.network.InitUploadRequest
import com.notekoi.core.network.NoteKoiApi
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.util.concurrent.TimeUnit

@HiltWorker
class UploadWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val api: NoteKoiApi,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val uriString = inputData.getString(KEY_FILE_URI) ?: return Result.failure()
        val fileName = inputData.getString(KEY_FILE_NAME) ?: "upload.bin"
        val mimeType = inputData.getString(KEY_MIME_TYPE) ?: "application/octet-stream"
        val title = inputData.getString(KEY_TITLE) ?: return Result.failure()
        val resourceType = inputData.getString(KEY_RESOURCE_TYPE) ?: return Result.failure()
        val courseId = inputData.getString(KEY_COURSE_ID) ?: return Result.failure()
        val folderId = inputData.getString(KEY_FOLDER_ID)
        val audience = inputData.getString(KEY_AUDIENCE)
        val tags = inputData.getString(KEY_TAGS)
        val isProtected = inputData.getBoolean(KEY_IS_PROTECTED, false)
        val description = inputData.getString(KEY_DESCRIPTION)
        val categoryId = inputData.getString(KEY_CATEGORY_ID)
        val semesterCourseId = inputData.getString(KEY_SEMESTER_COURSE_ID)
        val sessionIds = inputData.getString(KEY_SESSION_IDS)

        val notificationId = id.hashCode()
        runCatching { setForeground(createForegroundInfo(notificationId, title, 0, indeterminate = true)) }
        setProgress(
            workDataOf(
                KEY_TITLE to title,
                KEY_FILE_NAME to fileName,
                KEY_PROGRESS to 0,
                KEY_STAGE to "Preparing upload...",
            ),
        )

        var lastNotifiedProgress = -1
        var lastNotifiedAtMs = 0L

        suspend fun publishProgress(progressPercent: Int, stage: String = "Uploading...") {
            val clamped = progressPercent.coerceIn(0, 100)
            val now = System.currentTimeMillis()
            if (clamped == lastNotifiedProgress && now - lastNotifiedAtMs < 400L) return
            if (clamped - lastNotifiedProgress < 3 && clamped < 100 && now - lastNotifiedAtMs < 400L) return
            lastNotifiedProgress = clamped
            lastNotifiedAtMs = now
            setProgress(
                workDataOf(
                    KEY_TITLE to title,
                    KEY_FILE_NAME to fileName,
                    KEY_PROGRESS to clamped,
                    KEY_STAGE to stage,
                ),
            )
            updateNotification(notificationId, title, clamped, indeterminate = false, text = "$stage $clamped%")
        }

        return runCatching {
            val tokenResp = api.uploadToken().data
            val uri = Uri.parse(uriString)
            val bytes = if (uri.scheme == "file") {
                val file = java.io.File(uri.path ?: uri.schemeSpecificPart)
                if (file.exists()) file.readBytes() else null
            } else {
                appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } ?: error("Cannot read selected file ($fileName)")

            val fileSize = bytes.size.toLong()
            publishProgress(5, "Initializing upload...")

            val initResp = api.initUpload(
                "Bearer ${tokenResp.token}",
                InitUploadRequest(
                    fileName = fileName,
                    mimeType = mimeType,
                    sizeBytes = fileSize,
                    isProtected = isProtected,
                ),
            ).data

            val sessionUri = initResp.sessionUri
            if (initResp.mode == "DIRECT_DRIVE" && !sessionUri.isNullOrBlank()) {
                val driveFileId = uploadToDriveInChunks(
                    sessionUri = sessionUri,
                    bytes = bytes,
                    mimeType = mimeType,
                    onProgress = { progressPercent ->
                        publishProgress(progressPercent, "Uploading...")
                    },
                )

                publishProgress(100, "Finalizing...")
                val tagList = tags?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                val sessionList = sessionIds?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }

                api.completeUpload(
                    "Bearer ${tokenResp.token}",
                    CompleteUploadRequest(
                        uploadSessionId = initResp.uploadSessionId,
                        driveFileId = driveFileId,
                        title = title,
                        resourceType = resourceType,
                        courseId = courseId,
                        description = description,
                        tags = tagList,
                        audience = audience,
                        isProtected = isProtected,
                        folderId = folderId,
                        semesterCourseId = semesterCourseId,
                        categoryId = categoryId,
                        sessionIds = sessionList,
                    ),
                )
            } else {
                val fileBody = ProgressRequestBody(
                    bytes = bytes,
                    contentType = mimeType.toMediaType(),
                    onProgress = { pct ->
                        setProgressAsync(
                            workDataOf(
                                KEY_TITLE to title,
                                KEY_FILE_NAME to fileName,
                                KEY_PROGRESS to pct,
                                KEY_STAGE to "Uploading...",
                            ),
                        )
                        updateNotification(notificationId, title, pct, indeterminate = false, text = "Uploading... $pct%")
                    },
                )
                val filePart = MultipartBody.Part.createFormData("file", fileName, fileBody)

                val textPlain = "text/plain".toMediaType()
                val fields = buildMap<String, RequestBody> {
                    put("title", title.toRequestBody(textPlain))
                    put("resourceType", resourceType.toRequestBody(textPlain))
                    put("courseId", courseId.toRequestBody(textPlain))
                    put("isProtected", isProtected.toString().toRequestBody(textPlain))
                    folderId?.takeIf { it.isNotBlank() }?.let { put("folderId", it.toRequestBody(textPlain)) }
                    audience?.takeIf { it.isNotBlank() }?.let { put("audience", it.toRequestBody(textPlain)) }
                    tags?.takeIf { it.isNotBlank() }?.let { put("tags", it.toRequestBody(textPlain)) }
                    description?.takeIf { it.isNotBlank() }?.let { put("description", it.toRequestBody(textPlain)) }
                    categoryId?.takeIf { it.isNotBlank() }?.let { put("categoryId", it.toRequestBody(textPlain)) }
                    semesterCourseId?.takeIf { it.isNotBlank() }?.let { put("semesterCourseId", it.toRequestBody(textPlain)) }
                    sessionIds?.takeIf { it.isNotBlank() }?.let { put("sessionIds", it.toRequestBody(textPlain)) }
                }

                api.uploadResource("Bearer ${tokenResp.token}", filePart, fields)
            }
        }.fold(
            onSuccess = {
                val uri = Uri.parse(uriString)
                if (uri.scheme == "file") {
                    java.io.File(uri.path ?: uri.schemeSpecificPart).delete()
                }
                postTerminalNotification(notificationId + 1, "Uploaded: $title", fileName)
                Result.success(
                    workDataOf(
                        KEY_TITLE to title,
                        KEY_FILE_NAME to fileName,
                    ),
                )
            },
            onFailure = { err ->
                if (err is CancellationException) throw err
                android.util.Log.e("UploadWorker", "UploadWorker failed for $fileName ($uriString)", err)
                val serverMsg = if (err is retrofit2.HttpException) {
                    val errBody = err.response()?.errorBody()?.string()
                    runCatching {
                        val json = JSONObject(errBody ?: "")
                        val msg = json.optString("message")
                        val errors = json.optJSONArray("errors")
                        if (errors != null && errors.length() > 0) {
                            val firstErr = errors.getJSONObject(0)
                            "${msg}: ${firstErr.optString("message")}"
                        } else {
                            msg
                        }
                    }.getOrNull()
                } else null

                val friendlyError = when {
                    !serverMsg.isNullOrBlank() -> serverMsg
                    err is SecurityException || err.message?.contains("Cannot read selected file") == true ->
                        "File access permission expired. Tap Dismiss and select the file again via + Upload."
                    else -> err.message ?: "Upload failed"
                }
                postTerminalNotification(notificationId + 1, "Upload failed: $title", friendlyError)
                Result.failure(
                    workDataOf(
                        KEY_ERROR to friendlyError,
                        KEY_FILE_URI to uriString,
                        KEY_FILE_NAME to fileName,
                        KEY_MIME_TYPE to mimeType,
                        KEY_TITLE to title,
                        KEY_RESOURCE_TYPE to resourceType,
                        KEY_COURSE_ID to courseId,
                        KEY_FOLDER_ID to folderId,
                        KEY_AUDIENCE to audience,
                        KEY_TAGS to tags,
                        KEY_IS_PROTECTED to isProtected,
                        KEY_DESCRIPTION to description,
                        KEY_CATEGORY_ID to categoryId,
                        KEY_SEMESTER_COURSE_ID to semesterCourseId,
                        KEY_SESSION_IDS to sessionIds,
                    ),
                )
            },
        )
    }

    private suspend fun uploadToDriveInChunks(
        sessionUri: String,
        bytes: ByteArray,
        mimeType: String,
        onProgress: suspend (progressPercent: Int) -> Unit,
    ): String {
        val client = OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        val totalSize = bytes.size.toLong()
        val chunkSize = 4 * 1024 * 1024 // 4 MiB chunks for Google Drive
        var uploadedBytes = 0L
        var driveFileId: String? = null

        while (uploadedBytes < totalSize) {
            val currentChunkSize = minOf(chunkSize.toLong(), totalSize - uploadedBytes).toInt()
            val start = uploadedBytes
            val end = uploadedBytes + currentChunkSize - 1

            val chunkBytes = bytes.copyOfRange(uploadedBytes.toInt(), (uploadedBytes + currentChunkSize).toInt())
            val chunkBody = chunkBytes.toRequestBody(mimeType.toMediaType())

            val request = Request.Builder()
                .url(sessionUri)
                .put(chunkBody)
                .header("Content-Type", mimeType)
                .header("Content-Length", currentChunkSize.toString())
                .header("Content-Range", "bytes $start-$end/$totalSize")
                .build()

            val response = client.newCall(request).execute()
            val code = response.code
            val bodyString = response.body?.string() ?: ""

            if (end + 1 < totalSize) {
                if (code != 308 && code != 200 && code != 201) {
                    error("Google Drive upload chunk failed at $start-$end/$totalSize with HTTP $code: $bodyString")
                }
            } else {
                if (code != 200 && code != 201) {
                    error("Google Drive upload failed on final chunk with HTTP $code: $bodyString")
                }
                val json = JSONObject(bodyString)
                driveFileId = json.getString("id")
            }

            uploadedBytes += currentChunkSize
            val progress = ((uploadedBytes.toDouble() / totalSize) * 100).toInt()
            onProgress(progress)
        }

        return driveFileId ?: error("Drive upload response missing file ID")
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val title = inputData.getString(KEY_TITLE) ?: "NoteKoi Upload"
        return createForegroundInfo(id.hashCode(), title, 0, indeterminate = true)
    }

    private fun ensureUploadChannel() {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Uploads",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Background file upload progress"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun createForegroundInfo(
        notificationId: Int,
        title: String,
        progress: Int,
        indeterminate: Boolean,
        text: String = if (indeterminate) "Preparing upload..." else "Uploading... $progress%",
    ): ForegroundInfo {
        ensureUploadChannel()
        val notification = NotificationCompat.Builder(appContext, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("Uploading: $title")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .build()
        return ForegroundInfo(notificationId, notification)
    }

    private fun updateNotification(
        notificationId: Int,
        title: String,
        progress: Int,
        indeterminate: Boolean,
        text: String,
    ) {
        if (!canPostNotifications()) return
        ensureUploadChannel()
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(appContext, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("Uploading: $title")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .build()
        manager.notify(notificationId, notification)
    }

    private fun postTerminalNotification(
        notificationId: Int,
        title: String,
        text: String,
    ) {
        if (!canPostNotifications()) return
        ensureUploadChannel()
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(appContext, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        manager.notify(notificationId, notification)
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private class ProgressRequestBody(
        private val bytes: ByteArray,
        private val contentType: MediaType,
        private val onProgress: (Int) -> Unit,
    ) : RequestBody() {
        override fun contentType(): MediaType = contentType
        override fun contentLength(): Long = bytes.size.toLong()

        override fun writeTo(sink: BufferedSink) {
            val total = bytes.size.toLong().coerceAtLeast(1L)
            var offset = 0
            var lastReported = -1
            val chunkSize = 16 * 1024
            while (offset < bytes.size) {
                val len = minOf(chunkSize, bytes.size - offset)
                sink.write(bytes, offset, len)
                offset += len
                val pct = ((offset.toDouble() / total) * 100).toInt().coerceIn(0, 100)
                if (pct - lastReported >= 5 || pct == 100) {
                    lastReported = pct
                    onProgress(pct)
                }
            }
        }
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "notekoi_uploads"
        const val TAG_UPLOAD = "notekoi_upload"
        const val KEY_FILE_URI = "file_uri"
        const val KEY_FILE_NAME = "file_name"
        const val KEY_MIME_TYPE = "mime_type"
        const val KEY_TITLE = "title"
        const val KEY_PROGRESS = "progress"
        const val KEY_STAGE = "stage"
        const val KEY_RESOURCE_TYPE = "resource_type"
        const val KEY_COURSE_ID = "course_id"
        const val KEY_FOLDER_ID = "folder_id"
        const val KEY_AUDIENCE = "audience"
        const val KEY_TAGS = "tags"
        const val KEY_IS_PROTECTED = "is_protected"
        const val KEY_DESCRIPTION = "description"
        const val KEY_CATEGORY_ID = "category_id"
        const val KEY_SEMESTER_COURSE_ID = "semester_course_id"
        const val KEY_SESSION_IDS = "session_ids"
        const val KEY_ERROR = "error"
    }
}

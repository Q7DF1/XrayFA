package com.android.xrayfa.core

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException

/** Handles Android SAF file export and FileProvider system sharing for diagnostic logs. */
object AndroidLogExporter {
    private const val TAG = "AndroidLogExporter"
    private const val LOGS_CACHE_SUBDIR = "logs"
    private const val MAX_RETAINED_SHARED_FILES = 5
    private const val STALE_FILE_AGE_MS = 24L * 60L * 60L * 1000L

    fun saveToUri(context: Context, uri: Uri, payload: String): Boolean =
        runCatching {
            val stream =
                context.contentResolver.openOutputStream(uri, "wt")
                    ?: context.contentResolver.openOutputStream(uri)
                    ?: throw IOException("ContentResolver returned null OutputStream")
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }
            true
        }.onFailure { error ->
            Log.e(TAG, "Failed to save diagnostic log to SAF Uri", error)
        }.getOrDefault(false)

    fun writeSharedLogFile(context: Context, fileName: String, payload: String): File? =
        runCatching {
            val safeName = sanitizeFileName(fileName)
            val logsDir = File(context.cacheDir, LOGS_CACHE_SUBDIR)
            if (!logsDir.exists() && !logsDir.mkdirs()) {
                throw IOException("Failed to create cache logs directory")
            }
            pruneExcessFiles(logsDir, keepLatest = MAX_RETAINED_SHARED_FILES - 1)
            val outFile = File(logsDir, safeName)
            outFile.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }
            outFile
        }.onFailure { error ->
            Log.e(TAG, "Failed to write shared diagnostic log file", error)
        }.getOrNull()

    fun launchShareSheet(context: Context, file: File, chooserTitle: String): Boolean =
        runCatching {
            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, file)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                putExtra(Intent.EXTRA_TITLE, file.name)
                clipData = ClipData.newUri(context.contentResolver, file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            true
        }.onFailure { error ->
            Log.e(TAG, "Failed to launch share sheet for diagnostic log", error)
        }.getOrDefault(false)

    /** Removes exported cache files older than 24 hours on app startup. */
    fun pruneStaleExportedLogs(context: Context) {
        runCatching {
            val logsDir = File(context.cacheDir, LOGS_CACHE_SUBDIR)
            if (!logsDir.isDirectory) return
            val cutoff = System.currentTimeMillis() - STALE_FILE_AGE_MS
            logsDir.listFiles()?.forEach { file ->
                if (file.isFile && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
    }

    private fun pruneExcessFiles(logsDir: File, keepLatest: Int) {
        val existing = logsDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (existing.size <= keepLatest) return
        existing.drop(keepLatest).forEach { it.delete() }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9._-]"), "_").trimStart('.')
        return cleaned.ifBlank { "xrayfa-log.txt" }
    }
}

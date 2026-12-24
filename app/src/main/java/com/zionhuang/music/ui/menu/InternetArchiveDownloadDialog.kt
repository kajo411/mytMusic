package com.zionhuang.music.ui.menu

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

private data class ArchiveAudioFile(
    val title: String,
    val artist: String,
    val fileName: String,
    val mimeType: String,
    val license: String,
    val downloadUrl: String,
)

private object InternetArchiveSource {
    private val client = OkHttpClient()

    suspend fun findExact(title: String, artist: String, durationSeconds: Int): ArchiveAudioFile? =
        withContext(Dispatchers.IO) {
            val query = "mediatype:audio AND title:\"$title\" AND creator:\"$artist\""
            val searchUrl = "https://archive.org/advancedsearch.php?q=${URLEncoder.encode(query, "UTF-8")}" +
                "&fl[]=identifier&rows=12&page=1&output=json"
            val searchJson = getJson(searchUrl)
            val docs = searchJson.optJSONObject("response")?.optJSONArray("docs") ?: return@withContext null

            for (index in 0 until docs.length()) {
                val identifier = docs.optJSONObject(index)?.optString("identifier").orEmpty()
                if (identifier.isBlank()) continue

                val item = getJson("https://archive.org/metadata/$identifier")
                val metadata = item.optJSONObject("metadata") ?: continue
                val itemTitle = metadata.optString("title")
                val itemArtist = metadata.opt("creator").asText()
                val license = metadata.optString("licenseurl").ifBlank { metadata.optString("rights") }

                if (normalize(itemTitle) != normalize(title)) continue
                if (normalize(itemArtist) != normalize(artist)) continue
                if (!isDownloadLicenseAllowed(license)) continue

                val itemDuration = metadata.optString("length").toDoubleOrNull()
                if (durationSeconds > 0 && itemDuration != null) {
                    val tolerance = maxOf(3.0, durationSeconds * 0.02)
                    if (kotlin.math.abs(itemDuration - durationSeconds) > tolerance) continue
                } else if (durationSeconds > 0) {
                    continue
                }

                val files = item.optJSONArray("files") ?: continue
                for (fileIndex in 0 until files.length()) {
                    val file = files.optJSONObject(fileIndex) ?: continue
                    val fileName = file.optString("name")
                    if (fileName.isBlank() || file.optString("private") == "true") continue
                    val mime = audioMimeType(fileName) ?: continue
                    val encodedPath = fileName.split("/").joinToString("/") {
                        Uri.encode(it)
                    }
                    return@withContext ArchiveAudioFile(
                        title = itemTitle,
                        artist = itemArtist,
                        fileName = fileName,
                        mimeType = mime,
                        license = license,
                        downloadUrl = "https://archive.org/download/$identifier/$encodedPath",
                    )
                }
            }
            null
        }

    suspend fun download(
        context: Context,
        file: ArchiveAudioFile,
        onProgress: (Float) -> Unit,
    ): Uri = withContext(Dispatchers.IO) {
        val displayName = file.fileName.substringAfterLast('/').replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.TITLE, file.title)
            put(MediaStore.Audio.Media.ARTIST, file.artist)
            put(MediaStore.Audio.Media.MIME_TYPE, file.mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/mytMusic")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val resolver = context.contentResolver
        val outputUri = resolver.insert(collection, values)
            ?: error("Android could not create the music file.")

        try {
            val response = client.newCall(Request.Builder().url(file.downloadUrl).build()).execute()
            response.use {
                if (!it.isSuccessful) error("Internet Archive download failed: HTTP ${it.code}")
                val body = it.body ?: error("The audio file is empty.")
                val total = body.contentLength()
                resolver.openOutputStream(outputUri, "w")?.use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var copied = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            copied += count
                            if (total > 0) onProgress((copied.toFloat() / total).coerceIn(0f, 1f))
                        }
                        output.flush()
                    }
                } ?: error("Could not open the music file for writing.")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(outputUri, ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }, null, null)
            }
            outputUri
        } catch (error: Throwable) {
            resolver.delete(outputUri, null, null)
            throw error
        }
    }

    private fun getJson(url: String): JSONObject {
        client.newCall(Request.Builder().url(url).header("User-Agent", "mytMusic/0.5").build())
            .execute().use { response ->
                if (!response.isSuccessful) error("Internet Archive search failed: HTTP ${response.code}")
                return JSONObject(response.body?.string().orEmpty())
            }
    }

    private fun isDownloadLicenseAllowed(value: String): Boolean {
        val license = value.trim().lowercase(Locale.ROOT)
        return license.startsWith("https://creativecommons.org/publicdomain/zero/") ||
            license.startsWith("https://creativecommons.org/publicdomain/mark/") ||
            license.startsWith("https://creativecommons.org/licenses/by/") ||
            license.startsWith("https://creativecommons.org/licenses/by-sa/") ||
            license == "public domain"
    }

    private fun audioMimeType(name: String): String? = when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "mp3" -> "audio/mpeg"
        "m4a", "mp4" -> "audio/mp4"
        "flac" -> "audio/flac"
        "ogg", "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        "aac" -> "audio/aac"
        else -> null
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]"), "")

    private fun Any?.asText(): String = when (this) {
        is org.json.JSONArray -> (0 until length()).joinToString(" ") { optString(it) }
        is String -> this
        else -> this?.toString().orEmpty()
    }
}

@Composable
fun InternetArchiveDownloadDialog(
    title: String,
    artist: String,
    durationSeconds: Int,
    autoSearch: Boolean = false,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searching by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var candidate by remember { mutableStateOf<ArchiveAudioFile?>(null) }
    var message by remember { mutableStateOf("Searches only openly licensed or public-domain audio.") }
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(autoSearch) {
        if (autoSearch && candidate == null) {
            searching = true
            message = "YouTube download failed. Checking Internet Archive for an openly licensed match…"
            try {
                candidate = InternetArchiveSource.findExact(title, artist, durationSeconds)
                message = if (candidate == null) {
                    "No sufficiently close, openly licensed recording was found. No substitute will be downloaded."
                } else {
                    "A metadata match was found. Metadata cannot prove it is the identical recording; review before saving."
                }
            } catch (error: Exception) {
                message = error.message ?: "Internet Archive search failed."
            } finally {
                searching = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!searching && !downloading) onDismiss() },
        title = { Text("Internet Archive") },
        text = {
            Column {
                Text(message)
                candidate?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it.title)
                    Text(it.artist)
                    Text("File: ${it.fileName.substringAfterLast('/')}")
                    Text("License: ${it.license}")
                }
                if (searching) {
                    Spacer(Modifier.height(12.dp))
                    CircularProgressIndicator()
                }
                if (downloading) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text("${(progress * 100).toInt()}%")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !searching && !downloading,
                onClick = {
                    if (candidate == null) {
                        searching = true
                        message = "Checking exact title, artist, duration, and license…"
                        scope.launch {
                            try {
                                candidate = InternetArchiveSource.findExact(title, artist, durationSeconds)
                                message = if (candidate == null) {
                                    "No sufficiently close, openly licensed recording was found. No substitute will be downloaded."
                                } else {
                                    "A metadata match was found. Metadata cannot prove it is the identical recording; review before saving."
                                }
                            } catch (error: Exception) {
                                message = error.message ?: "Internet Archive search failed."
                            } finally {
                                searching = false
                            }
                        }
                    } else {
                        downloading = true
                        scope.launch {
                            try {
                                InternetArchiveSource.download(context, candidate!!) { progress = it }
                                message = "Saved to Music/mytMusic."
                                candidate = null
                            } catch (error: Exception) {
                                message = error.message ?: "Download failed."
                            } finally {
                                downloading = false
                            }
                        }
                    }
                }
            ) {
                Text(if (candidate == null) "Search" else "Download")
            }
        },
        dismissButton = {
            TextButton(enabled = !searching && !downloading, onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

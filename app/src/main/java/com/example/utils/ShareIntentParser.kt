package com.example.utils

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

sealed interface IncomingSharePayload {
    data class TextShare(val title: String, val body: String) : IncomingSharePayload
    data class PdfShare(val uri: Uri) : IncomingSharePayload
    data class ImagesShare(val uris: List<Uri>) : IncomingSharePayload
}

object ShareIntentParser {

    fun parse(intent: Intent?, contentResolver: ContentResolver? = null): IncomingSharePayload? {
        if (intent == null) return null
        val action = intent.action ?: return null
        val mime = intent.type?.lowercase().orEmpty()

        return when (action) {
            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri

                if (streamUri != null && isAllowedScheme(streamUri)) {
                    val resolved = runCatching { contentResolver?.getType(streamUri)?.lowercase() }.getOrNull().orEmpty()
                    if (isPdfMimeOrUri(mime, resolved, streamUri)) {
                        return IncomingSharePayload.PdfShare(streamUri)
                    }
                    if (mime.startsWith("image/") || resolved.startsWith("image/") || mime == "*/*") {
                        return IncomingSharePayload.ImagesShare(listOf(streamUri))
                    }
                }

                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
                if (sharedText.isNotEmpty() || sharedSubject.isNotEmpty()) {
                    IncomingSharePayload.TextShare(
                        title = sharedSubject.ifBlank {
                            sharedText.lineSequence().firstOrNull()?.take(60).orEmpty()
                        },
                        body = sharedText.ifBlank { sharedSubject }
                    )
                } else {
                    null
                }
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                val collected = LinkedHashSet<Uri>()
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.filter { isAllowedScheme(it) }
                    ?.let { collected.addAll(it) }
                intent.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) {
                        val u = clip.getItemAt(i)?.uri
                        if (u != null && isAllowedScheme(u)) {
                            collected.add(u)
                        }
                    }
                }
                val list = collected.toList()
                if (list.isEmpty()) return null
                if (mime == "application/pdf") {
                    return IncomingSharePayload.PdfShare(list.first())
                }
                IncomingSharePayload.ImagesShare(list)
            }

            else -> null
        }
    }

    private fun isAllowedScheme(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase()
        return scheme == "content" || scheme == "file"
    }

    private fun isPdfMimeOrUri(declaredMime: String, resolvedMime: String, uri: Uri): Boolean {
        return declaredMime == "application/pdf" ||
            resolvedMime == "application/pdf" ||
            uri.toString().lowercase().endsWith(".pdf")
    }
}

package com.syedtechdevelopers.karachijobs.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns

const val MAX_FILE_BYTES = 2 * 1024 * 1024

val CV_MIME_TYPES = arrayOf(
    "application/pdf",
    "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "image/png",
    "image/jpeg",
)
val LOGO_MIME_TYPES = arrayOf("image/png", "image/jpeg", "image/webp")

/** A file the user picked, already read and checked (type and 2 MB limit). */
class PickedFile(val name: String, val ext: String, val bytes: ByteArray)

sealed class PickResult {
    class Ok(val file: PickedFile) : PickResult()
    class Error(val message: String) : PickResult()
}

fun readPicked(context: Context, uri: Uri, allowed: Array<String>): PickResult {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri) ?: ""
    var name = "file"
    var size = -1L
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            name = c.getString(0) ?: name
            if (!c.isNull(1)) size = c.getLong(1)
        }
    }
    val ext = when (mime) {
        "application/pdf" -> "pdf"
        "application/msword" -> "doc"
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
        "image/png" -> "png"
        "image/jpeg" -> "jpg"
        "image/webp" -> "webp"
        else -> name.substringAfterLast('.', "").lowercase()
    }
    val okExt = when {
        allowed === CV_MIME_TYPES -> ext in setOf("pdf", "doc", "docx", "png", "jpg", "jpeg")
        else -> ext in setOf("png", "jpg", "jpeg", "webp")
    }
    if (!okExt) {
        return PickResult.Error(
            if (allowed === CV_MIME_TYPES) "Only PDF, Word, PNG or JPG files are allowed"
            else "Only PNG, JPG or WEBP images are allowed",
        )
    }
    if (size > MAX_FILE_BYTES) return PickResult.Error("File is larger than 2 MB. Please choose a smaller file.")
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val buf = input.readNBytesCompat(MAX_FILE_BYTES + 1)
        buf
    } ?: return PickResult.Error("Could not read the file")
    if (bytes.size > MAX_FILE_BYTES) return PickResult.Error("File is larger than 2 MB. Please choose a smaller file.")
    return PickResult.Ok(PickedFile(name, if (ext == "jpeg") "jpg" else ext, bytes))
}

private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(16 * 1024)
    var total = 0
    while (total < limit) {
        val n = read(buf, 0, minOf(buf.size, limit - total))
        if (n < 0) break
        out.write(buf, 0, n)
        total += n
    }
    return out.toByteArray()
}

package com.abolfazl.bookwriter

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

internal fun fileName(context: Context, uri: Uri): String {
    var result = uri.lastPathSegment?.substringAfterLast('/') ?: "فایل"
    val cursor: Cursor? = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
    cursor?.use { if (it.moveToFirst()) result = it.getString(0) ?: result }
    return result
}

internal fun copyToUri(context: Context, file: File, uri: Uri) {
    val output = context.contentResolver.openOutputStream(uri) ?: error("مقصد ذخیره‌سازی در دسترس نیست.")
    output.use { out -> file.inputStream().use { input -> input.copyTo(out) } }
}

internal fun fileSafe(name: String): String =
    name.replace("/", "_").replace("\\", "_").replace(":", "_").take(60).ifBlank { "BookWriter" }

internal fun <T> moveById(items: List<T>, id: String, offset: Int, key: (T) -> String): List<T> {
    val list = items.toMutableList()
    val index = list.indexOfFirst { key(it) == id }
    val destination = index + offset
    if (index >= 0 && destination in list.indices) {
        val moved = list.removeAt(index)
        list.add(destination, moved)
    }
    return list
}

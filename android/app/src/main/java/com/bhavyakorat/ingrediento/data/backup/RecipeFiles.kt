package com.bhavyakorat.ingrediento.data.backup

/*
 * RecipeFiles: reads and writes the ONE file you picked in Android's "Save as" / "Open" screen.
 *
 * That screen is the Storage Access Framework (SAF): Android shows its own file picker, you
 * choose a place (Downloads, Google Drive...), and our app gets a "content://..." address for
 * just that one file. So the app needs no storage permission at all.
 *
 * The address travels through the app as plain text (a String), so the Settings ViewModel can be
 * tested on the laptop without Android; it becomes a Uri again only here.
 */

import android.content.Context
import androidx.core.net.toUri
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object RecipeFiles {

    /** All 32 built-in recipes are about 150 KB. A file over 10 MB is surely the wrong file. */
    private const val MAX_BYTES = 10 * 1024 * 1024

    /** Writes [text] (UTF-8, so Hindi and Gujarati letters survive) into the file at [address]. */
    suspend fun write(context: Context, address: String, text: String) = withContext(Dispatchers.IO) {
        val uri = address.toUri()
        val resolver = context.contentResolver
        // "wt" = write and empty the file first. A few storage apps only understand "w".
        val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: resolver.openOutputStream(uri, "w")
            ?: throw IOException("Can't write to this file")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    /** Reads the file at [address] as text. Throws if it can't be read or is far too big. */
    suspend fun read(context: Context, address: String): String = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(address.toUri())
            ?: throw IOException("Can't open this file")
        val bytes = stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                out.write(buffer, 0, count)
                if (out.size() > MAX_BYTES) throw IOException("This file is too big to be a recipe file")
            }
            out.toByteArray()
        }
        // Windows Notepad can put an invisible "BOM" mark at the start of a UTF-8 file; drop it.
        String(bytes, Charsets.UTF_8).removePrefix(Char(0xFEFF).toString())
    }
}

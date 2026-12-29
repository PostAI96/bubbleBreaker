package com.bubblebreaker.monarch

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.File
import java.io.FileNotFoundException

/**
 * Exposes commands.xml to KeySoft so the Monarch forwards Left/Right/Up/Down D-pad
 * arrows, single-dot keys (Dots1-Dots8), Space (Dots9), Enter, and Perkins letter
 * chords directly to our SelfBraillingWidget activity.
 */
class XmlResource : ContentProvider() {

    override fun onCreate(): Boolean {
        ensureCommandsFile()
        return true
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val path = uri.path.orEmpty()
        if (path.contains("commands")) {
            val file = ensureCommandsFile()
                ?: throw FileNotFoundException("Unable to prepare commands.xml")
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }
        throw FileNotFoundException("Unknown resource: $uri")
    }

    private fun ensureCommandsFile(): File? {
        val ctx = context ?: return null
        val target = File(ctx.filesDir, COMMANDS_FILE_NAME)
        return try {
            ctx.resources.openRawResource(R.raw.commands).use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            target
        } catch (e: Exception) {
            Log.e(TAG, "Failed writing commands.xml", e)
            null
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        private const val TAG = "BubbleBreakerXmlRes"
        private const val COMMANDS_FILE_NAME = "commands.xml"
    }
}

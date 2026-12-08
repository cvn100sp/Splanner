
package com.windows.splanner

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import java.io.File

class StorageProvider : DocumentsProvider() {

    companion object {
        private const val ROOT_ID = "splanner_root"
    }

    private val DEFAULT_ROOT_PROJECTION = arrayOf(
        Root.COLUMN_ROOT_ID,
        Root.COLUMN_DOCUMENT_ID,
        Root.COLUMN_TITLE,
        Root.COLUMN_FLAGS,
        Root.COLUMN_MIME_TYPES,
        Root.COLUMN_ICON
    )

    private val DEFAULT_DOCUMENT_PROJECTION = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_SIZE,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_FLAGS,
        Document.COLUMN_LAST_MODIFIED
    )

    private fun getDirectory(): File {
        return requireNotNull(context).filesDir.canonicalFile
    }

    private fun getFile(documentId: String): File {
        val directory = getDirectory()

        if (documentId == ROOT_ID) return directory

        val file = File(directory, documentId).canonicalFile

        if (file.parentFile != directory ||
            !file.isFile ||
            !file.name.endsWith(".json", ignoreCase = true)
        ) {
            throw SecurityException("Invalid file path")
        }

        return file
    }

    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val columns = projection ?: DEFAULT_ROOT_PROJECTION
        val cursor = MatrixCursor(columns)

        val values = mapOf<String, Any?>(
            Root.COLUMN_ROOT_ID to ROOT_ID,
            Root.COLUMN_DOCUMENT_ID to ROOT_ID,
            Root.COLUMN_TITLE to "Splanner",
            Root.COLUMN_FLAGS to Root.FLAG_SUPPORTS_CREATE,
            Root.COLUMN_MIME_TYPES to "*/*",
            Root.COLUMN_ICON to R.mipmap.ic_launcher
        )

        cursor.newRow().apply {
            columns.forEach { add(values[it]) }
        }

        return cursor
    }

    override fun queryDocument(
        documentId: String,
        projection: Array<out String>?
    ): Cursor {
        val file = getFile(documentId)
        val columns = projection ?: DEFAULT_DOCUMENT_PROJECTION
        val cursor = MatrixCursor(columns)

        addDocumentRow(cursor, columns, file, documentId)

        return cursor
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val directory = getFile(parentDocumentId)

        if (!directory.isDirectory) {
            throw IllegalArgumentException("Not a directory")
        }

        val columns = projection ?: DEFAULT_DOCUMENT_PROJECTION
        val cursor = MatrixCursor(columns)

        directory.listFiles()
            ?.filter {
                it.isFile && it.name.endsWith(".json", ignoreCase = true)
            }
            ?.forEach { file ->
                addDocumentRow(cursor, columns, file, file.name)
            }

        return cursor
    }

    private fun addDocumentRow(
        cursor: MatrixCursor,
        columns: Array<out String>,
        file: File,
        documentId: String
    ) {
        val isDirectory = file.isDirectory

        val values = mapOf<String, Any?>(
            Document.COLUMN_DOCUMENT_ID to documentId,
            Document.COLUMN_DISPLAY_NAME to file.name,
            Document.COLUMN_SIZE to if (isDirectory) null else file.length(),
            Document.COLUMN_MIME_TYPE to if (isDirectory) {
                Document.MIME_TYPE_DIR
            } else {
                "application/json"
            },
            Document.COLUMN_FLAGS to if (isDirectory) {
                Document.FLAG_DIR_SUPPORTS_CREATE
            } else {
                Document.FLAG_SUPPORTS_WRITE or
                        Document.FLAG_SUPPORTS_DELETE
            },
            Document.COLUMN_LAST_MODIFIED to file.lastModified()
        )

        cursor.newRow().apply {
            columns.forEach { add(values[it]) }
        }
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        val file = getFile(documentId)

        return ParcelFileDescriptor.open(
            file,
            ParcelFileDescriptor.parseMode(mode)
        )
    }

    override fun createDocument(
        parentDocumentId: String,
        mimeType: String,
        displayName: String
    ): String {
        val directory = getFile(parentDocumentId)

        if (!directory.isDirectory ||
            !displayName.endsWith(".json", ignoreCase = true) ||
            displayName.contains("/") ||
            displayName.contains("\\")
        ) {
            throw IllegalArgumentException("Invalid file")
        }

        val file = File(directory, displayName).canonicalFile

        if (file.parentFile != directory.canonicalFile) {
            throw SecurityException("Invalid file path")
        }

        if (!file.createNewFile()) {
            throw IllegalStateException("File already exists")
        }

        return file.name
    }

    override fun deleteDocument(documentId: String) {
        val file = getFile(documentId)

        if (!file.delete()) {
            throw IllegalStateException("Cannot delete file")
        }
    }

    override fun isChildDocument(
        parentDocumentId: String,
        documentId: String
    ): Boolean {
        return getFile(documentId).parentFile ==
                getFile(parentDocumentId)
    }
}

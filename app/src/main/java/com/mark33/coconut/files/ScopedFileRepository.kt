package com.mark33.coconut.files

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.mark33.coconut.core.TimeFormatting
import com.mark33.coconut.diagnostics.DiagnosticSeverity
import com.mark33.coconut.diagnostics.DiagnosticsRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

interface ScopedFileRepository {
    suspend fun persistTreePermission(treeUriString: String): GrantedFolderInfo
    suspend fun releaseTreePermission(treeUriString: String)
    suspend fun resolveRootDocumentId(treeUriString: String): String
    suspend fun listChildren(treeUriString: String, parentDocumentId: String): List<ScopedDocumentItem>
    suspend fun computeFileChecksum(documentUriString: String): FileChecksumResult
    suspend fun deleteDocument(documentUriString: String): Boolean
}

/**
 * Storage Access Framework (DocumentsContract) repository backed strictly by owner-selected
 * folder tree URI grants — zero broad storage permissions required.
 */
class AndroidScopedFileRepository(
    private val context: Context,
    private val diagnostics: DiagnosticsRecorder,
    private val nowUtcProvider: () -> String = { TimeFormatting.nowUtcIso() }
) : ScopedFileRepository {

    override suspend fun persistTreePermission(treeUriString: String): GrantedFolderInfo =
        withContext(Dispatchers.IO) {
            val treeUri = treeUriString.toUri()
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            } catch (_: SecurityException) {
                // Fall back to read-only persistable permission if the document provider only offered read access
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val displayName = resolveDocumentDisplayName(treeUri, rootDocId)
                ?: rootDocId.substringAfterLast(':').ifBlank { "Selected Folder" }

            GrantedFolderInfo(
                treeUriString = treeUriString,
                displayName = displayName,
                grantedAtUtc = nowUtcProvider()
            )
        }

    override suspend fun releaseTreePermission(treeUriString: String) =
        withContext(Dispatchers.IO) {
            val treeUri = treeUriString.toUri()
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                context.contentResolver.releasePersistableUriPermission(treeUri, flags)
            } catch (_: SecurityException) {
                try {
                    context.contentResolver.releasePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                    // Permission was already revoked by the OS
                }
            } catch (_: Exception) {
                // Ignore malformed or stale URI during cleanup
            }
        }

    override suspend fun resolveRootDocumentId(treeUriString: String): String =
        withContext(Dispatchers.IO) {
            val treeUri = treeUriString.toUri()
            DocumentsContract.getTreeDocumentId(treeUri)
        }

    override suspend fun listChildren(
        treeUriString: String,
        parentDocumentId: String
    ): List<ScopedDocumentItem> = withContext(Dispatchers.IO) {
        val treeUri = treeUriString.toUri()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_FLAGS
        )

        val entries = mutableListOf<ScopedDocumentItem>()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modifiedCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            val flagsCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS)

            while (cursor.moveToNext()) {
                val docId = if (idCol >= 0) cursor.getString(idCol).orEmpty() else ""
                if (docId.isBlank()) continue
                val displayName = if (nameCol >= 0 && !cursor.isNull(nameCol)) {
                    cursor.getString(nameCol)
                } else {
                    docId.substringAfterLast('/')
                }
                val mimeType = if (mimeCol >= 0 && !cursor.isNull(mimeCol)) {
                    cursor.getString(mimeCol)
                } else {
                    "application/octet-stream"
                }
                val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) {
                    cursor.getLong(sizeCol).coerceAtLeast(0L)
                } else {
                    0L
                }
                val lastModified = if (modifiedCol >= 0 && !cursor.isNull(modifiedCol)) {
                    cursor.getLong(modifiedCol).coerceAtLeast(0L)
                } else {
                    0L
                }
                val flags = if (flagsCol >= 0 && !cursor.isNull(flagsCol)) {
                    cursor.getInt(flagsCol)
                } else {
                    0
                }
                val isDir = mimeType == DocumentsContract.Document.MIME_TYPE_DIR
                val canDelete = !isDir && (flags and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                entries += ScopedDocumentItem(
                    documentId = docId,
                    documentUriString = docUri.toString(),
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    lastModifiedEpochMs = lastModified,
                    isDirectory = isDir,
                    canDelete = canDelete
                )
            }
        }

        entries.sortedWith(
            compareByDescending<ScopedDocumentItem> { it.isDirectory }
                .thenBy { it.displayName.lowercase() }
        )
    }

    override suspend fun computeFileChecksum(documentUriString: String): FileChecksumResult =
        withContext(Dispatchers.IO) {
            val uri = documentUriString.toUri()
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Unable to open document stream for SHA-256 calculation.")
            stream.use { input ->
                FileTransferIntegrity.computeSha256AndChunks(input)
            }
        }

    override suspend fun deleteDocument(documentUriString: String): Boolean =
        withContext(Dispatchers.IO) {
            val uri = documentUriString.toUri()
            try {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            } catch (sec: SecurityException) {
                diagnostics.record(
                    severity = DiagnosticSeverity.WARNING,
                    component = "files.saf",
                    message = "Document provider denied delete request (${sec.javaClass.simpleName}).",
                    repairHint = "Re-grant the folder with read/write access via SAF if you want to allow deletion."
                )
                false
            }
        }

    private fun resolveDocumentDisplayName(treeUri: Uri, documentId: String): String? {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        return try {
            context.contentResolver.query(docUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}

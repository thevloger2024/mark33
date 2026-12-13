package com.mark33.coconut.files

import kotlinx.serialization.Serializable
import java.io.InputStream
import java.security.MessageDigest

@Serializable
data class GrantedFolderInfo(
    val treeUriString: String,
    val displayName: String,
    val grantedAtUtc: String
)

data class ScopedDocumentItem(
    val documentId: String,
    val documentUriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModifiedEpochMs: Long,
    val isDirectory: Boolean,
    val canDelete: Boolean
)

data class BreadcrumbEntry(
    val documentId: String,
    val label: String
)

data class FileChecksumResult(
    val sha256Hex: String,
    val bytesHashed: Long,
    val chunkSizeBytes: Int,
    val totalChunks: Int
)

data class StagedTransferOffer(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val chunkSizeBytes: Int,
    val totalChunks: Int,
    val sha256Hex: String,
    val stagedAtUtc: String,
    val signedEnvelopeJson: String?,
    val verifiedLocally: Boolean
)

data class ScopedFilesUiState(
    val currentFolderId: String? = null,
    val breadcrumbs: List<BreadcrumbEntry> = emptyList(),
    val items: List<ScopedDocumentItem> = emptyList(),
    val isLoading: Boolean = false,
    val isHashing: Boolean = false,
    val isDeleting: Boolean = false,
    val errorMessage: String? = null,
    val statusNotice: String? = null,
    val stagedOffer: StagedTransferOffer? = null
)

/**
 * Pure deterministic SHA-256 streaming integrity and chunk-planning helpers for Phase 5 transfers.
 */
object FileTransferIntegrity {
    const val DEFAULT_CHUNK_SIZE_BYTES = 262_144 // 256 KiB per LAN transfer chunk
    const val HASH_BUFFER_BYTES = 65_536 // 64 KiB streaming read buffer

    fun computeSha256AndChunks(
        inputStream: InputStream,
        chunkSizeBytes: Int = DEFAULT_CHUNK_SIZE_BYTES
    ): FileChecksumResult {
        require(chunkSizeBytes > 0) { "chunkSizeBytes must be positive." }
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(HASH_BUFFER_BYTES)
        var totalBytes = 0L

        while (true) {
            val read = inputStream.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
            totalBytes += read
        }

        val hex = digest.digest().joinToString(separator = "") { byte ->
            "%02x".format(byte.toInt() and 0xFF)
        }
        val totalChunks = if (totalBytes == 0L) {
            0
        } else {
            ((totalBytes + chunkSizeBytes - 1L) / chunkSizeBytes).toInt()
        }

        return FileChecksumResult(
            sha256Hex = hex,
            bytesHashed = totalBytes,
            chunkSizeBytes = chunkSizeBytes,
            totalChunks = totalChunks
        )
    }

    fun formatHexShort(hex: String): String {
        val clean = hex.trim()
        if (clean.length <= 16) return clean
        return "${clean.take(8)}…${clean.takeLast(8)}"
    }
}

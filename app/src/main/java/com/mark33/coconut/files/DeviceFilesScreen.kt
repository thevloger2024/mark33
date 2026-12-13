package com.mark33.coconut.files

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.CoconutUiState
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.components.StatusPill
import com.mark33.coconut.app.ui.theme.CoconutTextStyles
import com.mark33.coconut.core.CoconutPreferences
import com.mark33.coconut.core.ReadinessState
import com.mark33.coconut.core.TimeFormatting
import java.time.Instant

@Composable
fun DeviceFilesScreen(
    uiState: CoconutUiState,
    preferences: CoconutPreferences,
    onFolderTreeGranted: (String) -> Unit,
    onLoadFolderRoot: () -> Unit,
    onOpenSubfolder: (ScopedDocumentItem) -> Unit,
    onNavigateUp: () -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onRefreshFolder: () -> Unit,
    onRevokeFolder: () -> Unit,
    onStageTransferOffer: (ScopedDocumentItem) -> Unit,
    onConfirmDeleteFile: (ScopedDocumentItem, Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val grantedFolder = preferences.grantedFolder
    val filesState = uiState.scopedFiles

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFile by remember { mutableStateOf<ScopedDocumentItem?>(null) }
    var pendingDeleteFile by remember { mutableStateOf<ScopedDocumentItem?>(null) }
    var deleteConfirmedChecked by remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onFolderTreeGranted(uri.toString())
        }
    }

    LaunchedEffect(grantedFolder?.treeUriString) {
        if (grantedFolder != null && filesState.currentFolderId == null && !filesState.isLoading) {
            onLoadFolderRoot()
        }
    }

    val filteredItems = remember(filesState.items, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            filesState.items
        } else {
            filesState.items.filter { it.displayName.contains(q, ignoreCase = true) }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (grantedFolder == null) {
            item(key = "saf_zero_state") {
                EmptyGrantFolderCard(
                    onGrantFolder = { folderPickerLauncher.launch(null) }
                )
            }
        } else {
            item(key = "granted_folder_header") {
                GrantedFolderHeaderCard(
                    folder = grantedFolder,
                    itemCount = filesState.items.size,
                    isBusy = filesState.isLoading || filesState.isHashing || filesState.isDeleting,
                    onSwitchFolder = { folderPickerLauncher.launch(null) },
                    onRefresh = onRefreshFolder,
                    onRevoke = onRevokeFolder
                )
            }

            if (filesState.breadcrumbs.isNotEmpty()) {
                item(key = "breadcrumbs") {
                    BreadcrumbBar(
                        breadcrumbs = filesState.breadcrumbs,
                        onNavigateUp = onNavigateUp,
                        onSelectBreadcrumb = onNavigateBreadcrumb
                    )
                }
            }

            item(key = "search_filter") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("files_search_input"),
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null
                        )
                    },
                    placeholder = { Text("Filter current folder by filename…") }
                )
            }

            if (filesState.isLoading || filesState.isHashing || filesState.isDeleting) {
                item(key = "busy_progress") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        val busyLabel = when {
                            filesState.isHashing -> "Streaming SHA-256 checksum…"
                            filesState.isDeleting -> "Deleting confirmed file from SAF folder…"
                            else -> "Loading folder entries…"
                        }
                        Text(
                            text = busyLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!filesState.errorMessage.isNullOrBlank()) {
                item(key = "files_error") {
                    CoconutCard(modifier = Modifier.testTag("files_error_card")) {
                        Text(
                            text = filesState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (!filesState.statusNotice.isNullOrBlank()) {
                item(key = "files_notice") {
                    CoconutCard(modifier = Modifier.testTag("files_notice_card")) {
                        Text(
                            text = filesState.statusNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            val staged = filesState.stagedOffer
            if (staged != null) {
                item(key = "staged_offer") {
                    StagedTransferOfferCard(
                        offer = staged,
                        onShowMessage = onShowMessage
                    )
                }
            }

            if (filteredItems.isEmpty() && !filesState.isLoading) {
                item(key = "empty_folder") {
                    CoconutCard(modifier = Modifier.testTag("files_empty_state_card")) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (searchQuery.isNotBlank()) {
                                    "No items matching \"$searchQuery\" in this folder."
                                } else {
                                    "This folder is currently empty."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = filteredItems,
                    key = { it.documentId }
                ) { item ->
                    ScopedDocumentRowCard(
                        item = item,
                        onClick = {
                            if (item.isDirectory) {
                                searchQuery = ""
                                onOpenSubfolder(item)
                            } else {
                                selectedFile = item
                            }
                        }
                    )
                }
            }
        }

        item(key = "files_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    // Step 1: File details & action dialog
    selectedFile?.let { file ->
        AlertDialog(
            onDismissRequest = { selectedFile = null },
            title = {
                Text(
                    text = file.displayName,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Type: ${file.mimeType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Size: ${TimeFormatting.formatBytes(file.sizeBytes)}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (file.lastModifiedEpochMs > 0L) {
                        val clock = TimeFormatting.formatLocalClock(
                            Instant.ofEpochMilli(file.lastModifiedEpochMs).toString()
                        )
                        Text(
                            text = "Modified: $clock",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Button(
                        onClick = {
                            selectedFile = null
                            onStageTransferOffer(file)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("files_stage_offer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Stage TransferOffer (SHA-256)")
                    }
                    OutlinedButton(
                        onClick = {
                            selectedFile = null
                            deleteConfirmedChecked = false
                            pendingDeleteFile = file
                        },
                        enabled = file.canDelete,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("files_request_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteForever,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (file.canDelete) "Delete File…" else "Read-Only (Delete Unavailable)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedFile = null }) {
                    Text("Close")
                }
            }
        )
    }

    // Step 2: Explicit two-step permanent deletion confirmation dialog
    pendingDeleteFile?.let { file ->
        AlertDialog(
            onDismissRequest = {
                pendingDeleteFile = null
                deleteConfirmedChecked = false
            },
            title = { Text("Confirm Permanent Delete") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "You are about to permanently delete this file from your granted phone folder:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = file.displayName,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${TimeFormatting.formatBytes(file.sizeBytes)} · ${file.mimeType}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deleteConfirmedChecked = !deleteConfirmedChecked }
                            .padding(vertical = 4.dp)
                            .testTag("files_delete_confirm_checkbox_row")
                    ) {
                        Checkbox(
                            checked = deleteConfirmedChecked,
                            onCheckedChange = { deleteConfirmedChecked = it },
                            modifier = Modifier.testTag("files_delete_confirm_checkbox")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "I understand this permanently deletes this file from my phone and cannot be undone.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val confirmed = deleteConfirmedChecked
                        pendingDeleteFile = null
                        deleteConfirmedChecked = false
                        onConfirmDeleteFile(file, confirmed)
                    },
                    enabled = deleteConfirmedChecked,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("files_delete_confirm_button")
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingDeleteFile = null
                        deleteConfirmedChecked = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EmptyGrantFolderCard(onGrantFolder: () -> Unit) {
    CoconutCard(modifier = Modifier.testTag("files_zero_state_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Scoped Folder Access (SAF)",
                style = MaterialTheme.typography.titleMedium
            )
            StatusPill(
                label = "Zero Storage Perms",
                state = ReadinessState.READY
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Coconut never requests broad All-Files or media storage permissions. Pick a single folder via Android Storage Access Framework to browse files, compute streaming SHA-256 TransferOffers, and perform two-step confirmed local deletions.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onGrantFolder,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("files_grant_folder_button"),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Filled.CreateNewFolder,
                contentDescription = stringResource(R.string.cd_grant_folder),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Grant Folder Access (SAF)")
        }
    }
}

@Composable
private fun GrantedFolderHeaderCard(
    folder: GrantedFolderInfo,
    itemCount: Int,
    isBusy: Boolean,
    onSwitchFolder: () -> Unit,
    onRefresh: () -> Unit,
    onRevoke: () -> Unit
) {
    CoconutCard(modifier = Modifier.testTag("files_granted_folder_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$itemCount item(s) · Granted ${TimeFormatting.formatLocalClock(folder.grantedAtUtc)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRefresh,
                enabled = !isBusy,
                modifier = Modifier.testTag("files_refresh_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh_files)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSwitchFolder,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("files_switch_folder_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CreateNewFolder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Switch Folder")
            }
            OutlinedButton(
                onClick = onRevoke,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("files_revoke_folder_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.LinkOff,
                    contentDescription = stringResource(R.string.cd_revoke_folder),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Revoke Access")
            }
        }
    }
}

@Composable
private fun BreadcrumbBar(
    breadcrumbs: List<BreadcrumbEntry>,
    onNavigateUp: () -> Unit,
    onSelectBreadcrumb: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = onNavigateUp,
            enabled = breadcrumbs.size > 1,
            modifier = Modifier.testTag("files_up_button")
        ) {
            Icon(
                imageVector = Icons.Filled.ArrowUpward,
                contentDescription = stringResource(R.string.cd_folder_up)
            )
        }
        breadcrumbs.forEachIndexed { index, crumb ->
            AssistChip(
                onClick = { onSelectBreadcrumb(index) },
                label = {
                    Text(
                        text = crumb.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.testTag("files_breadcrumb_$index")
            )
        }
    }
}

@Composable
private fun ScopedDocumentRowCard(
    item: ScopedDocumentItem,
    onClick: () -> Unit
) {
    CoconutCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("file_item_${item.documentId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = iconForDocument(item),
                contentDescription = null,
                tint = if (item.isDirectory) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = if (item.isDirectory) {
                    "Folder · Tap to open"
                } else {
                    "${TimeFormatting.formatBytes(item.sizeBytes)} · ${item.mimeType}"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StagedTransferOfferCard(
    offer: StagedTransferOffer,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showEnvelope by rememberSaveable { mutableStateOf(false) }

    CoconutCard(modifier = Modifier.testTag("files_staged_offer_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Staged TransferOffer",
                style = MaterialTheme.typography.titleSmall
            )
            StatusPill(
                label = when {
                    offer.signedEnvelopeJson != null && offer.verifiedLocally -> "ECDSA Verified"
                    offer.signedEnvelopeJson != null -> "Signed"
                    else -> "Hashed Only"
                },
                state = if (offer.verifiedLocally) ReadinessState.READY else ReadinessState.ACTION_REQUIRED
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = offer.fileName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${TimeFormatting.formatBytes(offer.sizeBytes)} · ${offer.totalChunks} chunk(s) × ${TimeFormatting.formatBytes(offer.chunkSizeBytes.toLong())}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "SHA-256: ${offer.sha256Hex}",
            style = CoconutTextStyles.monoFingerprint,
            color = MaterialTheme.colorScheme.primary
        )

        val envelopeJson = offer.signedEnvelopeJson
        if (envelopeJson != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showEnvelope = !showEnvelope },
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("files_toggle_offer_json_button")
                ) {
                    Text(if (showEnvelope) "Hide Protocol v1 JSON" else "Inspect Protocol v1 JSON")
                }
                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText("MARK 33 TransferOffer", envelopeJson)
                        )
                        onShowMessage("Copied signed TransferOffer JSON.")
                    },
                    modifier = Modifier.testTag("files_copy_offer_json_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_fingerprint)
                    )
                }
            }
            if (showEnvelope) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = envelopeJson,
                        style = CoconutTextStyles.monoFingerprint,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

private fun iconForDocument(item: ScopedDocumentItem): ImageVector = when {
    item.isDirectory -> Icons.Filled.Folder
    item.mimeType.startsWith("image/") -> Icons.Filled.Image
    item.mimeType.startsWith("video/") -> Icons.Filled.VideoFile
    item.mimeType.startsWith("audio/") -> Icons.Filled.AudioFile
    item.mimeType == "application/pdf" -> Icons.Filled.PictureAsPdf
    item.mimeType.startsWith("text/") -> Icons.Filled.Description
    else -> Icons.AutoMirrored.Filled.InsertDriveFile
}

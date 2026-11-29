@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.digitaldoc.manager.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.digitaldoc.manager.R
import com.digitaldoc.manager.data.DocKind
import com.digitaldoc.manager.data.DocumentWithMeta
import com.digitaldoc.manager.data.Tags
import com.digitaldoc.manager.ui.BusyDialog
import com.digitaldoc.manager.ui.CollectMessages
import com.digitaldoc.manager.ui.ConfirmDialog
import com.digitaldoc.manager.ui.DdmScaffold
import com.digitaldoc.manager.ui.DocumentDetailViewModel
import com.digitaldoc.manager.ui.DueBadge
import com.digitaldoc.manager.ui.ExpiryDatePickerDialog
import com.digitaldoc.manager.ui.SectionHeader
import com.digitaldoc.manager.ui.SelectField
import com.digitaldoc.manager.ui.SelectOption
import com.digitaldoc.manager.ui.categoryLabel
import com.digitaldoc.manager.ui.folderPathMap
import com.digitaldoc.manager.ui.rememberViewModel
import com.digitaldoc.manager.util.Formats

@Composable
fun DocumentDetailScreen(
    documentId: String,
    onBack: () -> Unit,
    onDeleted: () -> Unit
) {
    val vm = rememberViewModel(key = "detail-$documentId") {
        DocumentDetailViewModel(documentId)
    }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)

    val item by vm.document.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val busyMessage by vm.busyMessage.collectAsStateWithLifecycle()
    val ocrProgress by vm.ocrProgress.collectAsStateWithLifecycle()
    val deleted by vm.deleted.collectAsStateWithLifecycle()
    val previewImage by vm.previewImage.collectAsStateWithLifecycle()
    val previewPages by vm.previewPages.collectAsStateWithLifecycle()
    val previewLoading by vm.previewLoading.collectAsStateWithLifecycle()

    var menuOpen by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(item?.doc?.mimeType ?: "application/octet-stream")
    ) { uri -> if (uri != null) vm.export(uri) }

    LaunchedEffect(deleted) {
        if (deleted) onDeleted()
    }

    DdmScaffold(
        title = stringResource(R.string.doc_detail_title),
        subtitle = item?.doc?.name,
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            IconButton(onClick = { vm.share(context) }, enabled = item != null) {
                Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share))
            }
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = item != null) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.open_with)) },
                        onClick = {
                            menuOpen = false
                            vm.openWith(context)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.export)) },
                        onClick = {
                            menuOpen = false
                            item?.doc?.name?.let { exportLauncher.launch(it) }
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(R.string.delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuOpen = false
                            showDelete = true
                        }
                    )
                }
            }
        }
    ) { padding ->
        val document = item
        if (document == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            DetailBody(
                item = document,
                categories = categories,
                folders = folders,
                previewImage = previewImage,
                previewPages = previewPages,
                previewLoading = previewLoading,
                onSave = vm::save,
                onRunOcr = vm::runOcr,
                onOpenWith = { vm.openWith(context) },
                onShare = { vm.share(context) },
                padding = padding
            )
        }
    }

    BusyDialog(busyMessage, ocrProgress)

    if (showDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_document_title),
            message = stringResource(R.string.delete_document_message),
            confirmLabel = stringResource(R.string.delete),
            destructive = true,
            onDismiss = { showDelete = false },
            onConfirm = { vm.delete() }
        )
    }
}

@Composable
private fun DetailBody(
    item: DocumentWithMeta,
    categories: List<com.digitaldoc.manager.data.CategoryEntity>,
    folders: List<com.digitaldoc.manager.data.FolderEntity>,
    previewImage: java.io.File?,
    previewPages: List<java.io.File>,
    previewLoading: Boolean,
    onSave: (String, String?, String?, String, String, Long?, Boolean) -> Unit,
    onRunOcr: () -> Unit,
    onOpenWith: () -> Unit,
    onShare: () -> Unit,
    padding: PaddingValues
) {
    val context = LocalContext.current
    val isFa = Formats.isPersian(context)
    val document = item.doc

    var name by rememberSaveable(document.id) { mutableStateOf(document.name) }
    var categoryId by rememberSaveable(document.id) { mutableStateOf(document.categoryId.orEmpty()) }
    var folderId by rememberSaveable(document.id) { mutableStateOf(document.folderId.orEmpty()) }
    var tagsText by rememberSaveable(document.id) {
        mutableStateOf(Tags.decode(document.tags).joinToString(", "))
    }
    var notes by rememberSaveable(document.id) { mutableStateOf(document.notes.orEmpty()) }
    var expiryMillis by rememberSaveable(document.id) {
        mutableStateOf(document.expiryDate ?: -1L)
    }
    var encrypted by rememberSaveable(document.id) { mutableStateOf(document.encrypted) }
    var showDatePicker by remember { mutableStateOf(false) }

    val paths = remember(folders) { folderPathMap(folders) }
    val categoryOptions = listOf(
        SelectOption(null, stringResource(R.string.uncategorized))
    ) + categories.map {
        SelectOption(it.id, categoryLabel(context, it.presetKey, it.name))
    }
    val folderOptions = listOf(
        SelectOption(null, stringResource(R.string.no_folder))
    ) + folders.map {
        SelectOption(it.id, paths[it.id] ?: it.name)
    }
    val selectedCategory = categoryOptions.firstOrNull { it.value == categoryId.takeIf { v -> v.isNotEmpty() } }?.label
        ?: stringResource(R.string.uncategorized)
    val selectedFolder = folderOptions
        .firstOrNull { option -> option.value == folderId.takeIf { v -> v.isNotEmpty() } }?.label
        ?: stringResource(R.string.no_folder)
    val expiry = expiryMillis.takeIf { it > 0 }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = stringResource(R.string.preview),
                actionLabel = stringResource(R.string.share),
                onAction = onShare
            )
        }

        when (document.kind) {
            DocKind.IMAGE -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 140.dp, max = 520.dp)
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (previewImage != null) {
                                AsyncImage(
                                    model = previewImage,
                                    contentDescription = document.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else if (previewLoading) {
                                CircularProgressIndicator()
                            } else {
                                PreviewUnavailable(onOpenWith)
                            }
                        }
                    }
                }
            }

            DocKind.PDF -> {
                if (previewLoading) {
                    item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                }
                items(previewPages.size, key = { "page-$it" }) { index ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AsyncImage(
                            model = previewPages[index],
                            contentDescription = "${document.name} ${index + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 720.dp)
                                .padding(6.dp)
                        )
                    }
                }
                if (!previewLoading && previewPages.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                PreviewUnavailable(onOpenWith)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.open_external_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (previewPages.isNotEmpty() && (document.pageCount ?: 0) > previewPages.size) {
                    item {
                        Text(
                            text = stringResource(R.string.more_pages_format, previewPages.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            else -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.preview_unavailable),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = onOpenWith) {
                                Text(stringResource(R.string.open_with))
                            }
                        }
                    }
                }
            }
        }

        item {
            DetailCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.extracted_text),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (document.kind == DocKind.PDF || document.kind == DocKind.IMAGE) {
                        TextButton(onClick = onRunOcr) {
                            Text(stringResource(R.string.run_ocr))
                        }
                    }
                }
                if (document.kind == DocKind.PDF || document.kind == DocKind.IMAGE) {
                    Text(
                        text = stringResource(R.string.ocr_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                val textContent = document.textContent
                if (textContent.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.no_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = textContent,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 10,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (document.kind == DocKind.WORD || document.kind == DocKind.EXCEL) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.open_external_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            DetailCard {
                Text(
                    text = stringResource(R.string.edit_info),
                    style = MaterialTheme.typography.titleMedium
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.field_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SelectField(
                    label = stringResource(R.string.field_category),
                    selectedLabel = selectedCategory,
                    options = categoryOptions,
                    onSelect = { categoryId = it.orEmpty() }
                )

                SelectField(
                    label = stringResource(R.string.field_folder),
                    selectedLabel = selectedFolder,
                    options = folderOptions,
                    onSelect = { folderId = it.orEmpty() }
                )

                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text(stringResource(R.string.field_tags)) },
                    placeholder = { Text(stringResource(R.string.tags_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.field_notes)) },
                    placeholder = { Text(stringResource(R.string.notes_hint)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                Column {
                    Text(
                        text = stringResource(R.string.field_expiry),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = expiry?.let { Formats.dateOnly(it, isFa) }
                                ?: stringResource(R.string.no_expiry),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (expiry != null) {
                            DueBadge(expiry)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showDatePicker = true }) {
                            Text(stringResource(R.string.set_expiry))
                        }
                        if (expiry != null) {
                            TextButton(onClick = { expiryMillis = -1L }) {
                                Text(stringResource(R.string.clear_expiry))
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.protect_document),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.protect_document_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = encrypted, onCheckedChange = { encrypted = it })
                }

                Button(
                    onClick = {
                        onSave(
                            name,
                            categoryId.takeIf { it.isNotEmpty() },
                            folderId.takeIf { it.isNotEmpty() },
                            tagsText,
                            notes,
                            expiry,
                            encrypted
                        )
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.save_changes))
                }
            }
        }

        item {
            DetailCard {
                Text(
                    text = stringResource(R.string.doc_detail_title),
                    style = MaterialTheme.typography.titleMedium
                )
                InfoRow(stringResource(R.string.field_size), Formats.size(document.sizeBytes))
                InfoRow(
                    stringResource(R.string.field_added),
                    Formats.dateTime(document.createdAt, isFa)
                )
                InfoRow(
                    stringResource(R.string.field_updated),
                    Formats.dateTime(document.updatedAt, isFa)
                )
                document.pageCount?.let { pages ->
                    InfoRow(stringResource(R.string.field_pages), pages.toString())
                }
                InfoRow(
                    stringResource(R.string.field_expiry),
                    expiry?.let { Formats.dateOnly(it, isFa) } ?: stringResource(R.string.no_expiry)
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }

    if (showDatePicker) {
        ExpiryDatePickerDialog(
            initialMillis = expiry,
            onDismiss = { showDatePicker = false },
            onPick = { expiryMillis = it }
        )
    }
}

@Composable
private fun DetailCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun PreviewUnavailable(onOpenWith: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.preview_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenWith) {
            Text(stringResource(R.string.open_with))
        }
    }
}

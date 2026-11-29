@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.digitaldoc.manager.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.digitaldoc.manager.R
import com.digitaldoc.manager.data.DocKind
import com.digitaldoc.manager.ui.CollectMessages
import com.digitaldoc.manager.ui.DdmScaffold
import com.digitaldoc.manager.ui.DocumentRow
import com.digitaldoc.manager.ui.DocumentsViewModel
import com.digitaldoc.manager.ui.EmptyState
import com.digitaldoc.manager.ui.FilterMenuChip
import com.digitaldoc.manager.ui.IMPORT_MIME_TYPES
import com.digitaldoc.manager.ui.SelectOption
import com.digitaldoc.manager.ui.categoryLabel
import com.digitaldoc.manager.ui.rememberViewModel

@Composable
fun DocumentsScreen(
    folderId: String?,
    onBack: (() -> Unit)?,
    onOpenDocument: (String) -> Unit,
    onOpenFolders: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSubfolder: (String) -> Unit
) {
    val vm = rememberViewModel(key = "documents-${folderId ?: "all"}") {
        DocumentsViewModel(folderId)
    }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)

    val documents by vm.items.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> vm.importUris(uris) }

    val folderName = folders.firstOrNull { it.id == folderId }?.name
    val subfolders = folders.filter { it.parentId == folderId }.sortedBy { it.name }

    val categoryOptions = listOf(
        SelectOption(null, stringResource(R.string.all_categories))
    ) + categories.map {
        SelectOption(it.id, categoryLabel(context, it.presetKey, it.name))
    }
    val kindOptions = listOf(
        SelectOption(null, stringResource(R.string.all_types)),
        SelectOption(DocKind.PDF, stringResource(R.string.type_pdf)),
        SelectOption(DocKind.IMAGE, stringResource(R.string.type_images)),
        SelectOption(DocKind.WORD, stringResource(R.string.type_word)),
        SelectOption(DocKind.EXCEL, stringResource(R.string.type_excel)),
        SelectOption(DocKind.TEXT, stringResource(R.string.type_text))
    )
    val sortOptions = listOf(
        SelectOption(DocumentsViewModel.SORT_NEWEST.toString(), stringResource(R.string.sort_newest)),
        SelectOption(DocumentsViewModel.SORT_OLDEST.toString(), stringResource(R.string.sort_oldest)),
        SelectOption(DocumentsViewModel.SORT_NAME.toString(), stringResource(R.string.sort_name)),
        SelectOption(DocumentsViewModel.SORT_SIZE.toString(), stringResource(R.string.sort_size)),
        SelectOption(DocumentsViewModel.SORT_EXPIRY.toString(), stringResource(R.string.sort_expiry))
    )

    val selectedCategory = categoryOptions.firstOrNull { it.value == filters.categoryId }?.label
        ?: stringResource(R.string.all_categories)
    val selectedKind = kindOptions.firstOrNull { it.value == filters.kind }?.label
        ?: stringResource(R.string.all_types)
    val selectedSort = sortOptions.firstOrNull { it.value == filters.sort.toString() }?.label
        ?: stringResource(R.string.sort_newest)

    val hasFilters = filters.query.isNotBlank() ||
        filters.categoryId != null || filters.kind != null

    DdmScaffold(
        title = folderName ?: stringResource(R.string.all_documents),
        subtitle = stringResource(R.string.doc_count_format, documents.size),
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            IconButton(onClick = onOpenSearch) {
                Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search))
            }
            IconButton(onClick = onOpenFolders) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = stringResource(R.string.folders_title)
                )
            }
            IconButton(onClick = { importLauncher.launch(IMPORT_MIME_TYPES) }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.import_files))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (importing) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
            }

            OutlinedTextField(
                value = filters.query,
                onValueChange = vm::setQuery,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (filters.query.isNotEmpty()) {
                        IconButton(onClick = { vm.setQuery("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterMenuChip(
                    label = stringResource(R.string.field_category),
                    selectedLabel = selectedCategory,
                    options = categoryOptions,
                    onSelect = vm::setCategory
                )
                FilterMenuChip(
                    label = stringResource(R.string.search_type),
                    selectedLabel = selectedKind,
                    options = kindOptions,
                    onSelect = vm::setKind
                )
                FilterMenuChip(
                    label = stringResource(R.string.sort),
                    selectedLabel = selectedSort,
                    options = sortOptions,
                    onSelect = { vm.setSort(it?.toIntOrNull() ?: DocumentsViewModel.SORT_NEWEST) }
                )
                if (hasFilters) {
                    AssistChip(
                        onClick = { vm.clearFilters() },
                        label = { Text(stringResource(R.string.clear_filters)) }
                    )
                }
            }

            if (subfolders.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(subfolders, key = { it.id }) { folder ->
                        AssistChip(
                            onClick = { onOpenSubfolder(folder.id) },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_folder),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = folder.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }

            if (documents.isEmpty()) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    EmptyState(
                        title = stringResource(
                            if (hasFilters) R.string.no_results_title else R.string.empty_documents_title
                        ),
                        message = stringResource(
                            if (hasFilters) R.string.no_results_hint else R.string.empty_documents_hint
                        ),
                        actionLabel = stringResource(
                            if (hasFilters) R.string.clear_filters else R.string.import_files
                        ),
                        onAction = {
                            if (hasFilters) vm.clearFilters()
                            else importLauncher.launch(IMPORT_MIME_TYPES)
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(documents, key = { it.doc.id }) { item ->
                        DocumentRow(item = item, onClick = { onOpenDocument(item.doc.id) })
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }
}

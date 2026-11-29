@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.digitaldoc.manager.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import com.digitaldoc.manager.ui.SelectOption
import com.digitaldoc.manager.ui.categoryLabel
import com.digitaldoc.manager.ui.folderPathMap
import com.digitaldoc.manager.ui.rememberViewModel

@Composable
fun SearchScreen(onBack: () -> Unit, onOpenDocument: (String) -> Unit) {
    val vm = rememberViewModel { DocumentsViewModel() }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)

    val documents by vm.items.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val paths = remember(folders) { folderPathMap(folders) }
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
    val folderOptions = listOf(
        SelectOption(null, stringResource(R.string.all_folders))
    ) + folders.map {
        SelectOption(it.id, paths[it.id] ?: it.name)
    }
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
    val selectedFolder = folderOptions.firstOrNull { it.value == filters.folderId }?.label
        ?: stringResource(R.string.all_folders)
    val selectedSort = sortOptions.firstOrNull { it.value == filters.sort.toString() }?.label
        ?: stringResource(R.string.sort_newest)

    val hasFilters = filters.query.isNotBlank() || filters.categoryId != null ||
        filters.kind != null || filters.folderId != null

    DdmScaffold(
        title = stringResource(R.string.search_title),
        subtitle = stringResource(R.string.search_subtitle),
        onBack = onBack,
        snackbarHostState = snackbar
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = filters.query,
                onValueChange = vm::setQuery,
                placeholder = { Text(stringResource(R.string.search_content_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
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
                    .focusRequester(focusRequester)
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
                    label = stringResource(R.string.folder_label),
                    selectedLabel = selectedFolder,
                    options = folderOptions,
                    onSelect = vm::setFolder
                )
                FilterMenuChip(
                    label = stringResource(R.string.sort),
                    selectedLabel = selectedSort,
                    options = sortOptions,
                    onSelect = { vm.setSort(it?.toIntOrNull() ?: 0) }
                )
                if (hasFilters) {
                    AssistChip(
                        onClick = { vm.clearFilters(keepFolder = false) },
                        label = { Text(stringResource(R.string.clear_filters)) }
                    )
                }
            }

            Text(
                text = stringResource(R.string.results_format, documents.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(4.dp))

            if (documents.isEmpty()) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    EmptyState(
                        title = stringResource(R.string.search_empty_title),
                        message = stringResource(R.string.search_empty_hint),
                        actionLabel = if (hasFilters) stringResource(R.string.clear_filters) else null,
                        onAction = if (hasFilters) {
                            { vm.clearFilters(keepFolder = false) }
                        } else {
                            null
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(documents, key = { it.doc.id }) { item ->
                        DocumentRow(item = item, onClick = { onOpenDocument(item.doc.id) })
                    }
                }
            }
        }
    }
}

@file:OptIn(ExperimentalMaterial3Api::class)

package com.digitaldoc.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.digitaldoc.manager.R
import com.digitaldoc.manager.data.CategoryEntity
import com.digitaldoc.manager.data.CategoryWithCount
import com.digitaldoc.manager.data.FolderEntity
import com.digitaldoc.manager.ui.CategoryDialog
import com.digitaldoc.manager.ui.CollectMessages
import com.digitaldoc.manager.ui.ConfirmDialog
import com.digitaldoc.manager.ui.DdmScaffold
import com.digitaldoc.manager.ui.EmptyState
import com.digitaldoc.manager.ui.FolderNameDialog
import com.digitaldoc.manager.ui.FoldersViewModel
import com.digitaldoc.manager.ui.TextInputDialog
import com.digitaldoc.manager.ui.categoryLabel
import com.digitaldoc.manager.ui.parseHexColor
import com.digitaldoc.manager.ui.rememberViewModel

@Composable
fun FoldersScreen(onBack: () -> Unit, onOpenFolder: (String) -> Unit) {
    val vm = rememberViewModel { FoldersViewModel() }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)

    val folders by vm.folders.collectAsStateWithLifecycle()
    val counts by vm.folderCounts.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(0) }
    var showCreateRoot by remember { mutableStateOf(false) }
    var createSubfolderIn by remember { mutableStateOf<FolderEntity?>(null) }
    var renameFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var deleteFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var deleteCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    val collapsed = remember { mutableStateMapOf<String, Boolean>() }

    DdmScaffold(
        title = stringResource(R.string.folders_title),
        subtitle = stringResource(R.string.folders_subtitle),
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            IconButton(onClick = {
                if (tab == 0) showCreateRoot = true else {
                    editingCategory = null
                    showCategoryDialog = true
                }
            }) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(
                        if (tab == 0) R.string.new_folder else R.string.add_category
                    )
                )
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = tab,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(stringResource(R.string.tab_folders)) }
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(stringResource(R.string.tab_categories)) }
                )
            }

            if (tab == 0) {
                if (folders.isEmpty()) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        EmptyState(
                            title = stringResource(R.string.empty_folders_title),
                            message = stringResource(R.string.empty_folders_hint),
                            icon = painterResource(R.drawable.ic_folder),
                            actionLabel = stringResource(R.string.new_folder),
                            onAction = { showCreateRoot = true }
                        )
                    }
                } else {
                    val visible = buildList {
                        fun walk(parentId: String?, depth: Int) {
                            folders.filter { it.parentId == parentId }
                                .sortedBy { it.name }
                                .forEach { folder ->
                                    add(folder to depth)
                                    if (collapsed[folder.id] != true) walk(folder.id, depth + 1)
                                }
                        }
                        walk(null, 0)
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(visible, key = { it.first.id }) { (folder, depth) ->
                            val hasChildren = folders.any { it.parentId == folder.id }
                            FolderRow(
                                folder = folder,
                                depth = depth,
                                hasChildren = hasChildren,
                                expanded = collapsed[folder.id] != true,
                                documentCount = counts[folder.id] ?: 0,
                                onToggle = {
                                    collapsed[folder.id] = collapsed[folder.id] != true
                                },
                                onOpen = { onOpenFolder(folder.id) },
                                onAddSubfolder = { createSubfolderIn = folder },
                                onRename = { renameFolder = folder },
                                onDelete = { deleteFolder = folder }
                            )
                        }
                    }
                }
            } else {
                if (categories.isEmpty()) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        EmptyState(
                            title = stringResource(R.string.tab_categories),
                            message = stringResource(R.string.empty_categories_hint),
                            actionLabel = stringResource(R.string.add_category),
                            onAction = {
                                editingCategory = null
                                showCategoryDialog = true
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categories, key = { it.category.id }) { item ->
                            CategoryRow(
                                item = item,
                                onEdit = {
                                    editingCategory = item.category
                                    showCategoryDialog = true
                                },
                                onDelete = { deleteCategory = item.category }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateRoot) {
        FolderNameDialog(
            title = stringResource(R.string.new_folder),
            initialParentId = null,
            parentLocked = false,
            folders = folders,
            onDismiss = { showCreateRoot = false },
            onConfirm = { name, parentId ->
                showCreateRoot = false
                vm.createFolder(name, parentId)
            }
        )
    }

    createSubfolderIn?.let { parent ->
        FolderNameDialog(
            title = stringResource(R.string.subfolder),
            initialParentId = parent.id,
            parentLocked = true,
            folders = folders,
            onDismiss = { createSubfolderIn = null },
            onConfirm = { name, _ ->
                createSubfolderIn = null
                vm.createFolder(name, parent.id)
            }
        )
    }

    renameFolder?.let { folder ->
        TextInputDialog(
            title = stringResource(R.string.rename),
            label = stringResource(R.string.folder_name_label),
            initialValue = folder.name,
            onDismiss = { renameFolder = null },
            onConfirm = { name ->
                renameFolder = null
                vm.renameFolder(folder.id, name)
            }
        )
    }

    deleteFolder?.let { folder ->
        ConfirmDialog(
            title = stringResource(R.string.delete_folder_title),
            message = stringResource(R.string.delete_folder_message),
            confirmLabel = stringResource(R.string.delete),
            destructive = true,
            onDismiss = { deleteFolder = null },
            onConfirm = { vm.deleteFolder(folder.id) }
        )
    }

    if (showCategoryDialog) {
        CategoryDialog(
            category = editingCategory,
            onDismiss = { showCategoryDialog = false },
            onConfirm = { name, colorHex ->
                val target = editingCategory
                showCategoryDialog = false
                if (target == null) vm.createCategory(name, colorHex)
                else vm.updateCategory(target.id, name, colorHex)
            }
        )
    }

    deleteCategory?.let { category ->
        ConfirmDialog(
            title = stringResource(R.string.delete_category_title),
            message = stringResource(R.string.delete_category_message),
            confirmLabel = stringResource(R.string.delete),
            destructive = true,
            onDismiss = { deleteCategory = null },
            onConfirm = { vm.deleteCategory(category.id) }
        )
    }
}

@Composable
private fun FolderRow(
    folder: FolderEntity,
    depth: Int,
    hasChildren: Boolean,
    expanded: Boolean,
    documentCount: Int,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onAddSubfolder: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width((12 + depth * 16).dp))
        if (hasChildren) {
            IconButton(onClick = onToggle, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowDown
                    else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Spacer(Modifier.width(30.dp))
        }
        Icon(
            painter = painterResource(R.drawable.ic_folder),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.docs_count, documentCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.subfolder)) },
                    onClick = {
                        menuOpen = false
                        onAddSubfolder()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.rename)) },
                    onClick = {
                        menuOpen = false
                        onRename()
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
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun CategoryRow(
    item: CategoryWithCount,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val category = item.category
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(parseHexColor(category.colorHex).copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(category.colorHex))
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = categoryLabel(context, category.presetKey, category.name),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = stringResource(R.string.docs_count, item.docCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit))
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = stringResource(R.string.delete),
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.digitaldoc.manager.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.digitaldoc.manager.R
import com.digitaldoc.manager.data.DocKind
import com.digitaldoc.manager.data.DocumentEntity
import com.digitaldoc.manager.data.KindStat
import com.digitaldoc.manager.util.Formats
import com.digitaldoc.manager.ui.CollectMessages
import com.digitaldoc.manager.ui.DdmScaffold
import com.digitaldoc.manager.ui.DueBadge
import com.digitaldoc.manager.ui.EmptyState
import com.digitaldoc.manager.ui.IMPORT_MIME_TYPES
import com.digitaldoc.manager.ui.SectionHeader
import com.digitaldoc.manager.ui.StatCard
import com.digitaldoc.manager.ui.DashboardViewModel
import com.digitaldoc.manager.ui.kindStringRes
import com.digitaldoc.manager.ui.rememberViewModel

@Composable
fun DashboardScreen(
    onOpenDocuments: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenFolders: () -> Unit,
    onOpenScan: () -> Unit,
    onOpenReminders: () -> Unit
) {
    val vm = rememberViewModel { DashboardViewModel() }
    val context = LocalContext.current
    val isFa = Formats.isPersian(context)
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)

    val documentCount by vm.documentCount.collectAsStateWithLifecycle()
    val totalSize by vm.totalSize.collectAsStateWithLifecycle()
    val folderCount by vm.folderCount.collectAsStateWithLifecycle()
    val expiringCount by vm.expiringCount.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val expiring by vm.expiring.collectAsStateWithLifecycle()
    val kindStats by vm.kindStats.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> vm.importUris(uris) }

    DdmScaffold(
        title = stringResource(R.string.dashboard_title),
        subtitle = stringResource(R.string.app_tagline),
        snackbarHostState = snackbar
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (importing) {
                item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        label = stringResource(R.string.stat_total_docs),
                        value = Formats.number(documentCount.toLong(), isFa),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = stringResource(R.string.stat_storage),
                        value = Formats.size(totalSize),
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        label = stringResource(R.string.stat_folders),
                        value = Formats.number(folderCount.toLong(), isFa),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        label = stringResource(R.string.stat_expiring),
                        value = Formats.number(expiringCount.toLong(), isFa),
                        tint = if (expiringCount > 0) Color(0xFFF59E0B)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(
                        label = stringResource(R.string.import_files),
                        icon = painterResource(R.drawable.ic_notification),
                        modifier = Modifier.weight(1f),
                        onClick = { importLauncher.launch(IMPORT_MIME_TYPES) }
                    )
                    QuickAction(
                        label = stringResource(R.string.scan_document),
                        icon = painterResource(R.drawable.ic_camera),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenScan
                    )
                    QuickAction(
                        label = stringResource(R.string.new_folder),
                        icon = painterResource(R.drawable.ic_folder),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFolders
                    )
                }
            }

            if (documentCount == 0) {
                item {
                    EmptyState(
                        title = stringResource(R.string.empty_title),
                        message = stringResource(R.string.empty_hint),
                        actionLabel = stringResource(R.string.import_files),
                        onAction = { importLauncher.launch(IMPORT_MIME_TYPES) }
                    )
                }
            } else {
                if (recent.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.recent_documents),
                            actionLabel = stringResource(R.string.view_all),
                            onAction = onOpenDocuments
                        )
                    }
                    items(recent, key = { "recent-${it.id}" }) { document ->
                        RecentDocumentRow(document, onClick = { onOpenDocument(document.id) })
                    }
                }

                if (expiring.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.upcoming_expiries),
                            actionLabel = stringResource(R.string.view_all),
                            onAction = onOpenReminders
                        )
                    }
                    items(expiring, key = { "expiring-${it.id}" }) { document ->
                        RecentDocumentRow(
                            document = document,
                            onClick = { onOpenDocument(document.id) },
                            showExpiry = true
                        )
                    }
                }

                if (totalSize > 0) {
                    item { StorageBreakdown(kindStats, totalSize, isFa) }
                }
            }
        }
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: Painter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentDocumentRow(
    document: DocumentEntity,
    onClick: () -> Unit,
    showExpiry: Boolean = false
) {
    val context = LocalContext.current
    val isFa = Formats.isPersian(context)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.digitaldoc.manager.ui.DocumentThumbnail(document, Modifier.size(44.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = document.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(kindStringRes(document.kind)) + " · " +
                    Formats.size(document.sizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (showExpiry && document.expiryDate != null) {
            DueBadge(document.expiryDate)
        } else {
            Text(
                text = Formats.date(document.createdAt, isFa),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StorageBreakdown(stats: List<KindStat>, total: Long, isFa: Boolean) {
    if (stats.isEmpty() || total <= 0) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.storage_breakdown),
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
        ) {
            stats.filter { it.total > 0 }.forEach { stat ->
                Box(
                    Modifier
                        .weight(stat.total.toFloat())
                        .fillMaxHeight()
                        .background(kindColor(stat.kind))
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            stats.filter { it.total > 0 }.forEach { stat ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(kindColor(stat.kind))
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(kindStringRes(stat.kind)) + " · " + Formats.size(stat.total),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun kindColor(kind: String): Color = when (kind) {
    DocKind.PDF -> Color(0xFFEF4444)
    DocKind.IMAGE -> Color(0xFF0EA5E9)
    DocKind.WORD -> Color(0xFF6366F1)
    DocKind.EXCEL -> Color(0xFF10B981)
    DocKind.TEXT -> Color(0xFFF59E0B)
    else -> Color(0xFF94A3B8)
}

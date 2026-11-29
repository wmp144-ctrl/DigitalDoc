@file:OptIn(ExperimentalMaterial3Api::class)

package com.digitaldoc.manager.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.digitaldoc.manager.R
import com.digitaldoc.manager.data.DocumentEntity
import com.digitaldoc.manager.ui.DdmScaffold
import com.digitaldoc.manager.ui.DocumentThumbnail
import com.digitaldoc.manager.ui.DueBadge
import com.digitaldoc.manager.ui.EmptyState
import com.digitaldoc.manager.ui.RemindersViewModel
import com.digitaldoc.manager.ui.SectionHeader
import com.digitaldoc.manager.ui.SelectField
import com.digitaldoc.manager.ui.SelectOption
import com.digitaldoc.manager.ui.kindStringRes
import com.digitaldoc.manager.ui.rememberViewModel
import com.digitaldoc.manager.util.Formats

@Composable
fun RemindersScreen(onOpenDocument: (String) -> Unit) {
    val vm = rememberViewModel { RemindersViewModel() }
    val context = LocalContext.current
    val isFa = Formats.isPersian(context)
    val documents by vm.documents.collectAsStateWithLifecycle()
    val notificationsEnabled by vm.notificationsEnabled.collectAsStateWithLifecycle()
    val reminderDays by vm.reminderDays.collectAsStateWithLifecycle()

    var notificationGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notificationGranted = granted }

    val today = Formats.todayStartUtc()
    val dayMillis = 86_400_000L
    val overdue = documents.filter { (it.expiryDate ?: 0L) < today }
    val dueToday = documents.filter { (it.expiryDate ?: -1L) in today until (today + dayMillis) }
    val upcoming = documents.filter { (it.expiryDate ?: Long.MAX_VALUE) >= today + dayMillis }

    DdmScaffold(
        title = stringResource(R.string.reminders_title),
        subtitle = stringResource(R.string.reminders_subtitle)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.enable_notifications),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.enable_notifications_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = notificationsEnabled,
                                onCheckedChange = { vm.setNotificationsEnabled(it) }
                            )
                        }
                        if (notificationsEnabled) {
                            Spacer(Modifier.height(10.dp))
                            SelectField(
                                label = stringResource(R.string.reminder_days_before),
                                selectedLabel = stringResource(R.string.reminder_days_option, reminderDays),
                                options = listOf(3, 7, 14, 30).map {
                                    SelectOption(it.toString(), stringResource(R.string.reminder_days_option, it))
                                },
                                onSelect = { vm.setReminderDays(it?.toIntOrNull() ?: 7) }
                            )
                            if (!notificationGranted) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.reminder_permission_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }) {
                                    Text(stringResource(R.string.grant_permission))
                                }
                            }
                        }
                    }
                }
            }

            if (documents.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.no_reminders_title),
                        message = stringResource(R.string.no_reminders_hint)
                    )
                }
            } else {
                if (overdue.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.section_overdue) +
                                " · " + stringResource(R.string.doc_count_format, overdue.size)
                        )
                    }
                    items(overdue, key = { "overdue-${it.id}" }) { document ->
                        ReminderRow(document, isFa, onOpenDocument)
                    }
                }
                if (dueToday.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.section_today) +
                                " · " + stringResource(R.string.doc_count_format, dueToday.size)
                        )
                    }
                    items(dueToday, key = { "today-${it.id}" }) { document ->
                        ReminderRow(document, isFa, onOpenDocument)
                    }
                }
                if (upcoming.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.section_upcoming) +
                                " · " + stringResource(R.string.doc_count_format, upcoming.size)
                        )
                    }
                    items(upcoming, key = { "upcoming-${it.id}" }) { document ->
                        ReminderRow(document, isFa, onOpenDocument)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderRow(
    document: DocumentEntity,
    isFa: Boolean,
    onOpenDocument: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onOpenDocument(document.id) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DocumentThumbnail(document, Modifier.size(46.dp))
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
                    Formats.dateOnly(document.expiryDate, isFa),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        document.expiryDate?.let { DueBadge(it) }
    }
}

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.digitaldoc.manager.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.digitaldoc.manager.R
import com.digitaldoc.manager.ui.BusyDialog
import com.digitaldoc.manager.ui.CollectMessages
import com.digitaldoc.manager.ui.DdmScaffold
import com.digitaldoc.manager.ui.SettingsViewModel
import com.digitaldoc.manager.ui.rememberViewModel
import com.digitaldoc.manager.util.Formats
import com.digitaldoc.manager.util.ServiceLocator
import com.digitaldoc.manager.util.SettingsStore

@Composable
fun SettingsScreen() {
    val vm = rememberViewModel { SettingsViewModel() }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(vm.messages, snackbar)

    val theme by vm.theme.collectAsStateWithLifecycle()
    val ocrLanguage by vm.ocrLanguage.collectAsStateWithLifecycle()
    val storageBytes by vm.storageBytes.collectAsStateWithLifecycle()
    val documentCount by vm.documentCount.collectAsStateWithLifecycle()
    val busyMessage by vm.busyMessage.collectAsStateWithLifecycle()

    var lockEnabled by remember { mutableStateOf(vm.isLockEnabled()) }
    var biometricEnabled by remember { mutableStateOf(vm.isBiometricEnabled()) }
    val biometricAvailable = remember { vm.canUseBiometrics(context) }
    var currentLanguage by remember { mutableStateOf(ServiceLocator.settings.currentLanguage()) }
    var showSetPin by remember { mutableStateOf(false) }
    var showDisablePin by remember { mutableStateOf(false) }
    var showCreatePassword by remember { mutableStateOf(false) }
    var showRestorePassword by remember { mutableStateOf(false) }
    var pendingBackupPassword by remember { mutableStateOf<String?>(null) }
    var pendingRestorePassword by remember { mutableStateOf<String?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) vm.createBackup(uri, pendingBackupPassword)
        pendingBackupPassword = null
    }
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.restore(uri, pendingRestorePassword)
        pendingRestorePassword = null
    }

    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0.0"
    }

    DdmScaffold(
        title = stringResource(R.string.settings_title),
        snackbarHostState = snackbar
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsSection(stringResource(R.string.section_appearance)) {
                    Text(
                        text = stringResource(R.string.theme_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            SettingsStore.THEME_SYSTEM to R.string.theme_system,
                            SettingsStore.THEME_LIGHT to R.string.theme_light,
                            SettingsStore.THEME_DARK to R.string.theme_dark
                        ).forEach { (value, labelRes) ->
                            FilterChip(
                                selected = theme == value,
                                onClick = { vm.setTheme(value) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.language_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = currentLanguage == "fa",
                            onClick = {
                                currentLanguage = "fa"
                                vm.setLanguage("fa")
                            },
                            label = { Text(stringResource(R.string.language_fa)) }
                        )
                        FilterChip(
                            selected = currentLanguage == "en",
                            onClick = {
                                currentLanguage = "en"
                                vm.setLanguage("en")
                            },
                            label = { Text(stringResource(R.string.language_en)) }
                        )
                    }
                }
            }

            item {
                SettingsSection(stringResource(R.string.section_security)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_lock),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = stringResource(
                                    if (lockEnabled) R.string.app_lock_on_desc
                                    else R.string.app_lock_off_desc
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = lockEnabled,
                            onCheckedChange = { checked ->
                                if (checked) showSetPin = true else showDisablePin = true
                            }
                        )
                    }
                    if (lockEnabled) {
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.biometric_unlock),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(
                                        if (biometricAvailable) R.string.biometric_unlock_desc
                                        else R.string.biometric_unavailable
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = biometricEnabled && biometricAvailable,
                                enabled = biometricAvailable,
                                onCheckedChange = {
                                    biometricEnabled = it
                                    vm.setBiometric(it)
                                }
                            )
                        }
                        TextButton(onClick = { showSetPin = true }) {
                            Text(stringResource(R.string.change_pin))
                        }
                    }
                }
            }

            item {
                SettingsSection(stringResource(R.string.section_ocr)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = ocrLanguage == SettingsStore.OCR_FAS_ENG,
                            onClick = { vm.setOcrLanguage(SettingsStore.OCR_FAS_ENG) },
                            label = { Text(stringResource(R.string.ocr_fas_eng)) }
                        )
                        FilterChip(
                            selected = ocrLanguage == SettingsStore.OCR_ENG,
                            onClick = { vm.setOcrLanguage(SettingsStore.OCR_ENG) },
                            label = { Text(stringResource(R.string.ocr_eng)) }
                        )
                    }
                    Text(
                        text = stringResource(R.string.ocr_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SettingsSection(stringResource(R.string.section_backup)) {
                    Text(
                        text = stringResource(R.string.backup_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { showCreatePassword = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.create_backup))
                    }
                    OutlinedButton(
                        onClick = { showRestorePassword = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.restore_backup))
                    }
                }
            }

            item {
                SettingsSection(stringResource(R.string.section_storage)) {
                    Row {
                        Text(
                            text = stringResource(R.string.used_storage),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = Formats.size(storageBytes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row {
                        Text(
                            text = stringResource(R.string.stat_total_docs),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.docs_total_label, documentCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(
                        onClick = vm::clearCache,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.clear_cache))
                    }
                }
            }

            item {
                SettingsSection(stringResource(R.string.section_about)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.version_label, versionName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.offline_badge),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showSetPin) {
        SetPinDialog(
            title = stringResource(if (lockEnabled) R.string.change_pin else R.string.set_pin),
            onDismiss = { showSetPin = false },
            onConfirm = { pin ->
                showSetPin = false
                vm.setPin(pin)
                lockEnabled = true
            }
        )
    }

    if (showDisablePin) {
        VerifyPinDialog(
            title = stringResource(R.string.disable_lock_title),
            message = stringResource(R.string.disable_lock_message),
            onDismiss = { showDisablePin = false },
            verify = vm::verifyPin,
            onVerified = { pin ->
                showDisablePin = false
                vm.disableLock(pin)
                lockEnabled = false
                biometricEnabled = false
            }
        )
    }

    if (showCreatePassword) {
        PasswordPromptDialog(
            title = stringResource(R.string.create_backup),
            onDismiss = { showCreatePassword = false },
            onConfirm = { password ->
                showCreatePassword = false
                pendingBackupPassword = password.takeIf { it.isNotBlank() }
                createBackupLauncher.launch("digital-docs-backup-${Formats.shortDateForName()}.ddmbak")
            }
        )
    }

    if (showRestorePassword) {
        PasswordPromptDialog(
            title = stringResource(R.string.restore_backup),
            onDismiss = { showRestorePassword = false },
            onConfirm = { password ->
                showRestorePassword = false
                pendingRestorePassword = password.takeIf { it.isNotBlank() }
                restoreBackupLauncher.launch(arrayOf("*/*"))
            }
        )
    }

    BusyDialog(busyMessage)
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            content()
        }
    }
}

@Composable
private fun SetPinDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (it.length <= 6 && it.all { char -> char.isDigit() }) {
                            pin = it
                            errorRes = null
                        }
                    },
                    label = { Text(stringResource(R.string.pin_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    supportingText = { Text(stringResource(R.string.pin_rule)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        if (it.length <= 6 && it.all { char -> char.isDigit() }) {
                            confirmPin = it
                            errorRes = null
                        }
                    },
                    label = { Text(stringResource(R.string.pin_confirm_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                errorRes?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(it),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    pin.length < 4 -> errorRes = R.string.pin_rule
                    pin != confirmPin -> errorRes = R.string.pin_mismatch
                    else -> onConfirm(pin)
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun VerifyPinDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    verify: (String) -> Boolean,
    onVerified: (String) -> Unit
) {
    var pin by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (it.length <= 6 && it.all { char -> char.isDigit() }) {
                            pin = it
                            error = false
                        }
                    },
                    label = { Text(stringResource(R.string.pin_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = error,
                    supportingText = {
                        if (error) {
                            Text(
                                text = stringResource(R.string.pin_wrong),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pin.length >= 4 && verify(pin)) onVerified(pin) else error = true
            }) { Text(stringResource(R.string.confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun PasswordPromptDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.backup_password_label)) },
                    placeholder = { Text(stringResource(R.string.backup_password_hint)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.backup_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(password) }) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

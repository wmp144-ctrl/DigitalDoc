package com.digitaldoc.manager

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.digitaldoc.manager.ui.AppRoot
import com.digitaldoc.manager.ui.LockScreen
import com.digitaldoc.manager.ui.theme.DdmTheme
import com.digitaldoc.manager.util.AppSession
import com.digitaldoc.manager.util.NotificationHelper
import com.digitaldoc.manager.util.SecurityManager
import com.digitaldoc.manager.util.ServiceLocator

class MainActivity : AppCompatActivity() {
    private lateinit var security: SecurityManager
    private var locked by mutableStateOf(false)
    private var pendingDocumentId by mutableStateOf<String?>(null)
    private var lastStoppedAt = 0L

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ServiceLocator.init(applicationContext)
        security = ServiceLocator.security
        locked = security.isLockEnabled && !AppSession.unlockedInProcess
        pendingDocumentId = intent?.getStringExtra(NotificationHelper.EXTRA_DOCUMENT_ID)
        requestNotificationPermissionIfNeeded()

        setContent {
            val theme by ServiceLocator.settings.theme.collectAsStateWithLifecycle()
            DdmTheme(themeMode = theme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (locked && security.isLockEnabled) {
                        LockScreen(onUnlocked = {
                            AppSession.unlockedInProcess = true
                            locked = false
                        })
                    } else {
                        AppRoot(
                            pendingDocumentId = pendingDocumentId,
                            onDocumentOpened = { pendingDocumentId = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(NotificationHelper.EXTRA_DOCUMENT_ID)?.let {
            pendingDocumentId = it
        }
    }

    override fun onStart() {
        super.onStart()
        if (security.isLockEnabled &&
            lastStoppedAt > 0 &&
            System.currentTimeMillis() - lastStoppedAt > 60_000L
        ) {
            AppSession.unlockedInProcess = false
            locked = true
        }
    }

    override fun onStop() {
        super.onStop()
        lastStoppedAt = System.currentTimeMillis()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

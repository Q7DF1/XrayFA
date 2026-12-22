package com.android.xrayfa

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.android.xrayfa.shared.ui.widgets.SharedDialog
import com.android.xrayfa.shared.ui.widgets.SharedDialogAction
import com.android.xrayfa.shared.ui.widgets.SharedDialogActionTone
import com.android.xrayfa.ui.AndroidAppShell
import com.android.xrayfa.ui.navigation.AndroidRootAction
import com.android.xrayfa.ui.navigation.AndroidRootActionCoordinator
import com.android.xrayfa.ui.rememberAndroidRootLifecycle
import com.android.xrayfa.agent.AgentScreen
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.viewmodel.XrayViewmodel
import com.android.xrayfa.ui.XrayBaseActivity
import com.android.xrayfa.viewmodel.AppsViewmodel
import com.android.xrayfa.viewmodel.AppsViewmodelFactory
import com.android.xrayfa.viewmodel.SettingsViewmodel
import com.android.xrayfa.viewmodel.SettingsViewmodelFactory
import com.android.xrayfa.viewmodel.XrayViewmodelFactory
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
class MainActivity constructor(
    val xrayViewmodelFactory: XrayViewmodelFactory,
    val settingsViewmodelFactory: SettingsViewmodelFactory,
    val appViewmodelFactory: AppsViewmodelFactory,
    val rootActionCoordinator: AndroidRootActionCoordinator,
    private val settingsRepository: SettingsRepository,
) : XrayBaseActivity() {

    private lateinit var xrayViewmodel: XrayViewmodel

    private lateinit var settingsViewmodel: SettingsViewmodel
    private var showNotificationPermissionDialog by mutableStateOf(false)

    @SuppressLint("SourceLockedOrientationActivity")
    @Composable
    override fun Content(isLandscape: Boolean) {
        val appViewmodel =
            ViewModelProvider.create(this, appViewmodelFactory)[AppsViewmodel::class.java]
        val lifecycle = rememberAndroidRootLifecycle()

        LaunchedEffect(Unit) {
            checkNotificationPermission()
        }
        AndroidAppShell(
            lifecycle = lifecycle,
            settingsViewmodel = settingsViewmodel,
            appsViewmodel = appViewmodel,
            xrayViewmodel = xrayViewmodel,
            rootActionCoordinator = rootActionCoordinator,
        )
        if (showNotificationPermissionDialog) {
            SharedDialog(
                onDismissRequest = { showNotificationPermissionDialog = false },
                title = stringResource(R.string.notification_permission_title),
                confirmAction = SharedDialogAction(
                    label = stringResource(R.string.notification_permission_grant_button),
                    onClick = {
                        showNotificationPermissionDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                ),
                dismissAction = SharedDialogAction(
                    label = stringResource(R.string.notification_permission_reject_button),
                    onClick = { showNotificationPermissionDialog = false },
                    tone = SharedDialogActionTone.Neutral,
                ),
            ) {
                Text(stringResource(R.string.notification_permission_rationale))
            }
        }
    }

    companion object {
        const val TAG = "MainActivity"
        const val ACTION_OPEN_SCAN = "open_scan"
        const val ACTION_START_SERVICE = "start_service"
        const val ACTION_STOP_SERVICE = "stop_service"
        const val ACTION_WIDGET_HOME = "widget_home"
        const val ACTION_WIDGET_NODES = "widget_nodes"
    }


    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        xrayViewmodel =
            ViewModelProvider(this, xrayViewmodelFactory)[XrayViewmodel::class.java]
        settingsViewmodel = ViewModelProvider
            .create(this, settingsViewmodelFactory)[SettingsViewmodel::class.java]
        handleShortcutIntent(intent)
        lifecycleScope.launch {
            settingsRepository.settingsFlow.flowWithLifecycle(lifecycle, Lifecycle.State.STARTED)
                .collect { state ->
                    val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
                    activityManager.appTasks.forEach {
                        val taskInfo = it.taskInfo
                        val currentTaskId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            taskInfo?.taskId
                        } else {
                            @Suppress("DEPRECATION")
                            taskInfo?.id
                        }
                        if (currentTaskId == taskId) {
                            //set flag: Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                            it.setExcludeFromRecents(state.hideFromRecents)
                        }
                    }
                }

        }
    }


    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                //TODO migrate to after click the start button
            } else {
                Toast.makeText(this, getString(R.string.notification_permission_denied), Toast.LENGTH_SHORT).show()
            }
        }

    fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                    //todo migrate to after click the start button
                }
                shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS) -> {
                    showNotificationPermissionDialog = true
                }
                else -> {
                    requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        } else {
            //todo migrate to before click the start button
        }
    }


    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShortcutIntent(intent)
    }

    private val vpnPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && !xrayViewmodel.isServiceRunning()) {
                xrayViewmodel.startXrayService(applicationContext)
            } else if (result.resultCode != Activity.RESULT_OK) {
                Toast.makeText(this, R.string.core_start_failed, Toast.LENGTH_SHORT).show()
            }
        }

    private fun handleShortcutIntent(intent: Intent) {
        val action = intent.getStringExtra("shortcut_action")
        // A shortcut is a one-shot request, including after Activity recreation.
        intent.removeExtra("shortcut_action")
        when (action) {
            ACTION_WIDGET_HOME -> rootActionCoordinator.dispatch(
                AndroidRootAction.OpenScreen(AgentScreen.Home),
            )
            ACTION_WIDGET_NODES -> rootActionCoordinator.dispatch(
                AndroidRootAction.OpenScreen(AgentScreen.Config),
            )
            ACTION_OPEN_SCAN -> {
                rootActionCoordinator.dispatch(AndroidRootAction.OpenQrScan)
            }
            ACTION_START_SERVICE -> {
                if (!xrayViewmodel.isServiceRunning()) {
                    val prepare = VpnService.prepare(this)
                    if (prepare != null) {
                        vpnPermissionLauncher.launch(prepare)
                    } else {
                        xrayViewmodel.startXrayService(applicationContext)
                    }
                }
            }
            ACTION_STOP_SERVICE -> {
                if (xrayViewmodel.isServiceRunning()) {
                    xrayViewmodel.stopXrayService(applicationContext)
                }
            }
        }
    }

}

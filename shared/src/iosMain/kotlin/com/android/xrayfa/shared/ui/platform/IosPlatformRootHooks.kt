package com.android.xrayfa.shared.ui.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.xrayfa.shared.navigation.HomeComponent
import com.android.xrayfa.shared.navigation.SettingsComponent
import com.android.xrayfa.shared.resources.*
import org.jetbrains.compose.resources.stringResource
import com.android.xrayfa.shared.ui.SharedHomeSection
import com.android.xrayfa.shared.ui.nav.rememberFloatingNavClearance
import com.android.xrayfa.shared.ui.home.HomeUiLabels
import com.android.xrayfa.shared.ui.qr.SharedQrScannerScreen
import com.android.xrayfa.shared.ui.rememberSettingsUiLabels
import com.android.xrayfa.shared.ui.settings.SharedBugReport
import com.android.xrayfa.shared.ui.settings.SharedInDevelopmentScreen
import com.android.xrayfa.shared.ui.settings.SharedInProcessAppLogScreen

/**
 * iOS [PlatformRootHooks]. Unimplemented Android-only slots stay on the
 * in-development UI; BugReport is real (QR sharing is handled in commonMain).
 */
object IosPlatformRootHooks : PlatformRootHooks {
    override val supportsBootAutoStart = false
    override val supportsHideFromRecents = false
    override val agentFunctionsAvailable = false

    @Composable
    override fun ColumnScope.SettingsGeneralExtras(component: SettingsComponent) = Unit

    @Composable
    override fun ColumnScope.SettingsNetworkExtras(component: SettingsComponent) {
        InDevelopmentSettingsNetworkExtras()
    }

    @Composable
    override fun AppsScreen(
        component: SettingsComponent,
        onOpenSearch: () -> Unit,
        onBack: () -> Unit,
        modifier: Modifier,
    ) {
        val labels = rememberSettingsUiLabels()
        SharedInDevelopmentScreen(
            title = labels.appsTitle,
            message = stringResource(Res.string.in_development_message),
            onBack = onBack,
            modifier = modifier,
            backContentDescription = labels.cancelLabel,
        )
    }

    @Composable
    override fun LogcatScreen(
        component: SettingsComponent,
        onBack: () -> Unit,
        modifier: Modifier,
    ) {
        SharedInProcessAppLogScreen(
            component = component,
            onBack = onBack,
            modifier = modifier,
        )
    }

    @Composable
    override fun QrScannerScreen(
        onResult: (String) -> Unit,
        onBack: () -> Unit,
        title: String,
        permissionRequiredMessage: String,
        modifier: Modifier,
    ) {
        // `SharedQrScannerScreen` 是 expect/actual，没有 modifier 参数；包一层承载共享容器。
        Box(modifier = modifier) {
            SharedQrScannerScreen(
                onResult = onResult,
                onBack = onBack,
                title = title,
                permissionRequiredMessage = permissionRequiredMessage,
            )
        }
    }

    @Composable
    override fun HomeSection(
        component: HomeComponent,
        labels: HomeUiLabels,
        modifier: Modifier,
    ) {
        SharedHomeSection(
            component = component,
            labels = labels,
            modifier = modifier,
            bottomContentPadding = rememberFloatingNavClearance(extraAboveBar = 8.dp),
        )
    }

    @Composable
    override fun BugReport(
        visible: Boolean,
        onDismiss: () -> Unit,
    ) {
        SharedBugReport(visible = visible, onDismiss = onDismiss)
    }
}

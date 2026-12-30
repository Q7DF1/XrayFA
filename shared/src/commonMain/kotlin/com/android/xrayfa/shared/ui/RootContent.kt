package com.android.xrayfa.shared.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.xrayfa.shared.ui.icons.Icons
import com.android.xrayfa.shared.ui.config.SelectedNodeViewport
import com.android.xrayfa.shared.ui.widgets.SharedDialog
import com.android.xrayfa.shared.ui.widgets.SharedDialogAction
import com.android.xrayfa.shared.ui.widgets.SharedDialogActionTone
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.intl.Locale
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.xrayfa.model.Node
import com.android.xrayfa.shared.config.NodeFormEditor
import com.android.xrayfa.shared.navigation.ConfigComponent
import com.android.xrayfa.shared.navigation.ConfigFilterIds
import com.android.xrayfa.shared.navigation.QrScanTarget
import com.android.xrayfa.shared.navigation.RootComponent
import com.android.xrayfa.shared.navigation.RootStackConfig
import com.android.xrayfa.shared.navigation.RootTab
import com.android.xrayfa.shared.platform.currentEpochSeconds
import com.android.xrayfa.shared.subscription.SubscriptionSyncManager
import com.android.xrayfa.shared.subscription.SubscriptionSyncNotice
import com.android.xrayfa.shared.subscription.resolveSubscriptionUsageRing
import com.android.xrayfa.shared.resources.Res
import com.android.xrayfa.shared.resources.allow_insecure_stripped_ack
import com.android.xrayfa.shared.resources.allow_insecure_stripped_message
import com.android.xrayfa.shared.resources.allow_insecure_stripped_title
import com.android.xrayfa.shared.resources.config
import com.android.xrayfa.shared.resources.home
import com.android.xrayfa.shared.resources.menu_subscription
import com.android.xrayfa.shared.resources.russia_routing_recommendation_accept
import com.android.xrayfa.shared.resources.russia_routing_recommendation_decline
import com.android.xrayfa.shared.resources.russia_routing_recommendation_message
import com.android.xrayfa.shared.resources.russia_routing_recommendation_title
import com.android.xrayfa.shared.resources.scan_node_qr_title
import com.android.xrayfa.shared.resources.scan_qr_permission_desc
import com.android.xrayfa.shared.resources.scan_subscription_qr_title
import com.android.xrayfa.shared.resources.subscription_failed_notice
import com.android.xrayfa.shared.resources.subscription_title
import com.android.xrayfa.shared.resources.subscription_updated_notice
import com.android.xrayfa.shared.ui.config.ConfigTabChromeState
import com.android.xrayfa.shared.ui.config.ConfigUiLabels
import com.android.xrayfa.shared.ui.config.OverlayScrollPending
import com.android.xrayfa.shared.ui.config.SharedEditScreen
import com.android.xrayfa.model.isJsonConfig
import com.android.xrayfa.model.isManagedXDrive
import com.android.xrayfa.config.XDriveForm
import com.android.xrayfa.shared.ui.config.JsonConfigEditScreen
import com.android.xrayfa.shared.ui.config.SharedSearchScreen
import com.android.xrayfa.shared.ui.config.rememberConfigTabChromeState
import com.android.xrayfa.shared.ui.nav.FloatingNavBackdropSource
import com.android.xrayfa.shared.ui.nav.FloatingNavBarHeight
import com.android.xrayfa.shared.ui.nav.FloatingNavBottomFade
import com.android.xrayfa.shared.ui.nav.FloatingNavBottomMargin
import com.android.xrayfa.shared.ui.nav.FloatingNavItem
import com.android.xrayfa.shared.ui.nav.ProvideFloatingNavBackdrop
import com.android.xrayfa.shared.ui.nav.XrayFloatingNav
import com.android.xrayfa.shared.ui.nav.toFloatingNavItem
import com.android.xrayfa.shared.ui.platform.LocalPlatformRootHooks
import com.android.xrayfa.shared.ui.settings.SharedConnectMapScreen
import com.android.xrayfa.shared.ui.settings.SharedDnsSettingsScreen
import com.android.xrayfa.shared.ui.settings.SharedRouteSettingsScreen
import com.android.xrayfa.shared.ui.subscription.SharedSubscriptionScreen
import com.android.xrayfa.shared.ui.subscription.SubscriptionIcon
import com.android.xrayfa.shared.ui.subscription.subscriptionErrorReasonText
import com.android.xrayfa.shared.ui.transitions.LocalSharedTransitionScope
import com.android.xrayfa.shared.ui.transitions.LocalStackAnimationScope
import com.android.xrayfa.shared.ui.transitions.SettingsDetailTransitions
import com.android.xrayfa.shared.ui.transitions.settingsDetailDestination
import com.android.xrayfa.shared.ui.transitions.TransitionDestinations
import com.android.xrayfa.shared.ui.transitions.XrayMotion
import com.android.xrayfa.shared.ui.transitions.floatingNavOverlay
import com.android.xrayfa.shared.ui.transitions.rememberDestinationShape
import com.android.xrayfa.shared.ui.transitions.sharedContainer
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.extensions.compose.experimental.stack.ChildStack
import com.arkivanov.decompose.extensions.compose.experimental.stack.animation.PredictiveBackParams
import com.arkivanov.decompose.extensions.compose.experimental.stack.animation.fade
import com.arkivanov.decompose.extensions.compose.experimental.stack.animation.stackAnimation
import com.arkivanov.decompose.extensions.compose.pages.ChildPages
import com.arkivanov.decompose.extensions.compose.pages.PagesScrollAnimation
import com.arkivanov.decompose.extensions.compose.stack.animation.predictiveback.materialPredictiveBackAnimatable
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform

@OptIn(ExperimentalDecomposeApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun RootContent(
    component: RootComponent,
    modifier: Modifier = Modifier,
) {
    val stack by component.stack.subscribeAsState()
    val stackIdle = stack.active.configuration is RootStackConfig.Idle
    val language = Locale.current.language
    val routingSettings by component.settingsComponent.state.subscribeAsState()
    LaunchedEffect(component.settingsComponent, language) {
        component.settingsComponent.onInitializeRussiaRoutingRecommendation(language)
    }
    if (language == "ru" && routingSettings.showRussiaRoutingRecommendation) {
        SharedDialog(
            onDismissRequest = { component.settingsComponent.onResolveRussiaRoutingRecommendation(false) },
            title = stringResource(Res.string.russia_routing_recommendation_title),
            confirmAction = SharedDialogAction(
                label = stringResource(Res.string.russia_routing_recommendation_accept),
                onClick = { component.settingsComponent.onResolveRussiaRoutingRecommendation(true) },
            ),
            dismissAction = SharedDialogAction(
                label = stringResource(Res.string.russia_routing_recommendation_decline),
                onClick = { component.settingsComponent.onResolveRussiaRoutingRecommendation(false) },
                tone = SharedDialogActionTone.Neutral,
            ),
        ) {
            Text(stringResource(Res.string.russia_routing_recommendation_message))
        }
    }
    val configLabels = rememberConfigUiLabels()
    val configChromeState = rememberConfigTabChromeState()
    val pages by component.pages.subscribeAsState()
    val configComponent = remember(pages.items) {
        pages.items.firstNotNullOfOrNull { (it.instance as? RootComponent.Child.Config)?.component }
    }
    val subscriptionSyncManager = remember {
        runCatching { KoinPlatform.getKoin().get<SubscriptionSyncManager>() }.getOrNull()
    }
    val onSubscriptionsScreen = stack.active.configuration is RootStackConfig.Subscriptions

    Box(modifier = modifier.fillMaxSize()) {
        SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                val platformHooks = LocalPlatformRootHooks.current
                val settingsLabels = rememberSettingsUiLabels()
                val routeSettingsLabels = rememberRouteSettingsUiLabels()
                if (!platformHooks.usesDecomposePredictiveBack) {
                    platformHooks.SystemBackHandler(
                        enabled = !stackIdle,
                        onBack = component::navigateBack,
                    )
                }

                ChildStack(
                stack = component.stack,
                modifier = Modifier.fillMaxSize(),
                animation =
                    stackAnimation(
                        // 只淡入淡出。再叠一层整页 scale 会和共享元素各缩一次，结束时跳一下，
                        // 而且这段时间输入被动画吃掉。
                        animator = fade(),
                        predictiveBackParams = {
                            if (!platformHooks.usesDecomposePredictiveBack) {
                                null
                            } else {
                                PredictiveBackParams(
                                    backHandler = component.backHandler,
                                    onBack = component::navigateBack,
                                    animatable = ::materialPredictiveBackAnimatable,
                                )
                            }
                        },
                    ),
            ) { child ->
                CompositionLocalProvider(LocalStackAnimationScope provides this) {
                    when (val instance = child.instance) {
                        RootComponent.StackChild.Idle ->
                            IdleContent(
                                component = component,
                                chromeState = configChromeState,
                                configLabels = configLabels,
                            )
                        RootComponent.StackChild.Settings ->
                            SettingsTabScreen(
                                component = component.settingsComponent,
                                onBack = component::navigateBack,
                                onAppsClick = component::openApps,
                                onLogcatClick = component::openLogcat,
                                onRouteClick = component::openRouteSettings,
                                onConnectMapClick = component::openConnectMap,
                                onDnsSettingsClick = component::openDnsSettings,
                                modifier =
                                    Modifier.sharedContainer(
                                        destination = TransitionDestinations.SETTINGS,
                                        fixedContentSize = true,
                                        shape = rememberDestinationShape(startCorner = 20.dp),
                                        containerColor = MaterialTheme.colorScheme.background,
                                    )
                                    .fillMaxSize(),
                            )
                        is RootComponent.StackChild.Subscriptions ->
                            SharedSubscriptionScreen(
                                component = instance.component,
                                onBack = component::navigateBack,
                                labels = rememberSubscriptionUiLabels(),
                                onScanQr = { component.openQrScanner(QrScanTarget.Subscription) },
                                modifier =
                                    Modifier.sharedContainer(
                                        destination = TransitionDestinations.SUBSCRIPTIONS,
                                        fixedContentSize = true,
                                        shape = rememberDestinationShape(startCorner = 20.dp),
                                        containerColor = MaterialTheme.colorScheme.background,
                                    )
                                    .fillMaxSize(),
                            )
                        is RootComponent.StackChild.QrScanner -> {
                            val scannerTitle = when (instance.target) {
                                QrScanTarget.Subscription -> stringResource(Res.string.scan_subscription_qr_title)
                                QrScanTarget.Node -> stringResource(Res.string.scan_node_qr_title)
                            }
                            val scannerModifier = if (instance.target == QrScanTarget.Node) {
                                Modifier.sharedContainer(
                                    destination = TransitionDestinations.QR,
                                    shape = rememberDestinationShape(startCorner = 20.dp),
                                    containerColor = MaterialTheme.colorScheme.background,
                                ).fillMaxSize()
                            } else {
                                Modifier.fillMaxSize()
                            }
                            platformHooks.QrScannerScreen(
                                onResult = { rawText -> component.onQrScanResult(instance.target, rawText) },
                                onBack = component::navigateBack,
                                title = scannerTitle,
                                permissionRequiredMessage = stringResource(Res.string.scan_qr_permission_desc),
                                modifier = scannerModifier,
                            )
                        }
                        RootComponent.StackChild.Apps ->
                            platformHooks.AppsScreen(
                                component = component.settingsComponent,
                                onOpenSearch = component::openAppsSearch,
                                onBack = component::navigateBack,
                                modifier =
                                    Modifier.settingsDetailDestination(SettingsDetailTransitions.Apps)
                                    .fillMaxSize(),
                            )
                        RootComponent.StackChild.AppsSearch ->
                            platformHooks.AppsSearchScreen(
                                component = component.settingsComponent,
                                onBack = component::navigateBack,
                                modifier = Modifier.sharedContainer(
                                    destination = TransitionDestinations.APPS_SEARCH,
                                    fixedContentSize = true,
                                    shape = rememberDestinationShape(startCorner = 24.dp),
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ).fillMaxSize(),
                            )
                        RootComponent.StackChild.Logcat ->
                            platformHooks.LogcatScreen(
                                component = component.settingsComponent,
                                onBack = component::navigateBack,
                                modifier =
                                    Modifier.settingsDetailDestination(SettingsDetailTransitions.Logcat)
                                    .fillMaxSize(),
                            )
                        RootComponent.StackChild.ConnectMap ->
                            SharedConnectMapScreen(
                                component = component.settingsComponent,
                                onBack = component::navigateBack,
                                modifier = Modifier.settingsDetailDestination(SettingsDetailTransitions.ConnectMap)
                                    .fillMaxSize(),
                            )
                        RootComponent.StackChild.DnsSettings ->
                            SharedDnsSettingsScreen(
                                component = component.settingsComponent,
                                onBack = component::navigateBack,
                                labels = settingsLabels,
                                modifier = Modifier.settingsDetailDestination(SettingsDetailTransitions.Dns)
                                    .fillMaxSize(),
                            )
                        RootComponent.StackChild.RouteSettings ->
                            SharedRouteSettingsScreen(
                                component = component.settingsComponent,
                                onBack = component::navigateBack,
                                labels = routeSettingsLabels,
                                modifier =
                                    Modifier.settingsDetailDestination(SettingsDetailTransitions.Route)
                                    .fillMaxSize(),
                            )
                        RootComponent.StackChild.Search -> {
                            val cfg = configComponent
                            if (cfg != null) {
                                SharedSearchScreen(
                                    component = cfg,
                                    labels = configLabels,
                                    backContentDescription = settingsLabels.cancelLabel,
                                    onBack = component::navigateBack,
                                    onResultChosen = { nodeId ->
                                        configChromeState.pendingOverlayScroll =
                                            OverlayScrollPending(
                                                nodeId = nodeId,
                                                nodesAtTap = cfg.state.value.nodes,
                                                queryWasBlankAtTap =
                                                    cfg.state.value.searchQuery.isBlank(),
                                            )
                                    },
                                    modifier =
                                        Modifier.sharedContainer(
                                            destination = TransitionDestinations.SEARCH,
                                            fixedContentSize = true,
                                            // 28dp 对应 64dp 圆形按钮的半径，起点看起来才是圆的。
                                            shape = rememberDestinationShape(startCorner = 28.dp),
                                            containerColor = MaterialTheme.colorScheme.surface,
                                        )
                                        .fillMaxSize(),
                                )
                            }
                        }
                        is RootComponent.StackChild.JsonConfigEdit -> {
                            configComponent?.let {
                                JsonConfigEditScreen(
                                    id = instance.nodeId,
                                    component = it,
                                    onBack = component::navigateBack,
                                    modifier = Modifier.fillMaxSize(),
                                    sourceNodeId = instance.sourceNodeId,
                                    onSaved = {
                                        if (instance.sourceNodeId > 0) {
                                            component.selectTab(RootTab.Config)
                                        } else {
                                            component.navigateBack()
                                        }
                                    },
                                )
                            }
                        }
                        is RootComponent.StackChild.NodeEdit -> {
                            val latestNode = configComponent?.nodeById(instance.nodeId)
                            val nodeState =
                                remember(instance.nodeId) { mutableStateOf<Node?>(null) }
                            if (nodeState.value == null && latestNode != null) {
                                nodeState.value = latestNode
                            }
                            val node = nodeState.value
                            val nodeFormEditor =
                                remember { KoinPlatform.getKoin().get<NodeFormEditor>() }
                            if (node?.isJsonConfig == true && (!node.isManagedXDrive || XDriveForm.fromJson(node.jsonData.orEmpty())?.editableMuxConfig() == null)) {
                                configComponent?.let { JsonConfigEditScreen(instance.nodeId, it, component::navigateBack, Modifier.fillMaxSize()) }
                            } else SharedEditScreen(
                                nodeId = instance.nodeId,
                                protocol = node?.protocolPrefix,
                                initialContent = if (node?.isManagedXDrive == true) node.jsonData else node?.url,
                                initialRemark = node?.remark,
                                initialMuxSettings = node?.muxSettings,
                                initialPreNodeId = node?.preNodeId,
                                subscriptionId = node?.subscriptionId ?: ConfigFilterIds.SUB_MANUAL,
                                nodeFormEditor = nodeFormEditor,
                                onBack = component::navigateBack,
                                onSave = { form ->
                                    configComponent?.onSaveNodeEdit(instance.nodeId, form) { ok ->
                                        if (ok) component.navigateBack()
                                    }
                                },
                                labels = rememberEditUiLabels(),
                                onEditAsFullJson =
                                    if (node?.isJsonConfig == true) null
                                    else { id -> component.openJsonConfigEdit(0, id) },
                                modifier =
                                    Modifier.sharedContainer(
                                        destination =
                                            TransitionDestinations.nodeEdit(instance.nodeId),
                                        fixedContentSize = instance.nodeId <= 0,
                                        // 起点是列表里的矩形行，或顶栏那个圆形 Edit 按钮。
                                        shape =
                                            if (instance.nodeId > 0) {
                                                RectangleShape
                                            } else {
                                                rememberDestinationShape(startCorner = 20.dp)
                                            },
                                        containerColor = MaterialTheme.colorScheme.background,
                                    )
                                    .fillMaxSize(),
                            )
                        }
                    }
                }
            }
            }
        }
        SubscriptionSyncOverlayHost(
            configComponent = configComponent,
            syncManager = subscriptionSyncManager,
            stackIdle = stackIdle,
            onSubscriptionsScreen = onSubscriptionsScreen,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@OptIn(ExperimentalDecomposeApi::class)
@Composable
private fun IdleContent(
    component: RootComponent,
    chromeState: ConfigTabChromeState,
    configLabels: ConfigUiLabels,
) {
    val pages by component.pages.subscribeAsState()
    val selectedTab = pages.items.getOrNull(pages.selectedIndex)?.configuration ?: RootTab.Home
    var observedPagerState by remember { mutableStateOf<PagerState?>(null) }
    // Only feed live pager progress during user-initiated page swipes; programmatic scrolls
    // triggered by tapping or dragging the bottom nav must not pull the nav slider back.
    var userSwipingPager by remember { mutableStateOf(false) }
    LaunchedEffect(observedPagerState) {
        val state = observedPagerState ?: return@LaunchedEffect
        launch {
            state.interactionSource.interactions.collect { interaction ->
                if (interaction is DragInteraction.Start) {
                    userSwipingPager = true
                }
            }
        }
        launch {
            snapshotFlow { state.isScrollInProgress }.collect { scrolling ->
                if (!scrolling) {
                    userSwipingPager = false
                }
            }
        }
    }
    val pagerProgress by remember(observedPagerState) {
        derivedStateOf {
            val state = observedPagerState ?: return@derivedStateOf null
            if (userSwipingPager && state.isScrollInProgress) {
                (state.currentPage + state.currentPageOffsetFraction)
                    .coerceIn(0f, (state.pageCount - 1).coerceAtLeast(0).toFloat())
            } else {
                null
            }
        }
    }

    ProvideFloatingNavBackdrop {
    Box(modifier = Modifier.fillMaxSize()) {
        // Only the tab pages feed the nav backdrop; the bottom fade and nav stay outside the source.
        FloatingNavBackdropSource(modifier = Modifier.fillMaxSize()) {
        ChildPages(
            modifier = Modifier.fillMaxSize(),
            pages = component.pages,
            onPageSelected = component::onPageSelected,
            scrollAnimation = PagesScrollAnimation.Default,
            pager = { pagerModifier, pagerState, key, pageContent ->
                SideEffect {
                    if (observedPagerState !== pagerState) {
                        observedPagerState = pagerState
                    }
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = pagerModifier,
                    key = key,
                    pageContent = pageContent,
                )
            },
        ) { _, child ->
            when (child) {
                is RootComponent.Child.Home ->
                    HomeTabScreen(
                        component = child.component,
                        onSettingsClick = component::openSettings,
                    )
                is RootComponent.Child.Config ->
                    ConfigTabScreen(
                        component = child.component,
                        chromeState = chromeState,
                        onNodeSelectedNavigateHome = { component.selectTab(RootTab.Home) },
                        onOpenNodeEdit = component::openNodeEdit,
                        onOpenSearch = component::openSearch,
                        onOpenQrScanner = { component.openQrScanner(QrScanTarget.Node) },
                        onOpenJsonConfig = component::openJsonConfigEdit,
                    )
            }
        }
        }

        val navItems =
            listOf(
                FloatingNavItem(
                    id = RootTab.Config.name,
                    icon = when {
                        selectedTab == RootTab.Config && chromeState.selectedNodeViewport == SelectedNodeViewport.Above -> Icons.Default.KeyboardArrowUp
                        selectedTab == RootTab.Config && chromeState.selectedNodeViewport == SelectedNodeViewport.Below -> Icons.Default.KeyboardArrowDown
                        else -> RootTab.Config.toFloatingNavItem().icon
                    },
                    label = stringResource(Res.string.config),
                ),
                FloatingNavItem(
                    id = RootTab.Home.name,
                    icon = RootTab.Home.toFloatingNavItem().icon,
                    label = stringResource(Res.string.home),
                ),
            )
        Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            // Home reserves space for its fixed action; only scrolling Config needs a fade.
            AnimatedVisibility(
                visible = selectedTab == RootTab.Config,
                enter = fadeIn(XrayMotion.EffectsFloat),
                exit = fadeOut(XrayMotion.EffectsFloat),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                FloatingNavBottomFade()
            }
            val configComponent =
                remember(pages.items) {
                    pages.items.firstNotNullOfOrNull { (it.instance as? RootComponent.Child.Config)?.component }
                }
            XrayFloatingNav(
                items = navItems,
                selectedId = selectedTab.name,
                pagerProgress = pagerProgress,
                onItemSelected = { item ->
                    val tab = if (item.id == RootTab.Config.name) RootTab.Config else RootTab.Home
                    if (tab == RootTab.Config && selectedTab == RootTab.Config) {
                        chromeState.requestLocateSelected = true
                    } else {
                        component.selectTab(tab)
                    }
                },
                trailingContent = {
                    SubscriptionNavTrailingContent(configComponent = configComponent)
                },
                onTrailingClick = component::openSubscriptions,
                trailingContentDescription = stringResource(Res.string.menu_subscription),
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .floatingNavOverlay()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = FloatingNavBottomMargin, start = 16.dp, end = 16.dp),
            )
        }
    }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SubscriptionNavTrailingContent(
    configComponent: ConfigComponent?,
) {
    val configState = configComponent?.state?.subscribeAsState()?.value
    val activeSubscription =
        remember(configState?.selectedNodeSubscriptionId, configState?.subscriptions) {
            val subId = configState?.selectedNodeSubscriptionId ?: 0
            if (subId > 0) {
                configState?.subscriptions?.firstOrNull { it.id == subId }
            } else {
                null
            }
        }
    val now = remember(activeSubscription) { currentEpochSeconds() }
    val ring = remember(activeSubscription, now) { resolveSubscriptionUsageRing(activeSubscription, now) }

    Box(
        modifier =
            Modifier
                .sharedContainer(
                    destination = TransitionDestinations.SUBSCRIPTIONS,
                    shape = CircleShape,
                    // `XrayFloatingNav` 自己的 Surface 已经画了圆形底色，
                    // 再叠一层会变色。
                    containerColor = Color.Transparent,
                )
                .fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        if (ring != null) {
            val targetProgress = if (ring.isExpired && ring.progress == 0f) 1f else ring.progress
            val animatedProgress by animateFloatAsState(
                targetValue = targetProgress,
                label = "subscriptionUsageRingProgress",
            )
            val targetColor = when {
                ring.isExpired || ring.progress >= 0.95f -> MaterialTheme.colorScheme.error
                ring.progress >= 0.80f -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.primary
            }
            val progressColor by animateColorAsState(
                targetValue = targetColor,
                label = "subscriptionUsageRingColor",
            )
            val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidthPx = 2.5.dp.toPx()
                val inset = strokeWidthPx / 2f
                val diameter = (size.minDimension - inset * 2f).coerceAtLeast(0f)
                val arcTopLeft = Offset(
                    x = (size.width - diameter) / 2f,
                    y = (size.height - diameter) / 2f,
                )
                val arcSize = Size(diameter, diameter)
                val stroke = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = stroke,
                )
                if (animatedProgress > 0f) {
                    drawArc(
                        color = progressColor,
                        startAngle = -90f,
                        sweepAngle = animatedProgress * 360f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = stroke,
                    )
                }
            }
        }
        SubscriptionIcon(
            contentDescription = stringResource(Res.string.menu_subscription),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SubscriptionSyncOverlayHost(
    configComponent: ConfigComponent?,
    syncManager: SubscriptionSyncManager?,
    stackIdle: Boolean,
    onSubscriptionsScreen: Boolean,
    modifier: Modifier = Modifier,
) {
    val syncState = syncManager?.state?.collectAsState()?.value
    val rootStrippedCount = syncState?.pendingAllowInsecureStrippedCount ?: 0
    AllowInsecureNoticeHost(
        configComponent = configComponent,
        rootStrippedCount = rootStrippedCount,
        onDismissRoot = { syncManager?.dismissAllowInsecureNotice(rootStrippedCount) },
    )
    val notice = syncState?.latestNotice
    var displayedNotice by remember { mutableStateOf<SubscriptionSyncNotice?>(null) }
    if (notice != null) {
        displayedNotice = notice
    }
    LaunchedEffect(notice?.id) {
        val current = notice ?: return@LaunchedEffect
        delay(if (current.isSuccess) 3_000L else 5_000L)
        syncManager.dismissNotice(current.id)
    }
    val bottomClearance = when {
        stackIdle -> FloatingNavBarHeight + FloatingNavBottomMargin + 16.dp
        onSubscriptionsScreen -> 88.dp
        else -> 20.dp
    }
    AnimatedVisibility(
        visible = notice != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(
                start = 16.dp,
                end = 16.dp,
                bottom = bottomClearance,
            ),
    ) {
        displayedNotice?.let { current ->
            SubscriptionSyncNoticeBanner(
                notice = current,
                onDismiss = { syncManager?.dismissNotice(current.id) },
            )
        }
    }
}

@Composable
private fun SubscriptionSyncNoticeBanner(
    notice: SubscriptionSyncNotice,
    onDismiss: () -> Unit,
) {
    val resolvedLabel = notice.label.ifBlank { stringResource(Res.string.subscription_title) }
    val error = notice.error
    val message = if (error == null) {
        stringResource(Res.string.subscription_updated_notice, resolvedLabel)
    } else {
        val reason = subscriptionErrorReasonText(
            kind = error.kind,
            httpStatus = error.httpStatus,
        )
        stringResource(Res.string.subscription_failed_notice, resolvedLabel, reason)
    }
    val containerColor = if (notice.isSuccess) {
        MaterialTheme.colorScheme.inverseSurface
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (notice.isSuccess) {
        MaterialTheme.colorScheme.inverseOnSurface
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        onClick = onDismiss,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (notice.isSuccess) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AllowInsecureNoticeHost(
    configComponent: ConfigComponent?,
    rootStrippedCount: Int,
    onDismissRoot: () -> Unit,
) {
    val configStrippedCount =
        if (configComponent != null) {
            configComponent.state.subscribeAsState().value.allowInsecureStrippedCount
        } else {
            0
        }
    val totalStrippedCount = rootStrippedCount + configStrippedCount
    if (totalStrippedCount > 0) {
        val dismiss = {
            onDismissRoot()
            configComponent?.onDismissAllowInsecureNotice()
            Unit
        }
        SharedDialog(
            onDismissRequest = dismiss,
            title = stringResource(Res.string.allow_insecure_stripped_title),
            confirmAction = SharedDialogAction(
                label = stringResource(Res.string.allow_insecure_stripped_ack),
                onClick = dismiss,
            ),
        ) {
            Text(
                stringResource(
                    Res.string.allow_insecure_stripped_message,
                    totalStrippedCount,
                ),
            )
        }
    }
}

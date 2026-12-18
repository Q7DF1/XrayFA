package com.android.xrayfa.di

import com.android.xrayfa.common.core.XrayAssetPaths
import com.android.xrayfa.common.core.XrayCore
import com.android.xrayfa.core.XrayBaseService
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.parser.ParserFactory
import com.android.xrayfa.parser.SubscriptionParser
import com.android.xrayfa.repository.AppInfoRepository
import com.android.xrayfa.shared.di.KoinQualifiers
import com.android.xrayfa.vpn.VpnController
import com.android.xrayfa.viewmodel.AppsViewmodelFactory
import com.android.xrayfa.viewmodel.SettingsViewmodelFactory
import com.android.xrayfa.viewmodel.XrayViewmodelFactory
import kotlinx.coroutines.CoroutineScope
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

val appViewModelDiModule: Module = module {
    single {
        XrayViewmodelFactory(
            repository = get(),
            subscriptionRepository = get(),
            vpnController = get(),
            xrayCore = get(),
            settingsRepository = get(),
            parserFactory = get(),
            subscriptionParser = get(),
        )
    }
    single {
        SettingsViewmodelFactory(
            repository = get(),
            fileDownloader = get(),
            vpnController = get(),
            assetPaths = get<XrayAssetPaths>(),
        )
    }
    single {
        AppsViewmodelFactory(
            settingsRepo = get<SettingsRepository>(),
            appInfoSource = get<AppInfoRepository>(),
            vpnController = get<VpnController>(),
            activeSessionFlow = XrayBaseService.activeSession,
            appScope = get<CoroutineScope>(named(KoinQualifiers.BACKGROUND_SCOPE)),
            selfPackageName = androidContext().packageName,
        )
    }
}

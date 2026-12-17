package com.android.xrayfa.shared.di

import com.android.xrayfa.shared.config.ConfigLinkImporter
import com.android.xrayfa.shared.config.JsonConfigEditor
import com.android.xrayfa.shared.config.NodeEditor
import com.android.xrayfa.shared.config.NodeFormEditor
import com.android.xrayfa.shared.subscription.SubscriptionSyncManager
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

val sharedServicesDiModule: Module =
    module {
        single { JsonConfigEditor(get()) }
        single {
            SubscriptionSyncManager(
                subscriptionRepository = get(),
                nodeRepository = get(),
                logger = get(),
                scope = get(named(KoinQualifiers.BACKGROUND_SCOPE)),
            )
        }
        single {
            ConfigLinkImporter(
                nodeRepository = get(),
                parserFactory = get(),
                clipboardReader = get(),
                logger = get(),
            )
        }
        single {
            NodeEditor(
                nodeRepository = get(),
                parserFactory = get(),
                vpnController = get(),
                logger = get(),
            )
        }
        single {
            NodeFormEditor(
                parserFactory = get(),
                nodeRepository = get(),
                vpnController = get(),
                logger = get(),
                subscriptionRepository = get(),
            )
        }
    }

package com.android.xrayfa.helper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.koin.core.context.GlobalContext

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == UNPIN) GlobalContext.get().get<NotificationHelper>().unpin()
    }

    companion object {
        const val UNPIN = "com.android.xrayfa.notification.UNPIN"
    }
}

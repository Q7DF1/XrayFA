package com.android.xrayfa

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.android.xrayfa.core.XrayBaseService
import com.android.xrayfa.core.XrayCoreManager
import com.android.xrayfa.core.XrayBaseServiceManager
import com.android.xrayfa.datastore.SettingsRepository
import com.android.xrayfa.helper.NotificationHelper
import com.android.xrayfa.model.Node
import com.android.xrayfa.repository.NodeRepository
import java.io.DataInputStream
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

/** Isolated emulator test: APPLICATION_ID=com.android.xrayfa.notificationtest. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 36)
class LiveUpdateNotificationTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val notifications get() = context.getSystemService(NotificationManager::class.java)
    private fun current(): Notification? = notifications.activeNotifications
        .firstOrNull { it.id == NotificationHelper.NOTIFICATION_ID }?.notification

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).use {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes()
        }
    }

    private fun await(message: String, predicate: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 20_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (predicate()) return
            SystemClock.sleep(100)
        }
        fail(message)
    }

    private fun screenshot(name: String) {
        // SystemUI applies promoted notification changes asynchronously.
        SystemClock.sleep(2000)
        shell("cmd statusbar expand-notifications")
        SystemClock.sleep(1000)
        val screenshot = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        File(context.cacheDir, name).outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        screenshot.recycle()
        shell("cmd statusbar collapse")
    }

    @Test fun realVpnNotificationActionsAndLifecycle() = runBlocking {
        assumeTrue(context.packageName == "com.android.xrayfa.notificationtest")
        val settings = GlobalContext.get().get<SettingsRepository>()
        val repository = GlobalContext.get().get<NodeRepository>()
        val manager = GlobalContext.get().get<XrayBaseServiceManager>()
        shell("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS")
        shell("appops set ${context.packageName} ACTIVATE_VPN allow")
        shell("appops set ${context.packageName} POST_PROMOTED_NOTIFICATIONS allow")
        assertTrue("Emulator must allow promoted notifications", NotificationHelper.canPostPromotionsEnabled(context))
        val originalSettings = settings.settingsFlow.first()
        val fixture = LocalSocksHttpFixture()
        repository.deleteAllNodes()
        repository.addNode(Node(protocolPrefix = "socks", address = "127.0.0.1", port = fixture.port,
            subscriptionId = 0, selected = true, remark = "Live Update Test Node",
            url = "socks://127.0.0.1:${fixture.port}#LiveUpdateTest"))
        settings.setLiveUpdateNotification(true)
        settings.setLanHttpProxyEnable(true)
        try {
            assertTrue(manager.startXrayBaseService())
            await("VPN should start") { XrayBaseService.statusFlow.value }
            await("Node, connection state, totals and three actions should appear") {
                val n = current()
                n?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.contains("Live Update Test Node") == true &&
                    n.actions?.size == 3 && n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.contains("↑") == true
            }
            // Transfer real bytes through Xray's HTTP inbound and the local SOCKS outbound.
            Socket("127.0.0.1", settings.settingsFlow.first().httpPort).use { socket ->
                socket.soTimeout = 10_000
                socket.getOutputStream().write(("GET http://203.0.113.1/test HTTP/1.1\r\n" +
                    "Host: 203.0.113.1\r\nConnection: close\r\n\r\n").toByteArray())
                assertTrue(socket.getInputStream().readBytes().size > 256 * 1024)
            }
            val core = GlobalContext.get().get<XrayCoreManager>()
            await("Real transferred traffic should reach notification totals") {
                core.sessionTraffic.value.downloadedBytes >= 256 * 1024 &&
                    current()?.extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.contains("KB") == true
            }
            val connected = requireNotNull(current())
            assertTrue(connected.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
            assertTrue(connected.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("/s"))
            assertTrue(connected.flags and Notification.FLAG_ONGOING_EVENT != 0)
            assertTrue("System should actually promote the Live Update",
                connected.flags and Notification.FLAG_PROMOTED_ONGOING != 0)
            assertTrue(connected.extras.getBoolean("android.requestPromotedOngoing"))
            screenshot("live-update-connected.png")

            // Dispatch the actual immutable PendingIntent created for the node action.
            connected.actions[1].actionIntent.send()
            await("Switch node must open the Config tab, not just the app") {
                fun containsConfig(node: android.view.accessibility.AccessibilityNodeInfo?): Boolean {
                    if (node == null) return false
                    if (node.text?.toString() == "Config") return true
                    return (0 until node.childCount).any { containsConfig(node.getChild(it)) }
                }
                containsConfig(instrumentation.uiAutomation.rootInActiveWindow)
            }
            val window = instrumentation.uiAutomation.rootInActiveWindow
            assertNotNull("Switch node should open an app window", window)
            assertEquals(context.packageName, window.packageName.toString())
            File(context.cacheDir, "live-update-node-window.txt").writeText(window.toString())
            val nodeScreen = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
            File(context.cacheDir, "live-update-nodes.png").outputStream().use {
                nodeScreen.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            nodeScreen.recycle()
            assertTrue("Switching screen must keep the VPN running", XrayBaseService.statusFlow.value)

            requireNotNull(current()).actions[2].actionIntent.send()
            await("Unpin should demote without stopping VPN") {
                current()?.let { it.actions.size == 2 && !it.extras.getBoolean("android.requestPromotedOngoing") } == true
            }
            assertTrue(XrayBaseService.statusFlow.value)
            SystemClock.sleep(3500)
            assertFalse("A new traffic sample must not pin it again", requireNotNull(current()).extras.getBoolean("android.requestPromotedOngoing"))
            screenshot("live-update-unpinned.png")

            requireNotNull(current()).actions[0].actionIntent.send()
            await("Disconnect action should stop VPN and remove notification") {
                !XrayBaseService.statusFlow.value && current() == null
            }
            settings.setLiveUpdateNotification(false)
            settings.setLiveUpdateNotification(true)
            SystemClock.sleep(3500)
            assertNull("Background settings and traffic must not resurrect notification", current())

            assertTrue(manager.startXrayBaseService())
            await("A new connection should honor Live Update setting again") {
                XrayBaseService.statusFlow.value && current()?.actions?.size == 3
            }
            assertTrue("New connection should reset previous traffic totals",
                core.sessionTraffic.value.downloadedBytes < 256 * 1024)
            screenshot("live-update-reconnected.png")
            settings.setLiveUpdateNotification(false)
            await("Disabling Live Update should leave a normal foreground notification") {
                current()?.let { it.actions.size == 2 && !it.extras.getBoolean("android.requestPromotedOngoing") } == true
            }
            assertTrue(XrayBaseService.statusFlow.value)
            settings.setLiveUpdateNotification(true)
            await("Enabling Live Update should promote again") { current()?.actions?.size == 3 }
            requireNotNull(current()).deleteIntent.send()
            await("System dismissal should suppress promotion for the current connection") {
                current()?.let { it.actions.size == 2 && !it.extras.getBoolean("android.requestPromotedOngoing") } == true
            }
            requireNotNull(current()).actions[0].actionIntent.send()
            await("Second disconnect must clean up") { !XrayBaseService.statusFlow.value && current() == null }

            assertTrue(manager.startXrayBaseService())
            await("VPN should start before exercising failed restart") { XrayBaseService.statusFlow.value }
            // An invalid restart request cannot leave a disconnected service advertising Connecting.
            context.startService(Intent(context, XrayBaseService::class.java).setAction(XrayBaseService.RESTART))
            await("Failed restart must stop the foreground notification") {
                !XrayBaseService.statusFlow.value && current() == null
            }
            SystemClock.sleep(3500)
            assertNull("Failed restart must not resurrect a connecting notification", current())
        } finally {
            if (XrayBaseService.statusFlow.value) {
                manager.stopXrayBaseService()
                await("Test VPN must be stopped") { !XrayBaseService.statusFlow.value && current() == null }
            }
            fixture.close()
            repository.deleteAllNodes()
            settings.setLiveUpdateNotification(originalSettings.liveUpdateNotification)
            settings.setLanHttpProxyEnable(originalSettings.lanHttpProxyEnable)
        }
    }

    /** No external network: respond to proxied HTTP with a deterministic 256 KiB body. */
    private class LocalSocksHttpFixture : AutoCloseable {
        private val server = ServerSocket(0, 8, java.net.InetAddress.getByName("127.0.0.1"))
        val port get() = server.localPort
        init {
            thread(isDaemon = true, name = "notification-socks-fixture") {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: java.io.IOException) { break }
                    thread(isDaemon = true) {
                        socket.use {
                            try {
                                it.soTimeout = 10_000
                                val input = DataInputStream(it.getInputStream())
                                val output = it.getOutputStream()
                                if (input.readUnsignedByte() != 5) return@use
                                repeat(input.readUnsignedByte()) { input.readUnsignedByte() }
                                output.write(byteArrayOf(5, 0))
                                output.flush()
                                if (input.readUnsignedByte() != 5) return@use
                                val command = input.readUnsignedByte()
                                input.readUnsignedByte()
                                if (command != 1) {
                                    // Other emulator apps may request UDP association through the VPN.
                                    output.write(byteArrayOf(5, 7, 0, 1, 0, 0, 0, 0, 0, 0))
                                    output.flush()
                                    return@use
                                }
                                val addressSize = when (input.readUnsignedByte()) {
                                    1 -> 4
                                    3 -> input.readUnsignedByte()
                                    4 -> 16
                                    else -> return@use
                                }
                                input.readFully(ByteArray(addressSize + 2))
                                output.write(byteArrayOf(5, 0, 0, 1, 127, 0, 0, 1, 0, 80))
                                output.flush()
                                var ending = ""
                                while (!ending.endsWith("\r\n\r\n")) {
                                    ending = (ending + input.readUnsignedByte().toChar()).takeLast(4)
                                }
                                val body = ByteArray(256 * 1024) { 65 }
                                output.write("HTTP/1.1 200 OK\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
                                output.write(body)
                                output.flush()
                            } catch (_: java.io.IOException) { /* Client may close during teardown. */ }
                        }
                    }
                }
            }
        }
        override fun close() = server.close()
    }
}

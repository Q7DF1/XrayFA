@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.android.xrayfa.cli

import com.android.xrayfa.cli.host.xf_exe_dir_usable
import com.android.xrayfa.cli.host.xf_owned
import com.android.xrayfa.cli.host.xf_snapshot_open_path
import com.android.xrayfa.cli.host.xf_store_presence
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import platform.posix.F_OK
import platform.posix.access
import platform.posix.chmod
import platform.posix.close
import platform.posix.closedir
import platform.posix.getuid
import platform.posix.mkdir
import platform.posix.mkdtemp
import platform.posix.opendir
import platform.posix.read
import platform.posix.readdir
import platform.posix.rename
import platform.posix.rmdir
import platform.posix.symlink
import platform.posix.unlink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Temporary files only: no CLI entry point, external process, core, or network operation. */
class StoreFilesTest {
    private fun temporary(block: (String) -> Unit) = memScoped {
        val template = "/tmp/xrayfa-store-test-XXXXXX".cstr.getPointer(this)
        val root = mkdtemp(template)?.toKString() ?: error("mkdtemp failed")
        try {
            block(root)
        } finally {
            for (name in listOf("nodes.json", "nodes.lock", "original.json")) unlink("$root/$name")
            rmdir(root)
        }
    }

    @Test
    fun safeMissingCorruptAndSymlinkStoresRemainUntouched() = temporary { root ->
        assertEquals(0, xf_store_presence(root, getuid()))
        newFile("$root/nodes.json", "not JSON")
        assertEquals(1, xf_store_presence(root, getuid()))
        assertFails { NodeStoreCodec.decode(readBytes("$root/nodes.json")!!.decodeToString()) }
        assertEquals("not JSON", readBytes("$root/nodes.json")!!.decodeToString())
        assertEquals(0, chmod("$root/nodes.json", 420u)) // 0644
        assertEquals(-1, xf_store_presence(root, getuid()))
        assertEquals(0, chmod("$root/nodes.json", 384u)) // 0600
        assertEquals(0, rename("$root/nodes.json", "$root/original.json"))
        assertEquals(0, symlink("$root/original.json", "$root/nodes.json"))
        assertEquals(-1, xf_store_presence(root, getuid()))
        assertEquals("not JSON", readBytes("$root/original.json")!!.decodeToString())
    }

    @Test
    fun snapshotAndOrdinaryDecoderUseSameSchema() = temporary { root ->
        val text =
            """{"schemaVersion":1,"nextId":2,"nodes":[{"id":1,"url":"socks://192.0.2.1:1080","protocol":"socks","address":"192.0.2.1","port":1080,"name":"fixture"}]}"""
        newFile("$root/nodes.json", text)
        val fd = xf_snapshot_open_path(root, getuid())
        assertTrue(fd >= 0)
        val bytes = ByteArray(4096)
        val length =
            try {
                bytes.usePinned { read(fd, it.addressOf(0), bytes.size.convert()).toInt() }
            } finally {
                close(fd)
            }
        assertTrue(length > 0)
        val ordinary = NodeStoreCodec.decode(readBytes("$root/nodes.json")!!.decodeToString())
        val snapshot = NodeStoreCodec.decode(bytes.copyOf(length).decodeToString())
        assertEquals(ordinary, snapshot)
        assertEquals(1, NodeStoreCodec.find(snapshot, 1)!!.getValue("id").jsonPrimitive.int)
    }
    @Test
    fun clearConflictingStoresPreservesIdsAndPrivateBackups() = temporary { root ->
        val legacy = "$root/legacy"
        privateDir(legacy)
        val text = """{"schemaVersion":1,"nextId":7,"nodes":[{"id":1,"url":"socks://192.0.2.1:1080","protocol":"socks","address":"192.0.2.1","port":1080,"name":"fixture"}]}"""
        newFile("$root/nodes.json", text)
        newFile("$legacy/nodes.json", text)
        val paths = CliPaths(root, root, root, legacy, null, getuid())
        assertFails { selectedStoreDirectory(paths) }
        try {
            assertEquals(0, clearNodes(paths))
            assertEquals(root, selectedStoreDirectory(paths))
            val store = loadStore(root)
            assertTrue(store.getValue("nodes").jsonArray.isEmpty())
            assertEquals(7, store.getValue("nextId").jsonPrimitive.int)
            assertEquals(0, xf_store_presence(legacy, getuid()))
            for (directory in listOf(root, legacy)) {
                val handle = opendir(directory) ?: error("opendir")
                var backups = 0
                try {
                    while (true) {
                        val entry = readdir(handle) ?: break
                        val name = entry.pointed.d_name.toKString()
                        if (name.startsWith("nodes.json.backup-")) {
                            val path = "$directory/$name"
                            assertEquals(1, xf_owned(path, 0))
                            assertEquals(NodeStoreCodec.decode(text), NodeStoreCodec.decode(readBytes(path)!!.decodeToString()))
                            unlink(path)
                            backups++
                        }
                    }
                } finally { closedir(handle) }
                assertEquals(1, backups)
            }
        } finally {
            unlink("$legacy/nodes.json")
            unlink("$legacy/nodes.lock")
            rmdir(legacy)
        }
    }

    @Test
    fun removeNodeDeletesSingleEntryPreservesNextIdAndRejectsMissing() = temporary { root ->
        val paths = CliPaths(root, root, root, null, null, getuid())
        // Missing ID on an empty profile must return NODE_MISSING without creating nodes.json.
        assertEquals(ExitCode.NODE_MISSING, assertFailsWith<CliError> { removeNode(1, paths) }.exitCode)
        assertTrue(access("$root/nodes.json", F_OK) != 0)

        val text =
            """{"schemaVersion":1,"nextId":5,"nodes":[""" +
                """{"id":1,"url":"socks://192.0.2.1:1080","protocol":"socks","address":"192.0.2.1","port":1080,"name":"n1"},""" +
                """{"id":2,"url":"socks://192.0.2.2:1080","protocol":"socks","address":"192.0.2.2","port":1080,"name":"n2"}]}"""
        newFile("$root/nodes.json", text)
        assertEquals(0, removeNode(1, paths))
        val after = loadStore(root)
        assertEquals(5, after.getValue("nextId").jsonPrimitive.int)
        assertEquals(listOf(2), after.getValue("nodes").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.int })
        assertEquals(ExitCode.NODE_MISSING, assertFailsWith<CliError> { removeNode(1, paths) }.exitCode)
    }

    @Test
    fun portableExecutableDirCheckRequiresSafeOwnerPermissionsAndPrivateDotDir() = temporary { root ->
        val uid = getuid()
        // Normal user-owned 0755 or 0700 directory without .xrayfa is usable.
        assertEquals(0, chmod(root, 493u)) // 0755
        assertEquals(1, xf_exe_dir_usable(root, uid))
        assertEquals(0, chmod(root, 448u)) // 0700
        assertEquals(1, xf_exe_dir_usable(root, uid))

        // Group-writable directory is rejected.
        assertEquals(0, chmod(root, 509u)) // 0775
        assertEquals(0, xf_exe_dir_usable(root, uid))
        assertEquals(0, chmod(root, 448u)) // 0700

        // Existing private 0700 .xrayfa directory is accepted; world-readable or symlink is rejected.
        val dot = "$root/.xrayfa"
        assertEquals(0, mkdir(dot, 448u))
        try {
            assertEquals(1, xf_exe_dir_usable(root, uid))
            assertEquals(0, chmod(dot, 493u)) // 0755
            assertEquals(0, xf_exe_dir_usable(root, uid))
        } finally {
            chmod(dot, 448u)
            rmdir(dot)
        }
        assertEquals(0, symlink("/tmp", dot))
        try {
            assertEquals(0, xf_exe_dir_usable(root, uid))
        } finally {
            unlink(dot)
        }
    }
}

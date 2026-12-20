package org.mz.mzdkplayer.data.datasource

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mz.mzdkplayer.tool.logic.FileBrowserLogic
import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.IOException

class SmbResourcesTest {
    @Test
    fun blankUsernameUsesGuestEvenForSavedEmptyCredentials() {
        val saved = FileBrowserLogic.parseSmbUrl("smb://:@nas:1445/media/demo.mp4")!!
        for ((user, password) in listOf(saved.username to saved.password, "   " to "ignored")) {
            val auth = smbAuthentication(user, password)
            assertTrue(auth.isGuest)
            assertFalse(auth.isAnonymous)
            assertTrue(auth.password.isEmpty())
        }
    }

    @Test
    fun namedAccountsKeepPasswordAndDomain() {
        for (password in listOf("", "p@ss:+% 密码")) {
            val auth = smbAuthentication("viewer", password, "LAN")
            assertEquals("viewer", auth.username)
            assertEquals(password, String(auth.password))
            assertEquals("LAN", auth.domain)
        }
    }

    @Test
    fun failedLogoffDoesNotAffectVideoOrSkipConnectionCleanup() {
        val closed = mutableListOf<String>()
        val errors = mutableListOf<Exception>()
        val video = SmbResources()
        video.own(Closeable { closed += "video" })
        val sidecar = SmbResources { errors += it }
        sidecar.own(Closeable { closed += "client" })
        sidecar.ownRemote(Closeable { closed += "connection" })
        sidecar.ownRemote(Closeable {
            closed += "session"
            throw IOException("LOGOFF failed")
        })
        sidecar.ownRemote(Closeable { closed += "share" })
        sidecar.ownRemote(Closeable { closed += "file" })
        val stream = sidecar.managedStream(object : ByteArrayInputStream(byteArrayOf(42)) {
            override fun close() { closed += "stream" }
        })

        stream.use { assertEquals(42, it.read()) }
        stream.close()
        assertEquals(listOf("stream", "file", "share", "session", "connection", "client"), closed)
        assertEquals("LOGOFF failed", errors.single().message)
        video.close()
        assertEquals("video", closed.last())
    }

    @Test
    fun interruptedSeekClosesClientWithoutWaitingForLogoff() {
        val closed = mutableListOf<String>()
        val resources = SmbResources()
        resources.own(Closeable { closed += "client" })
        resources.ownRemote(Closeable { closed += "logoff" })
        Thread.currentThread().interrupt()
        try {
            resources.close()
            assertTrue(Thread.currentThread().isInterrupted)
        } finally {
            Thread.interrupted()
        }
        assertEquals(listOf("client"), closed)
    }

    @Test
    fun failedOpenPreservesOriginalErrorAndClosesPartialConnection() {
        val errors = mutableListOf<Exception>()
        var disconnected = false
        val failure = runCatching {
            SmbResources { errors += it }.use { resources ->
                resources.own(Closeable { disconnected = true })
                resources.ownRemote(Closeable { error("transport disconnected") })
                throw IOException("share missing")
            }
        }
        assertTrue(disconnected)
        assertEquals("transport disconnected", errors.single().message)
        assertEquals("share missing", failure.exceptionOrNull()?.message)
    }
}

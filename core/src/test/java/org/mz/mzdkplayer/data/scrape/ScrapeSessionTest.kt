package org.mz.mzdkplayer.data.scrape

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrapeSessionTest {
    @Test
    fun stoppingCancelsConcurrentWorkButKeepsObserversAlive() = runBlocking {
        val session = ScrapeSession()
        withTimeout(5_000) {
            val ready = List(2) { CompletableDeferred<Unit>() }
            val observers = ready.map { started ->
                launch {
                    val value = session.runIfActive<Unit> {
                        started.complete(Unit)
                        awaitCancellation()
                    }
                    assertNull(value)
                    assertTrue(isActive)
                }
            }
            ready.forEach { it.await() }
            session.stop()
            observers.forEach { it.join() }
            assertTrue(observers.none { it.isCancelled })
        }
    }

    @Test
    fun reEnablingCannotStartWorkQueuedInThePreviousSession() = runBlocking {
        val old = ScrapeSession()
        var ran = false
        val queued = old.launchIn(this) { ran = true }
        old.stop()
        val fresh = ScrapeSession()
        queued.join()
        assertFalse(ran)
        assertEquals("new", fresh.runIfActive { "new" })
        fresh.stop()
    }

    @Test
    fun leavingThePagePropagatesCancellationWithoutStoppingOtherWork() = runBlocking {
        val session = ScrapeSession()
        val started = CompletableDeferred<Unit>()
        var continued = false
        val page = launch {
            session.runIfActive<Unit> {
                started.complete(Unit)
                awaitCancellation()
            }
            continued = true
        }
        started.await()
        page.cancelAndJoin()
        assertFalse(continued)
        assertEquals(42, session.runIfActive { 42 })
        session.stop()
    }
}

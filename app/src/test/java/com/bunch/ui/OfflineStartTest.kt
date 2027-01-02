package com.bunch.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.bunch.data.BunchLocalStore
import com.bunch.data.ChatMessage
import com.bunch.data.MsgStatus
import com.bunch.data.PreviewMode
import com.bunch.fake.InMemoryWorkspaceAdapter
import com.bunch.workspace.WorkspaceGateway
import com.bunch.workspace.WorkspaceSyncResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.UUID

/**
 * Starting the app with the server down must keep the signed-in account usable: the cached
 * Workspace is shown instead of the login screen, and the device PIN gate still applies.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OfflineStartTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var backend: InMemoryWorkspaceAdapter
    private lateinit var store: BunchLocalStore

    @Before
    fun setUp() {
        store = BunchLocalStore(app)
        store.clearCachedWorkspace()
        backend = InMemoryWorkspaceAdapter()
    }

    private fun flush() {
        val scheduler = mainDispatcherRule.dispatcher.scheduler
        repeat(6) {
            scheduler.runCurrent()
            scheduler.advanceTimeBy(1_000)
        }
        scheduler.runCurrent()
    }

    private fun waitForCachedWorkspace() {
        val deadline = System.currentTimeMillis() + 5_000
        while (store.loadCachedWorkspaceUserId() == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        check(store.loadCachedWorkspaceUserId() != null) { "the workspace cache was never written" }
    }

    /** Sign in, sync a chat, let the cache be written, then simulate a cold start offline. */
    private fun signInAndCache(withAppLock: Boolean = false, otherOnline: Boolean = false): BunchViewModel {
        runBlocking {
            backend.createUser(
                "+91 90000 00500", "password123",
                mapOf("username" to "offline_me", "first_name" to "Offline", "full_name" to "Offline Me"),
            )
            val otherId = backend.createUser(
                "+91 90000 00501", "password123",
                mapOf("username" to "offline_other", "first_name" to "Other", "full_name" to "Other Person"),
            )
            if (otherOnline) {
                backend.signIn("+91 90000 00501", "password123")
                backend.updatePresence(true)
            }
            backend.signIn("+91 90000 00500", "password123")
            val chatId = backend.createDirectChat(otherId)
            backend.sendMessage(
                ChatMessage(
                    id = UUID.randomUUID().toString(), isMe = true, text = "Saved offline",
                    time = "10:00", status = MsgStatus.SENT,
                ),
                chatId,
            )
        }
        val online = BunchViewModel(app, backend)
        online.finishSplash()
        flush()
        online.retryLoadChats()
        flush()
        assertEquals("Saved offline", online.state.value.chats.single().lastMessage)
        waitForCachedWorkspace()

        if (withAppLock) {
            online.startAppLockFlow(AppLockMode.SETUP_CREATE)
            online.submitAppLockPin("1234")
            online.submitAppLockPin("1234")
            flush()
            assertTrue(online.state.value.appLockEnabled)
        }
        return online
    }

    private fun coldStartOffline(): BunchViewModel {
        backend.offline = true
        val vm = BunchViewModel(app, backend)
        vm.finishSplash()
        flush()
        return vm
    }

    @Test
    fun `cold start with the server down shows the cached workspace instead of the login screen`() {
        signInAndCache()
        val vm = coldStartOffline()

        assertFalse("Offline must never drop back to the onboarding screen", vm.state.value.showOnboarding)
        assertFalse(vm.state.value.showSplash)
        assertTrue(vm.state.value.isOffline)
        assertEquals(PreviewMode.NORMAL, vm.state.value.previewMode)
        assertEquals("Other Person", vm.state.value.chats.single().name)
        assertEquals("Saved offline", vm.state.value.chats.single().lastMessage)
        assertEquals("Offline Me", vm.state.value.meName)
    }

    @Test
    fun `cold start with the server down still requires the app lock PIN`() {
        signInAndCache(withAppLock = true)
        val vm = coldStartOffline()

        assertFalse(vm.state.value.showOnboarding)
        assertTrue(vm.state.value.isOffline)
        assertEquals(AppLockMode.UNLOCK, vm.state.value.appLockMode)
    }

    @Test
    fun `cold start offline never restores another user as online from the cache`() {
        signInAndCache(otherOnline = true)
        backend.offline = true
        val vm = BunchViewModel(app, backend)

        assertFalse("Cached presence must be cleared before the first frame", vm.state.value.chats.single().isOnline)
        vm.finishSplash()
        flush()

        assertTrue(vm.state.value.isOffline)
        assertFalse(vm.state.value.chats.single().isOnline)
    }

    @Test
    fun `repeated offline failures do not restart the offline toast`() {
        signInAndCache(otherOnline = true)
        backend.offline = true
        val vm = BunchViewModel(app, backend)
        vm.finishSplash()
        mainDispatcherRule.dispatcher.scheduler.runCurrent()
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(1_500)
        mainDispatcherRule.dispatcher.scheduler.runCurrent()
        val firstToast = vm.toastJob

        vm.retryLoadChats()
        mainDispatcherRule.dispatcher.scheduler.runCurrent()

        assertEquals("Offline — showing saved chats", vm.state.value.toastMessage)
        assertSame(firstToast, vm.toastJob)
        assertFalse(vm.state.value.chats.single().isOnline)
    }

    @Test
    fun `failed presence heartbeat clears stale online users without a chat refresh`() {
        val vm = signInAndCache(otherOnline = true)
        assertTrue(vm.state.value.chats.single().isOnline)
        backend.offline = true

        runBlocking { vm.updateRemotePresence() }

        assertTrue(vm.state.value.isOffline)
        assertFalse(vm.state.value.chats.single().isOnline)
    }

    @Test
    fun `cold start with the server down and no cache shows the error state, not the login screen`() {
        signInAndCache()
        // Let any in-flight cache write from the online session settle, then drop the cache.
        Thread.sleep(300)
        store.clearCachedWorkspace()
        val vm = coldStartOffline()

        assertFalse("A signed-in account must not be asked to log in again", vm.state.value.showOnboarding)
        assertTrue(vm.state.value.isOffline)
        assertEquals(PreviewMode.ERROR, vm.state.value.previewMode)
    }

    @Test
    fun `a cancelled workspace refresh never marks the app offline`() = runBlocking {
        signInAndCache(otherOnline = true)
        val gate = CompletableDeferred<Unit>()
        val gated = GatedSyncGateway(backend, gate)
        val vm = BunchViewModel(app, gated)
        assertFalse(vm.state.value.isOffline)

        val job = launch(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) {
            vm.refreshRemoteWorkspace()
        }
        job.cancel()
        runCatching { job.join() }

        assertFalse("Cancellation is not a network outage", vm.state.value.isOffline)
        assertNull(vm.state.value.toastMessage)
    }

    private class GatedSyncGateway(
        private val delegate: InMemoryWorkspaceAdapter,
        private val gate: CompletableDeferred<Unit>,
    ) : WorkspaceGateway by delegate {
        override suspend fun syncWorkspace(deviceKey: String?): WorkspaceSyncResult {
            gate.await()
            return delegate.syncWorkspace(deviceKey)
        }
    }

    @Test
    fun `an explicitly signed out account still lands on the login screen`() {
        signInAndCache()
        backend.offline = true
        runBlocking { backend.signOut() }

        val vm = BunchViewModel(app, backend)
        vm.finishSplash()
        flush()

        assertTrue(vm.state.value.showOnboarding)
    }
}

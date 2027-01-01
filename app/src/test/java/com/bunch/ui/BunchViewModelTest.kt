package com.bunch.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bunch.data.ChatMessage
import com.bunch.data.DELETED_MESSAGE_TEXT
import com.bunch.data.DialogState
import com.bunch.data.MainTab
import com.bunch.data.MsgStatus
import com.bunch.data.OnboardingStep
import com.bunch.data.PollData
import com.bunch.data.PollOption
import com.bunch.data.SharedContactData
import com.bunch.fake.InMemoryWorkspaceAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule : TestWatcher() {
    val dispatcher = StandardTestDispatcher()
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }
    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BunchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private lateinit var backend: InMemoryWorkspaceAdapter
    private lateinit var vm: BunchViewModel

    @Test
    fun `exposes the Application constructor required by AndroidViewModelFactory`() {
        val constructor = BunchViewModel::class.java.getConstructor(android.app.Application::class.java)
        assertNotNull(constructor)
    }

    @Before
    fun setUp() {
        com.bunch.data.BunchLocalStore(context).clearCachedWorkspace()
        backend = InMemoryWorkspaceAdapter()
        vm = BunchViewModel(context.applicationContext as android.app.Application, backend)
        vm.finishSplash()
        mainDispatcherRule.dispatcher.scheduler.runCurrent()
    }

    private fun flush() {
        val scheduler = mainDispatcherRule.dispatcher.scheduler
        scheduler.runCurrent()
        scheduler.advanceTimeBy(500)
        scheduler.runCurrent()
        scheduler.advanceTimeBy(500)
        scheduler.runCurrent()
    }

    private fun <T> actionSheet(block: () -> T): T {
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(300)
        mainDispatcherRule.dispatcher.scheduler.runCurrent()
        val sheet = vm.state.value.dialog as DialogState.ActionSheet
        return block().also { vm.dismissDialog() }
    }

    private suspend fun submitForm(vararg values: String): String? {
        val form = vm.state.value.dialog as DialogState.FormSheet
        val error = form.onSubmit(values.toList())
        if (error == null) vm.dismissDialog()
        return error
    }

    @Test
    fun `onboarding creates a real account with no demo chats or fake users`() = runTest {
        assertEquals(OnboardingStep.WELCOME, vm.state.value.onboardingStep)
        vm.submitPhone("IN", "9876543210")
        flush()
        assertEquals(OnboardingStep.ACCOUNT, vm.state.value.onboardingStep)

        vm.submitCreateAccountStep("Ada", "Lovelace", "ada_l", "password123", "password123")
        flush()
        assertEquals(OnboardingStep.PROFILE, vm.state.value.onboardingStep)

        vm.submitProfileStep("1995-04-02", "Builds things", agreed = true)
        flush()
        assertEquals(OnboardingStep.CODE, vm.state.value.onboardingStep)
        assertTrue(vm.state.value.showOnboarding)
        assertTrue(vm.state.value.onboardingRecoveryCode.isNotBlank())
        assertEquals("Ada Lovelace", vm.state.value.meName)
        assertTrue(vm.state.value.chats.isEmpty())
        assertEquals(1, vm.state.value.devices.size)
        assertEquals("This phone", vm.state.value.devices.first().name)
        assertEquals("ada_l", vm.state.value.settings.uname)
        assertEquals("1995-04-02", vm.state.value.meDob)

        vm.finishRecoveryCodeStep()
        flush()
        assertFalse(vm.state.value.showOnboarding)
        assertEquals(MainTab.CHATS, vm.state.value.currentTab)
        assertTrue(vm.state.value.chats.isEmpty())
        assertNull(vm.state.value.backendError)
    }

    @Test
    fun `login and recovery code reset work against backend`() = runTest {
        val hash = sha256("+91 90000 00014RECOVER1234")
        backend.signUp(
            "+91 90000 00014",
            "oldpassword1",
            mapOf(
                "first_name" to "Alan", "last_name" to "Turing", "full_name" to "Alan Turing",
                "username" to "alan_t", "dob" to "1990-01-01", "recovery_salt" to "+91 90000 00014",
                "recovery_hash" to hash,
            ),
        )
        backend.signOut()

        vm.submitPhone("IN", "9000000014")
        flush()
        assertEquals(OnboardingStep.LOGIN, vm.state.value.onboardingStep)

        vm.submitLogin("wrongpassword")
        flush()
        assertTrue(vm.state.value.onboardingError.isNotBlank())

        vm.submitLogin("oldpassword1")
        flush()
        assertFalse(vm.state.value.showOnboarding)
        assertEquals("Alan Turing", vm.state.value.meName)

        vm.promptLogout()
        actionSheet {
            (vm.state.value.dialog as DialogState.ActionSheet).actions.first { it.label == "Log out" }.onClick()
        }
        flush()
        assertTrue(vm.state.value.showOnboarding)
        assertTrue(vm.state.value.chats.isEmpty())

        vm.submitPhone("IN", "9000000014")
        flush()
        vm.onboardingGo(OnboardingStep.FORGOT, clearHistory = true)
        vm.submitForgotPassword("RECOVER-1234", "newpassword1", "newpassword1")
        flush()
        assertEquals(OnboardingStep.CODE, vm.state.value.onboardingStep)
        assertEquals("NEWCODE12345", vm.state.value.onboardingRecoveryCode)
        vm.finishRecoveryCodeStep()
        flush()
        assertEquals("Alan Turing", vm.state.value.meName)
        // Verify the new password works with a fresh sign-in.
        backend.signOut()
        backend.signIn("+91 90000 00014", "newpassword1")
        assertEquals("Alan Turing", vm.state.value.meName)
    }

    @Test
    fun `direct chat send react pin and delete persist to backend`() = runTest {
        signUpAda()
        val graceId = backend.createUser("+91 90000 00021", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"),
        )
        flush()
        backend.signOut()
        backend.signIn("+91 90000 00020", "password123")
        vm.finishRecoveryCodeStep()
        flush()
        vm.saveNewContact("grace_h", "", "")
        flush()
        assertEquals(graceId, backend.contactForOwner("Ada Lovelace")?.contact_id)

        vm.startChatWithPerson("Grace Hopper")
        flush()
        val chat = vm.state.value.activeChat
        assertNotNull(chat)
        assertEquals("Grace Hopper", chat!!.name)
        assertTrue(vm.state.value.chats.any { it.id == chat.id })

        vm.sendMessage("Hello Grace")
        flush()
        assertEquals(listOf("Hello Grace"), vm.state.value.activeChat?.history?.map { it.text })
        assertEquals("Hello Grace", vm.state.value.activeChat?.lastMessage)
        val msgId = vm.state.value.activeChat!!.history!!.last().id

        vm.reactToMessage(0, "🔥")
        flush()
        assertEquals("🔥", vm.state.value.activeChat?.history?.first()?.myReaction)
        assertEquals(1, vm.state.value.activeChat?.history?.first()?.reactions?.get("🔥"))

        vm.selectMessage(0)
        vm.togglePinSelectedMessage()
        flush()
        assertTrue(vm.state.value.activeChat?.history?.first()?.pinned == true)

        vm.selectMessage(0)
        vm.deleteSelectedMessage()
        actionSheet { (vm.state.value.dialog as DialogState.ActionSheet).actions.first().onClick() }
        flush()
        assertEquals(listOf(DELETED_MESSAGE_TEXT), vm.state.value.activeChat?.history?.map { it.text })
        assertTrue(vm.state.value.activeChat?.history?.single()?.isDeleted == true)
        assertEquals(0, backend.messageCount())
        assertEquals(2, backend.chatMembers(chat.id).size)
        assertTrue(graceId.isNotBlank())
    }

    @Test
    fun `realtime message insert applies without a full workspace reload`() = runTest {
        signUpAda()
        val graceId = backend.createUser("+91 90000 00025", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"))
        backend.createDirectChat(graceId)
        vm.retryLoadChats()
        flush()
        val chat = vm.state.value.chats.single { it.name == "Grace Hopper" }
        vm.openChat(chat.id)
        flush() // Let openChat's read-receipt refresh settle before observing Realtime.
        val before = backend.loadWorkspaceCalls
        val incoming = com.bunch.workspace.WorkspaceEvent.IncomingMessage(
            chatId = chat.id,
            message = ChatMessage(
                id = UUID.randomUUID().toString(),
                sender = "Grace Hopper",
                text = "Instant realtime message",
                time = "12:00",
                status = MsgStatus.DELIVERED,
            ),
            senderId = graceId,
            currentUserId = backend.currentUserId(),
            activeChatId = chat.id,
        )
        backend.emit(incoming)
        flush()
        assertEquals(listOf("Instant realtime message"), vm.state.value.activeChat?.history?.map { it.text })
        assertEquals("Instant realtime message", vm.state.value.activeChat?.lastMessage)
        assertEquals(before, backend.loadWorkspaceCalls)
        // Duplicate delivery is ignored without triggering a refresh.
        backend.emit(incoming)
        flush()
        assertEquals(1, vm.state.value.activeChat?.history?.size)
        assertEquals(before, backend.loadWorkspaceCalls)
    }

    @Test
    fun `group chat member management and poll voting`() = runTest {
        signUpAda()
        backend.createUser("+91 90000 00022", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"),
        )
        vm.saveNewContact("grace_h", "", "")
        flush()

        vm.toggleNewChatSelectedPerson("Grace Hopper")
        vm.proceedToGroupName()
        vm.createGroup("Builders")
        flush()
        val group = vm.state.value.activeChat
        assertNotNull(group)
        assertTrue(group!!.isGroup)
        assertEquals(setOf("Ada Lovelace", "Grace Hopper"), group.members.map { it.name }.toSet())

        vm.openMemberSheet(group.id, 1)
        actionSheet { (vm.state.value.dialog as DialogState.ActionSheet).actions.first { it.label == "Make admin" }.onClick() }
        flush()
        assertTrue(vm.state.value.activeChat!!.members[1].isAdmin)

        assertEquals("Ada Lovelace created the group", group.history?.first()?.text)
        assertTrue(group.history?.first()?.isSystem == true)
        assertEquals(0, group.unreadCount)
        val poll = PollData("Lunch?", listOf(PollOption(id = "p1", text = "Pizza"), PollOption(id = "p2", text = "Salad")))
        vm.sendPoll(poll)
        flush()
        assertEquals("Poll: Lunch?", vm.state.value.activeChat?.history?.last()?.text)
        val pollIdx = vm.state.value.activeChat!!.history!!.indexOfFirst { it.poll != null }
        vm.votePoll(pollIdx, "p1")
        flush()
        assertEquals(listOf("Ada Lovelace"), vm.state.value.activeChat!!.history!![pollIdx].poll?.options?.first()?.voters)

        vm.sendSharedContact(SharedContactData("Grace Hopper", "grace_h"))
        flush()
        assertEquals("grace_h", vm.state.value.activeChat?.history?.last()?.sharedContact?.username)

        vm.promptLeaveGroup(group.id)
        actionSheet { (vm.state.value.dialog as DialogState.ActionSheet).actions.first { it.label == "Leave group" }.onClick() }
        flush()
        assertTrue(vm.state.value.chats.none { it.id == group.id })
    }

    @Test
    fun `group is visible immediately with photo description and member notices`() = runTest {
        signUpAda()
        val graceId = backend.createUser(
            "+91 90000 00045", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"),
        )
        val thirdId = backend.createUser(
            "+91 90000 00046", "password123",
            mapOf("first_name" to "Third", "last_name" to "User", "full_name" to "Third User", "username" to "third_u"),
        )
        vm.saveNewContact("grace_h", "", "")
        vm.saveNewContact("third_u", "", "")
        flush()
        vm.toggleNewChatSelectedPerson("Grace Hopper")
        vm.proceedToGroupName()
        vm.createGroup("Builders", "Our group", "https://example.com/group.jpg")
        flush()
        val group = vm.state.value.activeChat!!
        assertEquals(listOf("https://example.com/group.jpg"), group.avatar)
        assertEquals("Our group", vm.state.value.personInfo[group.name]?.bio)
        assertEquals("Ada Lovelace created the group", group.history?.first()?.text)
        assertTrue(group.history?.first()?.isSystem == true)
        assertTrue(group.history.orEmpty().any { it.text == "Ada Lovelace added Grace Hopper" })
        assertEquals(0, group.unreadCount)

        vm.addPersonToGroup(group.id, "Third User")
        flush()
        val notices = vm.state.value.activeChat!!.history.orEmpty().filter { it.isSystem }
        assertTrue(notices.any { it.text == "Ada Lovelace added Third User" })
        assertNotNull(thirdId)
        assertNotNull(graceId)
    }

    @Test
    fun `contacts settings devices and profile updates sync to backend`() = runTest {
        signUpAda()
        backend.createUser("+91 90000 00023", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"),
        )
        vm.retryLoadChats()
        flush()

        vm.saveNewContact("grace_h", "", "")
        flush()
        assertEquals(listOf("Grace Hopper"), vm.state.value.extraContacts)
        // Saved contact must link to the real profile so clicking it can start a chat.
        assertNotNull(backend.contactForOwner("Ada Lovelace")?.contact_id)
        vm.startChatWithPerson("Grace Hopper")
        flush()
        assertEquals("Grace Hopper", vm.state.value.activeChat?.name)

        vm.toggleSettingSwitch("receipts")
        flush()
        assertFalse(vm.state.value.settings.receipts)
        vm.openSettingOptionSheet("font")
        actionSheet { (vm.state.value.dialog as DialogState.ActionSheet).actions.first { it.label == "Large" }.onClick() }
        flush()
        assertEquals("Large", vm.state.value.settings.fontSize)
        vm.applyColorScheme("Coral")
        flush()
        assertEquals("Coral", vm.state.value.settings.colorScheme)

        vm.openChangeUsernameSheet()
        assertNull(submitForm("ada_new"))
        flush()
        assertEquals("ada_new", vm.state.value.settings.uname)

        vm.openChangePasswordSheet()
        assertNull(submitForm("password123", "newpassword99", "newpassword99"))
        flush()
        backend.signOut()
        backend.signIn("+91 90000 00020", "newpassword99")

        vm.openChangePhoneSheet()
        assertNull(submitForm("+91 90000 00099"))
        flush()
        assertEquals("+91 90000 00099", vm.state.value.mePhone)

        // Register a second device on the same account and remove it, while the
        // current device ("This phone") must remain and cannot be removed.
        backend.registerDevice("second-device-key-1234", "Other Phone", "Android app")
        vm.retryLoadChats()
        flush()
        assertEquals(2, vm.state.value.devices.size)
        assertEquals("This phone", vm.state.value.devices.first().name)
        assertTrue(vm.state.value.devices.first().isCurrent)
        vm.promptRemoveDevice(0)
        assertNull(vm.state.value.dialog)
        vm.promptRemoveDevice(1)
        actionSheet { (vm.state.value.dialog as DialogState.ActionSheet).actions.first().onClick() }
        flush()
        assertEquals(1, vm.state.value.devices.size)
        assertEquals("This phone", vm.state.value.devices.first().name)

        vm.regenerateRecoveryCode()
        flush()
        mainDispatcherRule.dispatcher.scheduler.advanceTimeBy(300)
        mainDispatcherRule.dispatcher.scheduler.runCurrent()
        assertNotNull(vm.state.value.dialog)
        vm.dismissDialog()
    }

    @Test
    fun `restarting the app does not repeat old sign in alerts or support unread`() = runTest {
        signUpAda()
        backend.registerDevice("other-device-key-9876", "Pixel 9", "Android app")
        vm.retryLoadChats()
        flush()
        assertTrue(backend.supportRows().any { it.meta?.toString()?.contains("new_device_login") == true })
        val alerts = vm.state.value.chats.first { it.isSupport }.history.orEmpty().filter { it.isSecurityAlert }
        assertEquals(1, alerts.size)

        // Cold start: a new ViewModel over the same device preferences and server data.
        val restarted = BunchViewModel(context.applicationContext as android.app.Application, backend)
        restarted.finishSplash()
        flush()
        assertNull(restarted.state.value.toastMessage)
        assertEquals(0, restarted.state.value.chats.firstOrNull { it.isSupport }?.unreadCount ?: 0)
    }

    @Test
    fun `support chat feedback and reports are persisted to backend`() = runTest {
        signUpAda()
        assertTrue(vm.state.value.chats.isEmpty())
        vm.openSupportChat()
        flush()
        val support = vm.state.value.chats.first { it.isSupport }
        assertEquals("Bunch", support.name)
        assertTrue(support.history.orEmpty().isEmpty())
        assertEquals(SUPPORT_CHAT_ID, vm.state.value.activeChatId)

        vm.sendMessage("Need help with groups")
        flush()
        assertEquals(listOf("Need help with groups"), vm.state.value.activeChat?.history?.map { it.text })
        assertEquals(1, backend.supportRows().count { it.thread == "support" })

        vm.openFeedbackSheet()
        assertNull(submitForm("Love the app"))
        flush()
        assertEquals(1, backend.supportRows().count { it.thread == "feedback" })

        vm.askReport(SUPPORT_CHAT_ID)
        actionSheet { (vm.state.value.dialog as DialogState.ActionSheet).actions.first().onClick() }
        flush()
        assertEquals(1, backend.supportRows().count { it.thread == "report" })

        vm.selectMessage(0)
        vm.deleteSelectedMessage()
        actionSheet { (vm.state.value.dialog as DialogState.ActionSheet).actions.first().onClick() }
        flush()
        assertEquals(0, backend.supportRows().count { it.thread == "support" })
    }

    @Test
    fun `app lock setup confirm and unlock`() = runTest {
        signUpAda()
        vm.startAppLockFlow(AppLockMode.SETUP_CREATE)
        vm.submitAppLockPin("1234")
        assertEquals(AppLockMode.SETUP_CONFIRM, vm.state.value.appLockMode)
        vm.submitAppLockPin("9999")
        assertEquals(AppLockMode.SETUP_CREATE, vm.state.value.appLockMode)
        vm.submitAppLockPin("1234")
        vm.submitAppLockPin("1234")
        assertEquals(null, vm.state.value.appLockMode)
        assertTrue(vm.state.value.appLockEnabled)

        vm.lockAppNow()
        assertEquals(AppLockMode.UNLOCK, vm.state.value.appLockMode)
        vm.submitAppLockPin("0000")
        assertEquals("Incorrect PIN. Try again.", vm.state.value.appLockError)
        vm.submitAppLockPin("1234")
        assertNull(vm.state.value.appLockMode)
    }

    @Test
    fun `theme stays device local even when remote account settings differ`() = runTest {
        signUpAda()
        vm.applyThemeModeSetting("Dark")
        vm.applyColorScheme("Violet")
        vm.applyDoodleStyle("Space & Stars")
        flush()

        backend.setRemoteTheme("Light", "Rose", "Classic Cats")
        vm.retryLoadChats()
        flush()

        assertEquals(true, vm.state.value.darkOverride)
        assertEquals("Dark", vm.state.value.settings.themeMode)
        assertEquals("Violet", vm.state.value.settings.colorScheme)
        assertEquals("Space & Stars", vm.state.value.settings.doodleStyle)
        vm.toggleSettingSwitch("receipts")
        flush()
        assertEquals("Light", backend.settingSnapshot().theme_mode)
        assertEquals("Rose", backend.settingSnapshot().color_scheme)
    }

    @Test
    fun `delete for me hides the message only locally while pinning stays consistent`() = runTest {
        signUpAda()
        val graceId = backend.createUser(
            "+91 90000 00040", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"),
        )
        vm.saveNewContact("grace_h", "", "")
        flush()
        vm.startChatWithPerson("Grace Hopper")
        flush()
        val chatId = vm.state.value.activeChat!!.id

        vm.sendMessage("Pin me")
        flush()
        val pinnedId = vm.state.value.activeChat!!.history!!.last().id
        vm.selectMessage(0)
        vm.togglePinSelectedMessage()
        flush()
        assertTrue(vm.state.value.activeChat!!.history!!.first().pinned)

        // Grace posts a reply, then Ada deletes the pinned message only for herself.
        backend.signOut()
        backend.signIn("+91 90000 00040", "password123")
        backend.sendMessage(
            ChatMessage(id = UUID.randomUUID().toString(), isMe = true, text = "From Grace", time = "12:00", status = MsgStatus.SENT),
            chatId,
        )
        backend.signOut()
        backend.signIn("+91 90000 00020", "password123")
        vm.retryLoadChats()
        flush()

        vm.selectMessage(0)
        vm.deleteSelectedMessage()
        actionSheet {
            (vm.state.value.dialog as DialogState.ActionSheet).actions
                .first { it.label == "Delete for me" }.onClick()
        }
        flush()
        assertEquals(listOf(DELETED_MESSAGE_TEXT, "From Grace"), vm.state.value.activeChat?.history?.map { it.text })
        assertTrue(vm.state.value.activeChat!!.history!!.first().isDeleted)
        assertFalse(vm.state.value.activeChat!!.history!!.any { it.pinned })

        // Grace still sees the message and its pin: deletion was local to Ada.
        backend.signOut()
        backend.signIn("+91 90000 00040", "password123")
        val graceChat = backend.syncWorkspace().snapshot.chats.single { it.id == chatId }
        val graceHistory = graceChat.history.orEmpty()
        assertEquals(2, graceHistory.size)
        assertTrue(graceHistory.first { it.id == pinnedId }.pinned)
        backend.signOut()
        backend.signIn("+91 90000 00020", "password123")

        // Pinning Grace's message clears the hidden pin on the server cleanly.
        vm.retryLoadChats()
        flush()
        vm.selectMessage(1)
        vm.togglePinSelectedMessage()
        flush()
        assertTrue(vm.state.value.activeChat!!.history!!.last().pinned)
        backend.signOut()
        backend.signIn("+91 90000 00040", "password123")
        val graceAfterRepin = backend.loadWorkspace().chats.single { it.id == chatId }.history.orEmpty()
        assertFalse(graceAfterRepin.first { it.id == pinnedId }.pinned)
        assertTrue(graceAfterRepin.last().pinned)
        assertNotNull(graceId)
    }

    @Test
    fun `delete for everyone removes the message for both users`() = runTest {
        signUpAda()
        val graceId = backend.createUser(
            "+91 90000 00041", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"),
        )
        vm.saveNewContact("grace_h", "", "")
        flush()
        vm.startChatWithPerson("Grace Hopper")
        flush()
        vm.sendMessage("Remove for all")
        flush()
        val msgId = vm.state.value.activeChat!!.history!!.single().id

        vm.selectMessage(0)
        vm.deleteSelectedMessage()
        actionSheet {
            (vm.state.value.dialog as DialogState.ActionSheet).actions
                .first { it.label == "Delete for everyone" }.onClick()
        }
        flush()
        assertEquals(listOf(DELETED_MESSAGE_TEXT), vm.state.value.activeChat?.history?.map { it.text })
        assertTrue(vm.state.value.activeChat?.history?.single()?.isDeleted == true)
        backend.signOut()
        backend.signIn("+91 90000 00041", "password123")
        assertFalse(backend.loadWorkspace().chats.single { it.id == vm.state.value.chats.first { c -> c.name == "Grace Hopper" }.id }
            .history.orEmpty().any { it.id == msgId })
        assertNotNull(graceId)
    }

    @Test
    fun `offline messages wait with pending status and flush in order once server is back`() = runTest {
        signUpAda()
        val graceId = backend.createUser(
            "+91 90000 00042", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"),
        )
        vm.saveNewContact("grace_h", "", "")
        flush()
        vm.startChatWithPerson("Grace Hopper")
        flush()

        backend.offline = true
        vm.sendMessage("First queued")
        vm.sendMessage("Second queued")
        flush()
        assertEquals(
            listOf("First queued", "Second queued"),
            vm.state.value.activeChat?.history?.map { it.text },
        )
        assertEquals(
            listOf(MsgStatus.PENDING, MsgStatus.PENDING),
            vm.state.value.activeChat?.history?.map { it.status },
        )
        assertEquals(0, backend.messageCount())

        // A queued message can be cancelled before sending.
        vm.sendMessage("Cancelled")
        flush()
        vm.selectMessage(2)
        vm.deleteSelectedMessage()
        actionSheet {
            val cancelSending = (vm.state.value.dialog as DialogState.ActionSheet).actions
                .first { it.label == "Cancel sending" }
            cancelSending.onClick()
        }
        flush()
        assertEquals(2, vm.state.value.activeChat?.history?.size)

        // Server returns: the whole queue is sent immediately in order.
        backend.offline = false
        vm.retryLoadChats()
        flush()
        assertEquals(
            listOf(MsgStatus.SENT, MsgStatus.SENT),
            vm.state.value.activeChat?.history?.map { it.status },
        )
        val history = backend.loadWorkspace().chats.single { it.name == "Grace Hopper" }.history.orEmpty()
        assertEquals(listOf("First queued", "Second queued"), history.map { it.text })
        assertNotNull(graceId)
    }

    @Test
    fun `ticks progress from sent to delivered to read`() = runTest {
        signUpAda()
        val graceId = backend.createUser(
            "+91 90000 00043", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"),
        )
        vm.saveNewContact("grace_h", "", "")
        flush()
        vm.startChatWithPerson("Grace Hopper")
        flush()
        val chatId = vm.state.value.activeChat!!.id
        vm.sendMessage("Tick test")
        flush()
        assertEquals(MsgStatus.SENT, vm.state.value.activeChat?.history?.single()?.status)

        // Grace opens the app (foreground presence) but does not open the chat.
        backend.signOut()
        backend.signIn("+91 90000 00043", "password123")
        backend.updatePresence(true)
        backend.signOut()
        backend.signIn("+91 90000 00020", "password123")
        vm.retryLoadChats()
        flush()
        assertEquals(MsgStatus.DELIVERED, vm.state.value.activeChat?.history?.single()?.status)

        // Grace opens and reads the chat.
        backend.signOut()
        backend.signIn("+91 90000 00043", "password123")
        backend.markChatRead(chatId)
        backend.signOut()
        backend.signIn("+91 90000 00020", "password123")
        vm.retryLoadChats()
        flush()
        assertEquals(MsgStatus.READ, vm.state.value.activeChat?.history?.single()?.status)
        assertNotNull(graceId)
    }

    @Test
    fun `self chat lets you send messages to yourself`() = runTest {
        signUpAda()
        vm.openSelfChat()
        flush()
        val self = vm.state.value.activeChat
        assertNotNull(self)
        assertFalse(self!!.isGroup)
        assertEquals("Ada Lovelace", self.name)
        vm.sendMessage("Note to self")
        flush()
        assertEquals(listOf("Note to self"), vm.state.value.activeChat?.history?.map { it.text })
        assertEquals(0, vm.state.value.activeChat?.unreadCount)
        assertEquals(1, backend.chatMembers(self.id).size)
    }

    @Test
    fun `devices are per install and a new sign in raises a Bunch warning`() = runTest {
        signUpAda()
        assertEquals(1, vm.state.value.devices.size)
        assertEquals("This phone", vm.state.value.devices.single().name)
        assertTrue(vm.state.value.devices.single().isCurrent)

        backend.registerDevice("other-device-key-9876", "Pixel 9", "Android app")
        vm.retryLoadChats()
        flush()
        assertEquals(2, vm.state.value.devices.size)
        assertEquals("Pixel 9", vm.state.value.devices.last().name)
        assertFalse(vm.state.value.devices.last().isCurrent)
        assertTrue(backend.supportRows().any { it.meta?.toString()?.contains("new_device_login") == true })

        vm.openSupportChat()
        flush()
        val alerts = vm.state.value.chats.first { it.isSupport }.history.orEmpty()
            .filter { it.isSecurityAlert }
        assertEquals(1, alerts.size)
        assertTrue(alerts.single().text.contains("New sign-in detected"))
        assertFalse(alerts.single().isMe)
        assertEquals("Bunch", alerts.single().sender)
    }

    @Test
    fun `settings opened from own profile return to profile on back`() = runTest {
        signUpAda()
        vm.selectTab(MainTab.PROFILE)
        assertTrue(vm.state.value.profileOpen)
        vm.openSettingsScreen("account")
        assertEquals(listOf("account"), vm.state.value.settingsPath)
        assertEquals(MainTab.PROFILE, vm.state.value.currentTab)
        assertTrue(vm.state.value.settingsReturnToProfile)
        vm.settingsBack()
        assertTrue(vm.state.value.settingsPath.isEmpty())
        assertEquals(MainTab.PROFILE, vm.state.value.currentTab)
        assertTrue(vm.state.value.profileOpen)

        vm.selectTab(MainTab.SETTINGS)
        vm.openSettingsScreen("privacy")
        vm.settingsBack()
        assertTrue(vm.state.value.settingsPath.isEmpty())
        assertEquals(MainTab.SETTINGS, vm.state.value.currentTab)
        assertFalse(vm.state.value.profileOpen)
    }

    @Test
    fun `mute and unmute work independently for direct chats and groups`() = runTest {
        signUpAda()
        val graceId = backend.createUser(
            "+91 90000 00077", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_m"),
        )
        val directId = backend.createDirectChat(graceId)
        val groupId = backend.createGroupChat(
            UUID.randomUUID().toString(), "Hikers", listOf(graceId),
        )
        vm.retryLoadChats()
        flush()

        vm.toggleMute(directId)
        flush()
        assertTrue(vm.state.value.chats.first { it.id == directId }.isMuted)
        assertFalse(vm.state.value.chats.first { it.id == groupId }.isMuted)
        assertEquals(true, backend.chatMembers(directId).first { it.role == "admin" }.is_muted)
        assertEquals(false, backend.chatMembers(groupId).first { it.role == "admin" }.is_muted)
        assertTrue(com.bunch.data.BunchLocalStore(context).loadMutedChatIds().contains(directId))

        vm.toggleMute(groupId)
        flush()
        assertTrue(vm.state.value.chats.first { it.id == groupId }.isMuted)
        assertEquals(true, backend.chatMembers(groupId).first { it.role == "admin" }.is_muted)

        vm.toggleMute(directId)
        flush()
        assertFalse(vm.state.value.chats.first { it.id == directId }.isMuted)
        assertTrue(vm.state.value.chats.first { it.id == groupId }.isMuted)
        assertEquals(false, backend.chatMembers(directId).first { it.role == "admin" }.is_muted)
        assertEquals(setOf(groupId), com.bunch.data.BunchLocalStore(context).loadMutedChatIds())
    }

    @Test
    fun `realtime incoming messages notify unmuted direct chats and groups only`() = runTest {
        signUpAda()
        val graceId = backend.createUser(
            "+91 90000 00088", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_n"),
        )
        val directId = backend.createDirectChat(graceId)
        val groupId = backend.createGroupChat(UUID.randomUUID().toString(), "Hikers", listOf(graceId))
        vm.retryLoadChats()
        flush()

        val notifier = object : com.bunch.push.PushNotifier {
            val shown = mutableListOf<com.bunch.push.PushMessage>()
            override fun ensureChannel() = Unit
            override fun show(message: com.bunch.push.PushMessage) { shown += message }
            override fun cancel(chatId: String) = Unit
            override fun areNotificationsEnabled(): Boolean = true
            override fun isPermissionGranted(): Boolean = true
        }
        com.bunch.push.PushNotifierHolder.override = notifier
        com.bunch.push.PushRuntime.setAppInForeground(false)
        try {
            fun incoming(chatId: String) = com.bunch.workspace.WorkspaceEvent.IncomingMessage(
                chatId = chatId,
                message = ChatMessage(
                    isMe = false, text = "Hi", sender = "Grace Hopper",
                    time = "12:00", status = MsgStatus.SENT,
                ),
                senderId = graceId,
                currentUserId = "my-user-id",
                activeChatId = null,
            )
            vm.dispatch(incoming(directId))
            assertEquals(listOf(directId), notifier.shown.map { it.chatId })

            vm.toggleMute(directId)
            flush()
            assertTrue("direct chat should be muted", vm.state.value.chats.first { it.id == directId }.isMuted)
            vm.dispatch(incoming(directId))
            vm.dispatch(incoming(groupId))
            assertEquals(listOf(directId, groupId), notifier.shown.map { it.chatId })

            vm.toggleMute(groupId)
            flush()
            vm.dispatch(incoming(groupId))
            assertEquals(listOf(directId, groupId), notifier.shown.map { it.chatId })

            // In-app messages never notify while Bunch is in the foreground.
            com.bunch.push.PushRuntime.setAppInForeground(true)
            vm.dispatch(incoming(directId))
            assertEquals(listOf(directId, groupId), notifier.shown.map { it.chatId })
        } finally {
            com.bunch.push.PushRuntime.setAppInForeground(false)
            com.bunch.push.PushNotifierHolder.override = null
        }
    }

    @Test
    fun `loads newest message page and pages older history on demand`() = runTest {
        signUpAda()
        val chatId = backend.createDirectChat(backend.currentUserId()!!)
        val expected = (1..120).map { i ->
            ChatMessage(id = "msg-$i", isMe = true, text = "Message $i", time = "12:00", status = MsgStatus.SENT)
        }
        for (msg in expected) {
            backend.sendMessage(msg, chatId)
        }

        vm.refreshRemoteWorkspace()
        val initial = vm.state.value.chats.single { it.id == chatId }
        assertEquals(50, initial.history!!.size)
        assertEquals("Message 120", initial.lastMessage)
        assertEquals("Message 71", initial.history.first().text)
        assertTrue(initial.hasMoreHistory)

        var guard = 0
        while (vm.state.value.chats.first { it.id == chatId }.hasMoreHistory && guard++ < 10) {
            vm.loadOlderMessages(chatId)
            flush()
        }
        val full = vm.state.value.chats.first { it.id == chatId }
        val fullHistory = full.history.orEmpty()
        assertEquals(expected.map { it.text }, fullHistory.map { it.text })
        assertFalse(full.hasMoreHistory)
        assertFalse(full.loadingOlderHistory)
        assertEquals(listOf("Today"), fullHistory.mapNotNull { it.dateHeader }.distinct())
        assertEquals("Today", fullHistory.first().dateHeader)
    }

    @Test
    fun `app lock stores a salted KDF hash and locks out after repeated wrong pins`() = runTest {
        signUpAda()
        val firstHash = vm.store.hashPin("1234")
        val secondHash = vm.store.hashPin("1234")
        assertTrue(firstHash.startsWith("pbkdf2$"))
        assertNotEquals(firstHash, secondHash)
        assertTrue(vm.store.verifyPin("1234", firstHash))
        assertFalse(vm.store.verifyPin("4321", firstHash))

        vm.startAppLockFlow(AppLockMode.SETUP_CREATE)
        vm.submitAppLockPin("1234")
        vm.submitAppLockPin("1234")
        assertNull(vm.state.value.appLockMode)
        val stored = vm.store.loadAppLockPinHash()
        assertNotNull(stored)
        assertTrue(stored!!.startsWith("pbkdf2$"))

        vm.lockAppNow()
        repeat(3) { vm.submitAppLockPin("0000") }
        assertTrue(vm.state.value.appLockError.contains("Too many attempts"))
        // Even the correct PIN is refused while the lockout is active.
        vm.submitAppLockPin("1234")
        assertEquals(AppLockMode.UNLOCK, vm.state.value.appLockMode)
        assertTrue(vm.state.value.appLockError.contains("Too many attempts"))
    }

    @Test
    fun `selected message stays anchored when older history is prepended`() = runTest {
        signUpAda()
        val graceId = backend.createUser("+91 90000 00077", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"))
        backend.createDirectChat(graceId)
        vm.retryLoadChats()
        flush()
        val chat = vm.state.value.chats.single { it.name == "Grace Hopper" }
        vm.openChat(chat.id)
        flush()
        vm.sendMessage("Original message")
        flush()
        val original = vm.state.value.activeChat!!.history!!.single()
        vm.selectMessage(0)
        assertEquals(original.id, vm.state.value.selectedMessageId)

        val older = ChatMessage(
            id = "older-message-id",
            isMe = false,
            sender = "Grace Hopper",
            text = "Older message",
            time = "09:00",
            createdAt = "2026-01-01T09:00:00Z",
        )
        backend.emit(com.bunch.workspace.WorkspaceEvent.OlderMessagesLoaded(chat.id, listOf(older), false))
        flush()
        assertEquals(listOf("Older message", "Original message"), vm.state.value.activeChat?.history?.map { it.text })
        assertEquals(original.id, vm.state.value.selectedMessageId)
        assertEquals(1, vm.state.value.selectedMessageIndex)

        // Pin action must target the originally selected message, not index 0.
        vm.togglePinSelectedMessage()
        val optimistic = vm.state.value.activeChat!!.history!!
        assertFalse(optimistic.first().pinned)
        assertTrue(optimistic.last().pinned)
        assertEquals(original.id, optimistic.last().id)
        flush()
        val remoteHistory = backend.loadWorkspace().chats.first { it.id == chat.id }.history.orEmpty()
        assertTrue(remoteHistory.single { it.id == original.id }.pinned)
    }

    @Test
    fun `optimistic chat preferences are not reverted by the next workspace event`() = runTest {
        signUpAda()
        val graceId = backend.createUser("+91 90000 00078", "password123",
            mapOf("first_name" to "Grace", "last_name" to "Hopper", "full_name" to "Grace Hopper", "username" to "grace_h"))
        backend.createDirectChat(graceId)
        vm.retryLoadChats()
        flush()
        val chat = vm.state.value.chats.single { it.name == "Grace Hopper" }

        vm.toggleMute(chat.id)
        assertTrue(vm.state.value.chats.first { it.id == chat.id }.isMuted)
        vm.toggleProfileFav(chat.id)
        assertTrue(vm.state.value.chats.first { it.id == chat.id }.isFav)

        // An unrelated Realtime event must not restore stale workspace.chats.
        backend.emit(com.bunch.workspace.WorkspaceEvent.IncomingMessage(
            chatId = chat.id,
            message = ChatMessage(id = "m-incoming", isMe = false, sender = "Grace Hopper", text = "Hi", time = "12:00"),
            senderId = graceId,
            currentUserId = backend.currentUserId(),
            activeChatId = chat.id,
        ))
        flush()
        val after = vm.state.value.chats.first { it.id == chat.id }
        assertTrue(after.isMuted)
        assertTrue(after.isFav)
        assertEquals("Hi", after.lastMessage)
    }

    private suspend fun signUpAda() {
        vm.submitPhone("IN", "9000000020")
        flush()
        vm.submitCreateAccountStep("Ada", "Lovelace", "ada_l", "password123", "password123")
        flush()
        vm.submitProfileStep("1995-04-02", "", agreed = true)
        flush()
        vm.finishRecoveryCodeStep()
        flush()
    }

    @Test
    fun `shows cached chats on startup without a reachable backend`() {
        val store = com.bunch.data.BunchLocalStore(context)
        val cached = com.bunch.workspace.WorkspaceSnapshot(
            meId = "cached-user",
            meName = "Ada Lovelace",
            meFirst = "Ada",
            meLast = "Lovelace",
            meDob = "",
            mePhone = "",
            mePhoto = null,
            chats = listOf(
                com.bunch.data.ChatItem(
                    id = "cached-chat",
                    name = "Grace Hopper",
                    lastMessage = "Saved offline",
                    lastTime = "12:30",
                    history = listOf(
                        com.bunch.data.ChatMessage(
                            id = "m1",
                            text = "Saved offline",
                            time = "12:30",
                            status = MsgStatus.READ,
                        ),
                    ),
                ),
            ),
            personInfo = emptyMap(),
            usernames = emptyMap(),
            picsMap = emptyMap(),
            baseContacts = emptyList(),
            extraContacts = emptyList(),
            blockedNames = emptySet(),
            devices = emptyList(),
            deviceKeys = emptyMap(),
            settings = com.bunch.data.AppSettings(),
            nameToUserId = emptyMap(),
            userIdToName = emptyMap(),
            chatDirectOtherId = emptyMap(),
        )
        store.saveCachedWorkspace("cached-user", com.bunch.data.WorkspaceCache.encode(cached, emptyList()))
        try {
            val offlineVm = BunchViewModel(context.applicationContext as android.app.Application, backend)
            assertEquals("cached-chat", offlineVm.state.value.chats.single().id)
            assertEquals("Saved offline", offlineVm.state.value.chats.single().history!!.single().text)
            assertFalse(offlineVm.state.value.showSplash)
        } finally {
            store.clearCachedWorkspace()
        }
    }

    private fun sha256(input: String): String {
        val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val SUPPORT_CHAT_ID = "support"
    }
}

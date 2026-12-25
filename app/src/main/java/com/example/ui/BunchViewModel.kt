package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountRecord
import com.example.data.AppSettings
import com.example.data.BookOp
import com.example.data.BunchFormatting
import com.example.data.BunchLocalStore
import com.example.data.BunchSeedData
import com.example.data.ChatItem
import com.example.data.ChatMessage
import com.example.data.DeviceEntry
import com.example.data.DialogState
import com.example.data.FileAttachment
import com.example.data.FormFieldSpec
import com.example.data.GroupMember
import com.example.data.MainTab
import com.example.data.MsgStatus
import com.example.data.OnboardingStep
import com.example.data.PersonInfo
import com.example.data.PollData
import com.example.data.PreviewMode
import com.example.data.RecentFileEntry
import com.example.data.SharedContactData
import com.example.data.SheetAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.UUID

sealed interface NewChatRoute {
    data object List : NewChatRoute
    data object Contact : NewChatRoute
    data object GroupName : NewChatRoute
    data class Forward(val message: ChatMessage) : NewChatRoute
    data class AddMembers(val chatId: String) : NewChatRoute
    data class EditGroup(val chatId: String) : NewChatRoute
    data class EditName(val chatId: String) : NewChatRoute
    data object EditMe : NewChatRoute
}

enum class AppLockMode {
    UNLOCK,
    SETUP_CREATE,
    SETUP_CONFIRM,
    CHANGE_VERIFY,
    CHANGE_CREATE,
    CHANGE_CONFIRM,
    DISABLE_VERIFY,
}

data class BunchUiState(
    val showSplash: Boolean = true,
    val showOnboarding: Boolean = false,
    val onboardingStep: OnboardingStep = OnboardingStep.WELCOME,
    val onboardingDir: Int = 1,
    val onboardingHistory: List<OnboardingStep> = emptyList(),
    val onboardingError: String = "",
    val onboardingCountryIso: String = "IN",
    val onboardingPhoneDigits: String = "",
    val onboardingFullPhone: String = "",
    val onboardingFirst: String = "",
    val onboardingLast: String = "",
    val onboardingUname: String = "",
    val onboardingDob: String = "",
    val onboardingBio: String = "",
    val onboardingPhotoUri: String? = null,
    val onboardingPasswordHash: String = "",
    val onboardingRecoveryCode: String = "",
    val onboardingPendingAccount: AccountRecord? = null,
    val showTermsOverlay: Boolean = false,

    val darkOverride: Boolean? = null,
    val currentTab: MainTab = MainTab.CHATS,
    val tabSlideDir: Int = 0,
    val previewMode: PreviewMode = PreviewMode.NORMAL,
    val searchQuery: String = "",
    val showMainMenu: Boolean = false,
    val selectedChatRowId: String? = null,

    val meName: String = BunchSeedData.DEFAULT_ME,
    val mePhoto: String? = BunchSeedData.DEFAULT_ME_AVATAR,
    val chats: List<ChatItem> = BunchSeedData.initialChats(),
    val personInfo: Map<String, PersonInfo> = BunchSeedData.initialInfo(),
    val usernames: Map<String, String> = emptyMap(),
    val picsMap: Map<String, String> = BunchSeedData.initialPics,
    val baseContacts: List<String> = BunchSeedData.baseContacts,
    val extraContacts: List<String> = emptyList(),
    val blockedNames: Set<String> = emptySet(),
    val devices: List<DeviceEntry> = BunchSeedData.initialDevices(),
    val settings: AppSettings = AppSettings(),
    val recentFiles: List<RecentFileEntry> = emptyList(),

    // Chat screen
    val activeChatId: String? = null,
    val selectedMessageIndex: Int? = null,
    val replyQuote: String? = null,
    val chatSearchOpen: Boolean = false,
    val chatSearchQuery: String = "",
    val lastSentMessageId: String? = null,

    // Profile screen (null chatId = own profile)
    val profileOpen: Boolean = false,
    val profileChatId: String? = null,
    val profileDocsOrLinksView: String? = null,

    // Settings sub-pages
    val settingsPath: List<String> = emptyList(),
    val blockedPickerSelected: Set<String> = emptySet(),

    // New chat / edit / forward / add members overlay
    val newChatRoute: NewChatRoute? = null,
    val newChatPickMode: Boolean = false,
    val newChatSearchOpen: Boolean = false,
    val newChatSearchQuery: String = "",
    val newChatSelectedPeople: Set<String> = emptySet(),

    // App lock
    val appLockEnabled: Boolean = false,
    val appLockTimeoutSec: Int = 0,
    val appLockMode: AppLockMode? = null,
    val appLockError: String = "",
    val appLockErrorNonce: Int = 0,

    // Overlays
    val dialog: DialogState? = null,
    val toastMessage: String? = null,
) {
    val activeChat: ChatItem? get() = chats.firstOrNull { it.id == activeChatId }
    val profileChat: ChatItem? get() = profileChatId?.let { id -> chats.firstOrNull { it.id == id } }
    val selectedChatRow: ChatItem? get() = chats.firstOrNull { it.id == selectedChatRowId }

    fun allPeople(): List<String> {
        val fromChats = chats.filter { !it.isGroup && !it.isSupport }.map { it.name }
        return (fromChats + baseContacts + extraContacts).distinct()
    }

    fun isBlockedName(name: String): Boolean {
        return blockedNames.contains(name) || chats.any { it.name == name && it.isBlocked }
    }

    fun usernameFor(name: String): String {
        val override = usernames[name] ?: if (name == meName && settings.uname.isNotBlank()) settings.uname else null
        return BunchFormatting.formatUsername(name, override)
    }

    fun picFor(name: String): String? {
        chats.firstOrNull { it.name == name && !it.isGroup }?.avatar?.firstOrNull()?.let { return it }
        return picsMap[name]
    }
}

class BunchViewModel(application: Application) : AndroidViewModel(application) {
    private val store = BunchLocalStore(application)
    private val _state = MutableStateFlow(
        BunchUiState(
            darkOverride = store.loadDarkOverride(),
            appLockEnabled = store.loadAppLockEnabled() && store.loadAppLockPinHash() != null,
            appLockTimeoutSec = store.loadAppLockTimeoutSec(),
            settings = AppSettings(
                colorScheme = store.loadColorScheme(),
                doodleStyle = store.loadDoodleStyle(),
            ),
            recentFiles = store.loadRecentFiles(),
        )
    )
    val state: StateFlow<BunchUiState> = _state.asStateFlow()

    private var toastJob: Job? = null
    private var bookApplied = false
    private var splashDone = false
    private var pendingLockPin: String? = null
    private var backgroundedAtMs: Long = 0L

    init {
        viewModelScope.launch {
            delay(1500)
            finishSplash()
        }
    }

    fun finishSplash() {
        if (splashDone) return
        splashDone = true
        val accounts = store.loadAccounts()
        val curPhone = store.getCurrentPhone()
        val active = curPhone?.let { accounts[it] }
        if (active != null) {
            val shouldLock = store.loadAppLockEnabled() && store.loadAppLockPinHash() != null
            finishAuth(active, showWelcomeToast = false, lockImmediately = shouldLock)
        } else {
            _state.update {
                it.copy(
                    showSplash = false,
                    showOnboarding = true,
                    onboardingStep = OnboardingStep.WELCOME,
                    onboardingHistory = emptyList(),
                    onboardingError = "",
                )
            }
        }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _state.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(2200)
            _state.update { it.copy(toastMessage = null) }
        }
    }

    fun dismissDialog() {
        _state.update { it.copy(dialog = null) }
    }

    fun openActionSheet(title: String, actions: List<SheetAction>) {
        _state.update { it.copy(dialog = DialogState.ActionSheet(title, actions)) }
    }

    fun openFormSheet(
        title: String,
        fields: List<FormFieldSpec>,
        submitLabel: String,
        onSubmit: (List<String>) -> String?,
    ) {
        _state.update { it.copy(dialog = DialogState.FormSheet(title, fields, submitLabel, onSubmit)) }
    }

    private fun later(block: () -> Unit) {
        viewModelScope.launch {
            delay(230)
            block()
        }
    }

    // ---- Theme ----
    fun toggleDarkTheme(currentlyDark: Boolean) {
        val next = !currentlyDark
        store.saveDarkOverride(next)
        _state.update {
            it.copy(
                darkOverride = next,
                settings = it.settings.copy(themeMode = if (next) "Dark" else "Light"),
            )
        }
    }

    fun applyThemeModeSetting(mode: String) {
        val override = when (mode) {
            "Dark" -> true
            "Light" -> false
            else -> null
        }
        store.saveDarkOverride(override)
        _state.update {
            it.copy(
                darkOverride = override,
                settings = it.settings.copy(themeMode = mode),
            )
        }
    }

    fun applyColorScheme(label: String) {
        store.saveColorScheme(label)
        _state.update {
            it.copy(settings = it.settings.copy(colorScheme = label))
        }
        showToast("Color scheme: $label")
    }

    fun applyDoodleStyle(label: String) {
        store.saveDoodleStyle(label)
        _state.update {
            it.copy(settings = it.settings.copy(doodleStyle = label))
        }
        showToast("Chat doodles: $label")
    }

    // ---- App Lock ----
    fun appLockTimeoutLabel(seconds: Int = _state.value.appLockTimeoutSec): String = when (seconds) {
        0 -> "Immediately"
        60 -> "After 1 minute"
        300 -> "After 5 minutes"
        1800 -> "After 30 minutes"
        else -> "Immediately"
    }

    fun startAppLockFlow(mode: AppLockMode) {
        pendingLockPin = null
        _state.update { it.copy(appLockMode = mode, appLockError = "") }
    }

    fun dismissAppLockFlow() {
        val current = _state.value.appLockMode
        if (current == AppLockMode.UNLOCK) return
        pendingLockPin = null
        _state.update { it.copy(appLockMode = null, appLockError = "") }
    }

    fun clearAppLockError() {
        _state.update { it.copy(appLockError = "") }
    }

    fun lockAppNow() {
        if (!_state.value.appLockEnabled || store.loadAppLockPinHash() == null) return
        _state.update { it.copy(appLockMode = AppLockMode.UNLOCK, appLockError = "") }
    }

    fun onAppStopped() {
        backgroundedAtMs = System.currentTimeMillis()
    }

    fun onAppStarted() {
        val s = _state.value
        if (s.showSplash || s.showOnboarding) return
        if (!s.appLockEnabled || store.loadAppLockPinHash() == null) return
        if (s.appLockMode != null) return
        if (backgroundedAtMs == 0L) return
        val elapsedMs = System.currentTimeMillis() - backgroundedAtMs
        if (elapsedMs >= s.appLockTimeoutSec * 1000L) {
            _state.update { it.copy(appLockMode = AppLockMode.UNLOCK, appLockError = "") }
        }
    }

    private fun hashAppLockPin(pin: String): String = store.sha256("bunch_applock_v1|$pin")

    private fun triggerAppLockError(message: String) {
        _state.update {
            it.copy(
                appLockError = message,
                appLockErrorNonce = it.appLockErrorNonce + 1,
            )
        }
    }

    fun submitAppLockPin(pin: String) {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            triggerAppLockError("Enter 4 digits")
            return
        }
        val mode = _state.value.appLockMode ?: return
        val storedHash = store.loadAppLockPinHash()
        val inputHash = hashAppLockPin(pin)

        when (mode) {
            AppLockMode.UNLOCK -> {
                if (storedHash == null || inputHash == storedHash) {
                    backgroundedAtMs = 0L
                    _state.update { it.copy(appLockMode = null, appLockError = "") }
                } else {
                    triggerAppLockError("Incorrect PIN. Try again.")
                }
            }
            AppLockMode.SETUP_CREATE -> {
                pendingLockPin = pin
                _state.update { it.copy(appLockMode = AppLockMode.SETUP_CONFIRM, appLockError = "") }
            }
            AppLockMode.SETUP_CONFIRM -> {
                if (pin == pendingLockPin) {
                    store.saveAppLockPinHash(inputHash)
                    store.saveAppLockEnabled(true)
                    pendingLockPin = null
                    _state.update {
                        it.copy(
                            appLockEnabled = true,
                            appLockMode = null,
                            appLockError = "",
                        )
                    }
                    showToast("App lock turned on")
                } else {
                    pendingLockPin = null
                    _state.update {
                        it.copy(
                            appLockMode = AppLockMode.SETUP_CREATE,
                            appLockError = "PINs didn’t match. Try again.",
                            appLockErrorNonce = it.appLockErrorNonce + 1,
                        )
                    }
                }
            }
            AppLockMode.CHANGE_VERIFY -> {
                if (storedHash != null && inputHash == storedHash) {
                    _state.update { it.copy(appLockMode = AppLockMode.CHANGE_CREATE, appLockError = "") }
                } else {
                    triggerAppLockError("Incorrect PIN. Try again.")
                }
            }
            AppLockMode.CHANGE_CREATE -> {
                pendingLockPin = pin
                _state.update { it.copy(appLockMode = AppLockMode.CHANGE_CONFIRM, appLockError = "") }
            }
            AppLockMode.CHANGE_CONFIRM -> {
                if (pin == pendingLockPin) {
                    store.saveAppLockPinHash(inputHash)
                    pendingLockPin = null
                    _state.update { it.copy(appLockMode = null, appLockError = "") }
                    showToast("PIN changed")
                } else {
                    pendingLockPin = null
                    _state.update {
                        it.copy(
                            appLockMode = AppLockMode.CHANGE_CREATE,
                            appLockError = "PINs didn’t match. Try again.",
                            appLockErrorNonce = it.appLockErrorNonce + 1,
                        )
                    }
                }
            }
            AppLockMode.DISABLE_VERIFY -> {
                if (storedHash == null || inputHash == storedHash) {
                    store.saveAppLockEnabled(false)
                    store.saveAppLockPinHash(null)
                    pendingLockPin = null
                    _state.update {
                        it.copy(
                            appLockEnabled = false,
                            appLockMode = null,
                            appLockError = "",
                        )
                    }
                    showToast("App lock turned off")
                } else {
                    triggerAppLockError("Incorrect PIN. Try again.")
                }
            }
        }
    }

    fun openAppLockTimeoutSheet() {
        val options = listOf(0, 60, 300, 1800)
        openActionSheet(
            title = "Auto-lock",
            actions = options.map { sec ->
                SheetAction(
                    label = appLockTimeoutLabel(sec) + if (sec == _state.value.appLockTimeoutSec) "  ✓" else "",
                ) {
                    store.saveAppLockTimeoutSec(sec)
                    _state.update { it.copy(appLockTimeoutSec = sec) }
                    showToast("Auto-lock: ${appLockTimeoutLabel(sec)}")
                }
            },
        )
    }

    // ---- Onboarding & Accounts ----
    fun setTermsVisible(visible: Boolean) {
        _state.update { it.copy(showTermsOverlay = visible) }
    }

    fun onboardingBack() {
        _state.update { s ->
            val prev = s.onboardingHistory.lastOrNull() ?: return@update s
            s.copy(
                onboardingStep = prev,
                onboardingHistory = s.onboardingHistory.dropLast(1),
                onboardingDir = -1,
                onboardingError = "",
            )
        }
    }

    fun onboardingGo(next: OnboardingStep, clearHistory: Boolean = false) {
        _state.update { s ->
            s.copy(
                onboardingStep = next,
                onboardingHistory = if (clearHistory) emptyList() else s.onboardingHistory + s.onboardingStep,
                onboardingDir = 1,
                onboardingError = "",
            )
        }
    }

    fun setOnboardingError(msg: String) {
        _state.update { it.copy(onboardingError = msg) }
    }

    fun updateOnboardingDraft(
        countryIso: String? = null,
        phoneDigits: String? = null,
        first: String? = null,
        last: String? = null,
        uname: String? = null,
        dob: String? = null,
        bio: String? = null,
        photoUri: String? = null,
    ) {
        _state.update { s ->
            s.copy(
                onboardingCountryIso = countryIso ?: s.onboardingCountryIso,
                onboardingPhoneDigits = phoneDigits ?: s.onboardingPhoneDigits,
                onboardingFirst = first ?: s.onboardingFirst,
                onboardingLast = last ?: s.onboardingLast,
                onboardingUname = uname ?: s.onboardingUname,
                onboardingDob = dob ?: s.onboardingDob,
                onboardingBio = bio ?: s.onboardingBio,
                onboardingPhotoUri = photoUri ?: s.onboardingPhotoUri,
                onboardingError = "",
            )
        }
    }

    fun submitPhone(countryIso: String, rawPhone: String) {
        val country = BunchSeedData.countries.firstOrNull { it.iso == countryIso }
            ?: BunchSeedData.countries.first()
        val digits = rawPhone.replace(Regex("\\D"), "")
        val valid = if (country.iso == "IN") {
            Regex("^[6-9]\\d{9}$").matches(digits)
        } else {
            digits.length in 6..12
        }
        if (!valid) {
            setOnboardingError("Enter a valid phone number.")
            return
        }
        val fullPhone = "+${country.dial} $digits"
        val existing = store.loadAccounts()[fullPhone]
        _state.update {
            it.copy(
                onboardingCountryIso = country.iso,
                onboardingPhoneDigits = digits,
                onboardingFullPhone = fullPhone,
                onboardingError = "",
                onboardingHistory = it.onboardingHistory + it.onboardingStep,
                onboardingStep = if (existing != null) OnboardingStep.LOGIN else OnboardingStep.ACCOUNT,
                onboardingDir = 1,
            )
        }
    }

    fun submitLogin(password: String) {
        val s = _state.value
        val account = store.loadAccounts()[s.onboardingFullPhone]
        if (account == null) {
            setOnboardingError("Account not found.")
            return
        }
        val salt = account.salt.ifBlank { account.phone }
        if (store.sha256(salt + password) != account.passwordHash) {
            setOnboardingError("That password doesn’t match.")
            return
        }
        finishAuth(account, showWelcomeToast = false)
    }

    fun submitForgotPassword(codeInput: String, newPw: String, confirmPw: String) {
        val s = _state.value
        val accounts = store.loadAccounts()
        val account = accounts[s.onboardingFullPhone] ?: return
        val salt = account.salt.ifBlank { account.phone }
        val normalizedCode = codeInput.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
        if (store.sha256(salt + normalizedCode) != account.recoveryHash) {
            setOnboardingError("That recovery code doesn’t match.")
            return
        }
        if (newPw.length < 8) {
            setOnboardingError("Password needs 8 or more characters.")
            return
        }
        if (newPw != confirmPw) {
            setOnboardingError("The passwords don’t match.")
            return
        }
        val freshCode = store.newRecoveryCode()
        val updated = account.copy(
            passwordHash = store.sha256(salt + newPw),
            recoveryHash = store.sha256(salt + freshCode),
        )
        accounts[account.phone] = updated
        store.saveAccounts(accounts)
        _state.update {
            it.copy(
                onboardingRecoveryCode = freshCode,
                onboardingPendingAccount = updated,
                onboardingHistory = emptyList(),
                onboardingStep = OnboardingStep.CODE,
                onboardingDir = 1,
                onboardingError = "",
            )
        }
    }

    fun submitCreateAccountStep(
        firstRaw: String,
        lastRaw: String,
        unameRaw: String,
        pw: String,
        confirmPw: String,
    ) {
        val first = BunchFormatting.sanitizeName(firstRaw)
        val last = BunchFormatting.sanitizeName(lastRaw)
        val fullName = "$first $last".trim()
        val uname = unameRaw.trim().lowercase(Locale.US)
        if (first.isBlank()) {
            setOnboardingError("Enter your first name.")
            return
        }
        if (!Regex("^[a-z0-9_]{3,20}$").matches(uname)) {
            setOnboardingError("Username: 3–20 letters, numbers or _.")
            return
        }
        if (store.loadAccounts().values.any { it.uname == uname }) {
            setOnboardingError("That username is taken.")
            return
        }
        if (pw.length < 8) {
            setOnboardingError("Password needs 8 or more characters.")
            return
        }
        if (pw != confirmPw) {
            setOnboardingError("The passwords don’t match.")
            return
        }
        val s = _state.value
        _state.update {
            it.copy(
                onboardingFirst = first,
                onboardingLast = last,
                onboardingUname = uname,
                onboardingPasswordHash = store.sha256(s.onboardingFullPhone + pw),
                onboardingHistory = it.onboardingHistory + it.onboardingStep,
                onboardingStep = OnboardingStep.PROFILE,
                onboardingDir = 1,
                onboardingError = "",
            )
        }
    }

    fun isOldEnough(isoDob: String): Boolean {
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(isoDob)) return false
        val cal = Calendar.getInstance()
        cal.add(Calendar.YEAR, -13)
        val maxIso = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
        return isoDob in "1900-01-01"..maxIso
    }

    fun submitProfileStep(dob: String, bio: String, agreed: Boolean) {
        if (dob.isBlank() || !isOldEnough(dob)) {
            setOnboardingError("You need to be 13 or older.")
            return
        }
        if (!agreed) {
            setOnboardingError("Tick the box to agree.")
            return
        }
        val s = _state.value
        val fullName = "${s.onboardingFirst} ${s.onboardingLast}".trim()
        val code = store.newRecoveryCode()
        val recHash = store.sha256(s.onboardingFullPhone + code)
        val account = AccountRecord(
            phone = s.onboardingFullPhone,
            salt = s.onboardingFullPhone,
            first = s.onboardingFirst,
            last = s.onboardingLast,
            name = fullName,
            uname = s.onboardingUname,
            dob = dob,
            bio = bio.trim(),
            photoUri = s.onboardingPhotoUri,
            passwordHash = s.onboardingPasswordHash,
            recoveryHash = recHash,
        )
        val accounts = store.loadAccounts()
        accounts[account.phone] = account
        store.saveAccounts(accounts)
        _state.update {
            it.copy(
                onboardingRecoveryCode = code,
                onboardingPendingAccount = account,
                onboardingHistory = emptyList(),
                onboardingStep = OnboardingStep.CODE,
                onboardingDir = 1,
                onboardingError = "",
            )
        }
    }

    fun finishRecoveryCodeStep() {
        val pending = _state.value.onboardingPendingAccount ?: return
        finishAuth(pending, showWelcomeToast = true)
    }

    private fun finishAuth(account: AccountRecord, showWelcomeToast: Boolean, lockImmediately: Boolean = false) {
        store.setCurrentPhone(account.phone)
        val oldMe = _state.value.meName
        val updatedChats = _state.value.chats.map { c ->
            c.copy(
                members = c.members.map { m -> if (m.name == oldMe) m.copy(name = account.name) else m },
                flares = c.flares.mapKeys { (k, _) -> if (k == oldMe) account.name else k },
            )
        }
        val infoMap = _state.value.personInfo.toMutableMap()
        infoMap[account.name] = PersonInfo(
            bio = account.bio,
            birthday = BunchFormatting.formatBirthdayLong(account.dob),
            phone = account.phone,
        )
        _state.update {
            it.copy(
                showSplash = false,
                showOnboarding = false,
                showTermsOverlay = false,
                meName = account.name,
                mePhoto = account.photoUri,
                chats = updatedChats,
                personInfo = infoMap,
                settings = it.settings.copy(uname = account.uname, hasPass = true),
                currentTab = MainTab.CHATS,
                activeChatId = null,
                profileOpen = false,
                settingsPath = emptyList(),
                newChatRoute = null,
                appLockMode = if (lockImmediately) AppLockMode.UNLOCK else null,
                appLockError = "",
            )
        }
        applySavedBookOps()
        if (showWelcomeToast) showToast("Welcome to Bunch")
    }

    private fun currentBookKey(): String {
        val cur = store.getCurrentPhone() ?: return "default"
        val acct = store.loadAccounts()[cur]
        return acct?.salt?.ifBlank { acct.phone } ?: cur
    }

    private fun applySavedBookOps() {
        if (bookApplied) return
        bookApplied = true
        store.loadBookOps(currentBookKey()).forEach { op ->
            when (op) {
                is BookOp.Add -> addContactLocal(op.name, op.uname, op.phone)
                is BookOp.Rename -> renameLocal(op.oldName, op.newName)
            }
        }
    }

    private fun updateCurrentAccount(transform: (AccountRecord) -> AccountRecord) {
        val cur = store.getCurrentPhone() ?: return
        val accounts = store.loadAccounts()
        val existing = accounts[cur] ?: return
        val updated = transform(existing)
        accounts.remove(cur)
        accounts[updated.phone] = updated
        store.saveAccounts(accounts)
        store.setCurrentPhone(updated.phone)
    }

    fun regenerateRecoveryCode() {
        val cur = store.getCurrentPhone() ?: return
        val acct = store.loadAccounts()[cur] ?: return
        val code = store.newRecoveryCode()
        val salt = acct.salt.ifBlank { acct.phone }
        updateCurrentAccount { it.copy(recoveryHash = store.sha256(salt + code)) }
        val formatted = BunchFormatting.formatRecoveryCode(code)
        later {
            openActionSheet(
                title = "New recovery code: $formatted",
                actions = listOf(
                    SheetAction("Copy code") { copyToClipboard(formatted, "Copied") },
                    SheetAction("Done") {},
                ),
            )
        }
    }

    fun promptLogout() {
        later {
            openActionSheet(
                title = "Log out of Bunch?",
                actions = listOf(
                    SheetAction("Log out", isDanger = true) { performLogout() },
                ),
            )
        }
    }

    private fun performLogout() {
        store.setCurrentPhone(null)
        store.saveAppLockEnabled(false)
        store.saveAppLockPinHash(null)
        pendingLockPin = null
        bookApplied = false
        _state.update {
            it.copy(
                showOnboarding = true,
                onboardingStep = OnboardingStep.WELCOME,
                onboardingHistory = emptyList(),
                onboardingError = "",
                onboardingPhoneDigits = "",
                onboardingFirst = "",
                onboardingLast = "",
                onboardingUname = "",
                onboardingDob = "",
                onboardingBio = "",
                onboardingPhotoUri = null,
                chats = BunchSeedData.initialChats(),
                personInfo = BunchSeedData.initialInfo(),
                meName = BunchSeedData.DEFAULT_ME,
                mePhoto = BunchSeedData.DEFAULT_ME_AVATAR,
                activeChatId = null,
                profileOpen = false,
                settingsPath = emptyList(),
                newChatRoute = null,
                selectedChatRowId = null,
                showMainMenu = false,
                currentTab = MainTab.CHATS,
                appLockEnabled = false,
                appLockMode = null,
                appLockError = "",
            )
        }
    }

    fun promptDeleteAccount() {
        openFormSheet(
            title = "Delete account? This can’t be undone.",
            fields = listOf(FormFieldSpec("confirm", "Type DELETE to confirm")),
            submitLabel = "Delete account",
        ) { vals ->
            if (vals.firstOrNull()?.trim() != "DELETE") {
                "Type DELETE in capitals"
            } else {
                val cur = store.getCurrentPhone()
                if (cur != null) {
                    val accts = store.loadAccounts()
                    accts.remove(cur)
                    store.saveAccounts(accts)
                }
                performLogout()
                showToast("Account deleted")
                null
            }
        }
    }

    // ---- Tabs & Header ----
    fun selectTab(tab: MainTab) {
        val order = listOf(MainTab.CHATS, MainTab.FAVOURITES, MainTab.GROUPS, MainTab.SETTINGS, MainTab.PROFILE)
        _state.update { s ->
            val dir = (order.indexOf(tab) - order.indexOf(s.currentTab)).coerceIn(-1, 1)
            s.copy(
                currentTab = tab,
                tabSlideDir = dir,
                selectedChatRowId = null,
                showMainMenu = false,
                settingsPath = emptyList(),
                profileOpen = tab == MainTab.PROFILE,
                profileChatId = null,
                profileDocsOrLinksView = null,
            )
        }
    }

    fun setMainSearchQuery(q: String) {
        _state.update { it.copy(searchQuery = q) }
    }

    fun setMainMenuOpen(open: Boolean) {
        _state.update { it.copy(showMainMenu = open) }
    }

    fun retryLoadChats() {
        _state.update { it.copy(previewMode = PreviewMode.NORMAL) }
    }

    fun markAllRead() {
        _state.update { s ->
            s.copy(
                showMainMenu = false,
                chats = s.chats.map { it.copy(unreadCount = 0) },
            )
        }
        showToast("All chats marked as read")
    }

    // ---- Row selection ----
    fun selectChatRow(chatId: String?) {
        _state.update { it.copy(selectedChatRowId = chatId) }
    }

    fun togglePinSelectedRow() {
        val id = _state.value.selectedChatRowId ?: return
        val wasPinned = _state.value.chats.firstOrNull { it.id == id }?.isPinned == true
        _state.update { s ->
            s.copy(
                selectedChatRowId = null,
                chats = s.chats.map { if (it.id == id) it.copy(isPinned = !it.isPinned) else it },
            )
        }
        showToast(if (wasPinned) "Chat unpinned" else "Chat pinned")
    }

    fun toggleFavSelectedRow() {
        val id = _state.value.selectedChatRowId ?: return
        val wasFav = _state.value.chats.firstOrNull { it.id == id }?.isFav == true
        _state.update { s ->
            s.copy(
                selectedChatRowId = null,
                chats = s.chats.map { if (it.id == id) it.copy(isFav = !it.isFav) else it },
            )
        }
        showToast(if (wasFav) "Removed from favourites" else "Added to favourites")
    }

    fun deleteSelectedRow() {
        val c = _state.value.selectedChatRow ?: return
        openActionSheet(
            title = "Delete chat with ${c.name}?",
            actions = listOf(
                SheetAction("Delete chat", isDanger = true) {
                    _state.update { s ->
                        s.copy(
                            selectedChatRowId = null,
                            chats = s.chats.filterNot { it.id == c.id },
                        )
                    }
                },
            ),
        )
    }

    fun openSelectedRowMore() {
        val c = _state.value.selectedChatRow ?: return
        openActionSheet(
            title = c.name,
            actions = listOf(
                SheetAction("View profile") {
                    selectChatRow(null)
                    openProfile(c.id)
                },
                SheetAction("Clear chat") {
                    later {
                        openActionSheet(
                            title = "Clear all messages?",
                            actions = listOf(
                                SheetAction("Clear chat", isDanger = true) {
                                    _state.update { s ->
                                        s.copy(
                                            selectedChatRowId = null,
                                            chats = s.chats.map {
                                                if (it.id == c.id) it.copy(history = emptyList(), lastMessage = "", status = null) else it
                                            },
                                        )
                                    }
                                },
                            ),
                        )
                    }
                },
                SheetAction(
                    label = when {
                        c.isBlocked -> "Unblock"
                        c.isGroup -> "Block group"
                        else -> "Block user"
                    },
                    isDanger = !c.isBlocked,
                ) {
                    selectChatRow(null)
                    askBlock(c.id)
                },
                SheetAction("Export chat") {
                    exportChats(listOf(c))
                    selectChatRow(null)
                },
                SheetAction("Mark as unread") {
                    _state.update { s ->
                        s.copy(
                            selectedChatRowId = null,
                            chats = s.chats.map {
                                if (it.id == c.id) it.copy(unreadCount = if (it.unreadCount > 0) it.unreadCount else 1) else it
                            },
                        )
                    }
                },
            ),
        )
    }

    // ---- Chat screen ----
    fun openChat(chatId: String) {
        _state.update { s ->
            val updated = s.chats.map { c ->
                if (c.id == chatId) {
                    c.copy(
                        history = c.history ?: BunchSeedData.buildHistoryFor(c),
                        unreadCount = 0,
                    )
                } else c
            }
            s.copy(
                chats = updated,
                activeChatId = chatId,
                selectedMessageIndex = null,
                replyQuote = null,
                chatSearchOpen = false,
                chatSearchQuery = "",
                showMainMenu = false,
                selectedChatRowId = null,
            )
        }
    }

    fun closeChat() {
        _state.update {
            it.copy(
                activeChatId = null,
                selectedMessageIndex = null,
                replyQuote = null,
                chatSearchOpen = false,
                chatSearchQuery = "",
            )
        }
    }

    fun toggleChatSearch() {
        _state.update { s ->
            val next = !s.chatSearchOpen
            s.copy(
                chatSearchOpen = next,
                chatSearchQuery = "",
                selectedMessageIndex = null,
            )
        }
    }

    fun openChatSearchDirectly() {
        _state.update {
            it.copy(
                profileOpen = false,
                chatSearchOpen = true,
                chatSearchQuery = "",
                selectedMessageIndex = null,
            )
        }
    }

    fun setChatSearchQuery(q: String) {
        _state.update { it.copy(chatSearchQuery = q, selectedMessageIndex = null) }
    }

    fun selectMessage(index: Int?) {
        _state.update { it.copy(selectedMessageIndex = index) }
    }

    fun toggleActiveChatFav() {
        val c = _state.value.activeChat ?: return
        val nextFav = !c.isFav
        _state.update { s ->
            s.copy(chats = s.chats.map { if (it.id == c.id) it.copy(isFav = nextFav) else it })
        }
        showToast(if (nextFav) "Added to favourites" else "Removed from favourites")
    }

    fun startReply(index: Int) {
        val c = _state.value.activeChat ?: return
        val msg = c.history?.getOrNull(index) ?: return
        _state.update { it.copy(replyQuote = msg.text, selectedMessageIndex = null) }
    }

    fun cancelReply() {
        _state.update { it.copy(replyQuote = null) }
    }

    fun reactToMessage(index: Int, emoji: String) {
        val c = _state.value.activeChat ?: return
        val history = c.history?.toMutableList() ?: return
        val msg = history.getOrNull(index) ?: return
        val map = msg.reactions.toMutableMap()
        msg.myReaction?.let { prev ->
            val n = (map[prev] ?: 1) - 1
            if (n <= 0) map.remove(prev) else map[prev] = n
        }
        val nextMy = if (msg.myReaction == emoji) null else {
            map[emoji] = (map[emoji] ?: 0) + 1
            emoji
        }
        history[index] = msg.copy(reactions = map, myReaction = nextMy)
        _state.update { s ->
            s.copy(
                selectedMessageIndex = null,
                chats = s.chats.map { if (it.id == c.id) it.copy(history = history) else it },
            )
        }
    }

    fun togglePinSelectedMessage() {
        val c = _state.value.activeChat ?: return
        val idx = _state.value.selectedMessageIndex ?: return
        val history = c.history ?: return
        val target = history.getOrNull(idx) ?: return
        val wasPinned = target.pinned
        val updated = history.mapIndexed { i, m -> m.copy(pinned = if (i == idx) !wasPinned else false) }
        _state.update { s ->
            s.copy(
                selectedMessageIndex = null,
                chats = s.chats.map { if (it.id == c.id) it.copy(history = updated) else it },
            )
        }
        showToast(if (wasPinned) "Message unpinned" else "Message pinned")
    }

    fun deleteSelectedMessage() {
        val c = _state.value.activeChat ?: return
        val idx = _state.value.selectedMessageIndex ?: return
        openActionSheet(
            title = "Delete this message?",
            actions = listOf(
                SheetAction("Delete message", isDanger = true) {
                    val history = c.history?.toMutableList() ?: return@SheetAction
                    if (idx !in history.indices) return@SheetAction
                    val removed = history.removeAt(idx)
                    if (removed.dateHeader != null && idx < history.size && history[idx].dateHeader == null) {
                        history[idx] = history[idx].copy(dateHeader = removed.dateHeader)
                    }
                    val last = history.lastOrNull()
                    _state.update { s ->
                        s.copy(
                            selectedMessageIndex = null,
                            chats = s.chats.map {
                                if (it.id == c.id) it.copy(
                                    history = history,
                                    lastMessage = last?.text.orEmpty(),
                                    status = if (last?.isMe == true) last.status else null,
                                ) else it
                            },
                        )
                    }
                },
            ),
        )
    }

    fun sendMessage(
        text: String,
        chatIdOverride: String? = null,
        forwarded: Boolean = false,
        file: FileAttachment? = null,
        poll: PollData? = null,
        sharedContact: SharedContactData? = null,
    ) {
        val targetId = chatIdOverride ?: _state.value.activeChatId ?: return
        val c = _state.value.chats.firstOrNull { it.id == targetId } ?: return
        val time = BunchFormatting.currentTime24()
        val history = (c.history ?: BunchSeedData.buildHistoryFor(c)).toMutableList()
        val hasToday = history.any { it.dateHeader == "Today" }
        val msg = ChatMessage(
            isMe = true,
            text = text,
            time = time,
            status = MsgStatus.SENT,
            quote = if (forwarded) null else _state.value.replyQuote,
            forwarded = forwarded,
            file = file,
            poll = poll,
            sharedContact = sharedContact,
            dateHeader = if (hasToday) null else "Today",
        )
        history.add(msg)

        _state.update { s ->
            s.copy(
                replyQuote = null,
                selectedMessageIndex = null,
                chatSearchQuery = "",
                lastSentMessageId = msg.id,
                chats = s.chats.map {
                    if (it.id == targetId) it.copy(
                        history = history,
                        lastMessage = text,
                        lastTime = time,
                        status = MsgStatus.SENT,
                    ) else it
                },
            )
        }

        // Exact status progression from HTML: delivered @ 900ms, support reply @ 1500ms, read @ 2200ms
        viewModelScope.launch {
            delay(900)
            advanceMessageStatus(targetId, msg.id, MsgStatus.DELIVERED)
        }
        if (c.isSupport) {
            viewModelScope.launch {
                delay(1500)
                val replyText = "Thanks, we’ve got your message. This is a prototype, so no one is reading it yet."
                val replyTime = BunchFormatting.currentTime24()
                _state.update { s ->
                    s.copy(
                        chats = s.chats.map { ch ->
                            if (ch.id == targetId) {
                                val h = (ch.history ?: emptyList()) + ChatMessage(
                                    text = replyText,
                                    time = replyTime,
                                )
                                ch.copy(
                                    history = h,
                                    lastMessage = replyText,
                                    lastTime = replyTime,
                                    unreadCount = if (s.activeChatId == targetId) 0 else ch.unreadCount + 1,
                                )
                            } else ch
                        }
                    )
                }
            }
        }
        if (c.isOnline && _state.value.settings.receipts) {
            viewModelScope.launch {
                delay(2200)
                advanceMessageStatus(targetId, msg.id, MsgStatus.READ)
            }
        }
    }

    private fun advanceMessageStatus(chatId: String, msgId: String, nextStatus: MsgStatus) {
        _state.update { s ->
            s.copy(
                chats = s.chats.map { ch ->
                    if (ch.id == chatId) {
                        val h = ch.history?.map { m ->
                            if (m.id == msgId) m.copy(status = nextStatus) else m
                        }
                        val isLast = h?.lastOrNull()?.id == msgId
                        ch.copy(
                            history = h,
                            status = if (isLast) nextStatus else ch.status,
                        )
                    } else ch
                }
            )
        }
    }

    fun sendPoll(poll: PollData) {
        sendMessage(text = "Poll: ${poll.question}", poll = poll)
    }

    fun votePoll(msgIndex: Int, optionId: String) {
        val c = _state.value.activeChat ?: return
        val history = c.history?.toMutableList() ?: return
        val msg = history.getOrNull(msgIndex) ?: return
        val poll = msg.poll ?: return
        val me = _state.value.meName

        val alreadyVotedThis = poll.options.any { it.id == optionId && me in it.voters }
        val alreadyVotedAny = poll.options.any { me in it.voters }

        if (!poll.allowRevote && !poll.allowMultiple && alreadyVotedAny && !alreadyVotedThis) {
            showToast("Revoting is turned off for this poll")
            return
        }
        if (!poll.allowRevote && alreadyVotedThis) {
            showToast("Your vote is locked")
            return
        }

        val updatedOptions = poll.options.map { opt ->
            val hasMe = me in opt.voters
            when {
                opt.id == optionId && hasMe -> opt.copy(voters = opt.voters - me)
                opt.id == optionId && !hasMe -> opt.copy(voters = opt.voters + me)
                !poll.allowMultiple && hasMe -> opt.copy(voters = opt.voters - me)
                else -> opt
            }
        }
        history[msgIndex] = msg.copy(poll = poll.copy(options = updatedOptions))
        _state.update { s ->
            s.copy(
                chats = s.chats.map { if (it.id == c.id) it.copy(history = history) else it },
            )
        }
    }

    fun sendSharedContact(contact: SharedContactData) {
        sendMessage(
            text = "Contact: ${contact.name}",
            sharedContact = contact,
        )
    }

    fun attachFileUri(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
        }
        var fileName = "attachment"
        var fileSize = 1024L
        try {
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                    if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                }
            }
        } catch (_: Exception) {
        }
        val mimeType = try {
            resolver.getType(uri) ?: "*/*"
        } catch (_: Exception) {
            "*/*"
        }
        val lowerName = fileName.lowercase(Locale.US)
        val isImage = mimeType.startsWith("image/") ||
            listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic").any { lowerName.endsWith(it) }
        val isVideo = mimeType.startsWith("video/") ||
            listOf(".mp4", ".mov", ".mkv", ".webm", ".avi").any { lowerName.endsWith(it) }
        val sizeLabel = BunchFormatting.fileSizeLabel(fileSize)
        val uriString = uri.toString()

        val entry = RecentFileEntry(
            name = fileName,
            size = sizeLabel,
            uriString = uriString,
            mimeType = mimeType,
        )
        store.addRecentFile(entry)
        val updatedRecent = store.loadRecentFiles()
        _state.update { it.copy(recentFiles = updatedRecent) }

        sendMessage(
            text = fileName,
            file = FileAttachment(
                size = sizeLabel,
                uriString = uriString,
                fileName = fileName,
                mimeType = mimeType,
                isImage = isImage,
                isVideo = isVideo,
            ),
        )
    }

    fun attachRecentFile(entry: RecentFileEntry) {
        store.addRecentFile(entry.copy(timestampMs = System.currentTimeMillis()))
        val updatedRecent = store.loadRecentFiles()
        _state.update { it.copy(recentFiles = updatedRecent) }
        sendMessage(
            text = entry.name,
            file = FileAttachment(
                size = entry.size,
                uriString = entry.uriString,
                fileName = entry.name,
                mimeType = entry.mimeType,
                isImage = entry.isImage,
                isVideo = entry.isVideo,
            ),
        )
    }

    fun unblockActiveChat() {
        val c = _state.value.activeChat ?: return
        _state.update { s ->
            s.copy(
                blockedNames = s.blockedNames - c.name,
                chats = s.chats.map { if (it.id == c.id) it.copy(isBlocked = false) else it },
            )
        }
    }

    fun openChatMoreSheet() {
        val c = _state.value.activeChat ?: return
        val actions = buildList {
            add(SheetAction("View profile") { openProfile(c.id) })
            add(SheetAction(if (c.isGroup) "Share group" else "Share profile") { shareUsername(c.name) })
            if (c.isGroup) {
                add(SheetAction("Group members") { openProfile(c.id) })
                add(SheetAction("My flare") { later { openFlareSheet(c.id) } })
            }
            add(SheetAction("Export chat") { exportChats(listOf(c)) })
            add(SheetAction(if (c.isMuted) "Unmute notifications" else "Mute notifications") { toggleMute(c.id) })
            add(SheetAction("Clear history") {
                later {
                    openActionSheet(
                        title = "Clear all messages?",
                        actions = listOf(
                            SheetAction("Clear history", isDanger = true) {
                                _state.update { s ->
                                    s.copy(
                                        selectedMessageIndex = null,
                                        replyQuote = null,
                                        chats = s.chats.map {
                                            if (it.id == c.id) it.copy(history = emptyList(), lastMessage = "", status = null) else it
                                        },
                                    )
                                }
                            },
                        ),
                    )
                }
            })
            add(
                SheetAction(
                    label = when {
                        c.isBlocked -> "Unblock"
                        c.isGroup -> "Block group"
                        else -> "Block user"
                    },
                    isDanger = !c.isBlocked,
                ) { askBlock(c.id) }
            )
            add(SheetAction(if (c.isGroup) "Report group" else "Report user", isDanger = true) { askReport(c.id) })
        }
        openActionSheet(c.name, actions)
    }

    fun askBlock(chatId: String) {
        val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
        if (c.isBlocked) {
            _state.update { s ->
                s.copy(
                    blockedNames = s.blockedNames - c.name,
                    chats = s.chats.map { if (it.id == chatId) it.copy(isBlocked = false) else it },
                )
            }
            showToast("Unblocked")
        } else {
            later {
                openActionSheet(
                    title = "Block ${c.name}?",
                    actions = listOf(
                        SheetAction("Block", isDanger = true) {
                            _state.update { s ->
                                s.copy(
                                    blockedNames = s.blockedNames + c.name,
                                    chats = s.chats.map { if (it.id == chatId) it.copy(isBlocked = true) else it },
                                )
                            }
                            showToast("Blocked")
                        },
                        SheetAction("Cancel") {},
                    ),
                )
            }
        }
    }

    fun askReport(chatId: String) {
        val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
        later {
            openActionSheet(
                title = "Report ${c.name}?",
                actions = listOf(
                    SheetAction("Report", isDanger = true) { showToast("Report noted (prototype, not sent)") },
                    SheetAction("Report and block", isDanger = true) {
                        _state.update { s ->
                            s.copy(
                                blockedNames = s.blockedNames + c.name,
                                chats = s.chats.map { if (it.id == chatId) it.copy(isBlocked = true) else it },
                            )
                        }
                        showToast("Blocked")
                    },
                    SheetAction("Cancel") {},
                ),
            )
        }
    }

    fun toggleMute(chatId: String) {
        val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
        val next = !c.isMuted
        _state.update { s ->
            s.copy(chats = s.chats.map { if (it.id == chatId) it.copy(isMuted = next) else it })
        }
        showToast(if (next) "Muted" else "Unmuted")
    }

    fun toggleProfileFav(chatId: String) {
        _state.update { s ->
            s.copy(chats = s.chats.map { if (it.id == chatId) it.copy(isFav = !it.isFav) else it })
        }
    }

    // ---- Profile ----
    fun openProfile(chatId: String?) {
        _state.update { s ->
            val updated = s.chats.map { c ->
                if (chatId == null || c.id == chatId) {
                    c.copy(history = c.history ?: BunchSeedData.buildHistoryFor(c))
                } else c
            }
            s.copy(
                chats = updated,
                profileOpen = true,
                profileChatId = chatId,
                profileDocsOrLinksView = null,
            )
        }
    }

    fun closeProfile() {
        val s = _state.value
        if (s.profileDocsOrLinksView != null) {
            _state.update { it.copy(profileDocsOrLinksView = null) }
        } else if (s.profileChatId != null) {
            _state.update { it.copy(profileOpen = false, profileChatId = null) }
        } else {
            selectTab(MainTab.CHATS)
        }
    }

    fun openProfileDocsOrLinks(kind: String) {
        _state.update { it.copy(profileDocsOrLinksView = kind) }
    }

    fun openMemberSheet(chatId: String, memberIndex: Int) {
        val s = _state.value
        val c = s.chats.firstOrNull { it.id == chatId } ?: return
        val m = c.members.getOrNull(memberIndex) ?: return
        if (m.name == s.meName) {
            openFlareSheet(chatId)
            return
        }
        val amAdmin = c.members.any { it.name == s.meName && it.isAdmin }
        if (!amAdmin) {
            showToast("Only admins can manage members")
            return
        }
        openActionSheet(
            title = m.name,
            actions = listOf(
                SheetAction(if (m.isAdmin) "Dismiss as admin" else "Make admin") {
                    val newMem = c.members.mapIndexed { i, gm ->
                        if (i == memberIndex) gm.copy(isAdmin = !m.isAdmin) else gm
                    }
                    _state.update { st ->
                        st.copy(chats = st.chats.map { if (it.id == chatId) it.copy(members = newMem) else it })
                    }
                },
                SheetAction("Remove from group", isDanger = true) {
                    val newMem = c.members.filterIndexed { i, _ -> i != memberIndex }
                    _state.update { st ->
                        st.copy(chats = st.chats.map { if (it.id == chatId) it.copy(members = newMem) else it })
                    }
                },
            ),
        )
    }

    fun openFlareSheet(chatId: String) {
        val s = _state.value
        val c = s.chats.firstOrNull { it.id == chatId } ?: return
        openFormSheet(
            title = "Your flare in ${c.name}",
            fields = listOf(
                FormFieldSpec(
                    key = "flare",
                    placeholder = "Up to 20 characters, empty to remove",
                    initialValue = c.flares[s.meName].orEmpty(),
                    maxLength = 20,
                )
            ),
            submitLabel = "Save flare",
        ) { vals ->
            val v = vals.firstOrNull().orEmpty().trim().take(20)
            val newFlares = c.flares.toMutableMap()
            if (v.isEmpty()) newFlares.remove(s.meName) else newFlares[s.meName] = v
            _state.update { st ->
                st.copy(chats = st.chats.map { if (it.id == chatId) it.copy(flares = newFlares) else it })
            }
            null
        }
    }

    fun openAddPersonToGroupSheet(personName: String) {
        val groups = _state.value.chats.filter { it.isGroup }
        openActionSheet(
            title = "Add to group",
            actions = groups.map { g ->
                SheetAction(g.name) { addPersonToGroup(g.id, personName) }
            },
        )
    }

    fun addPersonToGroup(groupId: String, personName: String) {
        val s = _state.value
        val g = s.chats.firstOrNull { it.id == groupId } ?: return
        val amAdmin = g.members.any { it.name == s.meName && it.isAdmin }
        if (!amAdmin) {
            showToast("Only admins can add members")
            return
        }
        if (g.members.any { it.name == personName }) {
            showToast("$personName is already in ${g.name}")
            return
        }
        val pics = s.picsMap.toMutableMap()
        if (!pics.containsKey(personName)) {
            s.picFor(personName)?.let { pics[personName] = it }
        }
        val updatedMembers = g.members + GroupMember(personName, false)
        _state.update { st ->
            st.copy(
                picsMap = pics,
                chats = st.chats.map { if (it.id == groupId) it.copy(members = updatedMembers) else it },
            )
        }
        showToast("Added to ${g.name}")
    }

    fun promptLeaveGroup(chatId: String) {
        val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
        later {
            openActionSheet(
                title = "Leave ${c.name}?",
                actions = listOf(
                    SheetAction("Leave group", isDanger = true) {
                        _state.update { s ->
                            s.copy(
                                chats = s.chats.filterNot { it.id == chatId },
                                profileOpen = false,
                                profileChatId = null,
                                activeChatId = null,
                                currentTab = MainTab.CHATS,
                            )
                        }
                        showToast("You left ${c.name}")
                    },
                    SheetAction("Cancel") {},
                ),
            )
        }
    }

    // ---- Support chat ----
    fun openSupportChat() {
        val existing = _state.value.chats.firstOrNull { it.isSupport }
        val targetId = if (existing != null) {
            existing.id
        } else {
            val time = BunchFormatting.currentTime24()
            val text = "Hi! This is Bunch support. Tell us what’s going on."
            val support = ChatItem(
                id = "chat_support",
                name = "Bunch",
                isSupport = true,
                avatar = listOf("support"),
                lastMessage = text,
                lastTime = time,
                isOnline = true,
                history = listOf(ChatMessage(dateHeader = "Today", text = text, time = time)),
                colorIndex = 0,
            )
            _state.update { s ->
                s.copy(
                    chats = listOf(support) + s.chats,
                    personInfo = s.personInfo + ("Bunch" to PersonInfo("Customer support for the Bunch app.")),
                )
            }
            support.id
        }
        selectTab(MainTab.CHATS)
        openChat(targetId)
    }

    // ---- Settings ----
    fun openSettingsScreen(key: String) {
        if (key == "contact") {
            openSupportChat()
            return
        }
        _state.update { s ->
            s.copy(
                currentTab = MainTab.SETTINGS,
                profileOpen = false,
                settingsPath = s.settingsPath + key,
                blockedPickerSelected = if (key == "pick") emptySet() else s.blockedPickerSelected,
            )
        }
    }

    fun settingsBack() {
        _state.update { s ->
            s.copy(settingsPath = s.settingsPath.dropLast(1))
        }
    }

    fun toggleSettingSwitch(key: String) {
        _state.update { s ->
            val st = s.settings
            s.copy(
                settings = when (key) {
                    "enter" -> st.copy(enterSends = !st.enterSends)
                    "receipts" -> st.copy(receipts = !st.receipts)
                    "notify" -> st.copy(notifications = !st.notifications)
                    else -> st
                }
            )
        }
    }

    fun openSettingOptionSheet(key: String) {
        val st = _state.value.settings
        val (title, options, current) = when (key) {
            "photo" -> Triple("Profile photo", BunchSeedData.privacyOptions, st.photoPrivacy)
            "seen" -> Triple("Last seen", BunchSeedData.privacyOptions, st.seenPrivacy)
            "online" -> Triple("Online status", BunchSeedData.privacyOptions, st.onlinePrivacy)
            "about" -> Triple("About", BunchSeedData.privacyOptions, st.aboutPrivacy)
            "links" -> Triple("Links I share", BunchSeedData.privacyOptions, st.linksPrivacy)
            "groups" -> Triple("Who can add me to groups", BunchSeedData.privacyOptions, st.groupsPrivacy)
            "font" -> Triple("Font size", BunchSeedData.fontOptions, st.fontSize)
            "emoji" -> Triple("Default reaction", BunchSeedData.emojiOptions, st.defaultEmoji)
            "mode" -> Triple("Theme", BunchSeedData.themeOptions, st.themeMode)
            "icon" -> Triple("App icon", BunchSeedData.iconOptions, st.appIcon)
            "dl" -> Triple("Auto-download files", BunchSeedData.autoDownloadOptions, st.autoDownload)
            else -> return
        }
        openActionSheet(
            title = title,
            actions = options.map { opt ->
                SheetAction(if (opt == current) "✓ $opt" else opt) {
                    when (key) {
                        "mode" -> applyThemeModeSetting(opt)
                        "icon" -> {
                            _state.update { it.copy(settings = it.settings.copy(appIcon = opt)) }
                            showToast("$opt icon selected")
                        }
                        else -> _state.update { s ->
                            val cur = s.settings
                            s.copy(
                                settings = when (key) {
                                    "photo" -> cur.copy(photoPrivacy = opt)
                                    "seen" -> cur.copy(seenPrivacy = opt)
                                    "online" -> cur.copy(onlinePrivacy = opt)
                                    "about" -> cur.copy(aboutPrivacy = opt)
                                    "links" -> cur.copy(linksPrivacy = opt)
                                    "groups" -> cur.copy(groupsPrivacy = opt)
                                    "font" -> cur.copy(fontSize = opt)
                                    "emoji" -> cur.copy(defaultEmoji = opt)
                                    "dl" -> cur.copy(autoDownload = opt)
                                    else -> cur
                                }
                            )
                        }
                    }
                }
            },
        )
    }

    fun promptRemoveDevice(index: Int) {
        val dev = _state.value.devices.getOrNull(index) ?: return
        openActionSheet(
            title = "Remove ${dev.name}?",
            actions = listOf(
                SheetAction("Remove device", isDanger = true) {
                    _state.update { s ->
                        s.copy(devices = s.devices.filterIndexed { i, _ -> i != index })
                    }
                },
            ),
        )
    }

    fun unblockPerson(name: String) {
        _state.update { s ->
            s.copy(
                blockedNames = s.blockedNames - name,
                chats = s.chats.map { if (it.name == name) it.copy(isBlocked = false) else it },
            )
        }
        showToast("$name unblocked")
    }

    fun toggleBlockedPicker(name: String) {
        _state.update { s ->
            val set = if (name in s.blockedPickerSelected) s.blockedPickerSelected - name else s.blockedPickerSelected + name
            s.copy(blockedPickerSelected = set)
        }
    }

    fun commitBlockedPicker() {
        val chosen = _state.value.blockedPickerSelected
        if (chosen.isEmpty()) {
            showToast("Select a contact first")
            return
        }
        openActionSheet(
            title = "Block ${chosen.size} selected?",
            actions = listOf(
                SheetAction("Block", isDanger = true) {
                    _state.update { s ->
                        s.copy(
                            blockedNames = s.blockedNames + chosen,
                            chats = s.chats.map { if (it.name in chosen) it.copy(isBlocked = true) else it },
                            blockedPickerSelected = emptySet(),
                            settingsPath = s.settingsPath.dropLast(1),
                        )
                    }
                },
                SheetAction("Cancel") {},
            ),
        )
    }

    fun openChangeUsernameSheet() {
        val s = _state.value
        val curPhone = store.getCurrentPhone()
        openFormSheet(
            title = "Change username",
            fields = listOf(
                FormFieldSpec("u", "New username", s.settings.uname.ifBlank { s.meName.lowercase(Locale.US) })
            ),
            submitLabel = "Save username",
        ) { vals ->
            val u = vals.firstOrNull().orEmpty().trim().lowercase(Locale.US)
            if (!Regex("^\\w{3,}$").matches(u)) {
                "Use 3 or more letters, numbers or _"
            } else if (store.loadAccounts().values.any { it.uname == u && it.phone != curPhone }) {
                "That username is taken"
            } else {
                updateCurrentAccount { it.copy(uname = u) }
                _state.update { it.copy(settings = it.settings.copy(uname = u)) }
                null
            }
        }
    }

    fun openChangePhoneSheet() {
        val s = _state.value
        val curPhone = store.getCurrentPhone()
        openFormSheet(
            title = "Phone number",
            fields = listOf(
                FormFieldSpec(
                    "phone",
                    "Phone number with country code",
                    s.personInfo[s.meName]?.phone.orEmpty(),
                    isPhone = true,
                )
            ),
            submitLabel = "Save number",
        ) { vals ->
            val n = vals.firstOrNull().orEmpty().trim()
            val accounts = store.loadAccounts()
            if (!Regex("^\\+\\d[\\d ]{6,17}$").matches(n) || (accounts.containsKey(n) && n != curPhone)) {
                "Enter an unused number like +91 98765 43210"
            } else {
                updateCurrentAccount { it.copy(salt = it.salt.ifBlank { it.phone }, phone = n) }
                val info = s.personInfo.toMutableMap()
                val old = info[s.meName] ?: PersonInfo()
                info[s.meName] = old.copy(phone = n)
                _state.update { it.copy(personInfo = info) }
                null
            }
        }
    }

    fun openChangePasswordSheet() {
        openFormSheet(
            title = "Change password",
            fields = listOf(
                FormFieldSpec("old", "Current password", isPassword = true),
                FormFieldSpec("new", "New password (8 or more)", isPassword = true),
                FormFieldSpec("rep", "Repeat new password", isPassword = true),
            ),
            submitLabel = "Change password",
        ) { vals ->
            val old = vals.getOrNull(0).orEmpty()
            val n = vals.getOrNull(1).orEmpty()
            val m = vals.getOrNull(2).orEmpty()
            if (n.length < 8) return@openFormSheet "Use at least 8 characters"
            if (n != m) return@openFormSheet "New passwords don’t match"
            val cur = store.getCurrentPhone() ?: return@openFormSheet null
            val acct = store.loadAccounts()[cur] ?: return@openFormSheet null
            val salt = acct.salt.ifBlank { acct.phone }
            if (store.sha256(salt + old) != acct.passwordHash) {
                showToast("Current password is wrong")
                return@openFormSheet null
            }
            updateCurrentAccount { it.copy(passwordHash = store.sha256(salt + n)) }
            showToast("Password changed")
            null
        }
    }

    fun openFeedbackSheet() {
        openFormSheet(
            title = "Send feedback",
            fields = listOf(FormFieldSpec("msg", "What should we know?", isMultiline = true)),
            submitLabel = "Send feedback",
        ) {
            showToast("Feedback sent (prototype)")
            null
        }
    }

    fun backupAllChats() {
        _state.update { it.copy(settings = it.settings.copy(backupLabel = "Today")) }
        exportChats(_state.value.chats)
    }

    // ---- New chat / Contact / Group / Forward / Edit ----
    fun openNewChatList() {
        _state.update {
            it.copy(
                newChatRoute = NewChatRoute.List,
                newChatPickMode = false,
                newChatSearchOpen = false,
                newChatSearchQuery = "",
                newChatSelectedPeople = emptySet(),
            )
        }
    }

    fun openForwardOverlay(msg: ChatMessage) {
        _state.update {
            it.copy(
                selectedMessageIndex = null,
                newChatRoute = NewChatRoute.Forward(msg),
            )
        }
    }

    fun forwardMessageTo(chatId: String, msg: ChatMessage) {
        _state.update { it.copy(newChatRoute = null) }
        openChat(chatId)
        sendMessage(text = msg.text, chatIdOverride = chatId, forwarded = true, file = msg.file)
        showToast("Forwarded")
    }

    fun openAddMembersOverlay(chatId: String) {
        val s = _state.value
        val c = s.chats.firstOrNull { it.id == chatId } ?: return
        if (!c.members.any { it.name == s.meName && it.isAdmin }) {
            showToast("Only admins can add members")
            return
        }
        _state.update {
            it.copy(
                newChatRoute = NewChatRoute.AddMembers(chatId),
                newChatSelectedPeople = emptySet(),
            )
        }
    }

    fun commitAddMembers(chatId: String) {
        val sel = _state.value.newChatSelectedPeople
        if (sel.isEmpty()) {
            showToast("Select at least one person")
            return
        }
        sel.forEach { n -> addPersonToGroup(chatId, n) }
        _state.update { it.copy(newChatRoute = null, newChatSelectedPeople = emptySet()) }
    }

    fun openEditGroupOverlay(chatId: String) {
        val s = _state.value
        val c = s.chats.firstOrNull { it.id == chatId } ?: return
        if (!c.members.any { it.name == s.meName && it.isAdmin }) {
            showToast("Only admins can edit the group")
            return
        }
        _state.update { it.copy(newChatRoute = NewChatRoute.EditGroup(chatId)) }
    }

    fun saveEditGroup(chatId: String, rawName: String, desc: String, newPhotoUri: String?) {
        val s = _state.value
        val c = s.chats.firstOrNull { it.id == chatId } ?: return
        val name = BunchFormatting.sanitizeName(rawName)
        if (name.isBlank() || s.chats.any { it.id != chatId && it.name == name }) {
            showToast("Enter a name that isn’t used")
            return
        }
        val info = s.personInfo.toMutableMap()
        info.remove(c.name)
        info[name] = PersonInfo(bio = desc.trim())
        _state.update { st ->
            st.copy(
                personInfo = info,
                newChatRoute = null,
                chats = st.chats.map {
                    if (it.id == chatId) it.copy(
                        name = name,
                        avatar = if (newPhotoUri != null) listOf(newPhotoUri) else it.avatar,
                    ) else it
                },
            )
        }
        showToast("Group saved")
    }

    fun openEditContactNameOverlay(chatId: String) {
        _state.update { it.copy(newChatRoute = NewChatRoute.EditName(chatId)) }
    }

    fun saveContactName(chatId: String, newNameRaw: String) {
        val c = _state.value.chats.firstOrNull { it.id == chatId } ?: return
        val newName = BunchFormatting.sanitizeName(newNameRaw)
        val oldName = c.name
        if (!renameLocal(oldName, newName)) {
            showToast("That name is empty or already used")
            return
        }
        if (oldName != newName) {
            store.appendBookOp(currentBookKey(), BookOp.Rename(oldName, newName))
        }
        _state.update { it.copy(newChatRoute = null) }
    }

    fun openEditMeOverlay() {
        _state.update { it.copy(newChatRoute = NewChatRoute.EditMe) }
    }

    fun saveEditMe(
        firstRaw: String,
        lastRaw: String,
        unameRaw: String,
        bioRaw: String,
        dobRaw: String,
        photoUri: String?,
    ) {
        val s = _state.value
        val first = BunchFormatting.sanitizeName(firstRaw)
        val last = BunchFormatting.sanitizeName(lastRaw)
        val fullName = "$first $last".trim()
        val u = unameRaw.trim().lowercase(Locale.US)
        if (first.isBlank()) {
            showToast("Enter your first name")
            return
        }
        if (!Regex("^[a-z0-9_]{3,20}$").matches(u)) {
            showToast("Username: 3–20 letters, numbers or _")
            return
        }
        if (!isOldEnough(dobRaw)) {
            showToast("You need to be 13 or older")
            return
        }
        if (fullName != s.meName && (s.allPeople().contains(fullName) || s.chats.any { it.name == fullName })) {
            showToast("That name is already used")
            return
        }
        val curPhone = store.getCurrentPhone()
        if (store.loadAccounts().values.any { it.uname == u && it.phone != curPhone }) {
            showToast("That username is taken")
            return
        }
        renameLocal(s.meName, fullName)
        updateCurrentAccount {
            it.copy(
                name = fullName,
                first = first,
                last = last,
                uname = u,
                bio = bioRaw.trim(),
                dob = dobRaw,
                photoUri = photoUri,
            )
        }
        _state.update { st ->
            val info = st.personInfo.toMutableMap()
            info[fullName] = PersonInfo(
                bio = bioRaw.trim(),
                birthday = BunchFormatting.formatBirthdayLong(dobRaw),
                phone = info[fullName]?.phone ?: curPhone.orEmpty(),
            )
            st.copy(
                meName = fullName,
                mePhoto = photoUri,
                personInfo = info,
                settings = st.settings.copy(uname = u),
                newChatRoute = null,
                currentTab = MainTab.PROFILE,
                profileOpen = true,
                profileChatId = null,
            )
        }
        showToast("Profile saved")
    }

    fun closeNewChatOverlay() {
        _state.update { s ->
            when (s.newChatRoute) {
                is NewChatRoute.List -> if (s.newChatPickMode) {
                    s.copy(newChatPickMode = false, newChatSelectedPeople = emptySet())
                } else {
                    s.copy(newChatRoute = null)
                }
                is NewChatRoute.Contact, is NewChatRoute.GroupName -> s.copy(newChatRoute = NewChatRoute.List)
                else -> s.copy(newChatRoute = null)
            }
        }
    }

    fun setNewChatRoute(route: NewChatRoute?) {
        _state.update { it.copy(newChatRoute = route) }
    }

    fun setNewChatPickMode(pick: Boolean) {
        _state.update { it.copy(newChatPickMode = pick) }
    }

    fun toggleNewChatSearch() {
        _state.update { s ->
            s.copy(
                newChatSearchOpen = !s.newChatSearchOpen,
                newChatSearchQuery = "",
            )
        }
    }

    fun setNewChatSearchQuery(q: String) {
        _state.update { it.copy(newChatSearchQuery = q) }
    }

    fun toggleNewChatSelectedPerson(name: String, enterPickMode: Boolean = false) {
        _state.update { s ->
            val next = if (name in s.newChatSelectedPeople) s.newChatSelectedPeople - name else s.newChatSelectedPeople + name
            s.copy(
                newChatPickMode = if (enterPickMode) true else s.newChatPickMode,
                newChatSelectedPeople = next,
            )
        }
    }

    fun startChatWithPerson(name: String) {
        val s = _state.value
        val existing = s.chats.firstOrNull { it.name == name && !it.isGroup }
        val targetId = if (existing != null) {
            existing.id
        } else {
            val id = "chat_${UUID.randomUUID()}"
            val c = ChatItem(
                id = id,
                name = name,
                avatar = listOfNotNull(s.picFor(name)),
                lastMessage = "",
                lastTime = BunchFormatting.currentTime24(),
                history = emptyList(),
                colorIndex = s.chats.size % 7,
            )
            _state.update { st -> st.copy(chats = listOf(c) + st.chats) }
            id
        }
        _state.update { it.copy(newChatRoute = null, currentTab = MainTab.CHATS, profileOpen = false) }
        openChat(targetId)
    }

    fun proceedToGroupName() {
        if (_state.value.newChatSelectedPeople.isEmpty()) {
            showToast("Select at least one person")
            return
        }
        _state.update { it.copy(newChatRoute = NewChatRoute.GroupName) }
    }

    fun createGroup(rawName: String) {
        val s = _state.value
        val name = BunchFormatting.sanitizeName(rawName)
        if (name.isBlank() || s.chats.any { it.name == name }) {
            showToast("Enter a new group name")
            return
        }
        val selected = s.newChatSelectedPeople.toList()
        val pics = s.picsMap.toMutableMap()
        selected.forEach { n ->
            if (!pics.containsKey(n)) s.picFor(n)?.let { pics[n] = it }
        }
        val groupAvatars = listOfNotNull(
            s.picFor(selected.getOrNull(0).orEmpty()) ?: "",
            s.picFor(selected.getOrNull(1).orEmpty()) ?: "",
        )
        val newGroup = ChatItem(
            id = "chat_${UUID.randomUUID()}",
            name = name,
            isGroup = true,
            avatar = groupAvatars,
            lastMessage = "Group created",
            lastTime = BunchFormatting.currentTime24(),
            history = emptyList(),
            members = listOf(GroupMember(s.meName, true)) + selected.map { GroupMember(it, false) },
            flares = emptyMap(),
            colorIndex = s.chats.size % 7,
        )
        _state.update {
            it.copy(
                picsMap = pics,
                chats = listOf(newGroup) + it.chats,
                newChatRoute = null,
                newChatPickMode = false,
                newChatSelectedPeople = emptySet(),
                currentTab = MainTab.CHATS,
                profileOpen = false,
            )
        }
        openChat(newGroup.id)
    }

    fun lookupContact(id: String): Triple<String, String?, String?>? {
        val s = _state.value
        val u = id.trim().lowercase(Locale.US).removePrefix("@")
        val digits = id.replace(Regex("\\D"), "")
        fun samePhone(p: String?): Boolean {
            if (digits.length < 10) return false
            val cleaned = p.orEmpty().replace(Regex("\\D"), "")
            return cleaned.endsWith(digits)
        }
        val acct = store.loadAccounts().values.firstOrNull {
            it.name != s.meName && (it.uname == u || samePhone(it.phone))
        }
        if (acct != null) return Triple(acct.name, acct.uname, acct.phone)
        val existingName = s.allPeople().firstOrNull {
            s.usernameFor(it).removePrefix("@") == u || samePhone(s.personInfo[it]?.phone)
        }
        return existingName?.let { Triple(it, null, s.personInfo[it]?.phone) }
    }

    fun saveNewContact(idRaw: String, firstRaw: String, lastRaw: String) {
        val id = idRaw.trim()
        val hit = lookupContact(id)
        val typed = BunchFormatting.sanitizeName("$firstRaw $lastRaw")
        val isPhone = Regex("^\\+?[\\d ]{8,}$").matches(id)
        if (hit == null && !(isPhone && typed.isNotBlank())) {
            showToast(
                if (Regex("^\\+?[\\d ]+$").matches(id)) "Enter the full number and a first name"
                else "No one found with that username"
            )
            return
        }
        val baseName = hit?.first ?: typed
        val desiredName = typed.ifBlank { baseName }
        addContactLocal(baseName, hit?.second, hit?.third ?: id.takeIf { isPhone })
        store.appendBookOp(currentBookKey(), BookOp.Add(baseName, hit?.second, hit?.third ?: id.takeIf { isPhone }))
        if (renameLocal(baseName, desiredName)) {
            if (baseName != desiredName) {
                store.appendBookOp(currentBookKey(), BookOp.Rename(baseName, desiredName))
            }
        } else {
            showToast("That name is already used")
            return
        }
        showToast("Contact saved")
        _state.update {
            it.copy(
                newChatRoute = NewChatRoute.List,
                newChatPickMode = false,
                newChatSearchOpen = false,
                newChatSearchQuery = "",
            )
        }
    }

    private fun addContactLocal(name: String, uname: String?, phone: String?) {
        _state.update { s ->
            val extra = if (name in s.allPeople()) s.extraContacts else s.extraContacts + name
            val unames = if (!uname.isNullOrBlank()) s.usernames + (name to uname) else s.usernames
            val info = if (!phone.isNullOrBlank() && !s.personInfo.containsKey(name)) {
                s.personInfo + (name to PersonInfo(phone = phone))
            } else s.personInfo
            s.copy(extraContacts = extra, usernames = unames, personInfo = info)
        }
    }

    private fun renameLocal(oldName: String, newName: String): Boolean {
        if (oldName == newName) return true
        val s = _state.value
        if (newName.isBlank() || newName == s.meName || newName in s.allPeople() || s.chats.any { it.name == newName }) {
            return false
        }
        _state.update { st ->
            val unames = st.usernames.toMutableMap()
            if (oldName != st.meName) {
                unames[newName] = st.usernameFor(oldName).removePrefix("@")
                unames.remove(oldName)
            }
            val chats = st.chats.map { c ->
                c.copy(
                    originalName = if (c.name == oldName && !c.isGroup) (c.originalName ?: oldName) else c.originalName,
                    name = if (c.name == oldName && !c.isGroup) newName else c.name,
                    members = c.members.map { m -> if (m.name == oldName) m.copy(name = newName) else m },
                    flares = if (oldName in c.flares) {
                        c.flares.mapKeys { (k, _) -> if (k == oldName) newName else k }
                    } else c.flares,
                    history = c.history?.map { m -> if (m.sender == oldName) m.copy(sender = newName) else m },
                )
            }
            val info = st.personInfo.toMutableMap()
            info[oldName]?.let {
                info[newName] = it
                info.remove(oldName)
            }
            val pics = st.picsMap.toMutableMap()
            pics[oldName]?.let {
                pics[newName] = it
                pics.remove(oldName)
            }
            val blocked = if (oldName in st.blockedNames) (st.blockedNames - oldName) + newName else st.blockedNames
            st.copy(
                meName = if (st.meName == oldName) newName else st.meName,
                usernames = unames,
                chats = chats,
                personInfo = info,
                picsMap = pics,
                blockedNames = blocked,
                baseContacts = st.baseContacts.map { if (it == oldName) newName else it },
                extraContacts = st.extraContacts.map { if (it == oldName) newName else it },
            )
        }
        return true
    }

    // ---- Utilities ----
    fun copyToClipboard(text: String, successToast: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Bunch", text))
            showToast(successToast)
        } else {
            showToast("Couldn’t copy")
        }
    }

    fun shareUsername(name: String) {
        val handle = _state.value.usernameFor(name)
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TITLE, name)
                putExtra(Intent.EXTRA_TEXT, handle)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, name).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(chooser)
        } catch (_: Exception) {
            copyToClipboard(handle, "Username copied")
        }
    }

    fun exportChats(targets: List<ChatItem>) {
        val text = targets.joinToString("\n\n") { c ->
            val h = c.history ?: BunchSeedData.buildHistoryFor(c)
            var currentDay = ""
            val lines = h.joinToString("\n") { m ->
                if (!m.dateHeader.isNullOrBlank()) currentDay = m.dateHeader
                val author = if (m.isMe) _state.value.meName else m.sender.ifBlank { c.name }
                "[$currentDay ${BunchFormatting.formatTime12(m.time)}] $author: ${m.text}"
            }
            "# ${c.name}\n$lines"
        }
        showToast("Export started")
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, if (targets.size > 1) "bunch-backup.txt" else "${targets.first().name}.txt")
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(
                Intent.createChooser(intent, if (targets.size > 1) "Export chats" else "Export chat")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }

    fun getCurrentAccount(): AccountRecord? {
        val cur = store.getCurrentPhone() ?: return null
        return store.loadAccounts()[cur]
    }
}

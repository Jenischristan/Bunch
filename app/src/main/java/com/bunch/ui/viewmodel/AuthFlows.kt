package com.bunch.ui

import com.bunch.workspace.usernameAvailable
import com.bunch.workspace.WorkspaceCommand
import com.bunch.workspace.WorkspaceResult
import androidx.lifecycle.viewModelScope
import com.bunch.data.BunchFormatting
import com.bunch.data.BunchOptions
import com.bunch.data.FormFieldSpec
import com.bunch.data.MainTab
import com.bunch.data.OnboardingStep
import com.bunch.data.SheetAction
import com.bunch.push.PushRegistrarHolder
import com.bunch.workspace.WorkspaceEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.security.SecureRandom
import java.util.Calendar
import java.util.Locale



internal fun BunchViewModel.setTermsVisibleImpl(visible: Boolean) {
    updateUiState { it.copy(showTermsOverlay = visible) }
    }

internal fun BunchViewModel.onboardingBackImpl() {
    updateUiState { s ->
        val prev = s.onboardingHistory.lastOrNull() ?: return@updateUiState s
        s.copy(
            onboardingStep = prev,
            onboardingHistory = s.onboardingHistory.dropLast(1),
            onboardingDir = -1,
            onboardingError = "",
        )
    }
    }

internal fun BunchViewModel.onboardingGoImpl(next: OnboardingStep, clearHistory: Boolean = false) {
    updateUiState { s ->
        s.copy(
            onboardingStep = next,
            onboardingHistory = if (clearHistory) emptyList() else s.onboardingHistory + s.onboardingStep,
            onboardingDir = 1,
            onboardingError = "",
        )
    }
    }

internal fun BunchViewModel.setOnboardingErrorImpl(msg: String) {
    updateUiState { it.copy(onboardingError = msg) }
    }

internal fun BunchViewModel.updateOnboardingDraftImpl(
    countryIso: String? = null,
    phoneDigits: String? = null,
    first: String? = null,
    last: String? = null,
    uname: String? = null,
    dob: String? = null,
    bio: String? = null,
    photoUri: String? = null,
    ) {
    updateUiState { s ->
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


internal fun BunchViewModel.submitPhoneImpl(countryIso: String, rawPhone: String) {
    val country = BunchOptions.countries.firstOrNull { it.iso == countryIso }
        ?: BunchOptions.countries.first()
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
    val gw = gateway
    if (gw == null) {
        setOnboardingError("Backend is not configured.")
        return
    }
    viewModelScope.launch {
        val exists = try {
            (submitNow(WorkspaceCommand.Lookup(WorkspaceCommand.LookupAction.PhoneRegistered(fullPhone))) as? WorkspaceResult.Flag)?.value
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (exists == null) {
            setOnboardingError("Can’t reach the server. Check your connection.")
            return@launch
        }
        updateUiState {
            it.copy(
                onboardingCountryIso = country.iso,
                onboardingPhoneDigits = digits,
                onboardingFullPhone = fullPhone,
                onboardingError = "",
                onboardingHistory = it.onboardingHistory + it.onboardingStep,
                onboardingStep = if (exists) OnboardingStep.LOGIN else OnboardingStep.ACCOUNT,
                onboardingDir = 1,
            )
        }
    }
    }

internal fun BunchViewModel.submitLoginImpl(password: String) {
    val s = _state.value
    val gw = gateway
    if (gw == null) {
        setOnboardingError("Backend is not configured.")
        return
    }
    viewModelScope.launch {
        try {
            submitNow(WorkspaceCommand.Authenticate(WorkspaceCommand.AuthAction.SignIn(s.onboardingFullPhone, password)))
            applySync(gw.syncWorkspace(deviceKey))
            finishAuth()
            startRemoteSync()
            startPresenceHeartbeat()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setOnboardingError(errorMessage(e, "That password doesn’t match."))
        }
    }
    }

internal fun BunchViewModel.submitForgotPasswordImpl(codeInput: String, newPw: String, confirmPw: String) {
    val s = _state.value
    val repo = gateway
    if (repo == null) {
        setOnboardingError("Backend is not configured.")
        return
    }
    val normalizedCode = codeInput.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
    if (newPw.length < 8) {
        setOnboardingError("Password needs 8 or more characters.")
        return
    }
    if (newPw != confirmPw) {
        setOnboardingError("The passwords don’t match.")
        return
    }
    viewModelScope.launch {
        try {
            val freshCode = (repo.submit(WorkspaceCommand.Authenticate(WorkspaceCommand.AuthAction.Recover(s.onboardingFullPhone, normalizedCode, newPw))) as WorkspaceResult.Text).value
            repo.submit(WorkspaceCommand.Authenticate(WorkspaceCommand.AuthAction.SignIn(s.onboardingFullPhone, newPw)))
            applySync(repo.syncWorkspace(deviceKey))
            startRemoteSync()
            startPresenceHeartbeat()
            updateUiState {
                it.copy(
                    showOnboarding = true,
                    onboardingRecoveryCode = freshCode,
                    onboardingHistory = emptyList(),
                    onboardingStep = OnboardingStep.CODE,
                    onboardingDir = 1,
                    onboardingError = "",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setOnboardingError(errorMessage(e, "That recovery code doesn’t match."))
        }
    }
    }

internal fun BunchViewModel.submitCreateAccountStepImpl(
    firstRaw: String,
    lastRaw: String,
    unameRaw: String,
    pw: String,
    confirmPw: String,
    ) {
    val first = BunchFormatting.sanitizeName(firstRaw)
    val last = BunchFormatting.sanitizeName(lastRaw)
    val uname = unameRaw.trim().lowercase(Locale.US)
    if (first.isBlank()) {
        setOnboardingError("Enter your first name.")
        return
    }
    if (!Regex("^[a-z0-9_]{3,20}$").matches(uname)) {
        setOnboardingError("Username: 3–20 letters, numbers or _.")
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
    val repo = gateway
    if (repo == null) {
        setOnboardingError("Backend is not configured.")
        return
    }
    viewModelScope.launch {
        val available = try {
            repo.usernameAvailable(uname)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (available == null) {
            setOnboardingError("Can’t reach the server. Check your connection.")
            return@launch
        }
        if (!available) {
            setOnboardingError("That username is taken.")
            return@launch
        }
        pendingPasswordPlain = pw
        updateUiState {
            it.copy(
                onboardingFirst = first,
                onboardingLast = last,
                onboardingUname = uname,
                onboardingHistory = it.onboardingHistory + it.onboardingStep,
                onboardingStep = OnboardingStep.PROFILE,
                onboardingDir = 1,
                onboardingError = "",
            )
        }
    }
    }

internal fun BunchViewModel.isOldEnoughImpl(isoDob: String): Boolean {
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

internal fun BunchViewModel.submitProfileStepImpl(dob: String, bio: String, agreed: Boolean) {
    if (dob.isBlank() || !isOldEnough(dob)) {
        setOnboardingError("You need to be 13 or older.")
        return
    }
    if (!agreed) {
        setOnboardingError("Tick the box to agree.")
        return
    }
    val s = _state.value
    val repo = gateway
    val pw = pendingPasswordPlain
    if (repo == null) {
        setOnboardingError("Backend is not configured.")
        return
    }
    if (pw == null) {
        setOnboardingError("Please go back and re-enter your password.")
        return
    }
    val fullName = "${s.onboardingFirst} ${s.onboardingLast}".trim()
    val code = store.newRecoveryCode()
    val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val recSalt = saltBytes.joinToString("") { "%02x".format(it) }
    val recHash = store.sha256(recSalt + code)
    viewModelScope.launch {
        try {
            repo.submit(WorkspaceCommand.Authenticate(WorkspaceCommand.AuthAction.SignUp(
                phoneDisplay = s.onboardingFullPhone,
                password = pw,
                meta = mapOf(
                    "username" to s.onboardingUname,
                    "first_name" to s.onboardingFirst,
                    "last_name" to s.onboardingLast,
                    "full_name" to fullName,
                    "phone" to s.onboardingFullPhone,
                    "dob" to dob,
                    "bio" to bio.trim(),
                    "recovery_salt" to recSalt,
                    "recovery_hash" to recHash,
                ),
            )
            ))
            // Upload only after auth so the Storage path can use the new user's id.
            val photoRef = uploadAvatarIfNeeded(s.onboardingPhotoUri)
            if (photoRef != null) repo.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.UpdateProfile(mapOf("avatar_url" to photoRef))))
            pendingPasswordPlain = null
            applySync(repo.syncWorkspace(deviceKey))
            startRemoteSync()
            startPresenceHeartbeat()
            updateUiState {
                it.copy(
                    showOnboarding = true,
                    onboardingRecoveryCode = code,
                    onboardingHistory = emptyList(),
                    onboardingStep = OnboardingStep.CODE,
                    onboardingDir = 1,
                    onboardingError = "",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setOnboardingError(errorMessage(e, "Couldn’t create your account."))
        }
    }
    }

internal fun BunchViewModel.finishRecoveryCodeStepImpl() {
    finishAuth()
    if (remoteSessionActive) {
        scheduleRemoteRefresh()
    }
    }

internal fun BunchViewModel.finishAuthImpl(lockImmediately: Boolean = false) {
    updateUiState {
        it.copy(
            showSplash = false,
            showOnboarding = false,
            showTermsOverlay = false,
            backendError = null,
            currentTab = MainTab.CHATS,
            activeChatId = null,
            profileOpen = false,
            settingsPath = emptyList(),
            newChatRoute = null,
            appLockMode = if (lockImmediately) AppLockMode.UNLOCK else null,
            appLockError = "",
        )
    }
    PushRegistrarHolder.refresh(getApplication())
    }

internal fun BunchViewModel.regenerateRecoveryCodeImpl() {
    remoteCall(refresh = false) { repo ->
        val code = (repo.submit(WorkspaceCommand.Authenticate(WorkspaceCommand.AuthAction.RotateRecoveryCode)) as WorkspaceResult.Text).value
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
    }

internal fun BunchViewModel.promptLogoutImpl() {
    later {
        openActionSheet(
            title = "Log out of Bunch?",
            actions = listOf(
                SheetAction("Log out", isDanger = true) { performLogout() },
            ),
        )
    }
    }

internal fun BunchViewModel.performLogoutImpl() {
    val repo = gateway
    val wasActive = remoteSessionActive
    stopRemoteSync()
    dispatch(WorkspaceEvent.SignedOut)
    if (repo != null) {
        viewModelScope.launch {
            // Clear presence while the session is still valid, then sign out.
            // Otherwise the account stays "online" until the staleness window expires.
            if (wasActive) runCatching { repo.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.UpdatePresence(false, deviceKey))) }
            runCatching { repo.submit(WorkspaceCommand.Authenticate(WorkspaceCommand.AuthAction.SignOut)) }
        }
    }
    pendingPasswordPlain = null
    pendingLockPin = null
    updateUiState {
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
            onboardingRecoveryCode = "",
            meName = "",
            meFirst = "",
            meLast = "",
            meDob = "",
            mePhone = "",
            mePhoto = null,
            chats = emptyList(),
            personInfo = emptyMap(),
            usernames = emptyMap(),
            picsMap = emptyMap(),
            baseContacts = emptyList(),
            extraContacts = emptyList(),
            blockedNames = emptySet(),
            blockedUserIds = emptySet(),
            devices = emptyList(),
            activeChatId = null,
            profileOpen = false,
            settingsPath = emptyList(),
            newChatRoute = null,
            selectedChatRowIds = emptySet(),
            showMainMenu = false,
            currentTab = MainTab.CHATS,
            appLockEnabled = false,
            appLockMode = null,
            appLockError = "",
        )
    }
    store.saveAppLockEnabled(false)
    store.saveAppLockPinHash(null)
    }

internal fun BunchViewModel.promptDeleteAccountImpl() {
    openFormSheet(
        title = "Delete account? This can’t be undone.",
        fields = listOf(FormFieldSpec("confirm", "Type DELETE to confirm")),
        submitLabel = "Delete account",
    ) { vals ->
        if (vals.firstOrNull()?.trim() != "DELETE") {
            "Type DELETE in capitals"
        } else {
            try {
                withWorkspace { it.submit(WorkspaceCommand.Authenticate(WorkspaceCommand.AuthAction.DeleteAccount)) }
                performLogout()
                showToast("Account deleted")
                null
            } catch (e: Exception) {
                errorMessage(e, "Couldn’t delete your account")
            }
        }
    }
    }

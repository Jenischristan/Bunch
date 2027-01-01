package com.bunch.ui

import com.bunch.workspace.WorkspaceCommand
import androidx.lifecycle.viewModelScope
import com.bunch.data.SheetAction
import com.bunch.push.PushRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch



internal fun BunchViewModel.appLockTimeoutLabelImpl(seconds: Int = _state.value.appLockTimeoutSec): String = when (seconds) {
    0 -> "Immediately"
    60 -> "After 1 minute"
    300 -> "After 5 minutes"
    1800 -> "After 30 minutes"
    else -> "Immediately"
    }

internal fun BunchViewModel.startAppLockFlowImpl(mode: AppLockMode) {
    pendingLockPin = null
    updateUiState { it.copy(appLockMode = mode, appLockError = "") }
    }

internal fun BunchViewModel.dismissAppLockFlowImpl() {
    val current = _state.value.appLockMode
    if (current == AppLockMode.UNLOCK) return
    pendingLockPin = null
    updateUiState { it.copy(appLockMode = null, appLockError = "") }
    }

internal fun BunchViewModel.clearAppLockErrorImpl() {
    updateUiState { it.copy(appLockError = "") }
    }

internal fun BunchViewModel.lockAppNowImpl() {
    if (!_state.value.appLockEnabled || store.loadAppLockPinHash() == null) return
    updateUiState { it.copy(appLockMode = AppLockMode.UNLOCK, appLockError = "") }
    }

internal fun BunchViewModel.onAppStoppedImpl() {
    PushRuntime.setAppInForeground(false)
    backgroundedAtMs = System.currentTimeMillis()
    presenceJob?.cancel()
    presenceJob = null
    if (remoteSessionActive) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { gateway?.submit(WorkspaceCommand.ManageAccount(WorkspaceCommand.AccountAction.UpdatePresence(false, deviceKey))) }
        }
    }
    }

internal fun BunchViewModel.onAppStartedImpl() {
    PushRuntime.setAppInForeground(true)
    if (!remoteSessionActive && !_state.value.showSplash && gateway?.currentUserId() != null) {
        retryLoadChats()
    } else if (remoteSessionActive) {
        startPresenceHeartbeat()
        drainPendingSends()
    }
    val s = _state.value
    if (s.showSplash || s.showOnboarding) return
    if (s.appLockEnabled && store.loadAppLockPinHash() != null &&
        s.appLockMode == null && backgroundedAtMs != 0L &&
        System.currentTimeMillis() - backgroundedAtMs >= s.appLockTimeoutSec * 1000L
    ) {
        updateUiState { it.copy(appLockMode = AppLockMode.UNLOCK, appLockError = "") }
    }
    refreshNetworkUsage()
    scheduleRemoteRefresh()
    }

internal fun BunchViewModel.hashAppLockPinImpl(pin: String): String = store.hashPin(pin)

private fun BunchViewModel.appLockCooldownRemainingMs(): Long =
    (store.loadAppLockLockedUntilMs() - clock()).coerceAtLeast(0L)

private fun BunchViewModel.recordAppLockPinFailure() {
    val attempts = store.loadAppLockFailedAttempts() + 1
    store.saveAppLockFailedAttempts(attempts)
    if (attempts >= 3) {
        val cooldownSeconds = minOf(5L * (1L shl (attempts - 3).coerceAtMost(6)), 300L)
        store.saveAppLockLockedUntilMs(clock() + cooldownSeconds * 1000L)
    }
}

internal fun BunchViewModel.triggerAppLockErrorImpl(message: String) {
    updateUiState {
        it.copy(
            appLockError = message,
            appLockErrorNonce = it.appLockErrorNonce + 1,
        )
    }
    }

internal fun BunchViewModel.submitAppLockPinImpl(pin: String) {
    if (pin.length != 4 || !pin.all { it.isDigit() }) {
        triggerAppLockErrorImpl("Enter 4 digits")
        return
    }
    val mode = _state.value.appLockMode ?: return
    val verifiesExistingPin = mode == AppLockMode.UNLOCK ||
        mode == AppLockMode.CHANGE_VERIFY ||
        mode == AppLockMode.DISABLE_VERIFY
    if (verifiesExistingPin) {
        val remainingMs = appLockCooldownRemainingMs()
        if (remainingMs > 0L) {
            val seconds = (remainingMs + 999L) / 1000L
            triggerAppLockErrorImpl("Too many attempts. Try again in $seconds s.")
            return
        }
    }
    val storedHash = store.loadAppLockPinHash()
    val pinMatches = verifiesExistingPin && store.verifyPin(pin, storedHash)

    fun onWrongPin() {
        recordAppLockPinFailure()
        val remainingMs = appLockCooldownRemainingMs()
        if (remainingMs > 0L) {
            val seconds = (remainingMs + 999L) / 1000L
            triggerAppLockErrorImpl("Incorrect PIN. Too many attempts; try again in $seconds s.")
        } else {
            triggerAppLockErrorImpl("Incorrect PIN. Try again.")
        }
    }

    when (mode) {
        AppLockMode.UNLOCK -> {
            if (storedHash == null || pinMatches) {
                store.clearAppLockFailures()
                backgroundedAtMs = 0L
                updateUiState { it.copy(appLockMode = null, appLockError = "") }
                drainPendingPushChat()
            } else {
                onWrongPin()
            }
        }
        AppLockMode.SETUP_CREATE -> {
            pendingLockPin = pin
            updateUiState { it.copy(appLockMode = AppLockMode.SETUP_CONFIRM, appLockError = "") }
        }
        AppLockMode.SETUP_CONFIRM -> {
            if (pin == pendingLockPin) {
                store.saveAppLockPinHash(hashAppLockPin(pin))
                store.saveAppLockEnabled(true)
                store.clearAppLockFailures()
                pendingLockPin = null
                updateUiState {
                    it.copy(appLockEnabled = true, appLockMode = null, appLockError = "")
                }
                showToast("App lock turned on")
            } else {
                pendingLockPin = null
                updateUiState {
                    it.copy(
                        appLockMode = AppLockMode.SETUP_CREATE,
                        appLockError = "PINs didn’t match. Try again.",
                        appLockErrorNonce = it.appLockErrorNonce + 1,
                    )
                }
            }
        }
        AppLockMode.CHANGE_VERIFY -> {
            if (storedHash != null && pinMatches) {
                store.clearAppLockFailures()
                updateUiState { it.copy(appLockMode = AppLockMode.CHANGE_CREATE, appLockError = "") }
            } else {
                onWrongPin()
            }
        }
        AppLockMode.CHANGE_CREATE -> {
            pendingLockPin = pin
            updateUiState { it.copy(appLockMode = AppLockMode.CHANGE_CONFIRM, appLockError = "") }
        }
        AppLockMode.CHANGE_CONFIRM -> {
            if (pin == pendingLockPin) {
                store.saveAppLockPinHash(hashAppLockPin(pin))
                store.clearAppLockFailures()
                pendingLockPin = null
                updateUiState { it.copy(appLockMode = null, appLockError = "") }
                showToast("PIN changed")
            } else {
                pendingLockPin = null
                updateUiState {
                    it.copy(
                        appLockMode = AppLockMode.CHANGE_CREATE,
                        appLockError = "PINs didn’t match. Try again.",
                        appLockErrorNonce = it.appLockErrorNonce + 1,
                    )
                }
            }
        }
        AppLockMode.DISABLE_VERIFY -> {
            if (storedHash == null || pinMatches) {
                store.saveAppLockEnabled(false)
                store.saveAppLockPinHash(null)
                store.clearAppLockFailures()
                pendingLockPin = null
                updateUiState {
                    it.copy(appLockEnabled = false, appLockMode = null, appLockError = "")
                }
                drainPendingPushChat()
                showToast("App lock turned off")
            } else {
                onWrongPin()
            }
        }
    }
    }

internal fun BunchViewModel.openAppLockTimeoutSheetImpl() {
    val options = listOf(0, 60, 300, 1800)
    openActionSheet(
        title = "Auto-lock",
        actions = options.map { sec ->
            SheetAction(
                label = appLockTimeoutLabel(sec) + if (sec == _state.value.appLockTimeoutSec) "  ✓" else "",
            ) {
                store.saveAppLockTimeoutSec(sec)
                updateUiState { it.copy(appLockTimeoutSec = sec) }
                showToast("Auto-lock: ${appLockTimeoutLabel(sec)}")
            }
        },
    )
    }

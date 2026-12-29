package com.example.ui

import com.example.workspace.WorkspaceCommand
import androidx.lifecycle.viewModelScope
import com.example.data.SheetAction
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
    _state.update { it.copy(appLockMode = mode, appLockError = "") }
    }

internal fun BunchViewModel.dismissAppLockFlowImpl() {
    val current = _state.value.appLockMode
    if (current == AppLockMode.UNLOCK) return
    pendingLockPin = null
    _state.update { it.copy(appLockMode = null, appLockError = "") }
    }

internal fun BunchViewModel.clearAppLockErrorImpl() {
    _state.update { it.copy(appLockError = "") }
    }

internal fun BunchViewModel.lockAppNowImpl() {
    if (!_state.value.appLockEnabled || store.loadAppLockPinHash() == null) return
    _state.update { it.copy(appLockMode = AppLockMode.UNLOCK, appLockError = "") }
    }

internal fun BunchViewModel.onAppStoppedImpl() {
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
        _state.update { it.copy(appLockMode = AppLockMode.UNLOCK, appLockError = "") }
    }
    refreshNetworkUsage()
    scheduleRemoteRefresh()
    }

internal fun BunchViewModel.hashAppLockPinImpl(pin: String): String = store.sha256("bunch_applock_v1|$pin")

internal fun BunchViewModel.triggerAppLockErrorImpl(message: String) {
    _state.update {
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
    val storedHash = store.loadAppLockPinHash()
    val inputHash = hashAppLockPin(pin)

    when (mode) {
        AppLockMode.UNLOCK -> {
            if (storedHash == null || inputHash == storedHash) {
                backgroundedAtMs = 0L
                _state.update { it.copy(appLockMode = null, appLockError = "") }
            } else {
                triggerAppLockErrorImpl("Incorrect PIN. Try again.")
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
                    it.copy(appLockEnabled = true, appLockMode = null, appLockError = "")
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
                triggerAppLockErrorImpl("Incorrect PIN. Try again.")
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
                    it.copy(appLockEnabled = false, appLockMode = null, appLockError = "")
                }
                showToast("App lock turned off")
            } else {
                triggerAppLockErrorImpl("Incorrect PIN. Try again.")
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
                _state.update { it.copy(appLockTimeoutSec = sec) }
                showToast("Auto-lock: ${appLockTimeoutLabel(sec)}")
            }
        },
    )
    }

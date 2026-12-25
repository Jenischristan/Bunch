package com.example

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ChatItem
import com.example.ui.BunchUiState
import com.example.ui.BunchViewModel
import com.example.ui.NewChatRoute
import com.example.ui.components.BunchBottomSheetOverlay
import com.example.ui.components.BunchTabsBar
import com.example.ui.components.BunchToast
import com.example.ui.components.CircularRevealSnapshotOverlay
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.MainShellScreen
import com.example.ui.screens.NewChatOverlayScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsSubScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.BunchLagoonTheme
import com.example.ui.theme.BunchTheme

private val SlideEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.auto(
                Color.Transparent.toArgb(),
                Color.Transparent.toArgb(),
            ),
        )
        setContent {
            val vm: BunchViewModel = viewModel()
            val state by vm.state.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = state.darkOverride ?: systemDark

            val view = LocalView.current
            var revealSnapshot by remember { mutableStateOf<Bitmap?>(null) }
            var revealOrigin by remember { mutableStateOf(Offset.Zero) }
            var isCopying by remember { mutableStateOf(false) }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, vm) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> vm.onAppStopped()
                        Lifecycle.Event.ON_START -> vm.onAppStarted()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val onLightHeader = !state.showSplash && !state.showOnboarding && state.appLockMode == null
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                // Dark Lagoon headers always use white status bar icons; splash/onboarding/app-lock match theme bg
                controller.isAppearanceLightStatusBars = if (onLightHeader) false else !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }

            BunchLagoonTheme(
                darkTheme = isDark,
                colorSchemeName = state.settings.colorScheme,
            ) {
                BunchAppRoot(
                    state = state,
                    vm = vm,
                    onToggleThemeWithReveal = { origin ->
                        if (isCopying) return@BunchAppRoot
                        val targetDark = isDark
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && view.width > 0 && view.height > 0) {
                            val loc = IntArray(2)
                            view.getLocationInWindow(loc)
                            val rect = Rect(loc[0], loc[1], loc[0] + view.width, loc[1] + view.height)
                            val bmp = try {
                                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                            } catch (_: Throwable) {
                                null
                            }
                            if (bmp != null) {
                                isCopying = true
                                try {
                                    PixelCopy.request(
                                        window,
                                        rect,
                                        bmp,
                                        { result ->
                                            isCopying = false
                                            if (result == PixelCopy.SUCCESS) {
                                                revealOrigin = origin
                                                revealSnapshot = bmp
                                            }
                                            vm.toggleDarkTheme(targetDark)
                                        },
                                        Handler(Looper.getMainLooper()),
                                    )
                                } catch (_: Throwable) {
                                    isCopying = false
                                    vm.toggleDarkTheme(targetDark)
                                }
                            } else {
                                vm.toggleDarkTheme(targetDark)
                            }
                        } else {
                            vm.toggleDarkTheme(targetDark)
                        }
                    },
                    revealSnapshot = revealSnapshot,
                    revealOrigin = revealOrigin,
                    onRevealFinished = {
                        revealSnapshot = null
                    },
                )
            }
        }
    }
}

@Composable
private fun BunchAppRoot(
    state: BunchUiState,
    vm: BunchViewModel,
    onToggleThemeWithReveal: (Offset) -> Unit,
    revealSnapshot: Bitmap?,
    revealOrigin: Offset,
    onRevealFinished: () -> Unit,
) {
    val colors = BunchTheme.colors
    val activeChat = state.activeChat
    val profileChat = state.profileChat
    val ownProfileOpen = state.profileOpen && state.profileChatId == null
    val otherProfileOpen = state.profileOpen && profileChat != null
    val currentSettingsKey = state.settingsPath.lastOrNull()
    val newChatRoute = state.newChatRoute

    // Retain last non-null instances so exit slide animations render real content cleanly
    var lastActiveChat by remember { mutableStateOf<ChatItem?>(null) }
    if (activeChat != null) lastActiveChat = activeChat

    var lastOtherProfileChat by remember { mutableStateOf<ChatItem?>(null) }
    if (profileChat != null) lastOtherProfileChat = profileChat

    var lastSettingsKey by remember { mutableStateOf<String?>(null) }
    if (currentSettingsKey != null) lastSettingsKey = currentSettingsKey

    var lastNewChatRoute by remember { mutableStateOf<NewChatRoute?>(null) }
    if (newChatRoute != null) lastNewChatRoute = newChatRoute

    val showTabsBar = !state.showSplash &&
        !state.showOnboarding &&
        activeChat == null &&
        !otherProfileOpen &&
        currentSettingsKey == null &&
        newChatRoute == null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        // Layer 0: Main shell (Chats / Groups / Favourites / Settings) — deferred until splash completes
        if (!state.showSplash) {
            MainShellScreen(
                state = state,
                vm = vm,
                onToggleThemeWithReveal = onToggleThemeWithReveal,
            )
        }

        // Layer 1: Own profile sits beneath the floating tabs bar
        AnimatedVisibility(
            visible = ownProfileOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160)),
        ) {
            ProfileScreen(
                chat = null,
                state = state,
                vm = vm,
            )
        }

        // Layer 2: Floating pill bottom tabs bar
        AnimatedVisibility(
            visible = showTabsBar,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            BunchTabsBar(
                currentTab = state.currentTab,
                meName = state.meName,
                mePhoto = state.mePhoto,
                onSelect = vm::selectTab,
            )
        }

        // Layer 5: Chat thread screen
        AnimatedVisibility(
            visible = activeChat != null,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(250, easing = SlideEase),
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(280, easing = SlideEase),
            ),
        ) {
            val chat = activeChat ?: lastActiveChat
            if (chat != null) {
                ChatScreen(
                    chat = chat,
                    state = state,
                    vm = vm,
                )
            }
        }

        // Layer 6a: Contact / Group profile screen
        AnimatedVisibility(
            visible = otherProfileOpen,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(250, easing = SlideEase),
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(280, easing = SlideEase),
            ),
        ) {
            val chat = profileChat ?: lastOtherProfileChat
            if (chat != null) {
                ProfileScreen(
                    chat = chat,
                    state = state,
                    vm = vm,
                )
            }
        }

        // Layer 6b: Settings sub-screens
        AnimatedVisibility(
            visible = currentSettingsKey != null,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(250, easing = SlideEase),
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(280, easing = SlideEase),
            ),
        ) {
            val key = currentSettingsKey ?: lastSettingsKey
            if (key != null) {
                AnimatedContent(
                    targetState = key,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(150))
                    },
                    label = "settings_sub_key",
                ) { targetKey ->
                    SettingsSubScreen(
                        screenKey = targetKey,
                        state = state,
                        vm = vm,
                    )
                }
            }
        }

        // Layer 6c: New chat / contact / group / forward / edit overlay
        AnimatedVisibility(
            visible = newChatRoute != null,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(250, easing = SlideEase),
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(280, easing = SlideEase),
            ),
        ) {
            val route = newChatRoute ?: lastNewChatRoute
            if (route != null) {
                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(150))
                    },
                    label = "new_chat_route",
                ) { targetRoute ->
                    NewChatOverlayScreen(
                        route = targetRoute,
                        state = state,
                        vm = vm,
                    )
                }
            }
        }

        // Layer 7: Toast banner
        BunchToast(
            message = state.toastMessage,
            bottomPadding = if (activeChat != null) 90.dp else 86.dp,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // Layer 50: Onboarding & Splash overlays
        AnimatedVisibility(
            visible = state.showOnboarding,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(280)),
        ) {
            OnboardingScreen(
                state = state,
                vm = vm,
            )
        }

        AnimatedVisibility(
            visible = state.showSplash,
            enter = EnterTransition.None,
            exit = fadeOut(tween(240)),
        ) {
            SplashScreen(
                onSkip = vm::finishSplash,
            )
        }

        // Topmost modal bottom sheet
        BunchBottomSheetOverlay(
            dialog = state.dialog,
            onDismiss = vm::dismissDialog,
            onErrorToast = vm::showToast,
        )

        // App Lock PIN overlay (unlock / setup / change / disable)
        var lastAppLockMode by remember { mutableStateOf(state.appLockMode) }
        if (state.appLockMode != null) lastAppLockMode = state.appLockMode
        AnimatedVisibility(
            visible = state.appLockMode != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
        ) {
            val activeMode = state.appLockMode ?: lastAppLockMode
            if (activeMode != null) {
                AppLockScreen(
                    mode = activeMode,
                    errorMessage = state.appLockError,
                    errorNonce = state.appLockErrorNonce,
                    onSubmitPin = vm::submitAppLockPin,
                    onCancel = vm::dismissAppLockFlow,
                    onClearError = vm::clearAppLockError,
                )
            }
        }

        // Theme circular reveal snapshot overlay
        CircularRevealSnapshotOverlay(
            snapshot = revealSnapshot,
            origin = revealOrigin,
            onFinished = onRevealFinished,
        )
    }
}

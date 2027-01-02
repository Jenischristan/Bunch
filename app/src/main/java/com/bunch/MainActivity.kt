package com.bunch

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.createBitmap
import androidx.core.view.WindowCompat
import coil.Coil
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.bunch.data.BunchLocalStore
import com.bunch.push.PUSH_CHAT_ID_EXTRA
import com.bunch.push.PushNotifierHolder
import com.bunch.push.PushPermissionState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bunch.ui.BunchViewModel
import com.bunch.ui.theme.BunchLagoonTheme
import com.bunch.ui.theme.LocalUiScale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue



internal val SlideEase = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

internal class InsetsAppearance {
    var lightStatus: Boolean? = null
    var lightNav: Boolean? = null
}

class MainActivity : ComponentActivity() {
    private var pendingPushChatId by mutableStateOf<String?>(null)

    private fun readPushChatId(intent: Intent?): String? =
        intent?.getStringExtra(PUSH_CHAT_ID_EXTRA)
            ?: intent?.data?.takeIf { it.scheme == "bunch" }?.getQueryParameter(PUSH_CHAT_ID_EXTRA)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingPushChatId = readPushChatId(intent)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { PushPermissionState.refresh(this) }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PushPermissionState.granted
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingPushChatId = readPushChatId(intent)
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .components {
                    add(GifDecoder.Factory())
                    // ImageDecoderDecoder uses ImageDecoder (API 28+); minSdk is 24.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        add(ImageDecoderDecoder.Factory())
                    }
                }
                .memoryCache {
                    MemoryCache.Builder(this)
                        .maxSizePercent(0.20)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(cacheDir.resolve("image_cache"))
                        .maxSizeBytes(64L * 1024L * 1024L)
                        .build()
                }
                // Supabase Storage serves public avatars with "cache-control: no-cache", so
                // Coil's conditional revalidation gets a 304 with an empty body and renders a
                // blank avatar. Rely on Coil's own memory/disk cache instead of HTTP revalidation.
                .respectCacheHeaders(false)
                .build(),
        )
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

            val localContext = LocalView.current.context
            val localStore = remember { BunchLocalStore(localContext) }
            LaunchedEffect(Unit) {
                PushNotifierHolder.get(localContext).ensureChannel()
                PushPermissionState.refresh(localContext)
            }
            LaunchedEffect(pendingPushChatId, state.showSplash, state.showOnboarding, state.appLockMode) {
                val chatId = pendingPushChatId
                if (chatId != null && !state.showSplash && !state.showOnboarding && state.appLockMode == null) {
                    pendingPushChatId = null
                    vm.openChatFromNotification(chatId)
                }
            }
            LaunchedEffect(state.showSplash, state.showOnboarding) {
                if (!state.showSplash && !state.showOnboarding && !localStore.loadNotificationPromptShown()) {
                    localStore.saveNotificationPromptShown()
                    requestNotificationPermission()
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, vm) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> {
                            vm.onAppStopped()
                            // Swapping aliases in the foreground can close the app on some phones.
                            if (!isChangingConfigurations) {
                                AppIcons.sync(localContext, localStore.loadAppIcon(), localStore.loadColorScheme())
                            }
                        }
                        Lifecycle.Event.ON_START -> {
                            PushPermissionState.refresh(localContext)
                            vm.onAppStarted()
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val onLightHeader = !state.showSplash && !state.showOnboarding && state.appLockMode == null
            val insetsAppearance = remember { InsetsAppearance() }
            SideEffect {
                // Prevent Recents/screenshots from exposing chat content whenever
                // App Lock is enabled or the unlock screen is showing.
                val secure = state.appLockEnabled || state.appLockMode != null
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                // Compose 1.11 has unkeyed SideEffect only; a plain (non-snapshot)
                // holder avoids redundant insets-controller work on recomposition.
                val lightStatus = !onLightHeader && !isDark
                val lightNav = !isDark
                if (insetsAppearance.lightStatus != lightStatus || insetsAppearance.lightNav != lightNav) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    // Dark Lagoon headers always use white status bar icons; splash/onboarding/app-lock match theme bg
                    controller.isAppearanceLightStatusBars = lightStatus
                    controller.isAppearanceLightNavigationBars = lightNav
                    insetsAppearance.lightStatus = lightStatus
                    insetsAppearance.lightNav = lightNav
                }
            }

            BoxWithConstraints {
                val uiScale = (maxWidth.value / 400f).coerceIn(0.84f, 1f)
                CompositionLocalProvider(LocalUiScale provides uiScale) {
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
                                createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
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
                    onRequestNotificationPermission = ::requestNotificationPermission,
                )
                    }
                }
            }
        }
    }
}

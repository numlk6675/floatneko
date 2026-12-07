package com.floatneko.mobile

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.StyleRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.floatneko.mobile.data.AppTheme
import com.floatneko.mobile.data.ChatViewModel
import com.floatneko.mobile.data.PreferencesStore
import com.floatneko.mobile.data.WorkbenchTab
import com.floatneko.mobile.service.NotificationHelper
import com.floatneko.mobile.ui.ChatScreen
import com.floatneko.mobile.ui.components.LaunchSplashOverlay
import com.floatneko.mobile.ui.components.SplashHandoff
import com.floatneko.mobile.ui.theme.AppMobileTheme
import okio.Path.Companion.toOkioPath
import kotlin.math.min

class MainActivity : ComponentActivity() {
    companion object {
        // Matches the circular avatar diameter ratio inside res/drawable-nodpi/splash_logo_circle.png
        private const val SPLASH_CIRCLE_CONTENT_RATIO = 0.47f
    }

    private val viewModel: ChatViewModel by viewModels()

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val app = application as AppApplication
        if (granted) {
            app.syncKeepAliveService()
        }
    }

    private var splashHandoff by mutableStateOf(
        SplashHandoff(started = Build.VERSION.SDK_INT < Build.VERSION_CODES.S),
    )

    @StyleRes
    private fun splashThemeRes(theme: AppTheme): Int = when (theme) {
        AppTheme.DUSK -> R.style.Theme_FloatNeko_Splash_Dusk
        AppTheme.TELEGRAM -> R.style.Theme_FloatNeko_Splash_Telegram
        AppTheme.DAY -> R.style.Theme_FloatNeko_Splash_Day
    }

    private fun themeCanvasColorInt(theme: AppTheme): Int = when (theme) {
        AppTheme.DUSK -> Color.parseColor("#110E1D")
        AppTheme.TELEGRAM -> Color.parseColor("#0E1621")
        AppTheme.DAY -> Color.parseColor("#D8E2EE")
    }

    private fun applySystemThemeChrome(theme: AppTheme) {
        window.setBackgroundDrawable(ColorDrawable(themeCanvasColorInt(theme)))
        val barStyle = if (theme.isLight) {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        } else {
            SystemBarStyle.dark(Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                splashScreen.setSplashScreenTheme(splashThemeRes(theme))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val savedTheme = PreferencesStore(this).loadTheme()
        setTheme(splashThemeRes(savedTheme))
        super.onCreate(savedInstanceState)

        val launchedFromNotification = !intent?.getStringExtra("chatId").isNullOrBlank() ||
            intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_DEST) == NotificationHelper.DEST_WORKBENCH
        if (launchedFromNotification) {
            splashHandoff = SplashHandoff(started = true)
        }

        applySystemThemeChrome(savedTheme)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashView ->
                if (launchedFromNotification) {
                    splashView.remove()
                    return@setOnExitAnimationListener
                }
                val iconView = splashView.iconView
                var anchorCx: Float? = null
                var anchorCy: Float? = null
                var anchorDiameter: Float? = null
                if (iconView != null && iconView.width > 0 && iconView.height > 0) {
                    val loc = IntArray(2)
                    iconView.getLocationInWindow(loc)
                    val cx = loc[0] + iconView.width * 0.5f
                    val cy = loc[1] + iconView.height * 0.5f
                    val rawDiameter = min(iconView.width, iconView.height) * SPLASH_CIRCLE_CONTENT_RATIO
                    if (cx > 0f && cy > 0f && rawDiameter > 0f) {
                        anchorCx = cx
                        anchorCy = cy
                        anchorDiameter = rawDiameter
                    }
                }
                splashHandoff = SplashHandoff(
                    started = true,
                    anchorCxPx = anchorCx,
                    anchorCyPx = anchorCy,
                    anchorDiameterPx = anchorDiameter,
                )
                // Lift OS splash immediately once Compose first frame is ready so choreography starts with zero stall
                splashView.remove()
            }
        }

        val app = application as AppApplication
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            app.prefs.loadNotificationsEnabled() &&
            !app.notifications.hasNotificationPermission()
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        handleIncomingIntent(intent)

        setContent {
            setSingletonImageLoaderFactory { context ->
                ImageLoader.Builder(context)
                    .components {
                        add(OkHttpNetworkFetcherFactory(callFactory = { viewModel.gateway.httpClient }))
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            add(AnimatedImageDecoder.Factory())
                        } else {
                            add(GifDecoder.Factory())
                        }
                    }
                    .memoryCache {
                        MemoryCache.Builder()
                            .maxSizePercent(context, 0.25)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(context.cacheDir.resolve("coil_cache").toOkioPath())
                            .maxSizeBytes(128L * 1024 * 1024)
                            .build()
                    }
                    .build()
            }

            // Only observe theme here so chat streaming/input never recomposes the root theme host
            val theme by viewModel.theme.collectAsState()
            LaunchedEffect(theme) {
                applySystemThemeChrome(theme)
            }

            AppMobileTheme(theme = theme) {
                var showSplash by rememberSaveable { mutableStateOf(!launchedFromNotification) }
                var mountChatContent by rememberSaveable { mutableStateOf(launchedFromNotification) }
                val startupReady by viewModel.startupReady.collectAsState()

                Box(modifier = Modifier.fillMaxSize()) {
                    // Defer mounting heavy ChatScreen until the opening spring + twin-tube choreography settles,
                    // keeping the UI thread 100% dedicated to silky 120Hz splash frames with zero mid-animation freeze!
                    if (mountChatContent) {
                        ChatScreen(viewModel = viewModel)
                    }

                    if (showSplash) {
                        LaunchSplashOverlay(
                            logoRes = R.drawable.app_avatar,
                            title = "FloatNeko",
                            subtitle = "ANTIGRAVITY COMPANION",
                            isReady = startupReady,
                            handoff = splashHandoff,
                            onRevealUnderlying = { mountChatContent = true },
                            onFinished = {
                                mountChatContent = true
                                showSplash = false
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as AppApplication).setForeground(true)
        val state = viewModel.uiState.value
        if (state.showWorkbench && state.workbenchTab == WorkbenchTab.NOTICES) {
            viewModel.markAllDesktopEventsRead()
        }
    }

    override fun onStop() {
        (application as AppApplication).setForeground(false)
        viewModel.dismissDesktopBanner()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_DEST) == NotificationHelper.DEST_WORKBENCH) {
            viewModel.openWorkbench(true, WorkbenchTab.NOTICES)
        }
        val chatId = intent?.getStringExtra("chatId")
        if (!chatId.isNullOrBlank()) {
            viewModel.selectChat(chatId)
        }
    }
}

package com.ismeetxd.turbo

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import com.ismeetxd.turbo.App.Companion.context
import com.ismeetxd.turbo.ui.common.LocalDarkTheme
import com.ismeetxd.turbo.ui.common.SettingsProvider
import com.ismeetxd.turbo.ui.component.IncogniScreenShineOverlay
import com.ismeetxd.turbo.ui.component.IncogniSplashOverlay
import com.ismeetxd.turbo.ui.page.AppEntry
import com.ismeetxd.turbo.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.ismeetxd.turbo.ui.page.torrent.TorrentViewModel
import com.ismeetxd.turbo.ui.theme.TurboTheme
import com.ismeetxd.turbo.util.PreferenceUtil
import com.ismeetxd.turbo.util.matchUrlFromSharedText
import com.ismeetxd.turbo.util.setLanguage
import kotlinx.coroutines.runBlocking
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.compose.KoinContext

class MainActivity : AppCompatActivity() {
    private val dialogViewModel: DownloadDialogViewModel by viewModel()
    private val torrentViewModel: TorrentViewModel by viewModel()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashView -> splashView.remove() }
        }

        if (Build.VERSION.SDK_INT < 33) {
            runBlocking { setLanguage(PreferenceUtil.getLocaleFromPreference()) }
        }
        enableEdgeToEdge()

        context = this.baseContext
        if (intent?.action == Intent.ACTION_VIEW || intent?.action == Intent.ACTION_SEND) {
            handleIncomingIntent(intent)
        }
        setContent {
            KoinContext {
                val windowSizeClass = calculateWindowSizeClass(this)
                SettingsProvider(windowWidthSizeClass = windowSizeClass.widthSizeClass) {
                    TurboTheme(
                        darkTheme = LocalDarkTheme.current.isDarkTheme(),
                        isHighContrastModeEnabled = LocalDarkTheme.current.isHighContrastModeEnabled,
                    ) {
                        var showSplash by remember { mutableStateOf(true) }
                        var showScreenShine by remember { mutableStateOf(false) }
                        var isContentReady by remember { mutableStateOf(false) }

                        LaunchedEffect(Unit) {
                            delay(270)
                            isContentReady = true
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            if (isContentReady) {
                                AppEntry(
                                    dialogViewModel = dialogViewModel,
                                    torrentViewModel = torrentViewModel,
                                )
                            }
                            if (showScreenShine) {
                                IncogniScreenShineOverlay(
                                    onFinished = { showScreenShine = false }
                                )
                            }
                            if (showSplash) {
                                IncogniSplashOverlay(
                                    onFinished = {
                                        showSplash = false
                                        showScreenShine = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val dataUri = intent.data
        val dataStr = intent.dataString
        if (intent.action == Intent.ACTION_VIEW) {
            if (dataStr?.startsWith("magnet:", ignoreCase = true) == true) {
                torrentViewModel.setPendingMagnet(dataStr)
                return
            }
            if (dataUri != null &&
                (intent.type == "application/x-bittorrent" ||
                    dataStr?.endsWith(".torrent", ignoreCase = true) == true)
            ) {
                torrentViewModel.setPendingTorrentUri(dataUri)
                return
            }
        }
        val url = intent.getSharedURL()
        if (url != null) {
            if (url.startsWith("magnet:", ignoreCase = true)) {
                torrentViewModel.setPendingMagnet(url)
            } else {
                dialogViewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(listOf(url)))
            }
        }
    }

    private fun Intent.getSharedURL(): String? {
        val intent = this

        return when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.dataString
            }

            Intent.ACTION_SEND -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedContent ->
                    intent.removeExtra(Intent.EXTRA_TEXT)
                    matchUrlFromSharedText(sharedContent).also { matchedUrl ->
                        if (sharedUrlCached != matchedUrl) {
                            sharedUrlCached = matchedUrl
                        }
                    }
                }
            }

            else -> {
                null
            }
        }
    }

    companion object {
        private const val TAG = "MainActivity"
        private var sharedUrlCached = ""
    }
}

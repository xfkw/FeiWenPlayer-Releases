package com.lumen.player

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.lumen.player.player.GlobalIslandBridge
import com.lumen.player.player.GlobalIslandService
import com.lumen.player.ui.LumenRootScreen
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var hasStoragePermission by mutableStateOf(false)
    private var isInPipMode by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        hasStoragePermission = checkMediaPermissions()
        if (hasStoragePermission) {
            lifecycleScope.launch {
                (application as LumenApp).container.mediaRepository.refreshLibrary()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        hasStoragePermission = checkMediaPermissions()
        val appContainer = (application as LumenApp).container

        if (hasStoragePermission) {
            lifecycleScope.launch {
                appContainer.mediaRepository.refreshLibrary()
            }
        } else {
            requestMediaPermissions()
        }

        lifecycleScope.launch {
            val prefs = appContainer.preferencesStore.preferences.first()
            syncGlobalIslandService(prefs.enableGlobalIsland)
        }

        lifecycleScope.launch {
            appContainer.preferencesStore.preferences
                .map { it.hideStatusBar }
                .distinctUntilChanged()
                .collect { hide ->
                    applyStatusBarVisibility(hide)
                }
        }

        setContent {
            LumenRootScreen(
                container = appContainer,
                hasStoragePermission = hasStoragePermission,
                isInPipMode = isInPipMode,
                onRequestPermissions = { requestMediaPermissions() },
                onEnterPip = { enterVideoPipMode() },
                onGlobalIslandSettingChanged = { enabled -> syncGlobalIslandService(enabled) }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        GlobalIslandBridge.isAppForeground = true
    }

    override fun onStop() {
        super.onStop()
        GlobalIslandBridge.isAppForeground = false
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val state = (application as LumenApp).container.playerController.uiState.value
        if (state.isVideoScreenVisible && !state.isBackgroundVideoAudioMode) {
            enterVideoPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    private fun enterVideoPipMode() {
        val state = (application as LumenApp).container.playerController.uiState.value
        val item = state.currentItem ?: return
        val w = item.width.takeIf { it > 0 } ?: 16
        val h = item.height.takeIf { it > 0 } ?: 9
        val ratio = Rational(w, h).let { r ->
            val f = r.toFloat()
            when {
                f > 2.3f -> Rational(23, 10)
                f < 0.45f -> Rational(1, 2)
                else -> r
            }
        }
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .build()
        runCatching { enterPictureInPictureMode(params) }
    }

    private fun checkMediaPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestMediaPermissions() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    private fun applyStatusBarVisibility(hide: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hide) {
            controller.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    private fun syncGlobalIslandService(enabled: Boolean) {
        val intent = Intent(this, GlobalIslandService::class.java)
        if (enabled && Settings.canDrawOverlays(this)) {
            startService(intent)
        } else {
            stopService(intent)
        }
    }
}

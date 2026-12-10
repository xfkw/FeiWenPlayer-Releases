package com.lumen.player

import android.Manifest
import com.lumen.player.ui.i18n.t
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.lumen.player.security.AppIntegrityGuard
import com.lumen.player.ui.LumenRootScreen
import com.lumen.player.ui.theme.tokensForStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var hasStoragePermission by mutableStateOf(false)
    private var isInPipMode by mutableStateOf(false)

    private var carSteerChannelKeysEnabled: Boolean = false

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
        volumeControlStream = AudioManager.STREAM_MUSIC
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        // 强制内容延伸到系统栏与挖孔区域，确保所有界面（含播放页）真正全屏，
        // 兼容 MIUI/小米等对 WindowInsetsController 隐藏行为不一致的机型。
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.attributes.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        val integrity = AppIntegrityGuard.verify(this)
        if (!integrity.ok) {
            setContent {
                TamperBlockedScreen(
                    reason = integrity.reason,
                    onOpenOfficialRelease = {
                        runCatching {
                            startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/xfkw/FeiWenPlayer-Releases/releases")
                                )
                            )
                        }
                    },
                    onExit = { finishAffinity() }
                )
            }
            return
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

        // 状态栏显隐由界面层动态控制：常规页显示系统状态栏（信号/时间），
        // 播放页/视频页进入全屏沉浸时隐藏。这里只保留入口，初始按偏好设置一次。
        lifecycleScope.launch {
            applyStatusBarVisibility(appContainer.preferencesStore.preferences.first().hideStatusBar)
        }

        // 主题变化时同步系统栏图标明暗：浅色主题用深色图标，深色主题用浅色图标
        lifecycleScope.launch {
            appContainer.preferencesStore.preferences
                .map { tokensForStyle(it.themeStyle).isLight }
                .distinctUntilChanged()
                .collect { light -> applySystemBarAppearance(light) }
        }

        lifecycleScope.launch {
            appContainer.preferencesStore.preferences
                .map { it.carSteerChannelKeys }
                .distinctUntilChanged()
                .collect { enabled ->
                    carSteerChannelKeysEnabled = enabled
                }
        }

        setContent {
            LumenRootScreen(
                container = appContainer,
                hasStoragePermission = hasStoragePermission,
                isInPipMode = isInPipMode,
                onRequestPermissions = { requestMediaPermissions() },
                onEnterPip = { enterVideoPipMode() },
                onSetStatusBarHidden = { hidden -> applyStatusBarVisibility(hidden) }
            )
        }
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
        val partialMediaGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ==
            PackageManager.PERMISSION_GRANTED
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                partialMediaGranted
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

    private fun applySystemBarAppearance(isLight: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLight
        controller.isAppearanceLightNavigationBars = isLight
    }

    private fun applyStatusBarVisibility(hide: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hide) {
            // 全屏沉浸：同时隐藏状态栏与导航栏，内容延伸至挖孔/屏幕边缘
            controller.hide(WindowInsetsCompat.Type.statusBars())
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
            controller.show(WindowInsetsCompat.Type.navigationBars())
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val pc = (application as LumenApp).container.playerController
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                pc.seekToNext()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_MEDIA_REWIND -> {
                pc.skipToPreviousItem()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                pc.togglePlayPause()
                return true
            }
            KeyEvent.KEYCODE_CHANNEL_UP,
            KeyEvent.KEYCODE_PAGE_UP -> if (carSteerChannelKeysEnabled) {
                pc.seekToNext()
                return true
            }
            KeyEvent.KEYCODE_CHANNEL_DOWN,
            KeyEvent.KEYCODE_PAGE_DOWN -> if (carSteerChannelKeysEnabled) {
                pc.skipToPreviousItem()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

}

@Composable
private fun TamperBlockedScreen(
    reason: String,
    onOpenOfficialRelease: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C12))
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = Color(0xFFFF6B6B),
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = t("安装包签名校验异常"),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = t("检测到当前 飞文 (FeiWen) 安装包可能已被第三方二次打包或篡改（%s），已自动停止加载本地媒体与网络服务。", reason),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 13.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )
            Text(
                text = "正版发布地址：https://github.com/xfkw/FeiWenPlayer-Releases/releases",
                color = Color(0xFFFFB74D),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onOpenOfficialRelease,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9F43)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("前往官方 GitHub 下载正版", color = Color(0xFF11131A), fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onExit,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("退出应用", color = Color.White.copy(alpha = 0.8f))
            }
        }
    }
}

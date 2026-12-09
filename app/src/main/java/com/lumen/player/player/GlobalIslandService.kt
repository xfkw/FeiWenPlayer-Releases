package com.lumen.player.player

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import coil.load
import coil.transform.RoundedCornersTransformation
import com.lumen.player.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class GlobalIslandSnapshot(
    val title: String? = null,
    val artist: String? = null,
    val artworkUri: String? = null,
    val isPlaying: Boolean = false,
    val isVideo: Boolean = false,
    val activeLyric: String? = null
)

object GlobalIslandBridge {
    private val _snapshot = MutableStateFlow(GlobalIslandSnapshot())
    val snapshot: StateFlow<GlobalIslandSnapshot> = _snapshot.asStateFlow()

    private val _isAppForeground = MutableStateFlow(true)
    val isAppForeground: StateFlow<Boolean> = _isAppForeground.asStateFlow()

    var onSkipNext: (() -> Unit)? = null
    var onSkipPrev: (() -> Unit)? = null

    fun update(snapshot: GlobalIslandSnapshot) {
        _snapshot.value = snapshot
    }

    fun setAppForeground(foreground: Boolean) {
        _isAppForeground.value = foreground
    }
}

/**
 * 可选的应用外全局顶部灵动胶囊服务（需用户手动授予悬浮窗权限并在设置中开启）。
 * 当应用退到后台且正在播放时，在顶部居中挖孔位置渲染紧凑纯黑高光胶囊，支持点击回到播放器与左右滑切歌。
 */
class GlobalIslandService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var coverView: ImageView? = null
    private var labelView: TextView? = null
    private var dotView: View? = null
    private var collectJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        buildOverlayView()
        observeSnapshot()
    }

    private fun buildOverlayView() {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#EE08090D"))
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
        }

        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        pill.addView(cover, LinearLayout.LayoutParams(dp(20), dp(20)).apply {
            marginEnd = dp(8)
        })

        val label = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 11.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.MARQUEE
            isSelected = true
            maxWidth = dp(126)
        }
        pill.addView(label, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            marginEnd = dp(8)
        })

        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FA243C"))
            }
        }
        pill.addView(dot, LinearLayout.LayoutParams(dp(7), dp(7)))

        var startX = 0f
        pill.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = event.rawX - startX
                    when {
                        dx > dp(36) -> GlobalIslandBridge.onSkipPrev?.invoke()
                        dx < -dp(36) -> GlobalIslandBridge.onSkipNext?.invoke()
                        else -> openApp()
                    }
                    true
                }
                else -> false
            }
        }

        val safeOffsetY = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val metrics = windowManager?.currentWindowMetrics
                val centerX = (metrics?.bounds?.width() ?: 0) / 2
                val cutoutRects = metrics?.windowInsets?.displayCutout?.boundingRects.orEmpty()
                val centerTopCutout = cutoutRects.firstOrNull { rect ->
                    rect.top <= 40 && centerX > 0 && rect.left < centerX && rect.right > centerX
                }
                if (centerTopCutout != null) centerTopCutout.bottom + dp(4) else dp(8)
            }.getOrDefault(dp(8))
        } else {
            dp(8)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = safeOffsetY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }

        rootView = pill
        coverView = cover
        labelView = label
        dotView = dot
        windowManager?.addView(pill, params)
    }

    private fun observeSnapshot() {
        collectJob = scope.launch {
            combine(
                GlobalIslandBridge.snapshot,
                GlobalIslandBridge.isAppForeground
            ) { snap, foreground -> snap to foreground }
                .collect { (snap, foreground) ->
                    val view = rootView ?: return@collect
                    val shouldShow = !foreground && snap.title != null && snap.isPlaying
                    view.visibility = if (shouldShow) View.VISIBLE else View.GONE
                    if (shouldShow) {
                        val prefix = if (snap.isVideo) "🎬 " else "🎵 "
                        val textBody = snap.activeLyric?.takeIf { it.isNotBlank() } ?: snap.title.orEmpty()
                        labelView?.text = prefix + textBody
                        coverView?.load(snap.artworkUri) {
                            crossfade(true)
                            transformations(RoundedCornersTransformation(10f))
                        }
                    }
                }
        }
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sent = runCatching {
            PendingIntent.getActivity(
                this,
                101,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ).send()
        }.isSuccess
        if (!sent) {
            runCatching { startActivity(intent) }
        }
    }

    override fun onDestroy() {
        collectJob?.cancel()
        scope.cancel()
        rootView?.let { runCatching { windowManager?.removeView(it) } }
        super.onDestroy()
    }
}

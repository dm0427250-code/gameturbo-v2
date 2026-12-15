package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.R
import java.io.File
import kotlin.math.abs

/**
 * Crash-proof manager for up to 3 simultaneous gaming-blue-bordered floating mini-windows
 * over running games. Opens safely with zero eager WebView/Service crashes, supports live
 * message replies + quick notes + OS Freeform pop-up launch + lazy guarded Mini-Web view.
 */
class FloatingMiniWindowManager(
    private val context: Context,
    private val windowManager: WindowManager,
    private val onRequestOsFreeform: (String) -> Unit,
    private val onStatusAlert: (String, String) -> Unit
) {

    companion object {
        const val MAX_FLOATING_WINDOWS = 3
        private const val BLUE_NEON = "#00B0FF"
        private const val CYAN_NEON = "#00E5FF"
        private const val CARD_BG = "#EE09121F"
        private const val HEADER_BG = "#F20E1B30"
    }

    private enum class WindowTab {
        APP_HUB,
        MINI_WEB
    }

    private data class FloatingWindowSession(
        val packageName: String,
        val appLabel: String,
        val icon: Drawable?,
        var rootView: LinearLayout? = null,
        var params: WindowManager.LayoutParams? = null,
        var webHostContainer: FrameLayout? = null,
        var webView: WebView? = null,
        var webInitialized: Boolean = false,
        var alertsContainer: LinearLayout? = null,
        var hubScrollView: ScrollView? = null,
        var tabHubBtn: TextView? = null,
        var tabWebBtn: TextView? = null,
        var btnKeyboardFocus: ImageView? = null,
        var urlInput: EditText? = null,
        var scratchpadInput: EditText? = null,
        var activeTab: WindowTab = WindowTab.APP_HUB,
        var minimized: Boolean = false,
        var keyboardFocusable: Boolean = false
    )

    private val sessions = mutableListOf<FloatingWindowSession>()
    private var cornerBarRoot: LinearLayout? = null
    private var cornerBarParams: WindowManager.LayoutParams? = null

    fun openOrRestoreWindow(packageName: String) {
        if (!Settings.canDrawOverlays(context)) return

        val existing = sessions.firstOrNull { it.packageName == packageName }
        if (existing != null) {
            if (existing.minimized) {
                restoreSession(existing)
            } else {
                bringToFront(existing)
            }
            return
        }

        if (sessions.size >= MAX_FLOATING_WINDOWS) {
            onStatusAlert(
                "3 WINDOW LIMIT",
                "Max 3 floating apps active — minimize or close one"
            )
            pulseCornerBar()
            return
        }

        val label = resolveAppLabel(packageName)
        val icon = runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()

        val session = FloatingWindowSession(
            packageName = packageName,
            appLabel = label,
            icon = icon,
            activeTab = WindowTab.APP_HUB
        )
        sessions.add(session)
        val attached = attachWindowView(session, offsetIndex = sessions.size - 1)
        if (!attached) {
            sessions.remove(session)
            onStatusAlert("WINDOW ERROR", "Could not open mini-window — launching app")
            onRequestOsFreeform(packageName)
            return
        }
        updateCornerDockBar()
    }

    fun onNewNotificationForPackage(packageName: String) {
        val matching = sessions.firstOrNull { it.packageName == packageName } ?: return
        rebuildAlertsList(matching)
    }

    fun destroyAll() {
        sessions.toList().forEach { session ->
            detachWindowView(session)
        }
        sessions.clear()
        removeCornerBar()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachWindowView(session: FloatingWindowSession, offsetIndex: Int): Boolean {
        return runCatching {
            val density = context.resources.displayMetrics.density
            val screenW = context.resources.displayMetrics.widthPixels
            val screenH = context.resources.displayMetrics.heightPixels

            val winW = (screenW * 0.54f).toInt().coerceIn((230 * density).toInt(), (370 * density).toInt())
            val winH = (screenH * 0.50f).toInt().coerceIn((220 * density).toInt(), (410 * density).toInt())

            val startX = ((screenW - winW) / 2 + offsetIndex * (18 * density).toInt())
                .coerceIn((12 * density).toInt(), (screenW - winW - 12).coerceAtLeast(12))
            val startY = ((screenH - winH) / 2 + offsetIndex * (18 * density).toInt())
                .coerceIn((28 * density).toInt(), (screenH - winH - 24).coerceAtLeast(28))

            val params = WindowManager.LayoutParams(
                winW,
                winH,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = startX
                y = startY
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor(CARD_BG), Color.parseColor("#EE070D17"))
                ).apply {
                    setStroke((2f * density).toInt(), Color.parseColor(BLUE_NEON))
                    cornerRadius = 16 * density
                }
                elevation = 14 * density
                clipToOutline = true
            }

            // Top Header (Draggable)
            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(HEADER_BG))
                    cornerRadii = floatArrayOf(
                        16 * density, 16 * density,
                        16 * density, 16 * density,
                        0f, 0f, 0f, 0f
                    )
                }
                setPadding((10 * density).toInt(), (7 * density).toInt(), (8 * density).toInt(), (7 * density).toInt())
            }

            val appIconView = ImageView(context).apply {
                if (session.icon != null) {
                    setImageDrawable(session.icon)
                } else {
                    setImageResource(R.drawable.ic_turbo_miniwindow)
                    setColorFilter(Color.parseColor(CYAN_NEON))
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            header.addView(appIconView, LinearLayout.LayoutParams((20 * density).toInt(), (20 * density).toInt()))

            val titleTv = TextView(context).apply {
                text = "${session.appLabel} (${sessions.indexOf(session) + 1}/$MAX_FLOATING_WINDOWS)"
                setTextColor(Color.parseColor("#E6F4FF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTypeface(Typeface.DEFAULT_BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding((8 * density).toInt(), 0, (6 * density).toInt(), 0)
            }
            header.addView(titleTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            val kbBtn = headerIconButton(R.drawable.ic_turbo_keyboard, "#7DD3FC", density, "Toggle keyboard focus") {
                setKeyboardFocus(session, !session.keyboardFocusable)
            }.also { session.btnKeyboardFocus = it }
            header.addView(kbBtn, headerBtnLp(density))

            val freeformBtn = headerIconButton(R.drawable.ic_turbo_miniwindow, CYAN_NEON, density, "Pop-up OS window") {
                setKeyboardFocus(session, false)
                minimizeSession(session)
                onRequestOsFreeform(session.packageName)
            }
            header.addView(freeformBtn, headerBtnLp(density))

            val minBtn = headerIconButton(R.drawable.ic_turbo_minimize, BLUE_NEON, density, "Minimize to corner bar") {
                minimizeSession(session)
            }
            header.addView(minBtn, headerBtnLp(density))

            val closeBtn = headerIconButton(R.drawable.ic_turbo_close, "#FF526B", density, "Close floating window") {
                closeSession(session)
            }
            header.addView(closeBtn, headerBtnLp(density))

            // Drag header to reposition window anywhere (throttled to avoid SurfaceSyncGroup stalls)
            var dragDownRawX = 0f
            var dragDownRawY = 0f
            var dragStartX = 0
            var dragStartY = 0
            var lastDragSyncMs = 0L
            header.setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        dragDownRawX = ev.rawX
                        dragDownRawY = ev.rawY
                        dragStartX = params.x
                        dragStartY = params.y
                        lastDragSyncMs = 0L
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val curScreenW = context.resources.displayMetrics.widthPixels
                        val curScreenH = context.resources.displayMetrics.heightPixels
                        val nextX = (dragStartX + (ev.rawX - dragDownRawX).toInt())
                            .coerceIn(0, (curScreenW - params.width).coerceAtLeast(0))
                        val nextY = (dragStartY + (ev.rawY - dragDownRawY).toInt())
                            .coerceIn(0, (curScreenH - params.height).coerceAtLeast(0))
                        val now = SystemClock.uptimeMillis()
                        if ((abs(nextX - params.x) >= 3 || abs(nextY - params.y) >= 3) && now - lastDragSyncMs >= 24L) {
                            params.x = nextX
                            params.y = nextY
                            lastDragSyncMs = now
                            runCatching { windowManager.updateViewLayout(root, params) }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        val curScreenW = context.resources.displayMetrics.widthPixels
                        val curScreenH = context.resources.displayMetrics.heightPixels
                        val finalX = (dragStartX + (ev.rawX - dragDownRawX).toInt())
                            .coerceIn(0, (curScreenW - params.width).coerceAtLeast(0))
                        val finalY = (dragStartY + (ev.rawY - dragDownRawY).toInt())
                            .coerceIn(0, (curScreenH - params.height).coerceAtLeast(0))
                        if (params.x != finalX || params.y != finalY) {
                            params.x = finalX
                            params.y = finalY
                            runCatching { windowManager.updateViewLayout(root, params) }
                        }
                        true
                    }
                    else -> false
                }
            }
            root.addView(header)

            // Tab Bar: APP POP-UP & CHATS | MINI WEB
            val tabBar = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding((8 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
                setBackgroundColor(Color.parseColor("#0B1424"))
            }

            val tabHub = TextView(context).apply {
                text = "APP & MESSAGES"
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTypeface(Typeface.DEFAULT_BOLD)
                setPadding(0, (5 * density).toInt(), 0, (5 * density).toInt())
                setOnClickListener { switchSessionTab(session, WindowTab.APP_HUB) }
            }.also { session.tabHubBtn = it }

            val tabWeb = TextView(context).apply {
                text = "WEB MINI-VIEW"
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTypeface(Typeface.DEFAULT_BOLD)
                setPadding(0, (5 * density).toInt(), 0, (5 * density).toInt())
                setOnClickListener { switchSessionTab(session, WindowTab.MINI_WEB) }
            }.also { session.tabWebBtn = it }

            tabBar.addView(tabHub, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (6 * density).toInt()
            })
            tabBar.addView(tabWeb, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            root.addView(tabBar)

            // Body Stack + Resize Grip
            val bodyStack = FrameLayout(context)

            // 1. Native Crash-Free App Hub (OS Pop-up Launcher + Live Notification Replies + Scratchpad)
            val hubScroll = ScrollView(context).also { session.hubScrollView = it }
            val hubContent = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (28 * density).toInt())
            }

            val popBtn = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#132846"))
                    setStroke((1.2f * density).toInt(), Color.parseColor(CYAN_NEON))
                    cornerRadius = 10 * density
                }
                setPadding((10 * density).toInt(), (9 * density).toInt(), (10 * density).toInt(), (9 * density).toInt())
                setOnClickListener {
                    setKeyboardFocus(session, false)
                    minimizeSession(session)
                    onRequestOsFreeform(session.packageName)
                }
            }
            val popIcon = ImageView(context).apply {
                setImageResource(R.drawable.ic_turbo_miniwindow)
                setColorFilter(Color.parseColor(CYAN_NEON))
            }
            val popTv = TextView(context).apply {
                text = "Open ${session.appLabel} in Pop-up Window"
                setTextColor(Color.parseColor("#E6F4FF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTypeface(Typeface.DEFAULT_BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = (7 * density).toInt() }
            }
            popBtn.addView(popIcon, LinearLayout.LayoutParams((16 * density).toInt(), (16 * density).toInt()))
            popBtn.addView(popTv)
            hubContent.addView(popBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (8 * density).toInt() })

            val alertsList = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }.also { session.alertsContainer = it }
            hubContent.addView(alertsList)

            // Quick Gaming Scratchpad inside floating window
            val notesLabel = TextView(context).apply {
                text = "QUICK NOTES (ROOM CODE / CHAT DRAFT)"
                setTextColor(Color.parseColor("#7DD3FC"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                setTypeface(Typeface.MONOSPACE)
                setPadding(0, (6 * density).toInt(), 0, (4 * density).toInt())
            }
            hubContent.addView(notesLabel)

            val noteInput = EditText(context).apply {
                hint = "Tap keyboard icon or here to type notes..."
                setHintTextColor(Color.parseColor("#64748B"))
                setTextColor(Color.parseColor("#E2E8F0"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                minLines = 2
                maxLines = 4
                gravity = Gravity.TOP or Gravity.START
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#0B1424"))
                    setStroke((1 * density).toInt(), Color.parseColor("#244369"))
                    cornerRadius = 8 * density
                }
                setPadding((9 * density).toInt(), (7 * density).toInt(), (9 * density).toInt(), (7 * density).toInt())
                setOnTouchListener { _, _ ->
                    setKeyboardFocus(session, true)
                    false
                }
            }.also { session.scratchpadInput = it }
            hubContent.addView(noteInput, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))

            hubScroll.addView(hubContent)
            bodyStack.addView(hubScroll, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))

            // 2. Lazy Guarded Web Container (NEVER creates WebView unless user clicks WEB MINI-VIEW)
            val webHost = FrameLayout(context).apply {
                visibility = View.GONE
            }.also { session.webHostContainer = it }
            bodyStack.addView(webHost, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))

            // Bottom-right Resize Grip Handle
            val resizeGrip = ImageView(context).apply {
                setImageResource(R.drawable.ic_turbo_drag)
                setColorFilter(Color.parseColor(BLUE_NEON))
                rotation = 90f
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#CC0D1B2E"))
                    setStroke((1 * density).toInt(), Color.parseColor(CYAN_NEON))
                    cornerRadius = 8 * density
                }
                setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
            }
            var resDownRawX = 0f
            var resDownRawY = 0f
            var resStartW = params.width
            var resStartH = params.height
            var lastResizeSyncMs = 0L
            resizeGrip.setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        resDownRawX = ev.rawX
                        resDownRawY = ev.rawY
                        resStartW = params.width
                        resStartH = params.height
                        lastResizeSyncMs = 0L
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val curScreenW = context.resources.displayMetrics.widthPixels
                        val curScreenH = context.resources.displayMetrics.heightPixels
                        val maxW = (curScreenW * 0.92f).toInt()
                        val maxH = (curScreenH * 0.84f).toInt()
                        val nextW = (resStartW + (ev.rawX - resDownRawX).toInt())
                            .coerceIn((200 * density).toInt(), maxW)
                        val nextH = (resStartH + (ev.rawY - resDownRawY).toInt())
                            .coerceIn((190 * density).toInt(), maxH)
                        val now = SystemClock.uptimeMillis()
                        if ((abs(nextW - params.width) >= 4 || abs(nextH - params.height) >= 4) && now - lastResizeSyncMs >= 32L) {
                            params.width = nextW
                            params.height = nextH
                            lastResizeSyncMs = now
                            runCatching { windowManager.updateViewLayout(root, params) }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        val curScreenW = context.resources.displayMetrics.widthPixels
                        val curScreenH = context.resources.displayMetrics.heightPixels
                        val maxW = (curScreenW * 0.92f).toInt()
                        val maxH = (curScreenH * 0.84f).toInt()
                        val finalW = (resStartW + (ev.rawX - resDownRawX).toInt())
                            .coerceIn((200 * density).toInt(), maxW)
                        val finalH = (resStartH + (ev.rawY - resDownRawY).toInt())
                            .coerceIn((190 * density).toInt(), maxH)
                        if (params.width != finalW || params.height != finalH) {
                            params.width = finalW
                            params.height = finalH
                            runCatching { windowManager.updateViewLayout(root, params) }
                        }
                        true
                    }
                    else -> false
                }
            }
            bodyStack.addView(resizeGrip, FrameLayout.LayoutParams((26 * density).toInt(), (26 * density).toInt()).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                bottomMargin = (4 * density).toInt()
                marginEnd = (4 * density).toInt()
            })

            root.addView(bodyStack, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ))

            root.setOnTouchListener { _, ev ->
                if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE && session.keyboardFocusable) {
                    setKeyboardFocus(session, false)
                }
                false
            }

            session.rootView = root
            session.params = params
            rebuildAlertsList(session)
            switchSessionTab(session, WindowTab.APP_HUB)

            windowManager.addView(root, params)
            true
        }.getOrDefault(false)
    }

    private fun switchSessionTab(session: FloatingWindowSession, tab: WindowTab) {
        session.activeTab = tab
        val density = context.resources.displayMetrics.density
        val hubVisible = tab == WindowTab.APP_HUB
        session.hubScrollView?.visibility = if (hubVisible) View.VISIBLE else View.GONE
        session.webHostContainer?.visibility = if (!hubVisible) View.VISIBLE else View.GONE

        session.tabHubBtn?.apply {
            setTextColor(Color.parseColor(if (hubVisible) "#03181E" else "#94A3B8"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (hubVisible) CYAN_NEON else "#152236"))
                cornerRadius = 7 * density
            }
        }
        session.tabWebBtn?.apply {
            setTextColor(Color.parseColor(if (!hubVisible) "#03181E" else "#94A3B8"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (!hubVisible) BLUE_NEON else "#152236"))
                cornerRadius = 7 * density
            }
        }

        if (hubVisible) {
            rebuildAlertsList(session)
        } else if (!session.webInitialized) {
            session.webInitialized = true
            initSafeLazyWebView(session)
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun initSafeLazyWebView(session: FloatingWindowSession) {
        val host = session.webHostContainer ?: return
        val density = context.resources.displayMetrics.density
        host.removeAllViews()

        // Ensure Chromium cache hierarchy exists and is writable before creating WebView
        runCatching {
            File(context.cacheDir, "WebView/Default/HTTP Cache/Code Cache/wasm").mkdirs()
        }

        val themedContext = ContextThemeWrapper(context, R.style.Theme_GameTurbo)
        val result = runCatching {
            val webContainer = LinearLayout(themedContext).apply {
                orientation = LinearLayout.VERTICAL
            }
            val urlBar = LinearLayout(themedContext).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding((6 * density).toInt(), (4 * density).toInt(), (6 * density).toInt(), (4 * density).toInt())
                setBackgroundColor(Color.parseColor("#111C2E"))
            }

            val webView = WebView(themedContext).apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        session.urlInput?.setText(url.orEmpty())
                    }

                    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                        runCatching {
                            (view?.parent as? ViewGroup)?.removeView(view)
                            view?.stopLoading()
                            view?.destroy()
                        }
                        if (session.webView === view) {
                            session.webView = null
                        }
                        session.webInitialized = false
                        showWebFallbackCard(
                            session = session,
                            host = host,
                            density = density,
                            message = "Web renderer restarted under game load.\nTap Retry or open ${session.appLabel} in Pop-up Window."
                        )
                        // Return true so Android does NOT kill the Game Turbo process
                        return true
                    }
                }
                webChromeClient = WebChromeClient()
                setOnTouchListener { _, ev ->
                    if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                        setKeyboardFocus(session, true)
                    }
                    false
                }
            }.also { session.webView = it }

            val backBtn = ImageView(themedContext).apply {
                setImageResource(R.drawable.ic_turbo_back)
                setColorFilter(Color.parseColor(CYAN_NEON))
                setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
                setOnClickListener { if (webView.canGoBack()) webView.goBack() }
            }
            urlBar.addView(backBtn, LinearLayout.LayoutParams((24 * density).toInt(), (24 * density).toInt()))

            val initialUrl = resolveDefaultUrlForPackage(session.packageName, session.appLabel)
            val urlEdit = EditText(themedContext).apply {
                setText(initialUrl)
                hint = "URL or search..."
                setHintTextColor(Color.parseColor("#64748B"))
                setTextColor(Color.parseColor("#E2E8F0"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                setSingleLine(true)
                imeOptions = EditorInfo.IME_ACTION_GO
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#0A121F"))
                    setStroke((1 * density).toInt(), Color.parseColor("#244369"))
                    cornerRadius = 6 * density
                }
                setPadding((8 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
                setOnTouchListener { _, _ ->
                    setKeyboardFocus(session, true)
                    false
                }
                setOnEditorActionListener { _, actionId, _ ->
                    if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                        loadSmartUrl(webView, text.toString())
                        setKeyboardFocus(session, false)
                        true
                    } else false
                }
            }.also { session.urlInput = it }
            urlBar.addView(urlEdit, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = (6 * density).toInt()
                marginEnd = (6 * density).toInt()
            })

            val goBtn = TextView(themedContext).apply {
                text = "GO"
                setTextColor(Color.parseColor("#03181E"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTypeface(Typeface.DEFAULT_BOLD)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(BLUE_NEON))
                    cornerRadius = 6 * density
                }
                setPadding((8 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
                setOnClickListener {
                    loadSmartUrl(webView, urlEdit.text.toString())
                    setKeyboardFocus(session, false)
                }
            }
            urlBar.addView(goBtn)

            webContainer.addView(urlBar)
            webContainer.addView(webView, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ))
            webView.loadUrl(initialUrl)
            host.addView(webContainer, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }

        if (result.isFailure) {
            session.webInitialized = false
            showWebFallbackCard(
                session = session,
                host = host,
                density = density,
                message = "Web Mini-View is unavailable in overlay mode on this device.\nUse 'Open ${session.appLabel} in Pop-up Window' instead."
            )
        }
    }

    private fun showWebFallbackCard(
        session: FloatingWindowSession,
        host: FrameLayout,
        density: Float,
        message: String
    ) {
        host.removeAllViews()
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding((16 * density).toInt(), (16 * density).toInt(), (16 * density).toInt(), (16 * density).toInt())
        }
        val fallbackTv = TextView(context).apply {
            text = message
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (12 * density).toInt())
        }
        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val retryBtn = TextView(context).apply {
            text = "RETRY WEB"
            setTextColor(Color.parseColor("#03181E"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTypeface(Typeface.DEFAULT_BOLD)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(CYAN_NEON))
                cornerRadius = 8 * density
            }
            setPadding((12 * density).toInt(), (7 * density).toInt(), (12 * density).toInt(), (7 * density).toInt())
            setOnClickListener {
                session.webInitialized = true
                initSafeLazyWebView(session)
            }
        }
        val popBtn = TextView(context).apply {
            text = "OPEN POP-UP"
            setTextColor(Color.parseColor("#E6F4FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTypeface(Typeface.DEFAULT_BOLD)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#132846"))
                setStroke((1 * density).toInt(), Color.parseColor(BLUE_NEON))
                cornerRadius = 8 * density
            }
            setPadding((12 * density).toInt(), (7 * density).toInt(), (12 * density).toInt(), (7 * density).toInt())
            setOnClickListener {
                setKeyboardFocus(session, false)
                minimizeSession(session)
                onRequestOsFreeform(session.packageName)
            }
        }
        btnRow.addView(retryBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = (8 * density).toInt() })
        btnRow.addView(popBtn)

        container.addView(fallbackTv)
        container.addView(btnRow)
        host.addView(container, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun rebuildAlertsList(session: FloatingWindowSession) {
        val list = session.alertsContainer ?: return
        val density = context.resources.displayMetrics.density
        list.removeAllViews()

        val recent = TurboNotificationListenerService.getRecentForPackage(session.packageName)

        if (recent.isEmpty()) {
            val emptyTv = TextView(context).apply {
                text = "No new messages from ${session.appLabel}.\nIncoming messages appear here for instant quick-reply without leaving your game."
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (6 * density).toInt())
            }
            list.addView(emptyTv)
            return
        }

        recent.forEach { alert ->
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#121D30"))
                    setStroke((1 * density).toInt(), Color.parseColor("#254A75"))
                    cornerRadius = 10 * density
                }
                setPadding((9 * density).toInt(), (7 * density).toInt(), (9 * density).toInt(), (7 * density).toInt())
            }

            val titleTv = TextView(context).apply {
                text = alert.title
                setTextColor(Color.parseColor(CYAN_NEON))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                setTypeface(Typeface.DEFAULT_BOLD)
            }
            card.addView(titleTv)

            if (alert.body.isNotBlank()) {
                val bodyTv = TextView(context).apply {
                    text = alert.body
                    setTextColor(Color.parseColor("#E2E8F0"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    setPadding(0, (2 * density).toInt(), 0, (4 * density).toInt())
                }
                card.addView(bodyTv)
            }

            if (alert.replyAction != null && alert.replyInputKey != null) {
                val replyRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val replyEdit = EditText(context).apply {
                    hint = "Quick reply..."
                    setHintTextColor(Color.parseColor("#64748B"))
                    setTextColor(Color.parseColor("#FFFFFF"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#0A121F"))
                        setStroke((1 * density).toInt(), Color.parseColor(BLUE_NEON))
                        cornerRadius = 6 * density
                    }
                    setPadding((8 * density).toInt(), (5 * density).toInt(), (8 * density).toInt(), (5 * density).toInt())
                    setOnTouchListener { _, _ ->
                        setKeyboardFocus(session, true)
                        false
                    }
                }
                val sendBtn = TextView(context).apply {
                    text = "SEND"
                    setTextColor(Color.parseColor("#03181E"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    setTypeface(Typeface.DEFAULT_BOLD)
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor(CYAN_NEON))
                        cornerRadius = 6 * density
                    }
                    setPadding((10 * density).toInt(), (6 * density).toInt(), (10 * density).toInt(), (6 * density).toInt())
                    setOnClickListener {
                        val txt = replyEdit.text.toString().trim()
                        if (txt.isNotEmpty()) {
                            val sent = TurboNotificationListenerService.sendInlineReply(context, alert, txt)
                            if (sent) {
                                replyEdit.setText("")
                                setKeyboardFocus(session, false)
                                onStatusAlert("REPLY SENT", "Sent to ${alert.appName}")
                            }
                        }
                    }
                }
                replyRow.addView(replyEdit, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = (6 * density).toInt()
                })
                replyRow.addView(sendBtn)
                card.addView(replyRow)
            }

            list.addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (7 * density).toInt() })
        }
    }

    private fun setKeyboardFocus(session: FloatingWindowSession, enable: Boolean) {
        if (session.keyboardFocusable == enable) return
        session.keyboardFocusable = enable
        val root = session.rootView ?: return
        val params = session.params ?: return
        if (enable) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            session.btnKeyboardFocus?.setColorFilter(Color.parseColor("#00E676"))
        } else {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            session.btnKeyboardFocus?.setColorFilter(Color.parseColor("#7DD3FC"))
        }
        runCatching { windowManager.updateViewLayout(root, params) }
    }

    private fun minimizeSession(session: FloatingWindowSession) {
        setKeyboardFocus(session, false)
        session.minimized = true
        session.webView?.let { wv ->
            runCatching {
                wv.onPause()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_WAIVED, true)
                }
            }
        }
        session.rootView?.visibility = View.GONE
        updateCornerDockBar()
    }

    private fun restoreSession(session: FloatingWindowSession) {
        session.minimized = false
        session.webView?.let { wv ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                }
                wv.onResume()
            }
        }
        val root = session.rootView
        if (root != null) {
            root.visibility = View.VISIBLE
            bringToFront(session)
        } else {
            attachWindowView(session, offsetIndex = sessions.indexOf(session).coerceAtLeast(0))
        }
        updateCornerDockBar()
    }

    private fun bringToFront(session: FloatingWindowSession) {
        val root = session.rootView ?: return
        val params = session.params ?: return
        // Skip synchronous remove+add if already topmost visible window (avoids SurfaceSyncGroup timeout)
        if (sessions.lastOrNull { !it.minimized } === session) return
        sessions.remove(session)
        sessions.add(session)
        root.animate().cancel()
        runCatching { windowManager.removeView(root) }
        root.post {
            if (session.rootView === root && !session.minimized) {
                runCatching { windowManager.addView(root, params) }
            }
        }
    }

    private fun closeSession(session: FloatingWindowSession) {
        setKeyboardFocus(session, false)
        detachWindowView(session)
        sessions.remove(session)
        updateCornerDockBar()
    }

    private fun detachWindowView(session: FloatingWindowSession) {
        session.rootView?.let { root ->
            root.animate().cancel()
            runCatching { windowManager.removeView(root) }
        }
        session.webView?.let { wv ->
            runCatching {
                wv.stopLoading()
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.removeAllViews()
                wv.destroy()
            }
        }
        session.webHostContainer?.removeAllViews()
        session.webView = null
        session.webInitialized = false
        session.rootView = null
        session.params = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun updateCornerDockBar() {
        val minimizedList = sessions.filter { it.minimized }
        if (minimizedList.isEmpty()) {
            removeCornerBar()
            return
        }

        val density = context.resources.displayMetrics.density
        val existing = cornerBarRoot
        if (existing != null) {
            populateCornerBar(existing, minimizedList, density)
            return
        }

        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E80B1424"))
                setStroke((2f * density).toInt(), Color.parseColor(BLUE_NEON))
                cornerRadius = 22 * density
            }
            setPadding((8 * density).toInt(), (5 * density).toInt(), (8 * density).toInt(), (5 * density).toInt())
            elevation = 10 * density
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (14 * density).toInt()
            y = (58 * density).toInt()
        }

        var downRawX = 0f
        var downRawY = 0f
        var startX = params.x
        var startY = params.y
        var moved = false
        bar.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downRawX
                    val dy = ev.rawY - downRawY
                    if (abs(dx) > 10 * density || abs(dy) > 10 * density) {
                        moved = true
                        params.x = (startX - dx.toInt()).coerceAtLeast(4)
                        params.y = (startY + dy.toInt()).coerceAtLeast(12)
                        runCatching { windowManager.updateViewLayout(bar, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved && minimizedList.size == 1) {
                        restoreSession(minimizedList.first())
                    }
                    true
                }
                else -> false
            }
        }

        populateCornerBar(bar, minimizedList, density)
        runCatching {
            windowManager.addView(bar, params)
            cornerBarRoot = bar
            cornerBarParams = params
        }
    }

    private fun populateCornerBar(
        bar: LinearLayout,
        minimizedList: List<FloatingWindowSession>,
        density: Float
    ) {
        bar.removeAllViews()

        val badge = TextView(context).apply {
            text = "${sessions.size}/$MAX_FLOATING_WINDOWS"
            setTextColor(Color.parseColor(CYAN_NEON))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(0, 0, (6 * density).toInt(), 0)
        }
        bar.addView(badge)

        minimizedList.forEach { session ->
            val iconBtn = ImageView(context).apply {
                if (session.icon != null) {
                    setImageDrawable(session.icon)
                } else {
                    setImageResource(R.drawable.ic_turbo_miniwindow)
                    setColorFilter(Color.parseColor(CYAN_NEON))
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#16263E"))
                    setStroke((1 * density).toInt(), Color.parseColor(BLUE_NEON))
                    cornerRadius = 10 * density
                }
                setPadding((3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt())
                contentDescription = "Restore ${session.appLabel}"
                setOnClickListener { restoreSession(session) }
            }
            bar.addView(
                iconBtn,
                LinearLayout.LayoutParams((28 * density).toInt(), (28 * density).toInt()).apply {
                    marginEnd = (5 * density).toInt()
                }
            )
        }
    }

    private fun pulseCornerBar() {
        cornerBarRoot?.animate()?.scaleX(1.12f)?.scaleY(1.12f)?.setDuration(140L)?.withEndAction {
            cornerBarRoot?.animate()?.scaleX(1f)?.scaleY(1f)?.setDuration(140L)?.start()
        }?.start()
    }

    private fun removeCornerBar() {
        cornerBarRoot?.let { runCatching { windowManager.removeView(it) } }
        cornerBarRoot = null
        cornerBarParams = null
    }

    private fun headerIconButton(
        resId: Int,
        tintHex: String,
        density: Float,
        desc: String,
        onClick: () -> Unit
    ): ImageView {
        return ImageView(context).apply {
            setImageResource(resId)
            setColorFilter(Color.parseColor(tintHex))
            contentDescription = desc
            setPadding((5 * density).toInt(), (5 * density).toInt(), (5 * density).toInt(), (5 * density).toInt())
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#182740"))
                cornerRadius = 8 * density
            }
            setOnClickListener { onClick() }
        }
    }

    private fun headerBtnLp(density: Float): LinearLayout.LayoutParams {
        val size = (25 * density).toInt()
        return LinearLayout.LayoutParams(size, size).apply {
            marginStart = (5 * density).toInt()
        }
    }

    private fun loadSmartUrl(webView: WebView, raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val url = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${android.net.Uri.encode(trimmed)}"
        }
        webView.loadUrl(url)
    }

    private fun resolveDefaultUrlForPackage(pkg: String, label: String): String {
        val low = pkg.lowercase()
        return when {
            low.contains("youtube") -> "https://m.youtube.com"
            low.contains("whatsapp") -> "https://web.whatsapp.com"
            low.contains("telegram") -> "https://web.telegram.org"
            low.contains("discord") -> "https://discord.com/app"
            low.contains("facebook") || low.contains("orca") -> "https://m.facebook.com"
            low.contains("instagram") -> "https://www.instagram.com"
            low.contains("twitter") || low.contains("x.android") -> "https://mobile.twitter.com"
            low.contains("reddit") -> "https://www.reddit.com"
            low.contains("twitch") -> "https://m.twitch.tv"
            else -> "https://www.google.com/search?q=${android.net.Uri.encode(label)}"
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(pkg, 0)
            }
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrElse { pkg }
    }
}

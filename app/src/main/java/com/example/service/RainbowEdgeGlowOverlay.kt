package com.example.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.SweepGradient
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator

/**
 * Full-screen touch-pass-through rainbow glowing border displayed strictly around the
 * outer perimeter of the display while Screen Recording is active.
 */
class RainbowEdgeGlowOverlay(
    private val context: Context,
    private val windowManager: WindowManager
) {
    private var glowView: RainbowEdgeView? = null
    private var currentBrightness: Float = 0.45f

    fun show(brightness: Float) {
        currentBrightness = brightness.coerceIn(0.08f, 1.0f)
        if (!Settings.canDrawOverlays(context)) return

        val existing = glowView
        if (existing != null) {
            existing.setGlowBrightness(currentBrightness)
            return
        }

        val view = RainbowEdgeView(context).apply {
            setGlowBrightness(currentBrightness)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            windowManager.addView(view, params)
            glowView = view
        }
    }

    fun updateBrightness(brightness: Float) {
        currentBrightness = brightness.coerceIn(0.08f, 1.0f)
        glowView?.setGlowBrightness(currentBrightness)
    }

    fun hide() {
        val view = glowView ?: return
        view.stopAnimation()
        runCatching { windowManager.removeView(view) }
        glowView = null
    }
}

private class RainbowEdgeView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private val rainbowColors = intArrayOf(
        Color.parseColor("#FF2E63"),
        Color.parseColor("#FF9100"),
        Color.parseColor("#FFD600"),
        Color.parseColor("#00E676"),
        Color.parseColor("#00E5FF"),
        Color.parseColor("#2979FF"),
        Color.parseColor("#D500F9"),
        Color.parseColor("#FF2E63")
    )

    private var sweepShader: SweepGradient? = null
    private val shaderMatrix = Matrix()
    private val edgeRect = RectF()
    private var sweepAngle = 0f
    private var brightness = 0.45f

    private val outerHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val midGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val crispRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val animator = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 4200L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { anim ->
            sweepAngle = anim.animatedValue as Float
            invalidate()
        }
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        applyPaintStyles()
    }

    fun setGlowBrightness(level: Float) {
        brightness = level.coerceIn(0.08f, 1.0f)
        applyPaintStyles()
        invalidate()
    }

    private fun applyPaintStyles() {
        val outerBlur = (18f + brightness * 14f) * density
        val midBlur = (8f + brightness * 6f) * density

        outerHaloPaint.strokeWidth = (10f + brightness * 10f) * density
        outerHaloPaint.alpha = (brightness * 105).toInt().coerceIn(14, 125)
        outerHaloPaint.maskFilter = BlurMaskFilter(outerBlur, BlurMaskFilter.Blur.NORMAL)

        midGlowPaint.strokeWidth = (4.5f + brightness * 4.5f) * density
        midGlowPaint.alpha = (brightness * 150).toInt().coerceIn(24, 175)
        midGlowPaint.maskFilter = BlurMaskFilter(midBlur, BlurMaskFilter.Blur.NORMAL)

        crispRimPaint.strokeWidth = (1.6f + brightness * 1.4f) * density
        crispRimPaint.alpha = (brightness * 190).toInt().coerceIn(32, 210)
        crispRimPaint.maskFilter = BlurMaskFilter(2.5f * density, BlurMaskFilter.Blur.NORMAL)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animator.isStarted) animator.start()
    }

    override fun onDetachedFromWindow() {
        stopAnimation()
        super.onDetachedFromWindow()
    }

    fun stopAnimation() {
        animator.cancel()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            sweepShader = SweepGradient(w / 2f, h / 2f, rainbowColors, null)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val shader = sweepShader ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        shaderMatrix.setRotate(sweepAngle, w / 2f, h / 2f)
        shader.setLocalMatrix(shaderMatrix)

        outerHaloPaint.shader = shader
        midGlowPaint.shader = shader
        crispRimPaint.shader = shader

        val corner = 24f * density
        val inset = 2f * density
        edgeRect.set(inset, inset, w - inset, h - inset)

        canvas.drawRoundRect(edgeRect, corner, corner, outerHaloPaint)
        canvas.drawRoundRect(edgeRect, corner, corner, midGlowPaint)
        canvas.drawRoundRect(edgeRect, corner, corner, crispRimPaint)
    }
}

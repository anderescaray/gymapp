package com.kova.app.service

import com.kova.app.tr
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.kova.app.domain.logic.WeightFormatter
import com.kova.app.ui.state.RestTimerState
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Floating Dynamic-Island-style countdown pill rendered via WindowManager over other apps
 * while Kova is in the background. Supports buttery 120fps dragging anywhere on screen,
 * tight edge/corner placement in portrait and landscape, smooth release inertia, quick ±15s
 * tweaks, dismissing, and tapping to jump straight back into Kova.
 */
class FloatingRestTimerOverlay(
    private val context: Context,
    private val onAdjust: (Int) -> Unit,
    private val onDismiss: () -> Unit,
    private val onOpenApp: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val choreographer = Choreographer.getInstance()
    private val density = context.resources.displayMetrics.density
    private val viewConfig = ViewConfiguration.get(context)
    private val touchSlop = viewConfig.scaledTouchSlop
    private val minFlingVelocity = maxOf(viewConfig.scaledMinimumFlingVelocity.toFloat(), dp(120).toFloat())
    private val maxFlingVelocity = minOf(viewConfig.scaledMaximumFlingVelocity.toFloat(), dp(2400).toFloat())
    private val flingStopVelocity = dp(24).toFloat()

    private var rootView: DraggableOverlayFrameLayout? = null
    private var pillContainer: LinearLayout? = null
    private var pillBgDrawable: GradientDrawable? = null
    private var ringView: OverlayProgressRingView? = null
    private var timeTextView: TextView? = null
    private var subtitleTextView: TextView? = null
    private var minusBtn: TextView? = null
    private var plusBtn: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var isAttached = false
    private var isDragging = false
    private var lastBoundsWidth = 0
    private var lastBoundsHeight = 0

    // Coalesced vsync layout update state
    private var hasPendingLayoutUpdate = false
    private var pendingX = 0
    private var pendingY = 0
    private val layoutFrameCallback = Choreographer.FrameCallback {
        hasPendingLayoutUpdate = false
        applyLayoutPosition(pendingX, pendingY)
    }

    // Release inertia / fling state
    private var isFlinging = false
    private var flingX = 0f
    private var flingY = 0f
    private var flingVx = 0f
    private var flingVy = 0f
    private var lastFlingFrameNanos = 0L
    private val flingFrameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isFlinging || !isAttached) {
                isFlinging = false
                return
            }
            val wrapper = rootView ?: run {
                isFlinging = false
                return
            }

            val dt = ((frameTimeNanos - lastFlingFrameNanos) / 1_000_000_000.0)
                .toFloat()
                .coerceIn(0.001f, 0.05f)
            lastFlingFrameNanos = frameTimeNanos

            val decay = exp(-FLING_FRICTION * dt)
            val factor = (1f - decay) / FLING_FRICTION
            var nextX = flingX + flingVx * factor
            var nextY = flingY + flingVy * factor
            flingVx *= decay
            flingVy *= decay

            val bounds = getDisplayBounds()
            val pillW = if (wrapper.width > 0) wrapper.width else wrapper.measuredWidth
            val pillH = if (wrapper.height > 0) wrapper.height else wrapper.measuredHeight
            val clamp = computeClampBounds(bounds, pillW, pillH)

            if (nextX <= clamp.minX.toFloat()) {
                nextX = clamp.minX.toFloat()
                flingVx = 0f
            } else if (nextX >= clamp.maxX.toFloat()) {
                nextX = clamp.maxX.toFloat()
                flingVx = 0f
            }

            if (nextY <= clamp.minY.toFloat()) {
                nextY = clamp.minY.toFloat()
                flingVy = 0f
            } else if (nextY >= clamp.maxY.toFloat()) {
                nextY = clamp.maxY.toFloat()
                flingVy = 0f
            }

            flingX = nextX
            flingY = nextY
            val roundedX = flingX.roundToInt().coerceIn(clamp.minX, clamp.maxX)
            val roundedY = flingY.roundToInt().coerceIn(clamp.minY, clamp.maxY)
            savePosition(bounds, roundedX, roundedY)
            applyLayoutPosition(roundedX, roundedY)

            if (hypot(flingVx, flingVy) < flingStopVelocity) {
                isFlinging = false
            } else {
                choreographer.postFrameCallback(this)
            }
        }
    }

    // Cached view state to prevent unnecessary layout/draw invalidations
    private var lastFinished: Boolean? = null
    private var lastRingColor: Int? = null
    private var lastProgress: Float = Float.NaN
    private var lastTimeText: String? = null
    private var lastSubtitleText: String? = null
    private var lastSubtitleVisible: Boolean? = null
    private var lastButtonsVisible: Boolean? = null

    private data class ClampBounds(
        val minX: Int,
        val maxX: Int,
        val minY: Int,
        val maxY: Int
    )

    companion object {
        private const val FLING_FRICTION = 9.5f
        private var savedPortraitPos: Pair<Int, Int>? = null
        private var savedLandscapePos: Pair<Int, Int>? = null
    }

    fun showOrUpdate(state: RestTimerState) {
        if (!state.isVisible || !Settings.canDrawOverlays(context)) {
            hide()
            return
        }

        if (!isAttached) {
            attach(state)
        }
        if (isAttached) {
            if (!isDragging && !isFlinging) {
                val bounds = getDisplayBounds()
                if (bounds.width() != lastBoundsWidth || bounds.height() != lastBoundsHeight) {
                    onConfigurationChanged()
                }
            }
            bindState(state)
        }
    }

    fun onConfigurationChanged() {
        val wrapper = rootView ?: return
        val lp = layoutParams ?: return
        if (!isAttached) return

        cancelFling()
        cancelPendingLayoutUpdate()

        val newBounds = getDisplayBounds()
        val pillW = if (wrapper.width > 0) wrapper.width else wrapper.measuredWidth
        val pillH = if (wrapper.height > 0) wrapper.height else wrapper.measuredHeight
        val newClamp = computeClampBounds(newBounds, pillW, pillH)

        val dimensionsChanged =
            newBounds.width() != lastBoundsWidth || newBounds.height() != lastBoundsHeight
        val targetPos: Pair<Int, Int> = if (dimensionsChanged) {
            val savedForNew = getSavedPosition(newBounds)
            when {
                savedForNew != null -> savedForNew
                hasAnySavedPosition() && lastBoundsWidth > 0 && lastBoundsHeight > 0 -> {
                    val oldBounds = Rect(0, 0, lastBoundsWidth, lastBoundsHeight)
                    val oldClamp = computeClampBounds(oldBounds, pillW, pillH)
                    val oldRangeX = (oldClamp.maxX - oldClamp.minX).coerceAtLeast(0)
                    val oldRangeY = (oldClamp.maxY - oldClamp.minY).coerceAtLeast(0)
                    val fracX = if (oldRangeX > 0) {
                        ((lp.x - oldClamp.minX).toFloat() / oldRangeX).coerceIn(0f, 1f)
                    } else {
                        0.5f
                    }
                    val fracY = if (oldRangeY > 0) {
                        ((lp.y - oldClamp.minY).toFloat() / oldRangeY).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val mappedX = newClamp.minX + ((newClamp.maxX - newClamp.minX) * fracX).roundToInt()
                    val mappedY = newClamp.minY + ((newClamp.maxY - newClamp.minY) * fracY).roundToInt()
                    mappedX to mappedY
                }
                else -> defaultPosition(newBounds, pillW, newClamp)
            }
        } else {
            lp.x to lp.y
        }

        val clampedX = targetPos.first.coerceIn(newClamp.minX, newClamp.maxX)
        val clampedY = targetPos.second.coerceIn(newClamp.minY, newClamp.maxY)

        lastBoundsWidth = newBounds.width()
        lastBoundsHeight = newBounds.height()
        applyLayoutPosition(clampedX, clampedY)
    }

    fun hide() {
        cancelFling()
        cancelPendingLayoutUpdate()
        isDragging = false
        if (!isAttached) return
        val view = rootView
        view?.cleanup()
        isAttached = false
        rootView = null
        pillContainer = null
        pillBgDrawable = null
        ringView = null
        timeTextView = null
        subtitleTextView = null
        minusBtn = null
        plusBtn = null
        layoutParams = null
        lastBoundsWidth = 0
        lastBoundsHeight = 0
        resetBindCache()
        if (view != null) {
            runCatching { windowManager.removeView(view) }
        }
    }

    private fun attach(initialState: RestTimerState) {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(100).toFloat()
            setColor(Color.parseColor("#F2121419"))
            setStroke(dp(1), Color.parseColor("#323846"))
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            elevation = dp(8).toFloat()
            setPadding(dp(12), dp(9), dp(10), dp(9))
        }

        val ring = OverlayProgressRingView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply {
                marginEnd = dp(10)
            }
        }
        container.addView(ring)

        val textColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(10)
            }
        }

        val timeText = TextView(context).apply {
            setTextColor(Color.parseColor("#F5F6F8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            minWidth = dp(46)
            maxLines = 1
        }
        val subtitleText = TextView(context).apply {
            setTextColor(Color.parseColor("#9AA0AA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(112)
        }
        textColumn.addView(timeText)
        textColumn.addView(subtitleText)
        container.addView(textColumn)

        val minus = createMiniChip("-15s") { onAdjust(-15) }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(6)
            }
        }
        val plus = createMiniChip("+15s") { onAdjust(15) }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(6)
            }
        }
        val close = createCloseButton { onDismiss() }

        container.addView(minus)
        container.addView(plus)
        container.addView(close)

        val wrapper = DraggableOverlayFrameLayout(context).apply {
            clipToPadding = false
            clipChildren = false
            val pad = dp(2)
            setPadding(pad, pad, pad, pad)
            addView(container)
        }

        pillContainer = container
        pillBgDrawable = bg
        ringView = ring
        timeTextView = timeText
        subtitleTextView = subtitleText
        minusBtn = minus
        plusBtn = plus
        resetBindCache()
        bindState(initialState)

        val bounds = getDisplayBounds()
        wrapper.measure(
            View.MeasureSpec.makeMeasureSpec(bounds.width(), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(bounds.height(), View.MeasureSpec.AT_MOST)
        )
        val initialWidth = wrapper.measuredWidth
        val initialHeight = wrapper.measuredHeight
        val clamp = computeClampBounds(bounds, initialWidth, initialHeight)
        val saved = getSavedPosition(bounds)
        val (startX, startY) = if (saved != null) {
            saved.first.coerceIn(clamp.minX, clamp.maxX) to
                saved.second.coerceIn(clamp.minY, clamp.maxY)
        } else {
            defaultPosition(bounds, initialWidth, clamp)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = startX
            y = startY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        wrapper.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (!isAttached) return@addOnLayoutChangeListener
            val newW = right - left
            val newH = bottom - top
            val oldW = oldRight - oldLeft
            val oldH = oldBottom - oldTop
            if (newW <= 0 || newH <= 0) return@addOnLayoutChangeListener
            if (newW == oldW && newH == oldH) return@addOnLayoutChangeListener

            val currentBounds = getDisplayBounds()
            val newClamp = computeClampBounds(currentBounds, newW, newH)
            val curX = currentX()
            val curY = currentY()
            val clampedX = curX.coerceIn(newClamp.minX, newClamp.maxX)
            val clampedY = curY.coerceIn(newClamp.minY, newClamp.maxY)
            if (clampedX != curX || clampedY != curY) {
                if (getSavedPosition(currentBounds) != null) {
                    savePosition(currentBounds, clampedX, clampedY)
                }
                scheduleLayoutUpdate(clampedX, clampedY)
            }
        }

        runCatching {
            windowManager.addView(wrapper, params)
            rootView = wrapper
            layoutParams = params
            lastBoundsWidth = bounds.width()
            lastBoundsHeight = bounds.height()
            isAttached = true
        }.onFailure {
            pillContainer = null
            pillBgDrawable = null
            ringView = null
            timeTextView = null
            subtitleTextView = null
            minusBtn = null
            plusBtn = null
            resetBindCache()
        }
    }

    private fun bindState(state: RestTimerState) {
        val finishedGreen = Color.parseColor("#34D399")
        val ringColor = if (state.isFinished) finishedGreen else state.accentColorInt
        val ringProgress = if (state.isFinished) 1f else state.progress

        if (lastFinished != state.isFinished) {
            pillBgDrawable?.setStroke(
                dp(1),
                if (state.isFinished) Color.parseColor("#A634D399") else Color.parseColor("#323846")
            )
        }

        if (lastFinished != state.isFinished || lastRingColor != ringColor || lastProgress != ringProgress) {
            ringView?.update(
                progress = ringProgress,
                ringColor = ringColor,
                isFinished = state.isFinished
            )
            lastFinished = state.isFinished
            lastRingColor = ringColor
            lastProgress = ringProgress
        }

        val nextTimeText = if (state.isFinished) {
            tr("Rest complete!", "¡Descanso listo!")
        } else {
            val formatted = WeightFormatter.formatDuration(state.remainingSeconds.toLong())
            if (state.isRunning) formatted else tr("$formatted · Paused", "$formatted · Pausa")
        }
        if (lastTimeText != nextTimeText) {
            timeTextView?.text = nextTimeText
            lastTimeText = nextTimeText
        }

        val showSubtitle = state.exerciseName.isNotBlank()
        if (showSubtitle && lastSubtitleText != state.exerciseName) {
            subtitleTextView?.text = state.exerciseName
            lastSubtitleText = state.exerciseName
        }
        if (lastSubtitleVisible != showSubtitle) {
            subtitleTextView?.visibility = if (showSubtitle) View.VISIBLE else View.GONE
            lastSubtitleVisible = showSubtitle
        }

        val showButtons = !state.isFinished
        if (lastButtonsVisible != showButtons) {
            val vis = if (showButtons) View.VISIBLE else View.GONE
            minusBtn?.visibility = vis
            plusBtn?.visibility = vis
            lastButtonsVisible = showButtons
        }
    }

    private fun resetBindCache() {
        lastFinished = null
        lastRingColor = null
        lastProgress = Float.NaN
        lastTimeText = null
        lastSubtitleText = null
        lastSubtitleVisible = null
        lastButtonsVisible = null
    }

    private fun currentX(): Int = if (hasPendingLayoutUpdate) pendingX else (layoutParams?.x ?: 0)
    private fun currentY(): Int = if (hasPendingLayoutUpdate) pendingY else (layoutParams?.y ?: 0)

    private fun scheduleLayoutUpdate(x: Int, y: Int) {
        pendingX = x
        pendingY = y
        if (!hasPendingLayoutUpdate) {
            hasPendingLayoutUpdate = true
            choreographer.postFrameCallback(layoutFrameCallback)
        }
    }

    private fun cancelPendingLayoutUpdate() {
        if (hasPendingLayoutUpdate) {
            choreographer.removeFrameCallback(layoutFrameCallback)
            hasPendingLayoutUpdate = false
        }
    }

    private fun applyLayoutPosition(x: Int, y: Int) {
        val wrapper = rootView ?: return
        val lp = layoutParams ?: return
        if (!isAttached) return
        if (lp.x == x && lp.y == y) return
        lp.x = x
        lp.y = y
        runCatching { windowManager.updateViewLayout(wrapper, lp) }
    }

    private fun startFling(startX: Int, startY: Int, vx: Float, vy: Float) {
        cancelPendingLayoutUpdate()
        cancelFling()
        flingX = startX.toFloat()
        flingY = startY.toFloat()
        flingVx = vx
        flingVy = vy
        lastFlingFrameNanos = System.nanoTime()
        isFlinging = true
        choreographer.postFrameCallback(flingFrameCallback)
    }

    private fun cancelFling() {
        if (isFlinging) {
            choreographer.removeFrameCallback(flingFrameCallback)
            isFlinging = false
        }
    }

    private fun getDisplayBounds(): Rect {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Rect(windowManager.currentWindowMetrics.bounds)
        } else {
            val size = Point()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealSize(size)
            Rect(0, 0, size.x, size.y)
        }
    }

    private fun isLandscape(bounds: Rect): Boolean = bounds.width() > bounds.height()

    private fun computeClampBounds(bounds: Rect, pillWidth: Int, pillHeight: Int): ClampBounds {
        val edgeMargin = dp(4)
        val minX = edgeMargin
        val maxX = (bounds.width() - pillWidth.coerceAtLeast(0) - edgeMargin).coerceAtLeast(minX)
        val minY = edgeMargin
        val maxY = (bounds.height() - pillHeight.coerceAtLeast(0) - edgeMargin).coerceAtLeast(minY)
        return ClampBounds(minX, maxX, minY, maxY)
    }

    private fun defaultPosition(bounds: Rect, pillWidth: Int, clamp: ClampBounds): Pair<Int, Int> {
        return if (isLandscape(bounds)) {
            clamp.maxX to dp(8).coerceIn(clamp.minY, clamp.maxY)
        } else {
            val centeredX = ((bounds.width() - pillWidth) / 2).coerceIn(clamp.minX, clamp.maxX)
            val topY = (getStatusBarTop() + dp(8)).coerceIn(clamp.minY, clamp.maxY)
            centeredX to topY
        }
    }

    private fun getSavedPosition(bounds: Rect): Pair<Int, Int>? =
        if (isLandscape(bounds)) savedLandscapePos else savedPortraitPos

    private fun hasAnySavedPosition(): Boolean =
        savedPortraitPos != null || savedLandscapePos != null

    private fun savePosition(bounds: Rect, x: Int, y: Int) {
        if (isLandscape(bounds)) {
            savedLandscapePos = x to y
        } else {
            savedPortraitPos = x to y
        }
    }

    private fun getStatusBarTop(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val top = windowManager.currentWindowMetrics.windowInsets
                .getInsets(WindowInsets.Type.statusBars()).top
            if (top > 0) return top
        }
        val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) context.resources.getDimensionPixelSize(resId) else dp(28)
    }

    private fun createMiniChip(label: String, onClick: () -> Unit): TextView {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(100).toFloat()
            color = ColorStateList.valueOf(Color.parseColor("#232731"))
        }
        return TextView(context).apply {
            text = label
            setTextColor(Color.parseColor("#F5F6F8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            fontFeatureSettings = "tnum"
            background = bg
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(6), dp(9), dp(6))
            setOnClickListener { onClick() }
        }
    }

    private fun createCloseButton(onClick: () -> Unit): TextView {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            color = ColorStateList.valueOf(Color.parseColor("#232731"))
        }
        return TextView(context).apply {
            text = "✕"
            contentDescription = tr("Close timer", "Cerrar temporizador")
            setTextColor(Color.parseColor("#A0A6B1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            background = bg
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            setOnClickListener { onClick() }
        }
    }

    private fun dp(value: Int): Int = (value * density).roundToInt()

    private inner class DraggableOverlayFrameLayout(context: Context) : FrameLayout(context) {
        private val touchSlopSq = touchSlop * touchSlop
        private var downEventTime = -1L
        private var activePointerId = MotionEvent.INVALID_POINTER_ID
        private var downRawX = 0f
        private var downRawY = 0f
        private var anchorRawX = 0f
        private var anchorRawY = 0f
        private var anchorWindowX = 0
        private var anchorWindowY = 0
        private var dragBounds = Rect()
        private var velocityTracker: VelocityTracker? = null

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    beginTracking(ev)
                    return false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isDragging) return true
                    val rawX = pointerRawX(ev) ?: return false
                    val rawY = pointerRawY(ev) ?: return false
                    addRawMovement(ev)
                    val dx = rawX - downRawX
                    val dy = rawY - downRawY
                    if (dx * dx + dy * dy > touchSlopSq) {
                        startDrag(rawX, rawY)
                        return true
                    }
                    return false
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!isDragging) {
                        endTracking()
                    }
                    return false
                }
            }
            return false
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    beginTracking(event)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val rawX = pointerRawX(event) ?: return true
                    val rawY = pointerRawY(event) ?: return true
                    addRawMovement(event)
                    if (!isDragging) {
                        val dx = rawX - downRawX
                        val dy = rawY - downRawY
                        if (dx * dx + dy * dy > touchSlopSq) {
                            startDrag(rawX, rawY)
                        }
                    }
                    if (isDragging) {
                        val clamp = computeClampBounds(dragBounds, width, height)
                        val targetX = (anchorWindowX + (rawX - anchorRawX).roundToInt())
                            .coerceIn(clamp.minX, clamp.maxX)
                        val targetY = (anchorWindowY + (rawY - anchorRawY).roundToInt())
                            .coerceIn(clamp.minY, clamp.maxY)
                        savePosition(dragBounds, targetX, targetY)
                        scheduleLayoutUpdate(targetX, targetY)
                    }
                    return true
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    val pointerIndex = event.actionIndex
                    if (event.getPointerId(pointerIndex) == activePointerId && event.pointerCount > 1) {
                        val newIndex = if (pointerIndex == 0) 1 else 0
                        activePointerId = event.getPointerId(newIndex)
                        val offsetX = event.rawX - event.x
                        val offsetY = event.rawY - event.y
                        val newRawX = event.getX(newIndex) + offsetX
                        val newRawY = event.getY(newIndex) + offsetY
                        if (isDragging) {
                            anchorRawX = newRawX
                            anchorRawY = newRawY
                            anchorWindowX = currentX()
                            anchorWindowY = currentY()
                        } else {
                            downRawX = newRawX
                            downRawY = newRawY
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val wasDragging = isDragging
                    if (wasDragging) {
                        addRawMovement(event)
                        val tracker = velocityTracker
                        var vx = 0f
                        var vy = 0f
                        if (tracker != null && activePointerId != MotionEvent.INVALID_POINTER_ID) {
                            tracker.computeCurrentVelocity(1000, maxFlingVelocity)
                            vx = tracker.getXVelocity(activePointerId)
                            vy = tracker.getYVelocity(activePointerId)
                        }
                        endTracking()
                        val startX = currentX()
                        val startY = currentY()
                        if (hypot(vx, vy) >= minFlingVelocity) {
                            startFling(startX, startY, vx, vy)
                        } else {
                            savePosition(dragBounds, startX, startY)
                        }
                    } else {
                        endTracking()
                        performClick()
                    }
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    endTracking()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        override fun performClick(): Boolean {
            super.performClick()
            onOpenApp()
            return true
        }

        fun cleanup() {
            endTracking()
        }

        private fun beginTracking(ev: MotionEvent) {
            if (ev.downTime == downEventTime && velocityTracker != null) return
            cancelFling()
            downEventTime = ev.downTime
            activePointerId = ev.getPointerId(0)
            downRawX = ev.rawX
            downRawY = ev.rawY
            isDragging = false
            velocityTracker?.recycle()
            velocityTracker = VelocityTracker.obtain()
            addRawMovement(ev)
        }

        private fun startDrag(rawX: Float, rawY: Float) {
            isDragging = true
            anchorRawX = rawX
            anchorRawY = rawY
            anchorWindowX = currentX()
            anchorWindowY = currentY()
            dragBounds = getDisplayBounds()
            lastBoundsWidth = dragBounds.width()
            lastBoundsHeight = dragBounds.height()
        }

        private fun endTracking() {
            isDragging = false
            activePointerId = MotionEvent.INVALID_POINTER_ID
            downEventTime = -1L
            velocityTracker?.recycle()
            velocityTracker = null
        }

        private fun addRawMovement(ev: MotionEvent) {
            val tracker = velocityTracker ?: return
            val copy = MotionEvent.obtain(ev)
            copy.offsetLocation(ev.rawX - ev.x, ev.rawY - ev.y)
            tracker.addMovement(copy)
            copy.recycle()
        }

        private fun pointerRawX(ev: MotionEvent): Float? {
            val idx = ev.findPointerIndex(activePointerId)
            if (idx < 0) return null
            return if (idx == 0) ev.rawX else ev.getX(idx) + (ev.rawX - ev.x)
        }

        private fun pointerRawY(ev: MotionEvent): Float? {
            val idx = ev.findPointerIndex(activePointerId)
            if (idx < 0) return null
            return if (idx == 0) ev.rawY else ev.getY(idx) + (ev.rawY - ev.y)
        }
    }

    private class OverlayProgressRingView(context: Context) : View(context) {
        private val density = context.resources.displayMetrics.density
        private var progress: Float = 1f
        private var ringColor: Int = Color.parseColor("#70F2CA")
        private var isFinished: Boolean = false

        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#232731")
            strokeWidth = 3.2f * density
        }
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 3.2f * density
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 2.4f * density
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val arcBounds = RectF()

        fun update(progress: Float, ringColor: Int, isFinished: Boolean) {
            this.progress = progress.coerceIn(0f, 1f)
            this.ringColor = ringColor
            this.isFinished = isFinished
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w / 2f
            val cy = h / 2f

            if (isFinished) {
                fillPaint.color = Color.argb(52, Color.red(ringColor), Color.green(ringColor), Color.blue(ringColor))
                canvas.drawCircle(cx, cy, minOf(w, h) / 2f, fillPaint)
                checkPaint.color = ringColor
                canvas.drawLine(w * 0.30f, h * 0.52f, w * 0.44f, h * 0.66f, checkPaint)
                canvas.drawLine(w * 0.44f, h * 0.66f, w * 0.72f, h * 0.36f, checkPaint)
                return
            }

            val inset = 2.5f * density
            arcBounds.set(inset, inset, w - inset, h - inset)
            canvas.drawArc(arcBounds, 0f, 360f, false, trackPaint)
            arcPaint.color = ringColor
            canvas.drawArc(arcBounds, -90f, 360f * progress, false, arcPaint)
            dotPaint.color = ringColor
            canvas.drawCircle(cx, cy, 3f * density, dotPaint)
        }
    }
}

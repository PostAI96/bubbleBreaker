package com.bubblebreaker.monarch.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import android.widget.FrameLayout
import com.bubblebreaker.monarch.core.BrailleFrame
import com.bubblebreaker.monarch.core.BrailleMatrixConverter
import com.bubblebreaker.monarch.core.BrailleRenderer
import com.bubblebreaker.monarch.core.BreakerSet
import com.bubblebreaker.monarch.core.BubbleColor
import com.bubblebreaker.monarch.core.CellPos
import com.bubblebreaker.monarch.core.CoordinateFormatter
import com.bubblebreaker.monarch.core.DisplayMode
import com.bubblebreaker.monarch.core.GameEngine
import com.bubblebreaker.monarch.core.GameSettings
import kotlin.math.floor
import kotlin.math.min

class MonarchBrailleView(
    context: Context,
    private val engine: GameEngine,
    private val getActiveFilter: () -> BubbleColor?,
    private val getSettings: () -> GameSettings,
    private val isMonarchEnvironment: Boolean,
    private val onTouchCell: (displayRow: Int, displayCol: Int) -> Unit,
    private val onBoardCellTap: (boardRow: Int, boardCol: Int) -> Unit,
    private val onWidgetFocused: () -> Unit,
    private val onActivateAction: () -> Unit
) : FrameLayout(context) {

    var touchDebounceMs: Long = TOUCH_DEBOUNCE_MS

    private val accessibilityManager =
        context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    private val sprites = BubbleSpriteSheet(context)

    private var frame: BrailleFrame? = null
    private var lastTouchTimeMs: Long = 0L
    private var burstCells: Set<CellPos> = emptySet()
    private var burstColor: BubbleColor? = null
    private var burstExpiresAtMs: Long = 0L

    private var hoveredVirtualId: Int = INVALID_VIRTUAL_ID
    private var focusedVirtualId: Int = INVALID_VIRTUAL_ID

    private var gridLeft = 0f
    private var gridTop = 0f
    private var cellWidth = 1f
    private var cellHeight = 1f
    private val cellRect = RectF()
    private val spriteDstRect = RectF()

    private val useStandardMobileUi: Boolean
        get() = getSettings().displayMode == DisplayMode.STANDARD_MOBILE

    private val useMonarchSelfBrailling: Boolean
        get() = isMonarchEnvironment && !useStandardMobileUi

    private val bgPaint = Paint().apply {
        color = Color.parseColor("#0E1116")
    }
    private val mobileBoardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F2F4F8")
    }
    private val mobileBoardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#94A3B8")
    }
    private val mobileGridLinePaint = Paint().apply {
        color = Color.parseColor("#D8DEE9")
        strokeWidth = 1f
    }
    private val mobileSelectedFillPaint = Paint().apply {
        color = Color.parseColor("#FFF3B0")
    }
    private val mobileSelectedBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.parseColor("#D97706")
    }
    private val mobileFocusRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = Color.parseColor("#2563EB")
    }
    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val cellBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hudBgPaint = Paint().apply {
        color = Color.parseColor("#161B22")
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
    }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
        color = Color.parseColor("#546070")
    }
    private val highlightUnderlinePaint = Paint().apply {
        color = Color.parseColor("#FFD166")
        strokeWidth = 6f
    }
    private val burstPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = Color.parseColor("#FFE082")
    }
    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.parseColor("#FFFFFF")
    }
    private val hudHintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.LEFT
        color = Color.parseColor("#8B949E")
    }

    private val clearBurstRunnable = Runnable {
        burstCells = emptySet()
        burstColor = null
        invalidate()
    }

    private val exploreByTouchProvider: AccessibilityNodeProvider by lazy {
        object : AccessibilityNodeProvider() {
            override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
                val mobile = useStandardMobileUi
                val visibleRows = if (mobile) engine.rows else BrailleRenderer.LINES
                updateGridGeometry(width, height)

                if (virtualViewId == HOST_VIEW_ID) {
                    @Suppress("DEPRECATION")
                    val info = AccessibilityNodeInfo.obtain(this@MonarchBrailleView)
                    onInitializeAccessibilityNodeInfo(info)
                    info.packageName = context.packageName
                    info.className = MonarchBrailleView::class.java.name
                    info.isFocusable = false
                    info.isScreenReaderFocusable = false
                    info.setBoundsInParent(Rect(0, 0, width, height))
                    info.setBoundsInScreen(globalBounds())
                    for (r in 0 until visibleRows) {
                        for (c in 0 until engine.cols) {
                            info.addChild(this@MonarchBrailleView, virtualIdFor(r, c))
                        }
                    }
                    return info
                }

                val (rowIndex, boardCol) = cellFromVirtualId(virtualViewId, visibleRows) ?: return null
                val boardRow = if (mobile) rowIndex else engine.viewportTop + rowIndex
                @Suppress("DEPRECATION")
                val info = AccessibilityNodeInfo.obtain(this@MonarchBrailleView, virtualViewId)
                info.setParent(this@MonarchBrailleView)
                info.setSource(this@MonarchBrailleView, virtualViewId)
                info.packageName = context.packageName
                info.className = "android.view.View"
                info.isEnabled = true
                info.isFocusable = true
                info.isClickable = true
                info.isScreenReaderFocusable = true
                info.isVisibleToUser = true

                val cell = engine.getCell(boardRow, boardCol)
                val filter = getActiveFilter()
                val label = when {
                    cell == null -> "Empty"
                    filter != null && cell != filter -> "Hidden"
                    else -> cell.displayName
                }
                val isSelected = CellPos(boardRow, boardCol) in engine.selectedCluster
                val isFocused = virtualViewId == focusedVirtualId
                info.isSelected = isSelected
                info.isAccessibilityFocused = isFocused

                val baseDesc = CoordinateFormatter.formatCellSpeech(
                    colorLabel = label,
                    row = boardRow,
                    col = boardCol,
                    totalRows = engine.rows,
                    settings = getSettings()
                )
                info.contentDescription = if (isSelected) "$baseDesc, selected" else baseDesc

                if (isFocused) {
                    @Suppress("DEPRECATION")
                    info.addAction(AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS)
                } else {
                    @Suppress("DEPRECATION")
                    info.addAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
                }
                val clickLabel = if (isSelected || getSettings().singleTapPop) "Pop group" else "Select bubble"
                info.addAction(
                    AccessibilityNodeInfo.AccessibilityAction(
                        AccessibilityNodeInfo.ACTION_CLICK,
                        clickLabel
                    )
                )

                val parentRect = cellParentBounds(rowIndex, boardCol, mobile)
                val screenLoc = IntArray(2)
                getLocationOnScreen(screenLoc)
                val screenRect = Rect(
                    screenLoc[0] + parentRect.left,
                    screenLoc[1] + parentRect.top,
                    screenLoc[0] + parentRect.right,
                    screenLoc[1] + parentRect.bottom
                )
                info.setBoundsInParent(parentRect)
                info.setBoundsInScreen(screenRect)
                return info
            }

            override fun performAction(
                virtualViewId: Int,
                action: Int,
                arguments: Bundle?
            ): Boolean {
                val mobile = useStandardMobileUi
                val visibleRows = if (mobile) engine.rows else BrailleRenderer.LINES
                val (rowIndex, boardCol) = cellFromVirtualId(virtualViewId, visibleRows) ?: return false

                return when (action) {
                    AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> {
                        if (focusedVirtualId != virtualViewId) {
                            focusedVirtualId = virtualViewId
                            invalidate()
                            sendVirtualAccessibilityEvent(
                                virtualViewId,
                                AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED
                            )
                        }
                        true
                    }
                    AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS -> {
                        if (focusedVirtualId == virtualViewId) {
                            focusedVirtualId = INVALID_VIRTUAL_ID
                            invalidate()
                            sendVirtualAccessibilityEvent(
                                virtualViewId,
                                AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED
                            )
                        }
                        true
                    }
                    AccessibilityNodeInfo.ACTION_CLICK -> {
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (mobile) {
                            onBoardCellTap(rowIndex, boardCol)
                        } else {
                            onTouchCell(rowIndex, boardCol * 2)
                        }
                        sendVirtualAccessibilityEvent(virtualViewId, AccessibilityEvent.TYPE_VIEW_CLICKED)
                        notifySubtreeChanged()
                        true
                    }
                    else -> false
                }
            }
        }
    }

    init {
        setWillNotDraw(false)
        isFocusable = true
        isFocusableInTouchMode = true
        isClickable = !isMonarchEnvironment
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    fun updateFrame(newFrame: BrailleFrame) {
        frame = newFrame
        invalidate()
        if (!useMonarchSelfBrailling && accessibilityManager.isEnabled) {
            notifySubtreeChanged()
        }
    }

    fun triggerBurst(cells: Set<CellPos>, color: BubbleColor? = null) {
        if (cells.isEmpty() || !getSettings().displayBursts) return
        removeCallbacks(clearBurstRunnable)
        burstCells = cells
        burstColor = color
        burstExpiresAtMs = SystemClock.uptimeMillis() + BURST_DURATION_MS
        invalidate()
        postDelayed(clearBurstRunnable, BURST_DURATION_MS)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateGridGeometry(w, h)
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider? {
        // On APH Monarch Braille mode, keep the SelfBraillingWidget accessibility contract untouched.
        return if (useMonarchSelfBrailling) null else exploreByTouchProvider
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (useMonarchSelfBrailling) {
            info.className = SELF_BRAILLING_WIDGET_CLASS
            info.viewIdResourceName = SELF_BRAILLING_WIDGET_VIEW_ID
            info.addAction(
                AccessibilityNodeInfo.AccessibilityAction(
                    MONARCH_DOUBLE_TAP_ACTION,
                    "Accessibility Action to fetch taps on monarch"
                )
            )
        }
    }

    override fun onPopulateAccessibilityEvent(event: AccessibilityEvent?) {
        if (useMonarchSelfBrailling &&
            event?.eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED
        ) {
            onWidgetFocused()
        }
        super.onPopulateAccessibilityEvent(event)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        if (useMonarchSelfBrailling && action == AccessibilityNodeInfo.ACTION_CLICK) {
            onActivateAction()
            return true
        }
        if (useMonarchSelfBrailling &&
            (action == MONARCH_SINGLE_TAP_ACTION || action == MONARCH_DOUBLE_TAP_ACTION)
        ) {
            val x = arguments?.getInt(EXTRA_X_POINT, -1) ?: -1
            val y = arguments?.getInt(EXTRA_Y_POINT, -1) ?: -1
            if (x >= 0 && y >= 0) {
                val now = SystemClock.uptimeMillis()
                val shouldProcess = if (action == MONARCH_SINGLE_TAP_ACTION) {
                    (now - lastTouchTimeMs) >= touchDebounceMs
                } else {
                    true
                }
                if (shouldProcess) {
                    lastTouchTimeMs = now
                    val (displayRow, displayCol) = BrailleMatrixConverter.pinPointToCell(x, y)
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onTouchCell(displayRow, displayCol)
                }
                return true
            }
            Log.w(TAG, "Monarch tap missing coordinates")
            return false
        }
        return super.performAccessibilityAction(action, arguments)
    }

    override fun dispatchHoverEvent(event: MotionEvent): Boolean {
        if (!useMonarchSelfBrailling && accessibilityManager.isTouchExplorationEnabled) {
            updateGridGeometry(width, height)
            when (event.actionMasked) {
                MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                    val virtualId = virtualIdAtPoint(event.x, event.y)
                    updateHoveredVirtualId(virtualId)
                    return true
                }
                MotionEvent.ACTION_HOVER_EXIT -> {
                    updateHoveredVirtualId(INVALID_VIRTUAL_ID)
                    return true
                }
            }
        }
        return super.dispatchHoverEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        updateGridGeometry(width, height)

        if (useStandardMobileUi) {
            drawStandardMobile(canvas)
        } else {
            drawMonarchBraille(canvas)
        }
    }

    private fun drawStandardMobile(canvas: Canvas) {
        val boardRows = engine.rows
        val boardCols = engine.cols
        val boardW = boardCols * cellWidth
        val boardH = boardRows * cellHeight
        val boardRight = gridLeft + boardW
        val boardBottom = gridTop + boardH

        cellRect.set(gridLeft, gridTop, boardRight, boardBottom)
        canvas.drawRoundRect(cellRect, 14f, 14f, mobileBoardPaint)

        // Subtle gridlines
        for (c in 1 until boardCols) {
            val x = gridLeft + c * cellWidth
            canvas.drawLine(x, gridTop, x, boardBottom, mobileGridLinePaint)
        }
        for (r in 1 until boardRows) {
            val y = gridTop + r * cellHeight
            canvas.drawLine(gridLeft, y, boardRight, y, mobileGridLinePaint)
        }

        val activeFilter = getActiveFilter()
        val grayscale = getSettings().breakerSet == BreakerSet.GRAYSCALE
        val spriteInset = cellWidth * 0.04f

        for (r in 0 until boardRows) {
            val top = gridTop + r * cellHeight
            for (c in 0 until boardCols) {
                val left = gridLeft + c * cellWidth
                val pos = CellPos(r, c)
                val color = engine.getCell(r, c)
                val isSelected = pos in engine.selectedCluster
                val isHidden = activeFilter != null && color != null && color != activeFilter

                if (isSelected) {
                    cellRect.set(left + 1f, top + 1f, left + cellWidth - 1f, top + cellHeight - 1f)
                    canvas.drawRect(cellRect, mobileSelectedFillPaint)
                    canvas.drawRect(cellRect, mobileSelectedBorderPaint)
                }

                if (color != null) {
                    spriteDstRect.set(
                        left + spriteInset,
                        top + spriteInset,
                        left + cellWidth - spriteInset,
                        top + cellHeight - spriteInset
                    )
                    val bmp = sprites.bubbleFor(color, grayscale)
                    if (isHidden) {
                        spritePaint.alpha = 55
                    } else {
                        spritePaint.alpha = 255
                    }
                    if (bmp != null) {
                        canvas.drawBitmap(bmp, null, spriteDstRect, spritePaint)
                    } else {
                        cellBgPaint.color = bubbleTint(color, isHidden, isSelected, grayscale)
                        cellBgPaint.alpha = if (isHidden) 90 else 255
                        canvas.drawCircle(
                            left + cellWidth / 2f,
                            top + cellHeight / 2f,
                            (cellWidth / 2f) - spriteInset,
                            cellBgPaint
                        )
                        cellBgPaint.alpha = 255
                    }
                    spritePaint.alpha = 255
                }

                if (focusedVirtualId == virtualIdFor(r, c)) {
                    cellRect.set(left + 2.5f, top + 2.5f, left + cellWidth - 2.5f, top + cellHeight - 2.5f)
                    canvas.drawRect(cellRect, mobileFocusRingPaint)
                }
            }
        }

        // Pop burst sprites
        if (burstCells.isNotEmpty() && SystemClock.uptimeMillis() < burstExpiresAtMs) {
            val burstBmp = burstColor?.let { sprites.burstFor(it, grayscale) }
            for (pos in burstCells) {
                if (pos.row in 0 until boardRows && pos.col in 0 until boardCols) {
                    val left = gridLeft + pos.col * cellWidth
                    val top = gridTop + pos.row * cellHeight
                    if (burstBmp != null) {
                        spriteDstRect.set(
                            left + spriteInset,
                            top + spriteInset,
                            left + cellWidth - spriteInset,
                            top + cellHeight - spriteInset
                        )
                        canvas.drawBitmap(burstBmp, null, spriteDstRect, spritePaint)
                    } else {
                        canvas.drawCircle(
                            left + cellWidth / 2f,
                            top + cellHeight / 2f,
                            cellWidth * 0.42f,
                            burstPaint
                        )
                    }
                }
            }
        }

        cellRect.set(gridLeft, gridTop, boardRight, boardBottom)
        canvas.drawRoundRect(cellRect, 14f, 14f, mobileBoardBorderPaint)
    }

    private fun drawMonarchBraille(canvas: Canvas) {
        val current = frame ?: return
        val availH = (height - gridTop * 2f).coerceAtLeast(1f)
        val gridAreaH = availH * 0.90f

        val textSize = min(cellWidth * 1.45f, cellHeight * 0.72f)
        textPaint.textSize = textSize
        dividerPaint.textSize = textSize
        highlightUnderlinePaint.strokeWidth = (cellHeight * 0.09f).coerceAtLeast(3f)

        val hudLeft = gridLeft + BrailleRenderer.HUD_START_COL * cellWidth
        val hudRight = gridLeft + BrailleRenderer.WIDTH * cellWidth
        val hudBottom = gridTop + BrailleRenderer.LINES * cellHeight
        canvas.drawRect(hudLeft, gridTop, hudRight, hudBottom, hudBgPaint)

        val activeFilter = getActiveFilter()
        val grayscale = getSettings().breakerSet == BreakerSet.GRAYSCALE
        val fontMetrics = textPaint.fontMetrics
        val baselineOffset = -(fontMetrics.ascent + fontMetrics.descent) / 2f

        for (displayRow in 0 until BrailleRenderer.LINES) {
            val line = current.brailleLines[displayRow]
            val boardRow = current.viewportTop + displayRow
            val top = gridTop + displayRow * cellHeight
            val centerY = top + cellHeight / 2f

            for (col in 0 until BrailleRenderer.WIDTH) {
                val ch = line[col]
                val left = gridLeft + col * cellWidth
                val centerX = left + cellWidth / 2f

                if (col < BrailleRenderer.GRID_COLS && col % 2 == 0) {
                    val boardCol = col / 2
                    val color = engine.getCell(boardRow, boardCol)
                    val isSelected =
                        (ch.code and BrailleRenderer.DOTS_7_8_MASK) == BrailleRenderer.DOTS_7_8_MASK
                    val isHidden = activeFilter != null && color != null && color != activeFilter

                    if (color != null) {
                        cellRect.set(left + 2f, top + 2f, left + cellWidth - 2f, top + cellHeight - 2f)
                        cellBgPaint.color = bubbleTint(color, isHidden, isSelected, grayscale)
                        canvas.drawRoundRect(cellRect, 6f, 6f, cellBgPaint)
                    }

                    textPaint.color = when {
                        isSelected -> Color.parseColor("#FFE082")
                        isHidden -> Color.parseColor("#6E7681")
                        color != null -> Color.WHITE
                        else -> Color.parseColor("#30363D")
                    }
                    canvas.drawText(ch.toString(), centerX, centerY + baselineOffset, textPaint)

                    if (isSelected) {
                        val lineY = top + cellHeight - highlightUnderlinePaint.strokeWidth
                        canvas.drawLine(
                            left + 2f,
                            lineY,
                            left + cellWidth - 2f,
                            lineY,
                            highlightUnderlinePaint
                        )
                    }
                } else if (col < BrailleRenderer.GRID_COLS) {
                    canvas.drawText(ch.toString(), centerX, centerY + baselineOffset, dividerPaint)
                } else if (col >= BrailleRenderer.HUD_START_COL) {
                    textPaint.color = Color.parseColor("#C9D1D9")
                    canvas.drawText(ch.toString(), centerX, centerY + baselineOffset, textPaint)
                }
            }
        }

        // Visual burst flash when Display Bursts option is enabled
        if (burstCells.isNotEmpty() && SystemClock.uptimeMillis() < burstExpiresAtMs) {
            for (pos in burstCells) {
                val displayRow = pos.row - current.viewportTop
                if (displayRow in 0 until BrailleRenderer.LINES) {
                    val left = gridLeft + (pos.col * 2) * cellWidth
                    val top = gridTop + displayRow * cellHeight
                    val cx = left + cellWidth / 2f
                    val cy = top + cellHeight / 2f
                    val radius = min(cellWidth, cellHeight) * 0.45f
                    canvas.drawCircle(cx, cy, radius, burstPaint)
                }
            }
        }

        // Cursor outline
        val cLeft = gridLeft + current.cursorDisplayCol * cellWidth
        val cTop = gridTop + current.cursorDisplayRow * cellHeight
        cellRect.set(cLeft + 1f, cTop + 1f, cLeft + cellWidth - 1f, cTop + cellHeight - 1f)
        canvas.drawRoundRect(cellRect, 4f, 4f, cursorPaint)

        // Plain-text footer for sighted QA / testing
        val footerY = hudBottom + (availH - gridAreaH) * 0.65f
        hudHintPaint.textSize = min(width * 0.025f, (availH - gridAreaH) * 0.5f).coerceAtLeast(12f)
        val footer =
            "SCORE: ${current.hudPlainLines[1]}  |  GRP: ${current.hudPlainLines[4]}  |  ${current.hudPlainLines[5]}  |  MODE: ${current.hudPlainLines[8]}  |  Space+M / Menu: Options  |  U Undo"
        canvas.drawText(footer, gridLeft, footerY, hudHintPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val now = SystemClock.uptimeMillis()
            if (now - lastTouchTimeMs < touchDebounceMs) {
                return true
            }
            lastTouchTimeMs = now
            updateGridGeometry(width, height)

            if (useStandardMobileUi) {
                val col = floor((event.x - gridLeft) / cellWidth).toInt()
                val row = floor((event.y - gridTop) / cellHeight).toInt()
                if (row in 0 until engine.rows && col in 0 until engine.cols) {
                    requestFocus()
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onBoardCellTap(row, col)
                    return true
                }
            } else {
                val col = floor((event.x - gridLeft) / cellWidth).toInt()
                val row = floor((event.y - gridTop) / cellHeight).toInt()
                if (row in 0 until BrailleRenderer.LINES && col in 0 until BrailleRenderer.WIDTH) {
                    requestFocus()
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onTouchCell(row, col)
                    return true
                }
            }
        }
        return true
    }

    private fun updateGridGeometry(viewW: Int, viewH: Int) {
        if (viewW <= 0 || viewH <= 0) return
        if (useStandardMobileUi) {
            val boardRows = engine.rows
            val boardCols = engine.cols
            val pad = min(viewW, viewH) * 0.03f
            val availW = (viewW - pad * 2f).coerceAtLeast(1f)
            val availH = (viewH - pad * 2f).coerceAtLeast(1f)
            val cellSize = floor(min(availW / boardCols, availH / boardRows)).coerceAtLeast(1f)
            cellWidth = cellSize
            cellHeight = cellSize
            gridLeft = (viewW - boardCols * cellSize) / 2f
            gridTop = (viewH - boardRows * cellSize) / 2f
        } else {
            val padH = viewW * 0.02f
            val padV = viewH * 0.03f
            val availW = (viewW - padH * 2f).coerceAtLeast(1f)
            val availH = (viewH - padV * 2f).coerceAtLeast(1f)
            val gridAreaH = availH * 0.90f
            cellWidth = availW / BrailleRenderer.WIDTH
            cellHeight = gridAreaH / BrailleRenderer.LINES
            gridLeft = padH
            gridTop = padV
        }
    }

    private fun virtualIdAtPoint(x: Float, y: Float): Int {
        val mobile = useStandardMobileUi
        val visibleRows = if (mobile) engine.rows else BrailleRenderer.LINES
        val rawCol = floor((x - gridLeft) / cellWidth).toInt()
        val rawRow = floor((y - gridTop) / cellHeight).toInt()
        if (rawRow !in 0 until visibleRows) return INVALID_VIRTUAL_ID
        val boardCol = if (mobile) {
            if (rawCol !in 0 until engine.cols) return INVALID_VIRTUAL_ID
            rawCol
        } else {
            if (rawCol !in 0 until BrailleRenderer.GRID_COLS) return INVALID_VIRTUAL_ID
            rawCol / 2
        }
        return virtualIdFor(rawRow, boardCol)
    }

    private fun updateHoveredVirtualId(virtualId: Int) {
        if (hoveredVirtualId == virtualId) return
        val prev = hoveredVirtualId
        hoveredVirtualId = virtualId
        if (virtualId != INVALID_VIRTUAL_ID) {
            sendVirtualAccessibilityEvent(virtualId, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER)
        }
        if (prev != INVALID_VIRTUAL_ID) {
            sendVirtualAccessibilityEvent(prev, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT)
        }
    }

    private fun sendVirtualAccessibilityEvent(virtualViewId: Int, eventType: Int) {
        val p = parent ?: return
        @Suppress("DEPRECATION")
        val event = AccessibilityEvent.obtain(eventType)
        event.packageName = context.packageName
        event.className = "android.view.View"
        event.setSource(this, virtualViewId)
        p.requestSendAccessibilityEvent(this, event)
    }

    private fun notifySubtreeChanged() {
        val p = parent ?: return
        @Suppress("DEPRECATION")
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        event.contentChangeTypes = AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE
        event.packageName = context.packageName
        event.className = MonarchBrailleView::class.java.name
        event.setSource(this)
        p.requestSendAccessibilityEvent(this, event)
    }

    private fun cellParentBounds(rowIndex: Int, boardCol: Int, mobile: Boolean): Rect {
        return if (mobile) {
            val left = (gridLeft + boardCol * cellWidth).toInt()
            val top = (gridTop + rowIndex * cellHeight).toInt()
            val size = cellWidth.toInt().coerceAtLeast(1)
            Rect(left, top, left + size, top + size)
        } else {
            val left = (gridLeft + (boardCol * 2) * cellWidth).toInt()
            val top = (gridTop + rowIndex * cellHeight).toInt()
            val right = (left + cellWidth * 2f).toInt()
            val bottom = (top + cellHeight).toInt()
            Rect(left, top, right, bottom)
        }
    }

    private fun globalBounds(): Rect {
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        return Rect(loc[0], loc[1], loc[0] + width, loc[1] + height)
    }

    private fun virtualIdFor(rowIndex: Int, boardCol: Int): Int =
        VIRTUAL_ID_BASE + rowIndex * engine.cols + boardCol

    private fun cellFromVirtualId(id: Int, visibleRows: Int): Pair<Int, Int>? {
        val idx = id - VIRTUAL_ID_BASE
        if (idx < 0) return null
        val row = idx / engine.cols
        val col = idx % engine.cols
        if (row !in 0 until visibleRows || col !in 0 until engine.cols) return null
        return row to col
    }

    private fun bubbleTint(
        color: BubbleColor,
        hidden: Boolean,
        selected: Boolean,
        grayscale: Boolean
    ): Int {
        if (hidden) return Color.parseColor("#1C2128")
        if (grayscale) {
            val hex = when (color) {
                BubbleColor.BLUE -> if (selected) "#6E7681" else "#373E47"
                BubbleColor.GREEN -> if (selected) "#8B949E" else "#484F58"
                BubbleColor.PURPLE -> if (selected) "#A3AAB3" else "#5A626C"
                BubbleColor.RED -> if (selected) "#C9D1D9" else "#6B7280"
                BubbleColor.YELLOW -> if (selected) "#E6EDF3" else "#8B949E"
            }
            return Color.parseColor(hex)
        }
        val base = when (color) {
            BubbleColor.BLUE -> if (selected) "#1D4ED8" else "#1E3A5F"
            BubbleColor.GREEN -> if (selected) "#15803D" else "#1B4332"
            BubbleColor.PURPLE -> if (selected) "#7E22CE" else "#3B1D5E"
            BubbleColor.RED -> if (selected) "#B91C1C" else "#5C1E24"
            BubbleColor.YELLOW -> if (selected) "#A16207" else "#524014"
        }
        return Color.parseColor(base)
    }

    companion object {
        private const val TAG = "BubbleBreakerView"
        private const val BURST_DURATION_MS = 180L
        private const val INVALID_VIRTUAL_ID = Int.MIN_VALUE
        private const val VIRTUAL_ID_BASE = 1000
        const val SELF_BRAILLING_WIDGET_CLASS =
            "com.humanware.keysoftsdk.selfbrailling.widget.SelfBraillingWidget"
        const val SELF_BRAILLING_WIDGET_VIEW_ID = "SelfBraillingWidget"
        const val MONARCH_DOUBLE_TAP_ACTION = 0x69420321
        const val MONARCH_SINGLE_TAP_ACTION = 0x69420322
        const val EXTRA_X_POINT = "X_POINT"
        const val EXTRA_Y_POINT = "Y_POINT"
        const val TOUCH_DEBOUNCE_MS = 120L
    }
}

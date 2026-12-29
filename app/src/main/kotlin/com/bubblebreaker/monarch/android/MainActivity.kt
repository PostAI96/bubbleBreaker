package com.bubblebreaker.monarch.android

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.bubblebreaker.monarch.R
import com.bubblebreaker.monarch.core.BrailleRenderer
import com.bubblebreaker.monarch.core.DisplayMode
import com.bubblebreaker.monarch.core.FeedbackEvent
import com.bubblebreaker.monarch.core.GameEngine
import com.bubblebreaker.monarch.core.InputController
import com.bubblebreaker.monarch.core.SoundEffect

class MainActivity : Activity() {

    private lateinit var store: PreferencesStore
    private lateinit var engine: GameEngine
    private lateinit var controller: InputController
    private lateinit var selfBraillingClient: SelfBraillingClient
    private lateinit var audio: AudioFeedbackManager
    private lateinit var accessibilityManager: AccessibilityManager
    private lateinit var brailleView: MonarchBrailleView
    private lateinit var displayBridge: MonarchDisplayBridge
    private lateinit var mobileTopBar: LinearLayout
    private lateinit var mobileStatusText: TextView
    private lateinit var mobileSoftKeyBar: LinearLayout
    private lateinit var mobileUndoButton: Button
    private lateinit var floatingMenuButton: Button
    private val chordDecoder = BrailleChordDecoder()
    private var pendingMenuAction: String? = null

    private val isMonarchDevice: Boolean
        get() = Build.MODEL.contains("Monarch", ignoreCase = true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        accessibilityManager = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        store = PreferencesStore(this)
        val initialSettings = store.loadSettings()
        val initialStats = store.loadStats()

        engine = GameEngine(
            initialMode = initialSettings.gameMode,
            initialPreset = initialSettings.gridPreset
        )
        controller = InputController(
            engine = engine,
            renderer = BrailleRenderer(),
            settings = initialSettings,
            stats = initialStats
        )
        selfBraillingClient = SelfBraillingClient(
            context = this,
            onConnected = {
                runOnUiThread {
                    renderCurrentFrame()
                }
            }
        )
        audio = AudioFeedbackManager(
            context = this,
            speechOverride = { text ->
                if (isMonarchDevice) {
                    selfBraillingClient.announceText(text)
                } else {
                    if (accessibilityManager.isEnabled) {
                        brailleView.announceForAccessibility(text)
                    }
                    true
                }
            },
            enableFallbackTts = isMonarchDevice
        ).apply {
            soundEffectsEnabled = initialSettings.playSounds
            soundTheme = initialSettings.soundTheme
        }

        brailleView = MonarchBrailleView(
            context = this,
            engine = engine,
            getActiveFilter = { controller.activeFilter },
            getSettings = { controller.settings },
            isMonarchEnvironment = isMonarchDevice,
            onTouchCell = { row, col ->
                applyEvents(controller.onTouchCell(row, col))
            },
            onBoardCellTap = { boardRow, boardCol ->
                applyEvents(controller.onBoardCellTap(boardRow, boardCol))
            },
            onWidgetFocused = {
                renderCurrentFrame()
            },
            onActivateAction = {
                applyEvents(controller.onPopOrSelect())
            }
        )
        displayBridge = MonarchSelfBraillingBridge(
            brailleView = brailleView,
            selfBraillingClient = selfBraillingClient,
            hasSelectionProvider = { engine.selectedCluster.isNotEmpty() },
            showCursorPinProvider = { controller.settings.showCursorPin }
        )

        val dp = resources.displayMetrics.density
        val padH = (12 * dp).toInt()
        val padV = (8 * dp).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0E1116"))
            setOnApplyWindowInsetsListener { v, insets ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val bars = insets.getInsets(WindowInsets.Type.systemBars())
                    v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                } else {
                    @Suppress("DEPRECATION")
                    v.setPadding(
                        insets.systemWindowInsetLeft,
                        insets.systemWindowInsetTop,
                        insets.systemWindowInsetRight,
                        insets.systemWindowInsetBottom
                    )
                }
                insets
            }
        }

        mobileStatusText = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.WHITE)
            isFocusable = true
            gravity = Gravity.CENTER_VERTICAL
        }
        mobileTopBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#161B22"))
            setPadding(padH, padV, padH, padV)
            addView(
                mobileStatusText,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
        root.addView(
            mobileTopBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val boardContainer = FrameLayout(this)
        boardContainer.addView(
            brailleView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // Floating Menu button for Monarch Braille mode (hidden from a11y on Monarch).
        floatingMenuButton = Button(this).apply {
            text = "☰ Menu"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#CC1F2937"))
            contentDescription = "Menu"
            importantForAccessibility = if (isMonarchDevice) {
                View.IMPORTANT_FOR_ACCESSIBILITY_NO
            } else {
                View.IMPORTANT_FOR_ACCESSIBILITY_YES
            }
            setOnClickListener { openMenu() }
        }
        val btnParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END
        ).apply {
            setMargins(12, 12, 12, 12)
        }
        boardContainer.addView(floatingMenuButton, btnParams)

        root.addView(
            boardContainer,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        // Classic Windows Mobile bottom two-button soft-key bar (Standard Mobile mode only).
        val dividerPx = (1 * dp).toInt().coerceAtLeast(1)
        val softKeyMinHeight = (52 * dp).toInt()
        mobileUndoButton = Button(this).apply {
            text = "Undo Move"
            isAllCaps = false
            textSize = 16f
            minHeight = softKeyMinHeight
            contentDescription = "Undo Move"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#161B22"))
            setOnClickListener { applyEvents(controller.onUndo()) }
        }
        val mobileMoreOptionsButton = Button(this).apply {
            text = "Menu"
            isAllCaps = false
            textSize = 16f
            minHeight = softKeyMinHeight
            contentDescription = "Menu"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#161B22"))
            setOnClickListener { openMenu() }
        }
        val softKeyButtonsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#161B22"))
            addView(
                mobileUndoButton,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            addView(
                View(this@MainActivity).apply {
                    setBackgroundColor(Color.parseColor("#30363D"))
                },
                LinearLayout.LayoutParams(dividerPx, LinearLayout.LayoutParams.MATCH_PARENT)
            )
            addView(
                mobileMoreOptionsButton,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
        }
        mobileSoftKeyBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                View(this@MainActivity).apply {
                    setBackgroundColor(Color.parseColor("#30363D"))
                },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dividerPx)
            )
            addView(
                softKeyButtonsRow,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
        root.addView(
            mobileSoftKeyBar,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(root)
        updateDisplayModeChrome(initialSettings.displayMode)
        brailleView.requestFocus()
        renderCurrentFrame()
        if (isMonarchDevice) {
            audio.speak(getString(R.string.board_ready))
        }
    }

    override fun onResume() {
        super.onResume()
        syncSettingsFromStore()
        if (isMonarchDevice) {
            selfBraillingClient.bind()
        }
        brailleView.requestFocus()
        renderCurrentFrame()
        pendingMenuAction?.let { action ->
            pendingMenuAction = null
            brailleView.post {
                when (action) {
                    MenuActivity.RESULT_ACTION_UNDO -> applyEvents(controller.onUndo())
                    MenuActivity.RESULT_ACTION_NEW_GAME -> applyEvents(controller.resetBoard())
                }
            }
        }
    }

    override fun onPause() {
        if (isMonarchDevice) {
            selfBraillingClient.unbind()
        }
        super.onPause()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_MENU) {
            syncSettingsFromStore()
            if (resultCode == RESULT_OK && data != null) {
                pendingMenuAction = data.getStringExtra(MenuActivity.EXTRA_RESULT_ACTION)
            }
            renderCurrentFrame()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode

        if (chordDecoder.isPerkinsKey(keyCode)) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.repeatCount == 0) {
                    chordDecoder.onKeyDown(keyCode)
                }
                return true
            } else if (event.action == KeyEvent.ACTION_UP) {
                val mask = chordDecoder.onKeyUp(keyCode)
                if (mask != null) {
                    applyEvents(controller.onDotChord(mask))
                }
                return true
            }
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            if (handleHardwareKeyDown(keyCode, event)) {
                return true
            }
        } else if (event.action == KeyEvent.ACTION_UP) {
            when (keyCode) {
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_SPACE -> return true
            }
        }

        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (handleHardwareKeyDown(keyCode, event)) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyMultiple(keyCode: Int, repeatCount: Int, event: KeyEvent): Boolean {
        val chars = event.characters
        if (!chars.isNullOrEmpty()) {
            val events = controller.onImeInput(chars)
            if (events.isNotEmpty()) {
                applyEvents(events)
                return true
            }
            var handled = false
            for (ch in chars) {
                val charEvents = routeUnicodeChar(ch)
                if (charEvents.isNotEmpty()) {
                    applyEvents(charEvents)
                    handled = true
                }
            }
            if (handled) return true
        }
        return super.onKeyMultiple(keyCode, repeatCount, event)
    }

    private fun handleHardwareKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_F10) {
            openMenu()
            return true
        }

        val events: List<FeedbackEvent> = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> controller.onDpad(-1, 0)
            KeyEvent.KEYCODE_DPAD_DOWN -> controller.onDpad(1, 0)
            KeyEvent.KEYCODE_DPAD_LEFT -> controller.onDpad(0, -1)
            KeyEvent.KEYCODE_DPAD_RIGHT -> controller.onDpad(0, 1)
            KeyEvent.KEYCODE_SPACE -> controller.onSpace()
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_DPAD_CENTER -> controller.onPopOrSelect()
            KeyEvent.KEYCODE_DEL -> controller.onSingleDot(7)
            KeyEvent.KEYCODE_BACK -> {
                val (consumed, backEvents) = controller.onBackKey()
                if (consumed) {
                    applyEvents(backEvents)
                    return true
                }
                return false
            }
            KeyEvent.KEYCODE_1 -> controller.onSingleDot(1)
            KeyEvent.KEYCODE_2 -> controller.onSingleDot(2)
            KeyEvent.KEYCODE_3 -> controller.onSingleDot(3)
            KeyEvent.KEYCODE_4 -> controller.onSingleDot(4)
            KeyEvent.KEYCODE_5 -> controller.onSingleDot(5)
            KeyEvent.KEYCODE_6 -> controller.onSingleDot(6)
            KeyEvent.KEYCODE_7 -> controller.onSingleDot(7)
            KeyEvent.KEYCODE_8 -> controller.onSingleDot(8)
            KeyEvent.KEYCODE_B -> controller.onLetterCommand('b')
            KeyEvent.KEYCODE_G -> controller.onLetterCommand('g')
            KeyEvent.KEYCODE_P -> controller.onLetterCommand('p')
            KeyEvent.KEYCODE_R -> controller.onLetterCommand('r')
            KeyEvent.KEYCODE_Y -> controller.onLetterCommand('y')
            KeyEvent.KEYCODE_E -> controller.onLetterCommand('e')
            KeyEvent.KEYCODE_U -> controller.onLetterCommand('u')
            KeyEvent.KEYCODE_M -> controller.onLetterCommand('m')
            KeyEvent.KEYCODE_V -> controller.onLetterCommand('v')
            else -> {
                val ch = event.unicodeChar.toChar()
                if (ch.code != 0) routeUnicodeChar(ch) else emptyList()
            }
        }

        if (events.isNotEmpty()) {
            applyEvents(events)
            return true
        }
        return false
    }

    private fun routeUnicodeChar(ch: Char): List<FeedbackEvent> {
        val brailleMask = BrailleChordDecoder.extractBrailleDotMask(ch)
        if (brailleMask != null) {
            return controller.onDotChord(brailleMask)
        }
        return when (ch) {
            ' ' -> controller.onSpace()
            '\n', '\r' -> controller.onPopOrSelect()
            else -> controller.onLetterCommand(ch)
        }
    }

    private fun openMenu() {
        audio.playSound(SoundEffect.MENU_POP)
        val intent = Intent(this, MenuActivity::class.java).apply {
            putExtra(MenuActivity.EXTRA_SCREEN, MenuActivity.SCREEN_MAIN)
            putExtra(MenuActivity.EXTRA_IN_PROGRESS_GAME, engine.hasValidMoves())
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQUEST_MENU)
    }

    private fun showNewGameConfirmation() {
        audio.playSound(SoundEffect.MSG_BOX)
        AlertDialog.Builder(this)
            .setTitle("New Game?")
            .setMessage("Do you really want to begin a new game?")
            .setPositiveButton("New Game") { _, _ ->
                applyEvents(controller.resetBoard())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun syncSettingsFromStore() {
        val latest = store.loadSettings()
        controller.settings = latest
        controller.stats = store.loadStats()
        audio.soundEffectsEnabled = latest.playSounds
        audio.soundTheme = latest.soundTheme
        updateDisplayModeChrome(latest.displayMode)

        if (engine.preset != latest.gridPreset) {
            engine.setGridPreset(latest.gridPreset, saveUndo = false)
        }
        if (engine.mode != latest.gameMode) {
            engine.setMode(latest.gameMode, saveUndo = false)
        }
    }

    private fun updateDisplayModeChrome(mode: DisplayMode) {
        val mobile = mode == DisplayMode.STANDARD_MOBILE
        mobileTopBar.visibility = if (mobile) View.VISIBLE else View.GONE
        mobileSoftKeyBar.visibility = if (mobile) View.VISIBLE else View.GONE
        floatingMenuButton.visibility = if (mobile) View.GONE else View.VISIBLE
    }

    private fun applyEvents(events: List<FeedbackEvent>) {
        if (events.any { it is FeedbackEvent.RequestNewGameConfirmation }) {
            showNewGameConfirmation()
            return
        }

        // Persist updated mode/grid settings if toggled via quick shortcuts (M / V)
        val currentSettings = controller.settings
        if (currentSettings.gameMode != engine.mode || currentSettings.gridPreset != engine.preset) {
            val synced = currentSettings.copy(gameMode = engine.mode, gridPreset = engine.preset)
            controller.settings = synced
            store.saveSettings(synced)
        }

        // Visual burst flash when a pop event occurred
        val didPop = events.any {
            it is FeedbackEvent.PlaySound &&
                (it.effect == SoundEffect.POP || it.effect == SoundEffect.BIG_POP)
        }
        if (didPop) {
            brailleView.triggerBurst(controller.lastPoppedCells, controller.lastPoppedColor)
        }

        // Persist stats on game over / board clear
        val gameEnded = events.any {
            it is FeedbackEvent.PlaySound &&
                (it.effect == SoundEffect.GAME_OVER || it.effect == SoundEffect.BOARD_CLEAR)
        }
        if (gameEnded) {
            store.saveStats(controller.stats)
        }

        renderCurrentFrame()
        audio.dispatch(events)
    }

    private fun renderCurrentFrame() {
        val frame = controller.currentFrame()
        if (controller.settings.displayMode == DisplayMode.STANDARD_MOBILE) {
            val groupSize = engine.selectedCluster.size
            val status = if (groupSize > 0) {
                "Score: ${engine.score}  •  Group $groupSize (+${engine.selectedPoints})"
            } else {
                "Score: ${engine.score}  •  ${engine.mode.displayName}"
            }
            mobileStatusText.text = status
            mobileStatusText.contentDescription = if (groupSize > 0) {
                "Score ${engine.score}, selected group of $groupSize for ${engine.selectedPoints} points"
            } else {
                "Score ${engine.score}, mode ${engine.mode.displayName}"
            }
            mobileUndoButton.isEnabled = engine.canUndo
            mobileUndoButton.alpha = if (engine.canUndo) 1.0f else 0.45f
            brailleView.updateFrame(frame)
        } else {
            displayBridge.renderFrame(frame)
        }
    }

    override fun onDestroy() {
        chordDecoder.reset()
        selfBraillingClient.release()
        audio.release()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_MENU = 1001
    }
}

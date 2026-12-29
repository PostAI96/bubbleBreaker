package com.bubblebreaker.monarch.android

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import com.bubblebreaker.monarch.core.BreakerSet
import com.bubblebreaker.monarch.core.CoordinateFormat
import com.bubblebreaker.monarch.core.DisplayMode
import com.bubblebreaker.monarch.core.GameMode
import com.bubblebreaker.monarch.core.GameSettings
import com.bubblebreaker.monarch.core.GridPreset
import com.bubblebreaker.monarch.core.SoundEffect
import com.bubblebreaker.monarch.core.SoundTheme
import com.bubblebreaker.monarch.core.SpeechOrder

class MenuActivity : Activity() {

    private lateinit var store: PreferencesStore
    private lateinit var soundPlayer: SoundEffectsPlayer
    private lateinit var headerView: TextView
    private lateinit var contentContainer: FrameLayout
    private lateinit var leftSoftKey: Button
    private lateinit var rightSoftKey: Button
    private lateinit var screen: String
    private var hasInProgressGame: Boolean = false

    private data class MenuEntry(val label: String, val onSelect: () -> Unit)

    private var entries: List<MenuEntry> = emptyList()
    private var mainListView: ListView? = null

    private inner class SoundSpinner(context: Context) : Spinner(context, MODE_DIALOG) {
        override fun performClick(): Boolean {
            playUiSound(SoundEffect.MENU_POP)
            return super.performClick()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        store = PreferencesStore(this)
        soundPlayer = SoundEffectsPlayer.getInstance(this)
        screen = intent.getStringExtra(EXTRA_SCREEN) ?: SCREEN_MAIN
        hasInProgressGame = intent.getBooleanExtra(EXTRA_IN_PROGRESS_GAME, false)

        val dp = resources.displayMetrics.density
        val dividerPx = (1 * dp).toInt().coerceAtLeast(1)
        val softKeyMinHeight = (52 * dp).toInt()
        val headerPadH = (16 * dp).toInt()
        val headerPadV = (12 * dp).toInt()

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

        headerView = TextView(this).apply {
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FFD166"))
            setBackgroundColor(Color.parseColor("#161B22"))
            setPadding(headerPadH, headerPadV, headerPadH, headerPadV)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                isAccessibilityHeading = true
            }
        }
        root.addView(
            headerView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(
            dividerView(Color.parseColor("#30363D")),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dividerPx)
        )

        contentContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0E1116"))
        }
        root.addView(
            contentContainer,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        // Classic Windows Mobile two-button bottom Soft-Key Bar
        leftSoftKey = Button(this).apply {
            isAllCaps = false
            textSize = 16f
            minHeight = softKeyMinHeight
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#161B22"))
        }
        rightSoftKey = Button(this).apply {
            text = "Close"
            contentDescription = "Close"
            isAllCaps = false
            textSize = 16f
            minHeight = softKeyMinHeight
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#161B22"))
            setOnClickListener { closeMenu() }
        }
        val softKeyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#161B22"))
            addView(
                leftSoftKey,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
            addView(
                dividerView(Color.parseColor("#30363D")),
                LinearLayout.LayoutParams(dividerPx, LinearLayout.LayoutParams.MATCH_PARENT)
            )
            addView(
                rightSoftKey,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
        }
        root.addView(
            dividerView(Color.parseColor("#30363D")),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dividerPx)
        )
        root.addView(
            softKeyRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(root)
        refreshScreen()
    }

    override fun onResume() {
        super.onResume()
        refreshScreen()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_F10) {
            closeMenu()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun refreshScreen() {
        when (screen) {
            SCREEN_OPTIONS -> renderOptions()
            SCREEN_STATISTICS -> renderStatistics()
            SCREEN_HELP -> renderHelp()
            SCREEN_ABOUT -> renderAbout()
            else -> renderMain()
        }
    }

    private fun renderMain() {
        title = "Menu"
        headerView.text = "Menu"
        configureSoftKeys(
            leftLabel = "Undo Move",
            leftDesc = "Undo Move",
            onLeft = {
                playUiSound(SoundEffect.MENU_SEL)
                returnAction(RESULT_ACTION_UNDO)
            },
            rightDesc = "Close Menu"
        )

        val items = listOf(
            MenuEntry("Undo Move") {
                playUiSound(SoundEffect.MENU_SEL)
                returnAction(RESULT_ACTION_UNDO)
            },
            MenuEntry("New Game") {
                val settings = store.loadSettings()
                if (settings.confirmEndGame && hasInProgressGame) {
                    confirmNewGame()
                } else {
                    playUiSound(SoundEffect.MENU_SEL, settings)
                    returnAction(RESULT_ACTION_NEW_GAME)
                }
            },
            MenuEntry("Options...") {
                openSubScreen(SCREEN_OPTIONS)
            },
            MenuEntry("Statistics") {
                openSubScreen(SCREEN_STATISTICS)
            },
            MenuEntry("Help") {
                openSubScreen(SCREEN_HELP)
            },
            MenuEntry("About") {
                openSubScreen(SCREEN_ABOUT)
            }
        )
        entries = items

        val listView = ListView(this).apply {
            dividerHeight = 2
            setBackgroundColor(Color.parseColor("#161B22"))
            isFocusable = true
            isFocusableInTouchMode = true
            onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ ->
                entries.getOrNull(position)?.onSelect?.invoke()
            }
            adapter = object : ArrayAdapter<String>(
                this@MenuActivity,
                android.R.layout.simple_list_item_1,
                items.map { it.label }
            ) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val view = super.getView(position, convertView, parent) as TextView
                    view.textSize = 20f
                    view.setTextColor(Color.WHITE)
                    view.setPadding(24, 24, 24, 24)
                    return view
                }
            }
        }
        mainListView = listView
        setContent(listView)
        listView.requestFocus()
    }

    private fun renderOptions() {
        title = "Options"
        headerView.text = "Options"
        configureSoftKeys(
            leftLabel = "OK",
            leftDesc = "OK",
            onLeft = { closeMenu() }
        )

        var current = store.loadSettings()
        val form = newFormContainer()

        form.addView(sectionHeading("Game Options"))

        form.addView(
            makeCheckBox("Play Sounds", current.playSounds) { checked ->
                current = current.copy(playSounds = checked)
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )
        form.addView(
            makeCheckBox("Confirm End Game", current.confirmEndGame) { checked ->
                current = current.copy(confirmEndGame = checked)
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )
        form.addView(
            makeCheckBox("Display Bursts", current.displayBursts) { checked ->
                current = current.copy(displayBursts = checked)
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )
        form.addView(
            makeCheckBox("Guest Mode", current.guestMode) { checked ->
                current = current.copy(guestMode = checked)
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )

        form.addView(
            makeSpinnerRow(
                label = "Game Style:",
                options = GameMode.entries.map { it.displayName },
                initialIndex = current.gameMode.ordinal
            ) { idx ->
                current = current.copy(gameMode = GameMode.entries[idx])
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )
        form.addView(
            makeSpinnerRow(
                label = "Breaker Set:",
                options = BreakerSet.entries.map { it.displayName },
                initialIndex = current.breakerSet.ordinal
            ) { idx ->
                current = current.copy(breakerSet = BreakerSet.entries[idx])
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )
        form.addView(
            makeSpinnerRow(
                label = "Sound Theme:",
                options = SoundTheme.entries.map { it.displayName },
                initialIndex = current.soundTheme.ordinal
            ) { idx ->
                current = current.copy(soundTheme = SoundTheme.entries[idx])
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )

        form.addView(sectionHeading("Accessibility & Display", topMarginDp = 18))

        form.addView(
            makeSpinnerRow(
                label = "Display Mode:",
                options = DisplayMode.entries.map { it.displayName },
                initialIndex = current.displayMode.ordinal
            ) { idx ->
                current = current.copy(displayMode = DisplayMode.entries[idx])
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )
        form.addView(
            makeSpinnerRow(
                label = "Grid Size:",
                options = GridPreset.entries.map { it.displayName },
                initialIndex = current.gridPreset.ordinal
            ) { idx ->
                current = current.copy(gridPreset = GridPreset.entries[idx])
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )
        form.addView(
            makeSpinnerRow(
                label = "Coordinate Format:",
                options = CoordinateFormat.entries.map { it.displayName },
                initialIndex = current.coordinateFormat.ordinal
            ) { idx ->
                current = current.copy(coordinateFormat = CoordinateFormat.entries[idx])
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )
        form.addView(
            makeSpinnerRow(
                label = "Speech Order:",
                options = SpeechOrder.entries.map { it.displayName },
                initialIndex = current.speechOrder.ordinal
            ) { idx ->
                current = current.copy(speechOrder = SpeechOrder.entries[idx])
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )

        form.addView(
            makeCheckBox("Speak Coordinates on Select", current.speakCoordsOnSelect) { checked ->
                current = current.copy(speakCoordsOnSelect = checked)
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )
        form.addView(
            makeCheckBox("Cursor Indicator Pin", current.showCursorPin) { checked ->
                current = current.copy(showCursorPin = checked)
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )
        form.addView(
            makeCheckBox("Single-Tap Pop", current.singleTapPop) { checked ->
                current = current.copy(singleTapPop = checked)
                store.saveSettings(current)
                playUiSound(SoundEffect.MENU_SEL, current)
            }
        )

        mainListView = null
        setContent(wrapInScrollView(form))
    }

    private fun renderStatistics() {
        title = "Bubble Breaker Statistics"
        headerView.text = "Bubble Breaker Statistics"
        val stats = store.loadStats()

        configureSoftKeys(
            leftLabel = "Reset",
            leftDesc = "Reset Statistics",
            onLeft = {
                playUiSound(SoundEffect.MSG_BOX)
                AlertDialog.Builder(this)
                    .setTitle("Reset Statistics?")
                    .setMessage("Do you really want to reset your statistics?")
                    .setPositiveButton("Reset") { _, _ ->
                        playUiSound(SoundEffect.MENU_SEL)
                        stats.reset()
                        store.saveStats(stats)
                        contentContainer.announceForAccessibility("Statistics reset")
                        refreshScreen()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        )

        val dp = resources.displayMetrics.density
        val pad = (12 * dp).toInt()
        val form = newFormContainer()

        val tableCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#161B22"))
            setPadding(pad, pad, pad, pad)
        }

        // Column header row matching RT_DIALOG 1060
        tableCard.addView(
            statsRow(
                col1 = "Style",
                col2 = "Games",
                col3 = "Average",
                col4 = "High",
                isHeader = true
            )
        )
        tableCard.addView(
            dividerView(Color.parseColor("#30363D")),
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (1 * dp).toInt().coerceAtLeast(1)
            ).apply {
                topMargin = (6 * dp).toInt()
                bottomMargin = (6 * dp).toInt()
            }
        )

        for (mode in GameMode.entries) {
            val st = stats.get(mode)
            val row = statsRow(
                col1 = mode.displayName,
                col2 = st.gamesPlayed.toString(),
                col3 = st.averageScore.toString(),
                col4 = st.highScore.toString(),
                isHeader = false
            ).apply {
                isFocusable = true
                contentDescription =
                    "${mode.displayName}: Games ${st.gamesPlayed}, Average ${st.averageScore}, High ${st.highScore}"
            }
            tableCard.addView(row)
        }

        form.addView(tableCard)
        mainListView = null
        setContent(wrapInScrollView(form))
    }

    private fun renderHelp() {
        title = "Bubble Breaker Help"
        headerView.text = "Bubble Breaker Help"
        configureSoftKeys(
            leftLabel = "OK",
            leftDesc = "OK",
            onLeft = { closeMenu() }
        )

        val dp = resources.displayMetrics.density
        val cardPad = (14 * dp).toInt()
        val form = newFormContainer()

        val rawLines = try {
            assets.open("help.txt").bufferedReader(Charsets.UTF_8).use { it.readLines() }
        } catch (_: Exception) {
            listOf(
                "## Bubble Breaker Help",
                "Help text could not be loaded."
            )
        }

        var currentCard: LinearLayout? = null
        var firstHeading = true

        fun ensureCard(): LinearLayout {
            currentCard?.let { return it }
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#161B22"))
                setPadding(cardPad, cardPad, cardPad, (6 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (8 * dp).toInt()
                }
            }
            form.addView(card)
            currentCard = card
            return card
        }

        for (raw in rawLines) {
            val line = raw.trim()
            if (line.isEmpty()) {
                currentCard = null
                continue
            }
            when {
                line.startsWith("## ") -> {
                    currentCard = null
                    val topMargin = if (firstHeading) 0 else 16
                    firstHeading = false
                    form.addView(sectionHeading(line.removePrefix("## ").trim(), topMarginDp = topMargin))
                }
                line.startsWith("### ") -> {
                    currentCard = null
                    val sub = TextView(this).apply {
                        text = line.removePrefix("### ").trim()
                        textSize = 17f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(Color.parseColor("#C9D1D9"))
                        setPadding(0, (10 * dp).toInt(), 0, (6 * dp).toInt())
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            isAccessibilityHeading = true
                        }
                    }
                    form.addView(sub)
                }
                else -> {
                    val card = ensureCard()
                    val displayText = if (line.startsWith("- ")) {
                        "• " + line.removePrefix("- ").trim()
                    } else {
                        line
                    }
                    val tv = TextView(this).apply {
                        text = displayText
                        textSize = 16f
                        setTextColor(Color.WHITE)
                        setLineSpacing(0f, 1.2f)
                        isFocusable = true
                        setPadding(0, 0, 0, (8 * dp).toInt())
                    }
                    card.addView(tv)
                }
            }
        }

        mainListView = null
        setContent(wrapInScrollView(form))
    }

    private fun renderAbout() {
        title = "About Bubble Breaker"
        headerView.text = "About Bubble Breaker"
        configureSoftKeys(
            leftLabel = "OK",
            leftDesc = "OK",
            onLeft = { closeMenu() }
        )

        val dp = resources.displayMetrics.density
        val pad = (14 * dp).toInt()
        val form = newFormContainer()

        val titleCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#161B22"))
            setPadding(pad, pad, pad, pad)
            addView(infoLine("Bubble Breaker Monarch v1.0.0", bold = true, color = "#FFD166"))
            addView(infoLine("Accessible clean-room recreation of Windows Mobile Bubble Breaker for APH Monarch & Android"))
            addView(infoLine("Sound themes for PocketPC 2003, Windows Mobile 5, and Windows Mobile 6"))
        }
        form.addView(titleCard)

        val controlsHeading = sectionHeading("Quick Controls", topMarginDp = 16)
        form.addView(controlsHeading)

        val controlsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#161B22"))
            setPadding(pad, pad, pad, pad)
            addView(infoLine("D-Pad: Move cursor across rows and columns with spoken coordinates"))
            addView(infoLine("Single-dot mode: Dots 1-5 filter color, Dot 6 clear, Dot 7 new game, Space select, Dot 8 or Enter pop"))
            addView(infoLine("Chords: B G P R Y filter colors, E clear filter, U undo, M cycle mode, V grid size, Space+M menu"))
            addView(infoLine("Touch: First tap selects a cluster, second tap pops it"))
        }
        form.addView(controlsCard)

        mainListView = null
        setContent(wrapInScrollView(form))
    }

    private fun configureSoftKeys(
        leftLabel: String,
        leftDesc: String,
        onLeft: () -> Unit,
        rightDesc: String = "Close"
    ) {
        leftSoftKey.text = leftLabel
        leftSoftKey.contentDescription = leftDesc
        leftSoftKey.setOnClickListener { onLeft() }
        rightSoftKey.text = "Close"
        rightSoftKey.contentDescription = rightDesc
    }

    private fun newFormContainer(): LinearLayout {
        val dp = resources.displayMetrics.density
        val pad = (16 * dp).toInt()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
    }

    private fun wrapInScrollView(child: View): ScrollView {
        return ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.parseColor("#0E1116"))
            addView(
                child,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
    }

    private fun setContent(view: View) {
        contentContainer.removeAllViews()
        contentContainer.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }

    private fun sectionHeading(text: String, topMarginDp: Int = 0): TextView {
        val dp = resources.displayMetrics.density
        return TextView(this).apply {
            this.text = text
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FFD166"))
            setPadding(0, (topMarginDp * dp).toInt(), 0, (6 * dp).toInt())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                isAccessibilityHeading = true
            }
        }
    }

    private fun makeCheckBox(
        label: String,
        initialChecked: Boolean,
        onToggle: (Boolean) -> Unit
    ): CheckBox {
        val dp = resources.displayMetrics.density
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked)
        )
        val tint = ColorStateList(
            states,
            intArrayOf(Color.parseColor("#FFD166"), Color.parseColor("#8B949E"))
        )
        return CheckBox(this).apply {
            text = label
            textSize = 18f
            setTextColor(Color.WHITE)
            buttonTintList = tint
            isChecked = initialChecked
            minHeight = (48 * dp).toInt()
            setPadding((8 * dp).toInt(), (8 * dp).toInt(), (8 * dp).toInt(), (8 * dp).toInt())
            setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
        }
    }

    private fun makeSpinnerRow(
        label: String,
        options: List<String>,
        initialIndex: Int,
        onChanged: (Int) -> Unit
    ): LinearLayout {
        val dp = resources.displayMetrics.density
        val minH = (48 * dp).toInt()

        val spinner = SoundSpinner(this).apply {
            id = View.generateViewId()
            prompt = label.removeSuffix(":")
            minimumHeight = minH
            setBackgroundColor(Color.parseColor("#21262D"))
            setPadding((8 * dp).toInt(), 0, (8 * dp).toInt(), 0)
            adapter = object : ArrayAdapter<String>(
                this@MenuActivity,
                android.R.layout.simple_spinner_item,
                options
            ) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val tv = super.getView(position, convertView, parent) as TextView
                    tv.textSize = 16f
                    tv.setTextColor(Color.WHITE)
                    tv.setPadding((8 * dp).toInt(), (10 * dp).toInt(), (8 * dp).toInt(), (10 * dp).toInt())
                    return tv
                }

                override fun getDropDownView(
                    position: Int,
                    convertView: View?,
                    parent: ViewGroup
                ): View {
                    val tv = super.getDropDownView(position, convertView, parent) as TextView
                    tv.textSize = 18f
                    tv.setTextColor(Color.WHITE)
                    tv.setBackgroundColor(Color.parseColor("#161B22"))
                    tv.setPadding((16 * dp).toInt(), (14 * dp).toInt(), (16 * dp).toInt(), (14 * dp).toInt())
                    return tv
                }
            }
            setSelection(initialIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0)), false)
        }

        var lastSelected = initialIndex
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (position == lastSelected) return
                lastSelected = position
                onChanged(position)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        val labelView = TextView(this).apply {
            text = label
            textSize = 17f
            setTextColor(Color.parseColor("#C9D1D9"))
            labelFor = spinner.id
            setPadding(0, (10 * dp).toInt(), (10 * dp).toInt(), (10 * dp).toInt())
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = minH
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (6 * dp).toInt()
            }
            addView(
                labelView,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.45f)
            )
            addView(
                spinner,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.55f)
            )
        }
    }

    private fun statsRow(
        col1: String,
        col2: String,
        col3: String,
        col4: String,
        isHeader: Boolean
    ): LinearLayout {
        val dp = resources.displayMetrics.density
        val textColor = if (isHeader) Color.parseColor("#FFD166") else Color.WHITE
        val style = if (isHeader) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

        fun cell(text: String, weight: Float, align: Int): TextView {
            return TextView(this).apply {
                this.text = text
                textSize = if (isHeader) 15f else 17f
                typeface = style
                setTextColor(textColor)
                gravity = align
                setPadding(0, (8 * dp).toInt(), 0, (8 * dp).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    weight
                )
            }
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(cell(col1, 1.5f, Gravity.START))
            addView(cell(col2, 0.8f, Gravity.END))
            addView(cell(col3, 1.0f, Gravity.END))
            addView(cell(col4, 0.8f, Gravity.END))
        }
    }

    private fun infoLine(text: String, bold: Boolean = false, color: String = "#FFFFFF"): TextView {
        val dp = resources.displayMetrics.density
        return TextView(this).apply {
            this.text = text
            textSize = if (bold) 19f else 16f
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setTextColor(Color.parseColor(color))
            setPadding(0, 0, 0, (8 * dp).toInt())
        }
    }

    private fun dividerView(color: Int): View = View(this).apply { setBackgroundColor(color) }

    private fun playUiSound(effect: SoundEffect, settings: GameSettings = store.loadSettings()) {
        soundPlayer.play(effect, settings.soundTheme, settings.playSounds)
    }

    private fun closeMenu() {
        playUiSound(SoundEffect.MENU_SEL)
        finish()
    }

    private fun confirmNewGame() {
        playUiSound(SoundEffect.MSG_BOX)
        AlertDialog.Builder(this)
            .setTitle("New Game?")
            .setMessage("Do you really want to begin a new game?")
            .setPositiveButton("New Game") { _, _ ->
                returnAction(RESULT_ACTION_NEW_GAME)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openSubScreen(subScreen: String) {
        playUiSound(SoundEffect.MENU_POP)
        startActivity(
            Intent(this, MenuActivity::class.java).apply {
                putExtra(EXTRA_SCREEN, subScreen)
            }
        )
    }

    private fun returnAction(action: String) {
        val data = Intent().putExtra(EXTRA_RESULT_ACTION, action)
        setResult(RESULT_OK, data)
        finish()
    }

    companion object {
        const val EXTRA_SCREEN = "extra_screen"
        const val EXTRA_IN_PROGRESS_GAME = "extra_in_progress_game"
        const val EXTRA_RESULT_ACTION = "extra_result_action"

        const val SCREEN_MAIN = "main"
        const val SCREEN_OPTIONS = "options"
        const val SCREEN_STATISTICS = "statistics"
        const val SCREEN_HELP = "help"
        const val SCREEN_ABOUT = "about"

        const val RESULT_ACTION_UNDO = "action_undo"
        const val RESULT_ACTION_NEW_GAME = "action_new_game"
    }
}

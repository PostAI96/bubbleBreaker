# Bubble Breaker for APH Monarch — Player & Evaluator Guide

**Version:** 1.0.0  
**Platform:** APH Monarch (10-line × 32-cell refreshable tactile braille display running Android / KeySoft)  
**Accessibility Model:** Native KeySoft Self-Brailling (`SelfBraillingWidget`) with simultaneous tactile braille output, KeySoft speech announcements, and themed audio cues.

---

## 1. History of Bubble Breaker

**Bubble Breaker** belongs to the classic *SameGame* family of tile-matching puzzles:

1. ***Chain Shot!* (1985):** Created by Japanese developer Kuniaki Moribe (under the pseudonym *Morisuke*) for PC-98 and Fujitsu FM-7 computers. It introduced the core idea of removing orthogonally connected groups of identical tiles, letting remaining pieces fall with gravity, and awarding quadratically larger scores for bigger groups.
2. ***SameGame* (1992):** Adapted and renamed by Eiji Fukumoto for Unix/X11 and later ported to virtually every desktop, handheld, and mobile operating system.
3. **Windows Mobile *Bubble Breaker* (2003–2009):** Microsoft included **Bubble Breaker** alongside *Solitaire* as a built-in pack-in game on **Pocket PC 2003**, **Windows Mobile 5**, and **Windows Mobile 6**. Its crisp five-color bubble grid, satisfying pop audio, four game styles (`Standard`, `Continuous`, `Shifter`, and `MegaShift`), and iconic system sound cues made it a staple of early handheld gaming.
4. **Accessible *Bubble Breaker* for APH Monarch:** Because classic Bubble Breaker relied entirely on color differentiation and stylus taps, it was historically inaccessible to blind players. This clean-room native Android edition rebuilds the authentic rules, scoring, grid sizes, and classic Pocket PC / Windows Mobile sound themes specifically for the APH Monarch's 10×32 multiline tactile braille display and Perkins keyboard — replacing visual colors with distinct braille tokens, on-demand single-color filters, Dots 7–8 cluster underlines, spoken spatial coordinates, and directional audio feedback.

---

## 2. What Does the `notify` Sound Mean?

The **`notify` sound** (`notify.wav` from the active Windows Mobile sound theme) is the **Horizontal Shift Alert**.

Whenever you pop a group of bubbles, gravity first pulls remaining bubbles straight down inside their columns. Next, depending on the Game Style, bubbles may **also shift horizontally to the right**:

- In **Standard** and **Continuous** modes, **`notify` plays when an entire column becomes empty and columns to its left slide rightward** to close the gap.
- In **Shifter** and **MegaShift** modes, **`notify` plays when any bubble inside any row slides rightward** into an empty space left by a pop.

The `notify` cue fires **75 milliseconds after the pop sound** so you can clearly distinguish a simple vertical drop (`pop` only) from a board-wide horizontal shift (`pop`, then `notify`). For blind and tactile players, it serves as an immediate reminder that bubble positions in nearby columns have moved to the right — saving you from assuming a neighbor stayed in the same column before checking again.

---

## 3. Understanding the Game (For Blind & Tactile Players)

### The Tactile Board Layout (10 Lines × 32 Cells)

The entire Monarch display is divided into two tactile zones separated by a single blank column:

```text
Columns 1–22:  Playable board — 11 columns × 2 cells each ([bubble][⠸])
Column 23:     Blank vertical spacer column (⠀)
Columns 24–32: Vertical Status HUD (9 cells wide)
```

Every playable column uses **two braille cells**:
- The **left cell** holds the bubble color token (or blank `⠀` when empty, or dot 6 `⠠` when hidden by a color filter).
- The **right cell** always displays a vertical divider wall **`⠸` (dots 4-5-6)**. These dividers act like tactile gridlines so your fingers never lose track of column boundaries, even when the board is nearly empty or a color filter hides most bubbles.

#### Vertical Status HUD (Columns 24–32)

| Display Line | HUD Label | Meaning |
|---|---|---|
| Line 1 | `SCORE:` | Score heading |
| Line 2 | e.g. `1,420` | Current score |
| Line 3 | *(blank)* | Spacer |
| Line 4 | `GRP:` | Selected group heading |
| Line 5 | e.g. `5 (+20)` | Highlighted cluster size and point value (`--` if none selected) |
| Line 6 | `FLT: ALL` | Active filter (`FLT: ALL` or e.g. `FLT: 4-R` for Red) |
| Line 7 | *(blank)* | Spacer |
| Line 8 | `MODE:` | Game style heading |
| Line 9 | `Std` / `Cont` / `Shft` / `Mega` | Active Game Style |
| Line 10 | `[UNDO]` | Undo button (also tappable on the tactile surface) |

---

### Bubble Color Tokens

Each of the five bubble colors uses its **first-letter braille contraction** (and shares its filter dot number `1`–`5`):

| Color | Braille Token | Dots | Letter | Single-Dot Filter |
|---|---|---|---|---|
| **Blue** | `⠃` | 1-2 | `B` | Dot 1 |
| **Green** | `⠛` | 1-2-4-5 | `G` | Dot 2 |
| **Purple** | `⠏` | 1-2-3-4 | `P` | Dot 3 |
| **Red** | `⠗` | 1-2-3-5 | `R` | Dot 4 |
| **Yellow** | `⠽` | 1-3-4-5-6 | `Y` | Dot 5 |

Special tactile symbols:
- **Empty cell:** `⠀` (blank)
- **Hidden bubble (filtered out):** `⠠` (Dot 6 placeholder — shows a bubble is physically still there, even though it is not the filtered color)
- **Column divider:** `⠸` (dots 4-5-6 — always raised)
- **Selected cluster underline:** **Dots 7 and 8** raised directly underneath every bubble belonging to the highlighted group
- **Keyboard cursor indicator:** **Dot 8** raised underneath the current cursor cell when no cluster is selected (toggleable via **Options → Cursor Indicator Pin**)

---

### How Matching Works

To form a match, **two or more bubbles of the same color** must touch **orthogonally** — meaning **directly up, down, left, or right** (sharing a flat edge).

- **Diagonals do NOT connect.** A Red bubble at `A1` and a Red bubble at `B2` do not form a pair unless another Red bubble sits at `A2` or `B1` to bridge them.
- **Single isolated bubbles cannot be popped.** Pressing Select on a lone bubble plays the invalid tone (`Default.wav`) and announces `No match`.
- **Two-step Select-Then-Pop:**
  1. **First action (Highlight):** Pressing **Space**, **Dot 8**, **Enter**, or tapping a bubble once selects the entire connected group. Every bubble in that group immediately raises **Dots 7 & 8** so you can physically trace its exact shape across the display, and speech announces its color, size, point value, and coordinates (e.g., *"Red, group of 7, 42 points, row 10, column 1"*).
  2. **Second action (Pop):** Pressing **Dot 8**, **Enter**, **D-Pad Center**, or tapping anywhere inside that highlighted group pops all of those bubbles at once, adds the points to your score, drops bubbles above them downward, and shifts horizontally if applicable (playing the **`notify`** sound when a shift occurs).

---

### Scoring Formula & Strategy

Bubble Breaker rewards **patience and big groups**. The score for popping a group of **`n`** connected bubbles is:

> **Points = n × (n − 1)**

| Group Size (`n`) | Calculation | Points Awarded | Sound Effect |
|---|---|---|---|
| 1 | *(not allowed)* | 0 | `Default.wav` (Invalid) |
| 2 | 2 × 1 | **2** | `pop.wav` |
| 3 | 3 × 2 | **6** | `pop.wav` |
| 4 | 4 × 3 | **12** | `pop.wav` |
| 5 | 5 × 4 | **20** | `pop.wav` |
| 7 | 7 × 6 | **42** | `pop.wav` |
| 10 | 10 × 9 | **90** | `woopop.wav` (Big Pop!) |
| 15 | 15 × 14 | **210** | `woopop.wav` (Big Pop!) |

**Key takeaway:** Popping five separate pairs of 2 gives only `5 × 2 = 10` points, while popping one combined group of 10 gives **90 points** — **nine times more!**

**Tips for blind & tactile players:**
- **Use Color Filters (Dots 1–5)** to scan the whole board for a single color. Non-matching bubbles drop down to a quiet dot-6 placeholder (`⠠`), making large L-shapes, bridges, and near-misses pop out immediately under your fingertips.
- **Keep filters on while popping:** Color filters **persist after you pop a cluster**, so you can safely clear small blocking bubbles of one color while watching how your target color falls into place.
- **Preview before committing:** Highlighting a cluster raises **Dots 7 & 8** across every bubble in the group and does *not* pop it yet. Moving away or clearing selection lets you compare two candidate moves freely.
- **Aim to empty columns in Standard mode** so adjacent columns slide together (watch for the `notify` sound) and bring matching colors into contact.
- **Use Undo freely** if you are learning how gravity and shifting affect the board — Undo even restores a game you accidentally reset with Dot 7.

---

### Gravity, Shifting & the Four Game Styles

After every pop, bubbles fall **straight down** inside their columns to fill empty spaces beneath them. How empty spaces are handled horizontally depends on the **Game Style**:

| Game Style | HUD | Vertical Gravity | Horizontal Shift (triggers `notify`) | Replenish Left? |
|---|---|---|---|---|
| **Standard** | `Std` | Drops down | Entire empty columns collapse rightward | No — ends when no valid moves remain |
| **Continuous** | `Cont` | Drops down | Entire empty columns collapse rightward | **Yes** — new random partial columns (height 2 to full) appear on the left |
| **Shifter** | `Shft` | Drops down | Every bubble shifts right independently **row by row** | No — ends when no valid moves remain |
| **MegaShift** | `Mega` | Drops down | Every bubble shifts right independently **row by row** | **Yes** — empty left columns replenish with new random partial columns |

> **Important note on Shifter & MegaShift:** In row-by-row shifting, a bubble can move horizontally to fill a gap on its right even if the row beneath it is different. Listen for the **`notify`** sound to know that rows or columns shifted rightward after your pop.

---

### Grid Sizes & Auto-Panning Viewport

- **Monarch 10 by 11 (Default):** Fits the entire 10-row × 11-column board on the Monarch display at once with no scrolling. Every new game starts at **`A1`** (row 1, column 1 — top-left corner).
- **Classic 12 by 11 (Pocket PC Original):** Matches the full 12-row × 11-column Pocket PC grid. Because the Monarch shows 10 lines at a time, the viewport starts at the top (**rows 1–10**, cursor at `A1`) and **automatically pans** down to **rows 3–12** when you navigate to row 11 or 12, then pans back up to **rows 1–10** when you move up to row 1 or 2.

---

## 4. Sound Cues & Themes

### Sound Effects Reference

| Event | Audio File | Meaning |
|---|---|---|
| D-Pad Move / Keyboard Select | `nav.wav` | Moved cursor or highlighted a cluster with Space / Dot 8 / Enter |
| Touch Select | `select.wav` | Highlighted a cluster by tapping the tactile surface |
| Small/Medium Pop (2–9 bubbles) | `pop.wav` | Cluster popped and points awarded |
| Big Pop (10+ bubbles) | `woopop.wav` | Large cluster popped (10 or more bubbles) |
| **Horizontal Shift** | **`notify.wav`** | **Columns collapsed right (Standard/Continuous) or rows shifted right (Shifter/MegaShift) — plays 75 ms after the pop** |
| Invalid Action | `Default.wav` | Single isolated bubble (`No match`), empty cell, or Undo with nothing to undo |
| Undo | `undo.wav` | Reverted the previous move, mode change, grid change, or board reset |
| New Board / Normal Game Over | `gameover.wav` | Game ended with no remaining moves (without a new high score), or a new board was requested |
| Board Clear / New High Score | `clear.wav` | Cleared the entire board **or** set a new high score when a game ends |
| Menu Open | `MenuPop.wav` | Opened **Menu**, **Options...**, **Statistics**, **Help**, or **About** |
| Menu Select | `MenuSel.wav` *(or `hwandsw.wav`)* | Activated a menu item or changed a setting (also previews the active sound theme when cycling **Sound Theme**) |
| Confirmation Alert | `msgbox.wav` | Opened a confirmation dialog (**New Game?** or **Reset Statistics?**) |

### Available Sound Themes

Switch themes anytime in **More Options → Options... → Sound Theme**. Each theme supplies its own authentic Windows CE / Windows Mobile system sounds for **`Default.wav` (Invalid)**, **`notify.wav` (Shift)**, **`MenuPop.wav` (Menu Open)**, **`MenuSel.wav`/`hwandsw.wav` (Menu Select)**, and **`msgbox.wav` (Alert)**:

1. **PocketPC 2003** *(default)*
2. **Windows Mobile 5**
3. **Windows Mobile 6**

---

## 5. APH Monarch Keyboard & Touch Controls

### Navigation (Left or Right D-Pad)

| Key | Action |
|---|---|
| **Up / Down Arrow** | Move cursor one row up or down; speaks cell color & coordinates |
| **Left / Right Arrow** | Move cursor one column left or right; speaks cell color & coordinates |

*(Both the Left D-Pad and Right D-Pad are mapped identically on Monarch.)*

### One-Handed Single-Dot Mode (Primary)

| Key / Braille Input | Action |
|---|---|
| **Dot 1** | Toggle **Blue** (`⠃`) filter |
| **Dot 2** | Toggle **Green** (`⠛`) filter |
| **Dot 3** | Toggle **Purple** (`⠏`) filter |
| **Dot 4** | Toggle **Red** (`⠗`) filter |
| **Dot 5** | Toggle **Yellow** (`⠽`) filter |
| **Dot 6** | Clear filter (show all colors) |
| **Dot 7** / **Dots 7+9** / **Backspace** | Request **New Game** (prompts if *Confirm End Game* is On; saves previous board to Undo stack) |
| **Space** / **Dot 9** | Highlight connected cluster at cursor; announces color, group size, points, and coordinates |
| **Dot 8** / **Dots 8+9** / **Enter** / **D-Pad Center** | Pop highlighted cluster (or highlight first if none is selected) |
| **Back** | Clears active filter first; if no filter, clears active selection; otherwise exits |

### Perkins Braille Chords & Letter Commands

| Chord (Braille Dots) | Letter Key | Action |
|---|---|---|
| Dots **1-2** | `B` | Toggle **Blue** filter |
| Dots **1-2-4-5** | `G` | Toggle **Green** filter |
| Dots **1-2-3-4** | `P` | Toggle **Purple** filter |
| Dots **1-2-3-5** | `R` | Toggle **Red** filter |
| Dots **1-3-4-5-6** | `Y` | Toggle **Yellow** filter |
| Dots **1-5** | `E` | Clear filter (show all colors) |
| Dots **1-3-6** | `U` | **Undo** last move or reset |
| Dots **1-3-4** | `M` | Cycle **Game Style** (`Standard` → `Continuous` → `Shifter` → `MegaShift`) |
| Dots **1-2-3-6** | `V` | Toggle **Grid Size** (`Monarch 10 by 11` ↔ `Classic 12 by 11`) |
| Dots **1-3-4-9** (`Space+M`) / `Menu` / `Alt+M` | — | Open **Menu** |

### Optional USB / Bluetooth QWERTY Keyboard Shortcuts

- **Digits `1`–`8`:** Same as single-dot mode (`1`–`5` color filters, `6` clear filter, `7` new game, `8` pop/select).
- **Home-Row Perkins Chords:** Hold and release simultaneously: `F`=Dot 1, `D`=Dot 2, `S`=Dot 3, `J`=Dot 4, `K`=Dot 5, `L`=Dot 6, `A`=Dot 7, `;`=Dot 8.
- **Letters:** `B`, `G`, `P`, `R`, `Y`, `E`, `U`, `M`, `V` work identically to Perkins chords.
- **Menu:** `Menu` key or `F10`.

### Capacitive Tactile Touch Controls

| Surface Region | Action |
|---|---|
| **Playable Grid (Cols 1–22)** | **1st tap** highlights the bubble's connected cluster (Dots 7 & 8 + `select.wav` + speech). **2nd tap** anywhere inside the highlighted cluster pops it while **keeping any active color filter enabled**. |
| **HUD Line 10 (`[UNDO]`)** | Undo last move or reset |
| **HUD Lines 8–9 (`MODE:`)** | Cycle Game Style |
| **HUD Lines 6–7 (`FLT:`)** | Clear active color filter (or announce `All colors`) |
| **HUD Lines 1–2 (`SCORE:`)** | Announce current score |

*(On non-Monarch Android devices with TalkBack, Explore-By-Touch exposes every board cell as a separate accessible item announcing its color and coordinates.)*

---

## 6. Menu, Soft Keys & Settings

Open **Menu** anytime by pressing **`Space+M`** (`Dots 1-3-4-9`), **`Menu`**, **`Alt+M`**, or **`F10`**, or by tapping the bottom-right **`Menu`** soft key in Standard Mobile mode.

### Windows Mobile Soft Keys (Standard Mobile Mode)
- **Game Board:** Left soft key **`Undo Move`** | Right soft key **`Menu`**
- **Menu:** Left soft key **`Undo Move`** | Right soft key **`Close`**
- **Options / Help / About:** Left soft key **`OK`** | Right soft key **`Close`**
- **Statistics:** Left soft key **`Reset`** | Right soft key **`Close`**

### Menu Items
- **Undo Move** — Reverts the previous pop, mode/grid change, or board reset.
- **New Game** — Starts a fresh board with guaranteed valid moves (prompts for confirmation when *Confirm End Game* is checked and valid moves remain).
- **Options...** — Opens game and accessibility settings using native Windows Mobile **CheckBoxes** and **Drop-Down Pickers**.
- **Statistics** — Displays the Pocket PC-style table (**Style | Games | Average | High**) plus **Reset**.
- **Help** — Opens this in-app accessible guide covering history, the `notify` sound, mechanics, scoring, and all controls.
- **About** — Version, credits, and quick command summary.

### Options...
All settings are saved automatically across sessions:

| Setting | Control | Choices / Default | Purpose |
|---|---|---|---|
| **Play Sounds** | CheckBox | Checked *(default)* | Enables or mutes all sound effects |
| **Confirm End Game** | CheckBox | Unchecked *(default)* | Shows a confirmation dialog before starting a New Game when valid moves remain (including via Dot 7) |
| **Display Bursts** | CheckBox | Checked *(default)* | Shows visual pop burst sprites/rings for sighted and low-vision players |
| **Guest Mode** | CheckBox | Unchecked *(default)* | When checked, finished games do **not** affect saved Statistics |
| **Game Style** | Drop-Down | `Standard` *(default)*, `Continuous`, `Shifter`, `MegaShift` | Chooses gravity, horizontal shifting, and replenishment rules |
| **Breaker Set** | Drop-Down | `Colorful Breakers` *(default)* / `Grayscale Breakers` | Switches between authentic Pocket PC color and patterned grayscale bubble sprites |
| **Sound Theme** | Drop-Down | `PocketPC 2003` *(default)*, `Windows Mobile 5`, `Windows Mobile 6` | Picks the Windows Mobile system sound theme for invalid, shift (`notify`), menu, and alert sounds |
| **Display Mode** | Drop-Down | `Monarch Braille` *(Monarch)* / `Standard Mobile` *(phones & tablets)* | Switches between the 10×32 tactile braille board and the 1:1 square Pocket PC sprite grid without resetting the game |
| **Grid Size** | Drop-Down | `Monarch 10 by 11` *(default)* / `Classic 12 by 11` | Native no-scroll 10-row grid or classic 12-row Pocket PC grid |
| **Coordinate Format** | Drop-Down | `Row and Column` *(default)*, `Compact Numbers`, `Column Letter and Row (Top-Down)`, `Column Letter and Row (Bottom-Up)`, `Off` | Controls how cell positions are spoken |
| **Speech Order** | Drop-Down | `Color First` *(default)* / `Coordinates First` | Speaks either *"Blue, row 2, column 3"* or *"row 2, column 3, Blue"* |
| **Speak Coordinates on Select** | CheckBox | Checked *(default)* | Includes or omits coordinates when highlighting clusters or hearing `No match` |
| **Cursor Indicator Pin** | CheckBox | Checked *(default)* | Raises **Dot 8** under the current cursor cell when no cluster is highlighted |
| **Single-Tap Pop** | CheckBox | Unchecked *(default)* | Pops any valid matching cluster on a single tap (or single TalkBack double-tap) while still playing the classic PDA `select.wav` tap sound |

---

## 7. Quick-Start Walkthrough (Your First Minute on Monarch)

1. **Feel the board:** When the game launches, your cursor starts at the top-left cell (**`A1`**, row 1, column 1). Glide your fingers across lines 1–10 to feel the 11 bubble columns separated by `⠸` walls, and notice the vertical HUD on the far right.
2. **Try a Color Filter:** Press **Dot 1** (or **`B`**). Every non-Blue bubble turns into a quiet dot-6 (`⠠`), letting only Blue (`⠃`) clusters stand out clearly under your fingertips.
3. **Navigate and Highlight:** Use the **D-Pad arrows** to step onto a pair of touching Blue bubbles. Press **Space** (or **Dot 8** once). You will feel **Dots 7 & 8** rise beneath every bubble in that group and hear its color, group size, points, and coordinates.
4. **Pop the Cluster:** Press **Dot 8** (or **Enter** / **D-Pad Center** / tap inside the highlighted group) to pop it. Listen for **`pop.wav`** (or **`woopop.wav`** for 10+ bubbles). If you hear **`notify.wav`** right after the pop, a column collapsed or row shifted to the right!
5. **Clear the Filter & Explore Menu:** Press **Dot 6** (or **`E`** / **Back**) to see all colors again. Press **`Space+M`** on Monarch or tap **Menu** on mobile anytime to open **Menu**, change **Sound Theme**, view **Statistics**, or read **Help**.

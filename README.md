# Bubble Breaker for APH Monarch & Android

A faithful, blind-accessible recreation of the classic Windows Mobile **Bubble Breaker**, brought to the **APH Monarch** 10-line tactile braille display and modern Android phones and tablets.

If you just want to install and play, grab **[BubbleBreaker-Monarch-v1.0.0.apk](https://github.com/PostAI96/bubbleBreaker/releases/tag/v1.0.0)** from the Releases page.

---

## A Little History

If you spent time with a Pocket PC or Windows Mobile device in the mid-2000s, there is a good chance you lost a few hours to Bubble Breaker sitting in a waiting room or on a train. Its story goes back even further:

- **Chain Shot! (1985):** Kuniaki Moribe (writing as *Morisuke*) released the original concept in Japan for the PC-98 and Fujitsu FM-7. Clicking any connected group of matching tiles removed them, let the tiles above drop down, and paid out quadratically bigger rewards for holding out for larger groups.
- **SameGame (1992):** Eiji Fukumoto adapted and renamed the puzzle for Unix and X11, turning it into a quiet classic that spread to almost every desktop and handheld platform of the 1990s.
- **Windows Mobile Bubble Breaker (2003–2009):** Developed by *oopdreams software, inc.* and bundled by Microsoft alongside Solitaire on **Pocket PC 2003**, **Windows Mobile 5**, and **Windows Mobile 6**, Bubble Breaker became an iconic handheld time-killer thanks to its unmistakable pop audio, four game styles, soft-key menus, and crisp five-color board.
- **Bringing It to Tactile Braille & Modern Android:** Because the original game depended completely on color and stylus taps, blind players were left out. This project recreates the rules, pacing, menu structure, and unmistakable feel of those PDAs from the ground up — designed first for the **APH Monarch's** refreshable 10×32 multiline braille display and KeySoft, while also playing naturally on everyday Android phones with TalkBack or standard touch.

---

## What It Plays Like

- **Faithful rules & all four styles:** *Standard*, *Continuous*, *Shifter*, and *MegaShift* — with the exact `n × (n − 1)` scoring formula, undo support (even after an accidental reset), Guest Mode, statistics, and optional *Confirm End Game* prompts.
- **Built for the APH Monarch:** Every bubble color is mapped to its braille letter (`B`, `G`, `P`, `R`, `Y`) separated by tactile column dividers (`⠸`). Color filters quiet non-matching bubbles down to a single Dot 6 so large clusters stand out under your fingertips, and selecting a group raises Dots 7 and 8 underneath every bubble in it while announcing its color, size, points, and coordinates.
- **Authentic PDA sound & feel:** Switch between **PocketPC 2003**, **Windows Mobile 5**, and **Windows Mobile 6** sound themes in Options. On phones and tablets, the game displays a centered square grid, classic checkboxes and drop-down lists, and the familiar Windows Mobile bottom soft keys (**Undo Move** on the left, **Menu** on the right).
- **Play your way on Android:** Use TalkBack Explore-By-Touch with two-step select-then-pop, or toggle **Single-Tap Pop** in Options for classic one-tap play (still paired with the old-school PDA tap sound).

---

## Documentation

- **[HELP.md](HELP.md)** — Full player and evaluator guide (history, what every sound cue means, blind-friendly mechanics, scoring tips, Monarch keyboard commands, and touch controls). Also built right into the app under **Menu → Help**.
- **[BUILDING-FROM-SOURCE.md](BUILDING-FROM-SOURCE.md)** — Technical architecture, SDK requirements, optional Pocket PC sprite extraction from the [XDA Forums archive](https://xdaforums.com/t/solitaire-and-bubble-breaker.367686/), and exact steps to reproduce the `v1.0.0` release APK.

---

## Credits & Attribution

*Bubble Breaker* for Windows Mobile was originally created by *oopdreams software, inc.* and distributed with Microsoft Windows Mobile. All game logic and Android code in this repository are an independent clean-room implementation created for accessibility and preservation.

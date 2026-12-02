# Tusche

A game for two on one sheet of paper. Both plan a brush stroke in secret, both strokes are painted at once, and whoever closes off more of the paper wins.

Android 13 and later, in German. No permissions, no network, no accounts.

## Rules

- The paper is a triangular lattice. A stroke starts at your own ink and runs over up to four free points.
- Both strokes are painted at the same time, point by point. A stroke that reaches ink ends before it.
- Two strokes that reach the same point in the same step leave a blot there. It belongs to nobody, and both strokes end.
- An area belongs to you when nothing borders it but your ink, the edge of the paper, stones and blots.
- What you enclose completely is yours, enemy ink inside it included: that ink turns to yours for good, and the free points count for you. A ring never reaches past the paper's edge, so an area touching it captures nothing. What the other side has enclosed itself stays theirs: where two enclosures meet, the smaller one decides, and equal ones cancel out.
- Every point you cover or enclose counts one, a point in a jade ring four. The game ends when no point is open, when both sides pass, or when neither can draw any more.

## How it is built

- `core/` is plain Kotlin: the rules, the bot and saved games, tested without a device.
- The bot never sees your plan. Its two strong levels lay their plans against yours, play every pair out and solve the table by regret matching; the strongest keeps adding the best answer of each side (double oracle).
- `paint/` draws everything: paper, brush, wash, stones. A game is stored as its seed and its plans, and the same game always gives the same picture.
- `./tools/validate.sh` runs every check. A release build is signed with the key in `~/.config/tusche-android/`.

## Licence

GPL-3.0-or-later. The typeface is Alegreya, under the SIL Open Font License 1.1 (`app/src/main/res/raw/ofl_alegreya.txt`).

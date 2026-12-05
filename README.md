<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="96" alt="Tusche icon">
</p>

# Tusche

**A brush game for two: plan a stroke in secret, watch both strokes get painted at once, and win by closing off more of the paper.**

[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" alt="Get it on F-Droid" height="80">](https://f-droid.org/packages/dev.kaleve.tusche)

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03.png" width="280" alt="A game in progress">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02.png" width="280" alt="Choosing paper size and opponent">
</p>

Android 13 and later, in English and German. No permissions, no network, no accounts, no ads.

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
- `./tools/validate.sh` runs every check (unit tests and lint). The release build is byte-reproducible by design: no dependency metadata in the APK, pinned JDK and Gradle.
- Strings live in `values/` (English) and `values-de/` (German).

## Licence

GPL-3.0-or-later, see `LICENSE`. The typeface is Alegreya, under the SIL Open Font License 1.1. Everything that is not this project's own is listed in `THIRD_PARTY.md`, and the app shows the notices under Settings, Licences.

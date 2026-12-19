---
id: folio-widget-add-sheet-ios
status: open
created: 2026-12-19
branch: liquid-floating-rail
---
# Widget add sheet, matching the iOS reference exactly

연우's direction, 2026-12-19, after the .12.59–.12.61 widget-page overhaul
landed in one pass: the add-widget sheet still differs from the reference.
Make its content composition, add method, UI design, text spacing and text
sizes all match the reference recording (iPhone SE3, light sheet). The
recording is not in the repo; the observed behaviour and measurements are
transcribed below. Treat this transcript as the reference. Light
verification only, as with recent tasks.

Current version is `27.b.8.12.62`. Bump to `27.b.8.12.63` and add CHANGELOG
Unreleased lines in the existing format (`<!-- beta 63 -->` markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Set this file's status to done in the same
push.

## What Folio shows today (연우's screenshot, .12.61)

Dark sheet titled 위젯 with an X circle, search pill below the title, a
제안 row of horizontally scrolling preview cards each with a + button,
widget name, app name and a size label (4 × 2), then an app list with
chevrons. All of that goes.

## Reference behaviour and measurements

The sheet is **light** (white/off-white) even though the page behind it is
dark — match the recording. A short grabber sits top-centre. There is no
title row.

**Search pill.** Directly under the grabber: a light-grey pill, about
36pt tall, side margins about 16pt, magnifier + placeholder 위젯 검색
centred while empty. While searching it shows the query left-aligned with
a clear (⊗) button inside the pill's right end and a separate ✕ circle
button to the pill's right that cancels search. Typing filters the app
list live. No matches shows an empty state: large magnifier glyph,
"'음악'에 대한 결과 없음" in semibold, and a smaller grey line
"맞춤법을 확인하거나 새로운 검색을 시도하십시오." under it.

**Suggested widgets.** Below the search pill, suggested widgets appear as
**actual-size previews in a two-column grid**, not a horizontal scroller:
a wide widget spans both columns, then pairs of square widgets. Under
each preview, centred, two caption lines: app name in semibold about
13pt, widget name in grey about 11pt. No + button, no size label. Tapping
a suggested preview adds that widget directly and returns to the page in
edit mode.

**App list.** After the suggestions, a plain list of apps that offer
widgets: app icon (about 40pt, squircle) + app name about 17pt, rows
about 56pt tall, hairline separators inset to the text. No chevrons.

**App detail.** Tapping an app opens its variant picker inside the sheet:
header row with the app's icon and name at the left and an ✕ circle at
the right. Below, centred: the variant title in bold about 22pt, then its
description in grey about 13pt, centred, up to two lines. The preview
card is shown at actual widget size, centred, with the neighbouring
variants peeking in from both edges; swiping moves between variants with
a page-dot row under the preview (current dot dark, others light grey).
At the bottom, a full-width blue pill button (iOS blue, about 50pt tall,
side margins about 16pt) labelled "⊕ 위젯 추가" in white semibold.
Tapping it adds the shown variant, dismisses the sheet, and returns to
the widget page still in edit mode with the new widget present.

**Spacing rhythm.** Side margins about 16pt throughout; caption lines sit
about 6pt under their preview; grid gaps about 16pt; the search pill,
suggestions and list scroll together as one surface with the grabber
fixed.

## Constraints

- Android realities: previews come from each provider's preview image or
  generated preview; a provider without one shows its icon on a neutral
  card at the widget's span size. Variant sizes are the provider's
  supported spans. Suggested widgets: pick a sensible set from installed
  providers (연우 has not specified the selection rule; record the rule
  you chose in the commit message).
- The sheet is light like the recording regardless of the page behind it.
  Record that decision in the commit message so 연우 can reverse it.
- Keep the .12.62 widget wiggle (gentler, staggered) and the rest of the
  .12.59–.12.61 edit behaviour untouched. Widget placement geometry
  values are 연우's measured numbers — do not retune them.
- `LauncherScreen.kt`: avoid touching it; if truly needed, smallest
  possible gate, said in the commit message (VerifyError history, CI
  cannot catch it).
- State battery/heat/frame cost in the commit message for anything that
  adds recurring work.
- Verification scope: related tests only, plus APK build, version bump
  and commit split checks. No full suite, no full lint — CI runs those.
  New strings need Korean and Chinese translations in the same push
  (StringTranslationParityTest failed .12.61 for exactly this).
- Follow `tasks/CODING-RULES.md`.

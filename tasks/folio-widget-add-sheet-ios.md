---
id: folio-widget-add-sheet-ios
status: open
created: 2026-12-19
branch: liquid-floating-rail
---
# Widget add sheet, matching the iOS reference exactly

연우's direction, 2026-12-19: the add-widget sheet still differs from the
iOS reference. 연우 attaches the reference recording (iPhone SE3) to the
coding chat directly. **Watch it and do the rest yourself**: infer the
behaviour, measure the layout, select what to change, and implement it.
There is no transcript to follow — the recording is the spec.

Goal: the sheet's content composition, add method, UI design, text
spacing and text sizes all match the recording. That includes how
suggested widgets are presented, how search behaves, how an app's
variants are browsed, and how a widget is finally added.

Current version is `27.b.8.12.62`. Bump to `27.b.8.12.63` and add CHANGELOG
Unreleased lines in the existing format (`<!-- beta 63 -->` markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Set this file's status to done in the same
push.

## Constraints

- Android realities apply where iOS assumptions do not transfer (provider
  previews, supported spans, which widgets can be suggested). Record each
  decision you had to infer in the commit message so 연우 can reverse it
  from the record.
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

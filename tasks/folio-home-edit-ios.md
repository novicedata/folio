---
id: folio-home-edit-ios
status: done
created: 2026-12-20
branch: liquid-floating-rail
---
# Home-screen editing, iOS-style; one widget add sheet everywhere

연우's direction, 2026-12-20. The reference recording (iPhone SE3,
home-screen editing — its UI, behaviour and design) is in the repo at
`tasks/reference/home-edit-se3.mp4.b64`: base64-decode it to an mp4 and
watch it (extract frames with ffmpeg if that is how you see video).
**Watch it and do the rest yourself**: infer the behaviour, measure the
layout, select what to change, and implement it. There is no transcript
to follow — the recording is the spec.

Goal: Folio's home-screen editing matches the recording across the
board — how edit mode is entered and left, what elements appear, how
icons and widgets are moved, removed and resized, what menus exist and
what they contain, and the look of every piece.

Second goal, same task: there are currently two different widget-add
surfaces — the new sheet from the widget page (.12.63–.12.66) and the
older picker reached from Home. Remove the old one. The new sheet is the
only widget-add surface, from Home and from the widget page alike,
including its behaviour (real examples, real sizes, no grey plate,
shadow following the widget). Whatever placement flow Home needs after
choosing a widget stays; the choosing surface is the new sheet.

Current version is `27.b.8.12.66`. Bump to `27.b.8.12.67` for the first
landed stage (further stages bump the patch each time) and add CHANGELOG
Unreleased lines in the existing format (`<!-- beta 67 -->` markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). This is large: land it in shippable
stages with separate commits per stage, each stage leaving the app
working. Set this file's status to done in the final push; if a stage is
deferred, say which and why in the commit message instead of silently
dropping it.

## Constraints

- Android realities apply where iOS assumptions do not transfer. Record
  each decision you had to infer in the commit message of its stage so
  연우 can reverse it from the record.
- Do not break what 연우 has confirmed: tap dim, scroll-tap selection,
  diagonal-swipe arbitration, folder create/reorder, long-press grow and
  grey, the remove-type dialog, landscape settle retention, widget-page
  editing and its gentler staggered wiggle. Home geometry values are
  연우's measured numbers — do not retune placement to fit the new UI.
- `LauncherScreen.kt`: avoid touching it; if a stage truly needs it,
  smallest possible gate, said in the commit message (VerifyError
  history, CI cannot catch it).
- State battery/heat/frame cost in the commit message for anything that
  adds recurring work.
- Verification scope: related tests only, plus APK build, version bump
  and commit split checks. No full suite, no full lint — CI runs those.
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.

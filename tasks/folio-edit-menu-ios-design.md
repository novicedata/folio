---
id: folio-edit-menu-ios-design
status: open
created: 2026-12-20
branch: liquid-floating-rail
---
# Home edit menu design matches the iOS reference

연우's direction, 2026-12-20. The home edit menu's functions all work;
its design does not match iOS yet. Two reference photos are in the repo
(base64-decode them to jpgs and look at them):

- `tasks/reference/edit-menu-ios.jpg.b64` — the iOS (SE3) edit menu,
  the target.
- `tasks/reference/edit-menu-folio-now.jpg.b64` — Folio's current menu
  (.12.75), for comparison. Its glass reads too white and washed out
  against the wallpaper; iOS's keeps the wallpaper's colour through a
  deeper, more saturated blur.

Goal: match the iOS photo across the board — background colour, opacity,
blur strength, the label and icon of each of the four actions and their
order, and the spacing and layout of rows, icons and text. Measure from
the photo yourself and infer the values; there is no transcript.

Current version is `27.b.8.12.75`. Bump to `27.b.8.12.76` and add
CHANGELOG Unreleased lines in the existing format (`<!-- beta 76 -->`
markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Set this file's status to done in the
same push.

## Constraints

- Design only: the four actions, their behaviour and where the menu
  opens stay as they are. The same menu design should hold wherever this
  menu appears.
- Home geometry values are 연우's measured numbers — do not retune
  placement to fit the menu.
- `LauncherScreen.kt`: avoid touching it; if truly needed, smallest
  possible gate, said in the commit message (VerifyError history, CI
  cannot catch it).
- State battery/heat/frame cost in the commit message for anything that
  adds recurring work; a stronger blur is a per-frame cost, so say what
  it costs.
- Verification scope: related tests only, plus APK build, version bump
  and commit split checks. No full suite, no full lint — CI runs those.
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.

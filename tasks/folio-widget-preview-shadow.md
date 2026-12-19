---
id: folio-widget-preview-shadow
status: open
created: 2026-12-19
branch: liquid-floating-rail
---
# Widget gallery shadow follows the widget, not the frame

연우's direction, 2026-12-19. The Today add-widget gallery (.12.63–.12.65)
shows each widget's real example at its real ratio with no grey plate.
.12.65 removed the preview shadow entirely because a shadow under the
whole frame drew a grey rounded silhouette where the example did not fill
the frame. That went too far: widgets should keep their shadow.

Goal: the shadow is drawn under the example's actual bounds — the widget
as it stands — so a widget that fills its frame casts a frame-sized
shadow, a smaller example casts a shadow its own size, and no silhouette
stands where the example does not reach. Applies to the gallery cards and
the variant pages. A widget with no shipped example (app icon only) keeps
a shadow under the icon.

Current version is `27.b.8.12.65`. Bump to `27.b.8.12.66` and add CHANGELOG
Unreleased lines in the existing format (`<!-- beta 66 -->` markers).

**Push directly to `liquid-floating-rail`. Do not open a pull request**
(연우's direction, 2026-12-19). Set this file's status to done in the same
push.

## Constraints

- Keep the .12.64 rules: real examples only, real sizes only, no grey
  plate, preview-less widgets show the app icon alone. Keep the .12.62
  widget wiggle and the rest of the edit behaviour untouched. Widget
  placement geometry values are 연우's measured numbers — do not retune
  them.
- `LauncherScreen.kt`: avoid touching it; if truly needed, smallest
  possible gate, said in the commit message (VerifyError history, CI
  cannot catch it).
- State battery/heat/frame cost in the commit message for anything that
  adds recurring work.
- Verification scope: related tests only, plus APK build, version bump
  and commit split checks. No full suite, no full lint — CI runs those.
  New strings need Korean and Chinese translations in the same push.
- Follow `tasks/CODING-RULES.md`.

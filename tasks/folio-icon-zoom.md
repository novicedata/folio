---
id: folio-icon-zoom
status: done
created: 2026-12-14
branch: liquid-floating-rail
---
# Per-app icon zoom in the icon editor

## Goal

Let the owner fix one app's icon size by hand: in the existing per-app icon editor, add a centre-based zoom control for the app's own icon, so the icon can be scaled up or down inside its tile and pinned with Done. This is the owner's chosen workaround for the Claude icon, whose automatic rendering leaves it at ~58% of its tile through .91 while every other app fills its squircle.

## Background (already in the tree — build on it, do not rebuild it)

- Per-app icon overrides already exist: `AppIconOverride(style, shape, picture)` in `app/src/main/java/com/mccal/folio/LiveIcons.kt`, persisted per app id through `LauncherModel.setAppIconStyle`, serialised to JSON (`toJson` / `fromJson`), and applied at draw time in `AppIcon` via `LocalAppIconStyles` (`override?.applyTo(launcherLook)`). The override is applied when the icon is drawn, never in the saved or cached icon pictures, so changing or clearing it can't leave a stale icon behind.
- The editor already exists: `AppIconEditor` in `app/src/main/java/com/mccal/folio/IconEditor.kt`, opened from `MenuOverlays.kt` (`overlays.iconEditor`), with a live preview (`AppIcon` at 56dp fed the current override through `CompositionLocalProvider`), style chips, shape chips, a custom-picture picker, a Reset row, and a Done button (`icon-editor-done`).
- The tile itself is the frame and does not move: the squircle clip (`clipShape` / `TileIconShape`) and the glass light stay as they are. Only the icon artwork inside scales.
- What is missing is only the zoom: there is no scale in `AppIconOverride`, no zoom control in the editor, and nothing scales the drawn icon content.

## Requirements

- Add a zoom to `AppIconOverride` (a `Float`, `1f` = the icon as it is now). It is a plain numeric choice, not a picture: it is carried by backups (`withoutPictures` keeps it), it is dropped when it equals the default, and `isDefault` is true only when style, shape, picture and zoom are all at their defaults.
- Persist it in the existing JSON (`toJson` / `fromJson`): a missing or damaged zoom reads as `1f`; a zoom outside the allowed range is clamped to it on load, never trusted as-is.
- Add a zoom control to `AppIconEditor`, under its own group label, with a slider and the current value shown. Range `0.5×` to `2.5×`, default `1.0×`. Dragging it updates the live preview immediately (the preview already reflects the current override). The slider must be usable by touch and must not fight the sheet's own scrolling.
- Apply the zoom at draw time in `AppIcon`: scale the icon content centred inside the tile, so the artwork grows or shrinks around the tile's centre while the tile's squircle clip and the glass light do not move. The zoom applies to the app's own icon (the baked bitmap), and to a custom picture and an icon-pack icon the same way. Live icons (Clock, Calendar) keep their current behaviour — do not scale their faces.
- The zoom applies wherever that app's icon is drawn through `AppIcon` (home grid, library, folders), because the override travels with the app id, not with one surface.
- Reset (the existing "Reset Icon" row) clears the zoom back to `1.0×` along with style, shape and picture. Done closes the editor and the choice is already saved by `onChange` → `setAppIconStyle`, as the editor already does.
- Do not change the squircle shape, the glass-light bake or overlay, the grid, the badges, or any other app's icon. A zoom of `1.0×` must render pixel-identical to today for every app.
- Bump the patch version to `27.b.8.11.92` in `app/build.gradle.kts` and add a CHANGELOG entry in the existing format. If the fix changes how `launcherIcon` draws icons, bump `SavedIcons.FORMAT` (currently 13) so saved icons are redrawn — but prefer the draw-time application in `AppIcon`, which needs no `FORMAT` bump because the override is applied when the icon is drawn, never in the saved picture.

## Files to touch

- `app/src/main/java/com/mccal/folio/LiveIcons.kt` — `AppIconOverride` (zoom field, `isDefault`, `toJson`/`fromJson`, `withoutPictures` if it needs it) and `AppIcon` (apply the zoom to the drawn icon content).
- `app/src/main/java/com/mccal/folio/IconEditor.kt` — zoom slider group in `AppIconEditor` with live preview.
- `app/build.gradle.kts` — version `27.b.8.11.92`.
- `CHANGELOG.md` — new entry, existing format (`<!-- beta 92 -->`).
- Any other file the zoom actually implicates (for example the slider component, if the editor needs a shared one). Name it in the commit message if you add one.

## Do NOT touch

- `app/src/main/java/com/mccal/folio/LauncherScreen.kt` — it holds a giant lambda (~120 captures); changing its captures can produce an ART VerifyError at runtime that JVM unit tests cannot catch. If the fix needs it, stop and mark this task `status: blocked` with the reason instead.
- The icon editor's entry point, the style/shape/picture controls, the Done/Reset behaviour, and the saved-icon cache (`SavedIcons`, `launcherIcon`, `fillTile`, `tileClip`, `bakeGlassLight`) — unless the draw-time application genuinely cannot be done in `AppIcon`, in which case say so in the task file / commit message instead of quietly moving it.

## Constraints

- Never guess an API signature. Open the actual receiver type and its call sites first.
- Implement exactly what this task says — no extra refactors, no drive-by cleanups.
- The zoom is centre-based: the icon scales around the tile's centre, it does not drift toward a corner or an edge.
- Run the relevant unit tests and lint; report exact failure lines if anything fails. Do not diagnose by guessing.
- Commit to `liquid-floating-rail` with message `27.b.8.11.92: <what changed>`, and in the same push set this file's frontmatter `status: done` (or `status: blocked` with the reason if you stopped).

## Acceptance criteria

- [ ] The editor shows a zoom slider (0.5×–2.5×, default 1.0×) with the current value, and dragging it scales the preview icon live around the tile's centre.
- [ ] Done pins the zoom for that app; the app's icon renders at that zoom on the home grid (and everywhere else `AppIcon` draws it), with the squircle clip and glass light unmoved.
- [ ] Reset clears the zoom to 1.0×; a zoom of 1.0× renders exactly as today for every app.
- [ ] The zoom survives an app restart (persisted in the override JSON); a damaged or out-of-range stored zoom loads as 1.0× / clamped, never crashes.
- [ ] Live icons (Clock, Calendar) are unaffected.
- [ ] `LauncherScreen.kt` untouched.
- [ ] Version is `27.b.8.11.92`, CHANGELOG entry present.
- [ ] Unit tests and lint pass.

## Notes for the coding agent

- The Claude icon is the motivating case: its artwork renders at ~58% of its tile (orange 150px of a 260px tile, measured on the owner's Fold). A zoom of about 1.7× should fill it. The owner will confirm on device; a unit test that pins the zoom behaviour counts as supporting evidence.
- The baked-light note: for a normal app icon the glass light is baked into the bitmap by `launcherIcon`, and the overlay light in `AppIcon` only serves sources that never pass through the bake (picture, pack icon, live faces). Scale the icon content in a way that keeps the tile's clip and the overlay light fixed where the architecture already separates them; if the baked light necessarily scales with the bitmap, say so in the commit message rather than restructuring the bake to avoid it.
- The icon editor already has a `testTag("icon-editor")` root and `testTag("icon-editor-done")` on Done; give the zoom slider a `testTag` in the same style.
- If anything in this spec is ambiguous or contradicts the code, stop and say so in the task file / commit message instead of guessing.

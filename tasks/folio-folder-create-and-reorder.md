---
id: folio-folder-create-and-reorder
status: done
created: 2026-12-19
branch: liquid-floating-rail
---
# Create a folder from placed icons, and live reorder preview inside a folder

Two related folder-editing gaps, reported by 연우 from device video on
2026-12-19. Both are already diagnosed below — do not re-diagnose; implement
the goals. Make **two separate commits**, one per part, so Part 1 (the
LauncherScreen change) can be reverted alone if needed.

Current version is `27.b.8.12.45`. Bump once to `27.b.8.12.46` and add
CHANGELOG Unreleased lines for both parts in the existing format
(`<!-- beta 46 -->` markers).

## Part 1 — Dropping an app on another app creates a folder

### Cause (diagnosed, do not re-diagnose)
The FolderOrRoom mechanism is fully built: hold a carried app over the
middle of another app for `FolderOrRoom.FOLDER_WAIT_MS` and a folder plate
grows behind it (`drag.mergePreview`); release then creates the folder.
Held over an edge or a gap, the others make room instead. Passing over does
nothing.

It is unreachable for placed icons. `folderMergeTarget` in
`LauncherScreen.kt` returns null unless the carried app comes from the
Library, is not placed on Home (`indexOfShortcut == null`), and is not in
the dock — "a placed icon swaps with the destination." So in edit mode,
dragging one Home icon onto another only reorders; no folder is created.
연우's video: Google dragged onto 갤러리, held there, icons only shift.

### Goal
In edit mode, dragging a Home or dock app onto another app and holding over
its middle creates a folder containing both, with the existing plate-grow
preview, as on the Duo. Dragging to an edge or past the app still reorders.
Passing over an app still does nothing.

### Constraints
- **This part authorizes a minimal edit to `folderMergeTarget` in
  `LauncherScreen.kt`, contrary to the usual no-touch rule in
  CODING-RULES.md**, because the gate lives there and there is no other
  path. Keep it to the gate condition only: no capture-set changes, no
  other LauncherScreen changes. The resulting APK will be type-flow checked
  before 연우 installs it (ART VerifyError risk in that file).
- An app carried out of an open folder does not merge — drag it out to Home
  first, then merge as a Home icon. Keep that exclusion.
- Folders do not nest: a carried folder never merges.
- Dropping an app **into an existing folder** already works (27.b.8.12.45,
  `HomeDrag.destination`). Do not break it, and keep it distinct from
  app-on-app merge: occupant is a folder → drop in; occupant is an app →
  merge.

## Part 2 — Live reorder preview inside an open folder

### Cause (diagnosed, do not re-diagnose)
Inside an open folder, dragging an icon to reorder has no live preview: the
other icons do not shift to make room, the dragged icon floats over them,
and only on release does it swap with the cell under the finger
(`FolderPanel.kt` drag gesture + `moveFolderApp`). Home reorder shifts
live. The gesture, the backend, and the `FOLDER_EDITING` gate are all in
place and open.

### Goal
While dragging an icon inside a folder, the other icons shift live to show
where it will land, as on Home and the Duo (insert/flow, not just a swap
highlight). On release it lands there; preview and committed result agree.

### Constraints
- Works in both arrangements: the Duo 3×3 paged card and the scrolling
  grid (hand-sized card / chosen column count).
- Do not break: dragging out past the card edge to carry the app to Home,
  pager turning (already disabled while dragging), the edit-mode wiggle
  (27.b.8.12.45), remove buttons, or folder resize measures.
- If insert/flow semantics require changing `moveFolderApp` from swap to
  insert, do so and update its tests; preview and commit must agree.
- Shifts should be transform-based; do not introduce per-frame relayout
  storms. State the frame/battery cost of the approach in the commit or PR
  description.
- Reuse the existing cell bounds; no new geometry numbers. Any geometry
  touched is per-posture, absolute dp from screen centre (CODING-RULES).

## Files to touch
- `app/src/main/java/com/mccal/folio/LauncherScreen.kt` — Part 1 gate only.
- `app/src/main/java/com/mccal/folio/FolderPanel.kt` — Part 2 preview.
- `app/src/main/java/com/mccal/folio/FolderEditing.kt` — only if Part 2
  changes reorder semantics.
- Tests covering the above; `app/build.gradle.kts` and `CHANGELOG.md` for
  the version bump.

## Do NOT touch
- `LauncherScreen.kt` beyond the `folderMergeTarget` gate condition.
- `HomeDrag.kt` folder-drop judgement (27.b.8.12.45) — it works.

## Acceptance criteria
- [ ] Edit mode: Home app held over another app's middle shows the folder
      plate; release creates a folder with both apps. Edge/past still
      reorders. Dock app onto a Home app also merges.
- [ ] App carried out of a folder does not merge; carried folder does not
      nest; dropping into an existing folder still works.
- [ ] Folder drag: other icons shift live; release lands where the preview
      showed, in both arrangements. Carry-out, pager, wiggle unbroken.
- [ ] Relevant unit tests and lint pass; exact failure lines reported if not.
- [ ] Version `27.b.8.12.46`, CHANGELOG lines for both parts, two commits
      (one per part), this file's status set to done (or blocked + reason).

## Notes for the coding agent
- If the spec contradicts the code, stop and say so in this file / the PR
  instead of guessing (CODING-RULES).
- 연우 judges the result on device. Implementation + tests are your job;
  the final verdict is 연우's.

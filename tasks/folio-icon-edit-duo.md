---
id: folio-icon-edit-duo
status: todo
created: 2026-12-15
branch: liquid-floating-rail
---
# Icon editing like Duo (iOS): context menu, edit screen, swap reorder

## Goal
Make Folio's icon editing match the Duo (iOS) reference the owner provided: the
long-press context menu (colour, shape, font), the edit-mode screen layout, and
swap-based reorder. Fix the folder drag offset, remove the white placement grid,
make dragging out of a folder work, and make reordering inside a folder persist.
Do all of it with minimal resource cost: no per-frame re-recording, no new
always-on listeners, reuse the existing drag, ghost and glass paths.

## Reference
The owner's Duo reference video is the design source of truth for the look and
the edit flow. Key moments (the owner can attach the video to this chat):
- ~2.0s: long-press on an icon inside an open folder shows a context menu.
- ~3.0s: folder edit mode — title pill with the folder name and an X button,
  a minus badge on every icon, the dragged icon detached below the panel.
- ~10.2s: home edit mode — minus badges on every icon including the dock,
  a checkmark (done) button and a customise button at the top right.
- ~16–18s: dragging an icon on the home screen — the dragged icon follows the
  finger, enlarged, and the other icons make room.

## Cause (what is wrong now, from the code)
- The home long-press opens `AppContextMenu` at once, but its look is Folio's
  own (dark dialog, 260dp menu) — not Duo's frosted card.
- Inside a folder there is NO context menu at all. A folder child only has a
  tap-to-launch handler and a drop region, so long-press inside a folder can
  only start a drag. Duo shows a context menu there too.
- The folder drag never captures the finger's grab point: it moves the cell by
  its centre, so when the user grabs an icon off-centre the icon rides below
  the finger for the whole drag. The home drag keeps the grab point.
- During any drag a white placement grid is drawn on every empty slot
  (`showsDropHint`): a white-bordered rounded rect, faint on empty slots,
  stronger on the vacated gap, plus a highlight on the hovered cell. There is
  no toggle for it; the owner wants it gone.
- Reorder is insertion/shift, not swap: dropping an icon pushes a run of icons
  one cell at a time, even across an empty gap. The owner wants two icons to
  exchange places directly.
- Dragging out of a folder often snaps back: the hand-off to Home only happens
  when the finger crosses the panel bounds, the fallback drop target is only
  the first free cell per page, and there is no edge auto-scroll or paging
  inside the folder panel while dragging, so the drag cannot leave the panel
  and the icon returns to its original slot.
- Reordering inside a folder often does not persist: the drag only changes a
  local order list, and the commit on release is skipped whenever the drag ends
  by cancel, the commit guard fails, or the finger never entered another
  cell's bounds — and then the saved order resets the local list, so the grid
  visibly snaps back.

## Requirements
- **Context menu, Duo look.** On long-press of an icon — on the home grid AND
  inside an open folder — show one frosted-glass menu card: a light translucent
  card whose blurred background shows through, large rounded corners, rows of a
  left icon plus text. The destructive row (Remove) is red text with a red
  icon; the other rows are dark text with dark icons. The menu is compact
  (wraps its content) and appears near the pressed icon. The menu's actions
  stay the ones Folio already offers for that icon (quick actions, Edit Home
  Screen, Remove, and the rest) — only the look changes: colour, shape, font.
- **Context menu inside a folder.** A long-press on an icon inside an open
  folder shows the same frosted menu (with the actions that make sense there:
  Remove, Edit Home Screen, and the folder-relevant ones). Tapping "Edit Home
  Screen" (or the folder's edit entry) enters the folder's edit mode.
- **Folder edit mode, Duo layout.** The open folder shows a frosted-glass
  capsule (pill) at the top with the folder name in large white bold text and
  a circular X (close) button on the right. Every icon in the folder carries a
  small circular minus badge at its top-left corner (a light circle with a
  dark horizontal minus), overlapping the icon's edge. A page indicator sits at
  the bottom of the panel. The background home screen stays blurred/dimmed
  behind the panel.
- **Home edit mode, Duo layout.** Every icon on the home grid AND in the dock
  carries the same minus badge at its top-left. At the top right there are two
  circular frosted-glass buttons: a checkmark (done — exits edit mode) and a
  customise button. The dock stays visible. Tapping the checkmark, or the X in
  a folder title pill, exits edit mode.
- **Dragged icon follows the finger.** The dragged icon is shown slightly
  enlarged/lifted and follows the finger at the grab point — the point where
  the finger actually grabbed the icon — so it does not ride below the finger.
  Apply the home drag's grab-point behaviour to the folder drag too.
- **No white placement grid.** During a drag, draw no white-bordered slot
  outlines: not the faint empty-slot outlines, not the stronger vacated-gap
  outline, not the hovered-cell highlight. The drag itself keeps working;
  only those white grid visuals go away.
- **Swap reorder.** When the dragged icon is dropped onto another icon's cell,
  the two icons exchange places directly. Do not shift a run of icons one cell
  at a time, and do not shift across an empty gap. Dropping on an empty cell
  simply moves the icon there. This holds on the home grid and inside a
  folder.
- **Drag out of a folder works.** Dragging an icon out of an open folder hands
  off to Home reliably: once the finger leaves the panel, the drag continues
  on Home and the icon can be dropped on a home cell, the dock, or the remove
  area. While a folder drag is active the panel must let the drag leave — the
  folder pages while dragging (as in the Duo reference) or the drag exits the
  panel without the panel trapping it. If the drop has no valid target, the
  icon returns to its original folder slot (keep that behaviour for the
  no-target case). Do not snap back when a valid target exists.
- **Reorder inside a folder persists.** Dragging an icon to another position
  inside the same folder must be committed when the drag ends, so the saved
  order reflects the new position and the grid does not snap back on the next
  recomposition. The commit must happen for a normal release, not only while
  dragging.
- **Minimal resource cost.** No per-frame re-recording, no per-frame blur, no
  new always-on listeners, no new background work. Reuse the existing drag,
  ghost and glass paths. The minus badges, the title pill and the menu are
  static views, not animated per frame.

## Files to touch
- `AppContextMenu.kt` — the context menu's look (frosted card, rows, red
  destructive row).
- `MenuOverlays.kt` — where the menu is rendered and where "Edit Home Screen"
  enters edit mode.
- `FolderPanel.kt` — folder long-press menu, folder drag grab point, folder
  carry-out hand-off, folder reorder commit, folder title pill and minus
  badges.
- `HomeWorkspace.kt` — the white placement grid (`showsDropHint` draw) and
  the home drag visuals.
- `HomeDrag.kt`, `DragLanding.kt`, `DragOverlays.kt` — the drag ghost, the grab
  point, and the drop-target resolution (swap semantics).
- `LauncherScreen.kt` — edit-mode entry/exit and drag finish, only as far as
  the swap and the folder hand-off need it.
- `FolderEditing.kt`, `LauncherModel.kt` — the folder reorder commit
  (`moveFolderApp`) and the home reorder commit, for swap semantics.
- New or changed views for the minus badge, the folder title pill, and the
  checkmark/customise buttons, wherever the codebase puts such small views.

## Do NOT touch
- `LauncherScreen.kt`'s large lambda capture set — do not add or remove
  captures there (VerifyError risk: a capture change can break the whole
  class at load). Keep any change in that file minimal and outside the large
  lambda; prefer changing the drag/destination logic in `HomeDrag`,
  `FolderEditing` and `FolderPanel`.
- The menu's actions and their behaviour — only the look changes.
- The home grid, dock and folder geometry (sizes, gaps, positions) — this
  task does not move or resize them.
- The glass recipe (blur, tint, refraction band) — reuse it, do not retune it.

## Constraints
- The reorder must be a swap on the home grid AND inside a folder; do not
  leave one of them on shift/insert.
- The white grid must be gone in every drag (home, folder, dock) — not only
  in one of them.
- The folder drag must keep the grab point like the home drag does; do not
  leave the folder on centre-based dragging.
- Keep the `FOLDER_EDITING` gate behaviour: the folder drag/reorder/carry
  paths stay gated by it.
- Follow `tasks/CODING-RULES.md`. No AI attribution in the commit.

## Acceptance criteria
- [ ] Long-press on a home icon shows the frosted menu (Duo look); long-press
  on an icon inside a folder shows the same menu.
- [ ] "Edit Home Screen" from either menu enters edit mode: folder shows the
  title pill with name + X and minus badges on every icon; home shows minus
  badges on every icon and dock icon, plus the checkmark and customise
  buttons at the top right.
- [ ] The dragged icon follows the finger at the grab point (home and folder);
  it does not ride below the finger.
- [ ] No white placement grid appears during any drag.
- [ ] Dropping icon A onto icon B swaps them (home grid and inside a folder);
  dropping on an empty cell moves the icon there; no run of icons shifts one
  cell at a time.
- [ ] Dragging an icon out of a folder and dropping it on a home cell, the
  dock, or the remove area works; it does not snap back when the target is
  valid.
- [ ] Reordering inside a folder persists after release; the grid does not
  snap back.
- [ ] Unit tests and lint pass; no new per-frame work is introduced.

## Notes for the coding agent
- The Duo reference video is the design source of truth; the owner can attach
  it to this chat if you need the frames. The spec's descriptions above are
  measured from it — if a description and the video disagree, the video wins.
- If anything in this spec is unclear, ask Muse via 연우 rather than guessing.
- Do not dictate the implementation from the spec's file list: the list names
  the areas that own each behaviour, but judge from the code which files the
  change actually needs.

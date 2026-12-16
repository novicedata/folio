# Diagnose: sustained below-finger offset while dragging (not the pickup frame)

## Task

Diagnose ONLY. Do not change any code. Do not open a pull request.
Report the cause with file:line evidence. Follow tasks/CODING-RULES.md.

## The problem

On build 27.b.8.12.30, dragging an app icon in Home edit mode leaves the lifted
ghost consistently BELOW the finger while the finger keeps moving. This is a
SUSTAINED offset, not the pickup-frame bug that .12.30 fixed.

Measured from the device screen recording (Drive, .12.30, 1080x1708, 120fps),
touch indicator centre vs dragged Drive ghost centre, same posture:

- t=1.3s: ghost ~59px below the touch indicator
- t=1.4s: ghost ~68px below
- t=1.6s: ghost ~80px below

The gap persists across frames while the finger moves. It is NOT the first
lifted frame only.

## What is already fixed (do not re-diagnose)

.12.30 (commit 2d9d480b) fixed the PICKUP-frame bug: `awaitSlopOrLongPress()`
consumed the slop-crossing movement and returned only a Boolean, so the drag
initialised its pointer from the touch-down point. That fix is in and verified.
Do not propose it again. The sustained offset below is a different issue.

## What was already checked (do not re-do)

- The home grid does NOT shift down when entering edit mode. Measured row
  centres: normal mode 275/502/724, edit mode during drag 269/501/724
  (row 1 up ~6px is a measurement artefact of the "-" badge; rows 2-3
  unchanged). So "edit mode shifts all icons down" does not explain this.
- A ~16px grid down-shift appears only AFTER the drag ends (283/517/741),
  not during the drag, and is far smaller than the 60-80px drag offset.
- The previous diagnosis (tasks/folio-drag-below-finger-diagnose.md) already
  established there is no sustained below-finger offset in the lifted-ghost
  path AS READ THEN: the ghost centres on the latest pointer sample, and the
  66dp fallback path centres 9.9dp ABOVE the pointer. Either that reading
  missed a coordinate-frame mismatch, or the drag in this recording takes a
  different path. Determine which.

## What to determine

1. Which ghost path the edit-mode Home drag actually takes on device:
   the lifted path (`landing.lifted`, DragOverlays.kt) or the 66dp fallback
   path, and what decides between them (IconBounds lookup success/failure,
   `landing.begin` early return, Reduce Motion, the motion pass flag).
2. For that path, trace the ghost centre from the finger to the screen,
   naming every coordinate frame it passes through:
   - `change.position` in the pointerInput scope (HomeDrag.kt drag loop)
   - `drag.pointer = change.position + drag.rootOrigin`
   - `drag.rootOrigin` = `rootBounds.topLeft`, where `rootBounds` is
     `boundsInRoot()` of the `homeDragInput` composable (HomeDrag.kt:422),
     which is applied to the launcher root itself (LauncherScreen.kt:857)
   - the ghost offset `landing.heldAt(drag.pointer - drag.rootOrigin)`
     (DragOverlays.kt)
   - `landing.size` from `IconBounds::of(appId)` (window pixels, translated
     by `-rootInWindow` in DragLanding.kt `begin`; `rootInWindow` is set
     from `boundsInWindow().topLeft` at LauncherScreen.kt:857)
   - where `DragGhostOverlay` is placed (LauncherScreen.kt:1187) and which
     coordinate space its `Modifier.offset` is in
   - whether `IconBounds.update` (HomeTiles.kt, `boundsInWindow()`) records
     the bounds the drag actually starts from, and whether the "bounds are
     read outside the wiggle layer" comment means the recorded bounds can
     differ from the rendered icon position in edit mode
3. Find the term that can put the ghost ~60-80px (screen pixels in the
   recording, ~25-30dp) BELOW the finger and keep it there while the finger
   moves. Candidates to test, not to assume: a stale `rootOrigin` /
   `rootInWindow` captured before a layout shift; `landing.size` not matching
   the drawn ghost size so `heldAt`'s centre is wrong; the ghost being drawn
   in a different coordinate space than the pointer; a scale/shadow term
   shifting the rendered centre; the drag taking the fallback path with a
   different offset than the 9.9dp-above reading.
4. If the code alone cannot pin it down, say exactly what device evidence
   would decide it: which values to log (pointer, rootOrigin, rootInWindow,
   landing.size, the ghost's drawn bounds) on which frames, and what the
   comparison would look like.

## Constraints

- `LauncherScreen.kt` is out of scope for modification (giant capture lambda,
  VerifyError risk). If the cause lives there, say so and propose a fix in
  another file.
- Do not re-propose the .12.30 pickup fix or the edit-mode grid-shift
  hypothesis; both are already settled by measurement.
- Do not guess. Every claim needs a file:line and the coordinate frame it
  is stated in.

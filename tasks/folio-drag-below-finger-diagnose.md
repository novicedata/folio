# Diagnose: dragged icon still follows below the finger (.12.29 did not fix it)

## Symptom (the owner's words, device observation)

On the device, everything else from .12.29 works (the menu corner now reads as smooth as the Duo), but the drag is unchanged: when the owner long-presses an app icon and drags it (edit/jiggle mode), the dragged icon still follows from BELOW the fingertip. The duplicate copy is gone — this is the single lifted icon — but its centre sits below the finger instead of on it, so the finger covers its top and the icon reads as trailing underneath.

A video of the behaviour is in the chat (the owner sent it with the report); the key frame shows the Drive icon dragged out of its grid cell with the touch point above the icon's centre.

## What was already tried and ruled out (.12.29, commit f502f285)

.12.29 changed `DragLanding.heldAt` to centre the ghost on the finger:

- Before: `heldAt` returned `pointer - grab - (grab - center) * (scale - 1)`, keeping the spot the finger grabbed. Grabbing the icon above its centre left the copy trailing below the fingertip.
- After (.12.29): `heldAt` returns `pointer - center`, so the copy's top-left is the finger minus half the copy size and the copy is centred on the finger. The `grab` field and its assignment were removed. The lift scale is centred too (graphicsLayer scales about the copy's own centre, no transformOrigin override).

The owner is on .12.29 (the menu corner fix in the same build is confirmed working on device), so the build with this change is installed and the drag is still below the finger. Do NOT re-diagnose the `grab` offset — that mechanism is already removed. Do NOT re-propose centring `heldAt` — it is already done and did not fix the device behaviour.

## Goal

Find the actual cause, with file:line evidence, for why the dragged icon still follows below the finger on device despite `heldAt` centring the ghost. Diagnose only — do not change any code.

## Where to look (context, not directions)

- The lifted drag copy is drawn by `DragGhostOverlay` in `DragOverlays.kt` (the `landing.heldAt(drag.pointer - drag.rootOrigin)` offset). There is a second ghost path in the same file (a 66 dp copy used when `landing.lifted` is false) — establish which path the edit-mode home-grid drag actually takes on device, and whether the copy the owner sees is the one `heldAt` positions.
- `drag.pointer` is maintained in `HomeDrag.kt` (`drag.pointer = change.position + drag.rootOrigin`, i.e. window coordinates) and converted back with `- drag.rootOrigin` at the ghost. `drag.landing.begin` is called from `LauncherScreen.kt` (home/dock) and `FolderPanel.kt` (folder). Check whether the pointer, the root origin, or the icon bounds used at drag start carry an offset that survives the centring — for example a coordinate-frame mismatch, a stale origin, or a bounds record taken before/after the lift scale is applied.
- Consider whether the copy the owner sees is positioned by something other than `heldAt` at all during an edit-mode drag (for example the cell itself moving, a reorder offset, or a different overlay), and whether the finger the owner sees (the touch indicator in the recording) and the `drag.pointer` the code reads are the same point.
- The Duo (iPhone) reference: the dragged icon there is centred on (or slightly above) the finger. Do not assume the Duo's mechanism; establish Folio's own cause from Folio's code.

## Constraints

- Diagnose exactly — find the cause only. Do not change any code, do not open a pull request.
- Report the cause with file:line evidence: the exact function and lines where the below-finger offset is introduced, what the offset is (in dp or px), and why the .12.29 `heldAt` centring does not reach it.
- If the cause cannot be pinned from code alone, say exactly what device evidence (which frame, which measurement) would settle it, rather than guessing.
- Do not re-diagnose the `grab` offset or re-propose the `heldAt` centring. Do not touch `LauncherScreen.kt` in any proposed fix (its large lambda risks a VerifyError); if the cause lives there, say so and propose the fix in another file.
- Follow `tasks/CODING-RULES.md`.

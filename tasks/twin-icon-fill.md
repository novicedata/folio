---
id: twin-icon-fill
status: done
created: 2026-12-26
branch: liquid-floating-rail
---
# Twin icon fill on install

## Problem (owner's words, 2026-12-26)

The original icon logic: put the icon in the iPhone squircle shape; if there is empty space, enlarge it from the centre until there is no empty space; then apply the light expression. That logic no longer applies when an app is installed — the owner has to enlarge each icon by hand in the icon editor. In that process the icon colour also comes out greyish, a dark shade of the light, instead of the original colour.

Device evidence: a fresh Spotify install shows a black squircle tile with the green circle inset and black empty space around it. The Muse app shows a white tile with the blue m inset and white empty space around it, the white reading grey.

## Goal

A newly installed app's icon fills its squircle tile with no empty space around the artwork, centre-enlarged, with the light expression applied after — automatically, without the owner editing each icon. The original colour must not read grey/darkened.

## Constraints

- Do not touch the glass light's bottom shade value; the owner explicitly said to leave the bottom shade alone.
- Resource budget: no per-frame work. Icon baking happens at load; keep it there. If part of the goal cannot be met inside that budget, say so in the commit message instead of quietly dropping it or shipping an expensive version.
- LauncherScreen.kt: do not edit it. Its giant capture lambda has produced ART VerifyError crashes from capture-set changes; route around it.
- Version: bump to 1.0.1 (semver from 1.0.0). CHANGELOG [1.0.1] section with an Added heading (WhatsNewTest requires it) and a `<!-- beta N -->` tag on the line. roadmap.json needs a 1.0.1 section (RoadmapTest). If saved-icon drawing changes, bump SavedIcons.FORMAT so old saved icons redraw.
- Before removing or renaming anything, grep the tests for stale expectations and fix them in the same push.
- New user-facing strings need Korean and Chinese translations in the same push. No raw hex colours in screen code.
- Local build/test: skip the full suite; related tests only if cheap. CI verifies. Push directly to liquid-floating-rail, no PR.
- Read ~/workspace/shared-memory/MEMORY.md before work and update it directly before finishing.
- After pushing, fetch and reset --hard FETCH_HEAD so the tree is clean, and include `git status --porcelain` being empty in the report.

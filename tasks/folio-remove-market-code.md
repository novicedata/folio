---
id: folio-remove-market-code
status: done
created: 2026-12-22
branch: liquid-floating-rail
---
# Remove the Market/package feature from the code entirely

## User's words (verbatim)
- 2026-12-22 12:10: "위 3개도 안써. 창과 기능 자체 없애주고 패키지 연결해서 다운 받는 기능 자체를 없애줘" (about the Sources/Packages/Installed tabs)
- 2026-12-22 16:04: "잘됐는데 지금은 보이는 창만 없앤거잖아 맞지? 기능 자체도 코드에서 없애줘 코덱스 시켜" — the visible windows are gone (.13.6), now remove the feature itself from the code.

## Current state
- Head 00a0da0a, version 27.b.8.13.6. UI/entry points/background triggers already cut: MarketScreen shows only Folio Settings, MarketAccess.isOpen always false, MarketAutoUpdate.enabled always false, MarketRefreshJob.schedule only cancels, MarketLink.parse always null, manifest package/source intent filters and PackageImportActivity entry removed.
- Dormant code remains: the whole `:market` module, MarketSession, MarketSources, MarketHost, MarketWork, MarketApkInstall, MarketAppUpdate, MarketExternalApp, MarketImages, MarketProgress, MarketCompat, MarketUpdateNotice, MarketRefreshJob, PackageImportActivity class, market string resources, and references from LauncherScreen, MainActivity, BackupController, Supporter/customization code.

## Goal
Delete the package/Market feature from the code: no :market module, no Market* classes, no package download/install/update/source machinery, no market prefs/session, no leftover strings that only served it. Settings (CustomizationSheet) must keep working exactly as now; the app icon opens Settings; Android settings gear lands on Settings.

## Constraints
- **LauncherScreen.kt is dangerous**: its giant capture lambda (~120 captures) can produce ART VerifyError at class load when capture composition changes; JVM unit tests cannot catch it. Prefer restructuring that minimizes capture changes (e.g. move sheet hosting/state out, or replace market references with the smallest possible edit). Whatever you do, state in the commit message exactly how LauncherScreen was touched and why the change is minimal. If a clean removal truly requires restructuring LauncherScreen, do the smallest extraction that keeps the lambda's captures stable, and say so.
- Installed tweaks/packages on the user's phone: removing the machinery must not break Home. Whatever reads installedTweaks state today must keep behaving (tweaks the user already has on stay on, or degrade gracefully without crashing). Check BackupController restore and safe-mode/recovery paths that referenced packages; they should simply no longer mention packages.
- Tests: grep main+test+androidTest for every deleted symbol/string; update or delete stale tests in the same push (standing user rule). Source-string tests must not assert removed strings.
- Version bump to 27.b.8.13.7, CHANGELOG Unreleased entry with <!-- beta 7 --> tag. No new user-facing strings expected; if any, Korean+Chinese together. No raw hex colors.
- Resource constraint: removal only; nothing added may cost battery/heat/frames.
- No local build/test (VM too small; CI is the gate). Push directly to liquid-floating-rail; do not open a pull request. After pushing, fetch + reset --hard FETCH_HEAD and report git status --porcelain empty.
- If some piece genuinely cannot be removed without breaking Settings/Home, keep the smallest possible stub and name it explicitly in the commit message and your final report — do not silently leave dormant feature code.

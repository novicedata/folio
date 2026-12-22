# Example source

These are legacy packages based on Folio's themes and tweaks. CI uses them as examples for the standalone SDK validator.
The launcher no longer bundles this directory.

```
index.json                 the package list, with a copy of every manifest
revoked.json               nothing is revoked; the list exists so the format is always there
assets/                    images the index and depictions point at
packages/<name>/
  manifest.json            what the package is and what it may change
  depiction.json           its page in the Market
  tweaks.json              for tweak packages: which built-in tweak to turn on
```

## What's here

| Package | Section | Configures |
|---|---|---|
| Cabinet | tweaks | `tweaks.appPanels` |
| Harborline | tweaks | `tweaks.dockMagnify` |
| Roll Call | tweaks | `tweaks.notificationAppRow` |
| Palette | tweaks | `tweaks.tintNotifications` |
| Afterglow | tweaks | `tweaks.tintMedia` |
| Flipbook | tweaks | `tweaks.pageEffects` |
| Duet | tweaks | `tweaks.foldTransition` |
| StandBy 2 | tweaks | `tweaks.standby2` |
| Performatively | apps | `externalApp`, from Google Play |
| Classic, Dark, Tinted and Clear themes | themes | `theme` |

These entries originally shipped inside the app, so the index omits `url`, `sha256` and `size`. The example is unsigned.

## Images

`assets/home-clear.webp` is a real capture of the Clear theme. The other packages have no screenshots yet: their pages
are text until there are real captures of each tweak, rather than a picture that doesn't show the feature.

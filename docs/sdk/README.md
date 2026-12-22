# Folio SDK

This directory documents the legacy package format. As of 27.b.8.13.7 the launcher no longer bundles the example
source or reads package files. The standalone validator and schemas remain available for existing files.

| Page | What it covers |
|---|---|
| [Package format v1](format-v1.md) | `.foliopkg` files, sources, permissions, links |
| [JSON Schemas](schema/v1/) | Manifest, page, index, entry, revocation list, tweak bundle, settings page |
| [Example source](source/) | Sample themes and tweaks for the validator |
| [ADR 0002: signing](../adr/0002-signing.md) | Why ECDSA P-256, and how keys are pinned |
| [Threat model](threat-model.md) | Historical protections in the Market |
| [Cabinet sample](examples/cabinet/) | A complete `tweakBundle` package |
| [Decision records](../adr/) | Why the format works this way |

## Checking existing files

The validator needs only Python 3. From the repository root, run the following command with a source directory,
a package directory or a `.foliopkg` file.

```bash
python3 tools/folio-pkg.py validate docs/sdk/source
```

It checks files against the schemas, verifies references between files and checks format limits.

## Rules for every package

- **Data only:** JSON and images. No code of any kind: no DEX, JAR, native code or scripts (the `script` kind is reserved and refused).
- **Declare everything:** list every permission your package uses. The privacy label is built from that list.
- **Credit and licensing:** credit anything that inspired you, and don't include GPL code.
- **Made with AI:** if something helped make your package, set `aiAssisted` in the manifest and keep it on updates and
  forks, so the page can say so beside your name.
- **Look, read and fit like Folio:** contrast, screens, real screenshots and testing are in the template's
  [STANDARDS.md](https://github.com/McCal-Codes/folio-source-template/blob/main/STANDARDS.md), drawn from Folio's
  [standards](../standards/README.md).

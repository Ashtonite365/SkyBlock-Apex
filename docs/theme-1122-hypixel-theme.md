# Menu themes (theme-1122, 22 Nov 2026)

Themes: **Skyglass**, **Forge** (light / dark), **Hypixel**.

- The old "Hypixel" style (a chest-look /apex option of its own) is removed.
- "Vanilla" is renamed **Hypixel**. It is the same state as before: every Apex custom menu off (Hypixel's own
  chests), the vanilla inventory. Apex's own screens (/apex, the storage viewer) are drawn like Hypixel chest menus:
  a chest per section, Go Back arrow, no tabs, grey divider panes, toggles enchanted (glint) when ON, plain when OFF.

## Config migration (`config/apex/menu-style.json`)

| Saved before | Loads as |
|---|---|
| `"custom-menus": false` (old Vanilla, any `style`) | Hypixel; the saved `style` / `forge-mode` are kept for when custom menus go back on |
| `"style": "hypixel"` (removed Hypixel style) | Hypixel; Skyglass remembered |
| `"style": "vanilla"` or `"theme": "vanilla"` | Hypixel |
| `"theme": "skyglass" / "forge" / "hypixel"` | that theme |
| unknown / unreadable values | Skyglass defaults (loading never fails) |

Every save writes the new `"theme"` key plus `"custom-menus"` and a `"style"` of `skyglass`/`forge` only, so older
jars still read the file (they see custom menus off = their Vanilla).

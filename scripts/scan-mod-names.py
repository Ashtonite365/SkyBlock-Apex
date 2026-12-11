#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Name scan: other mods' names and the old mod id must not appear outside the listed exception set.

rg (PCRE2) finds identifier/word matches; this script then drops the listed exceptions and prints every
remaining hit. Exit code 0 = clean. Matching is per identifier part (camelCase / snake_case / kebab-case
boundaries), so words that merely contain the letters (encoding, neutral, Godin) are not hits.

Usage: scripts/scan-mod-names.py [repo root]
"""
import json, os, re, subprocess, sys

ROOT = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), '..'))

# Names searched for. Long names match anywhere inside an identifier; short ones only on identifier-part boundaries.
LONG = ['firmament', 'skyhanni', 'notenoughupdates', 'skyblockaddons', 'skytils', 'skyblocker', 'elitebot', 'dungeonroomsmod', 'jarvis']
SHORT = ['odin', 'neu', 'sba', 'drm', 'elite', 'danker']
L = r'(?:(?<![A-Za-z])|(?<=[a-z0-9])(?=[A-Z]))'
R = r'(?:(?![a-z])(?![A-Z][A-Z])|(?=[A-Z][a-z]))'
def short_re(w):
    return '|'.join([
        r'(?<![A-Za-z])' + w + r'(?![a-z])',                 # odin, odinSet, odin-pack
        L + w.capitalize() + r'(?![a-z])',                  # Odin, KuudraOdinLogic
        L + w.upper() + r'(?![a-z])(?![A-Z][A-Z])(?![A-Z]\b)', # ODIN, ODIN_POS, NEUItem (not NEUTRAL)
    ])
PATTERN = '(?i:' + '|'.join(LONG) + ')|' + '|'.join(short_re(w) for w in SHORT) + r'|Dungeon Rooms Mod'

# ---- exception set ----------------------------------------------------------------------------------
EXEMPT_PATHS = [
    r'^LICENSES/', r'^LICENSE$', r'^NOTICE$', r'^CREDITS\.md$', r'(^|/)[^/]*LICENSE[^/]*$', r'\.license$',
    r'^REUSE\.toml$', r'(^|/)REUSE\.toml$',                      # licence metadata (REUSE spec)
    r'^src/main/resources/META-INF/apex/(CREDITS\.md|credits\.json)$',  # Credits menu data
    r'^src/main/kotlin/features/credits/',                        # Credits menu sources
    r'^src/main/kotlin/features/misc/LicenseViewer\.kt$',         # licence viewer (part of the Credits menu)
    r'^src/main/kotlin/util/data/LegacyDataMigration\.kt$',       # must name the old ids to read old data
    r'^src/test/kotlin/util/data/LegacyDataMigrationTest\.kt$',
    r'^src/test/kotlin/util/data/KeyMappingMigrationTest\.kt$',  # pins the old key-mapping name it migrates from
    r'^scripts/scan-mod-names\.py$',
    r'^src/test/kotlin/features/menus/MenuSectionsTest\.kt$',     # guard test: asserts labels carry no mod-name tags                              # this scanner
    r'^scripts/gen-credits\.py$',                                 # Credits generator (CREDITS.md from credits.json)
    r'^src/main/resources/assets/apex/[^/]+/(SNAPSHOT\.txt|README\.md)$',  # licence notes of bundled third-party data
    r'^src/main/resources/assets/apex/old_look/old_look\.json$',   # bundled third-party item data, kept unmodified (source/credit fields)
    r'^src/main/kotlin/util/plus/ShHeader\.md$',                  # licence header template for ported files
    r'^\.git$',                                                   # worktree pointer file (not part of the source)
    r'^(SPLIT|REWRITE_PLAN|STATUS-[A-Z0-9]+)\.md$',                            # historical planning notes (record the removed vendored editor)
    r'^README\.md$',                                              # GPL section 5(a) notice and licence pointers
    r'^src/main/resources/fabric\.mod\.json$',                    # contributors (Firmament credit)
    r'^build-logic/src/main/kotlin/licenseinfo\.kt$',              # licence metadata (LICENSES-APEX.json)
    r'^third-party-licenses/',                                    # third-party licence texts and attributions
    r'^src/test/kotlin/buildcheck/',                                 # guard tests: assert licence/credit files ship
    r'^src/test/resources/apex-fixtures/item-wiki/',             # wiki fixture data (item names)
    r'^src/test/resources/ours-core-golden/repo-un189lore\.txt$',  # repo lore data: in-game text ("NEU NPC-Shops", "Elite X" enchant)
]
LICENCE_MARK = re.compile(r'SPDX|Copyright|©|\([cC]\)|[Ll]icen[cs]e|LGPL|GPL|BSD|Apache|MIT\b')
DATA_CREDIT = re.compile(r'"_(source|credit|licen[cs]e|attribution)"\s*:')
ALLOWED = [  # allowed external library / network references (spans are removed before matching)
    r'https?://[^\s"\'<>)\]`]+',                                  # URLs: network hosts and repo paths are unchanged
    r'io[./]github[./]moulberry[\w./]*',                          # NEU repo parser library
    r'io[./]github[./]notenoughupdates[./]moulconfig[\w./]*',      # MoulConfig library
    r'org\.notenoughupdates[\w.:-]*', r'notenoughupdates\.org',    # MoulConfig maven / xml namespace host
    r'\bNEU(?:Repository|RepositoryException|RepoFile|Item|Items|Ingredient|Recipe|CraftingRecipe|ForgeRecipe|'
    r'KatUpgradeRecipe|MobDropRecipe|NpcShopRecipe|TradeRecipe)\b',   # library class names
    r'\bNEU_SENTINEL_(?:COINS|EMPTY)\b',                          # library constants
    r'"[^"\s]*NotEnoughUpdates-REPO[^"\s]*"',                    # GitHub repo name of the item repo (download path)
    r'SkyHanni-REPO-main\b',
    r'NotEnoughUpdates/NotEnoughUpdates-REPO', r'"NotEnoughUpdates"',  # GitHub owner/repo of the item repo
    r'/resources/auctions/neu\b',                                 # remote lowest-BIN API path (host unchanged)
    r"Elite Voter's Badge",                                       # SkyBlock item name (not the mod)
    r'firmament:[\w/]*',                                          # texture-pack format keys packs use (forced, read-only compat)
]
ALLOWED_RE = re.compile('|'.join(ALLOWED))
GLOBS = ['!build/**', '!**/build/**', '!.gradle/**', '!run/**', '!.git/**', '!**/*.png', '!**/*.webp', '!**/*.jar', '!**/*.ogg']

def header_lines(path, lines):
    """Indexes of the leading comment block (licence header) of a source file."""
    out = set()
    for i, ln in enumerate(lines):
        s = ln.strip()
        if s == '' or s.startswith(('//', '/*', '*', '#', '<!--', '-->')) or s.endswith('*/'):
            out.add(i); continue
        break
    return out

def main():
    cmd = ['rg', '--pcre2', '--json', '--hidden', '-e', PATTERN] + sum((['-g', g] for g in GLOBS), []) + ['.']
    res = subprocess.run(cmd, cwd=ROOT, capture_output=True, text=True)
    if res.returncode not in (0, 1):
        print(res.stderr); return 2
    hits, cache, files_scanned = [], {}, set()
    exempt = [re.compile(p) for p in EXEMPT_PATHS]
    for line in res.stdout.splitlines():
        ev = json.loads(line)
        if ev['type'] != 'match': continue
        path = ev['data']['path']['text'].removeprefix('./')
        if any(e.search(path) for e in exempt): continue
        text = ev['data']['lines'].get('text', '')
        n = ev['data']['line_number'] - 1
        if path not in cache:
            try: cache[path] = open(os.path.join(ROOT, path), encoding='utf-8', errors='replace').read().split('\n')
            except OSError: cache[path] = []
        if n in header_lines(path, cache[path]) and LICENCE_MARK.search(text): continue
        if DATA_CREDIT.search(text): continue
        stripped = ALLOWED_RE.sub(lambda m: ' ' * len(m.group()), text)
        found = [m.group() for m in re.finditer(PATTERN, stripped)]
        if found: hits.append((path, n + 1, sorted(set(found)), text.rstrip()[:200]))
    for p, n, w, t in hits: print(f'{p}:{n}: {",".join(w)}: {t.strip()}')
    print(f'scan-mod-names: {len(hits)} hit(s) in {len({h[0] for h in hits})} file(s) outside the exception set')
    return 1 if hits else 0

if __name__ == '__main__':
    sys.exit(main())

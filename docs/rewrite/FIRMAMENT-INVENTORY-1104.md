<!-- SPDX-License-Identifier: GPL-3.0-or-later -->
# Remaining Firmament-derived code (chatnotif-1104 scan, 4 Nov 2026)

Nothing here has been rewritten yet. Every licence/copyright notice stays (REUSE.toml blanket `**/*.kt, **/*.java`
annotation to Linnea Gräf / Firmament Contributors, NOTICE, CREDITS.md, LICENSES/).

## Method
Baseline = `8ee5504ca` ("26.3 port baseline", the Firmament tree before Apex work: 604 .kt/.java files).
For each of the 2150 tracked .kt/.java files now: (1) share of non-trivial lines (>=14 chars, no imports/comments,
package renamed) that also occur somewhere in the baseline; (2) line diff ratio against the same-named baseline file.
Tier A = shared >= 30 % or ratio >= 0.6 (clearly derived). Tier B = shared >= 15 % or ratio >= 0.4 (review: many are
tiny mixins/utilities where boilerplate inflates the score). Everything else (2044 files) reads as already Apex's own
(earlier clean-room passes: ours-*, cleanroom2, cr1030, residue/specs). Per-file list: `firmament-inventory-1104.tsv`.

| Tier | Files | Lines |
|---|---|---|
| A (derived) | 37 | 1,854 |
| B (review) | 69 | 3,083 |
| Rewritten / own | 2,044 | rest |

Non-code still close to the baseline: build-logic `apex.*.gradle.kts` (5, identical), `settings.gradle.kts` (0.97),
`gradle/libs.versions.toml` (0.95), `gradle.properties`, `testagent/` + `javaplugin/` build scripts, `fabric.mod.json`
(0.65), `apex.mixins.json` (0.81), GUI XML (`gui/button_editor_fragment.xml` 0.79, `customchatcommands/wheel.xml` 0.70,
`editor_wheel.xml` 0.71), 6 storage-overlay/widget `.png.mcmeta` nine-slice files (identical), `filters/screen/always.json`,
`hotswap-agent.properties`, `web/package.json` + `web/REUSE.toml`, `translations/languages/zh_cn.json` (0.87),
`translations/extra.json`, and 467 of the 614 baseline `en_us.json` strings still worded exactly as upstream.
Shaders `circle_discard_color.{fsh,vsh}` differ from upstream (modified, still derived).

## What each group is and what depends on it
1. **Build tooling (not shipped in the jar)**: `build-logic/` (FabricModTransform, InnerJarsUnpacker, RepoDownload,
   licenseinfo, lookupversion, EnvFile), `javaplugin/` (javac plugin: Intermediary name resolution, InitReplacer,
   MappingTree, Utils), `symbols/` KSP processors (Subscribe, Config, GameTest, CompatMeta), `testagent/`
   (ProtectedToPublic agent). 20 files, ~1,265 lines. Everything depends on them at build time
   (`@Subscribe`/`@Config` registration, intermediary names in mixins, test agent for platformTest).
2. **Mixin accessors and key sanitizing**: `mixins/accessor/*` (HandledScreen, ChatHud, PlayerListHud, GameRenderer,
   NbtComponent, AbstractClientPlayer), `SanitizeInput`, `SanitizeKeyMappingPatch`, `SafeIsKeyDownPatch`,
   `AccessorKeyMappingKey`, `MixinAuditPreLaunch` + `MixinAuditTest`, Sodium accessor. 13 files, ~270 lines.
   Used by HUD, tab list, chat, storage, keybinds.
3. **Event glue**: input/HUD/entity/despawn/component mixins (`HudRenderEventsPatch`, `DispatchMouseInputEventsPatch`,
   `KeyPressInWorldEventPatch`, `EntityDespawnPatch`, `ComponentUpdateEventPatch`, `KeyboardHandlerRememberActionPatch`,
   `ChangeColorOfLivingEntities`, `CustomDurabilityBarPatch`, `DFUEntityIdFixPatch`, `SkippedPackItemModelFallbackPatch`,
   `customgui/PatchHandledScreen` 113 L), events (`EntityRenderTintEvent`, `SlotRenderEvents`, `EntityUpdateEvent`,
   `ChestInventoryUpdateEvent`, `DurabilityBarEvent`), texengine hooks (5, B, likely own). 21 files, ~770 lines.
   Every feature that subscribes to HUD, slot, entity or input events depends on these.
4. **JEI compat**: `ApexJeiPlugin` 246 L, `JeiRecipeLayouter` 154 L, `ApexJeiCategories`, `SBItemIngredient`, 2 JEI row
   mixins. 6 files, ~620 lines. Only the optional JEI integration.
5. **Core boot, API and config GUI glue**: `Apex.kt` 228 L (entrypoint), `api/v1/ApexAPI.java` + `impl/v1/ApexAPIImpl.kt`,
   `init/Intermediary.java`, `CaseInsensitiveLiteralCommandNode`, `AllConfigsGui`, `ApexConfigScreenProvider`,
   `IntegerInputHandler`, `ConfigHolderLoading`, `util/data/Config.kt`, `QuickCommands`, `CustomChatCommandsUI`,
   `misc/Hud.kt`, `ItemHotkeys`, `StoragePageSlot`, `ApexHoverComponent`, `ModifySize`, `PopupFragment`,
   `RememberedScrollPanel`. 19 files, ~1,280 lines. Boot order, config load/save, /apex commands.
6. **Small utilities**: `util/` Base64Util, ClipboardUtils, CommonSoundEffects, IntUtil, StringUtil, Timer, TestUtil,
   ScoreboardUtil, SortedMapSerializer, LoadResource, propertyutil, AbilityUtils, mc/NbtUtil, mc/FakeInventory,
   mc/CommonTextures, ChromaColourUtil, ... plus `CrystalHollowsWaypoints`, `PowderGrindingOverlay`, `OtherLodMods`,
   `SodiumTerrainNudge`, `TextUtilText` test. 27 files, ~740 lines. Several were already redone (e.g. AbilityUtils in
   2d-a) and only share boilerplate: confirm each against the baseline before touching it.
7. **Non-code** listed above.

## Phased clean-room plan (same process as cr1030: spec from behaviour/tests -> characterization golden on the old
file -> rewrite by someone who works from the spec only -> golden + all four test suites green -> notice narrowed)

| Phase | Scope | Order reason | Risk | Size (new lines, est.) |
|---|---|---|---|---|
| P1 | Group 6 small utilities + Group 2 accessors/sanitizers | Leaves first, tiny, easy to golden | Low | ~900 |
| P2 | Group 3 event glue mixins and events | Unblocks features; needs input/render goldens (HeadlessGui, platformTest) | Medium (input/render regressions) | ~800 |
| P3 | Group 5 core boot, API, config GUI glue | After events so boot wiring is rewritten once; config migration tests guard data | Medium-high (boot order, config loss) | ~1,300 |
| P4 | Group 4 JEI compat | Optional module, isolated; recipe-layout goldens first | Low-medium | ~650 |
| P5 | Group 1 build tooling (build-logic, javaplugin, KSP symbols, testagent) | Not shipped; do last so the build that checks the rest stays stable. Compare generated registries/jar listing byte-for-byte | Medium (breaks every build if wrong) | ~1,300 |
| P6 | Non-code: reword the 467 upstream en_us strings, drop or retranslate zh_cn, new GUI XML for button editor + chat wheel, own shaders, fresh fabric.mod.json/mixins json/gradle files | Text/data, no logic | Low | ~600 lines + 467 strings |
| P7 | Notices: replace the blanket REUSE `**/*.kt, **/*.java` Firmament line with per-path entries for anything still derived; keep NOTICE/CREDITS history credit; licence stays GPL-3.0-or-later | Only once P1-P6 land | Low (legal accuracy) | REUSE/CREDITS edits |

Total estimate: ~5,500 new lines over 6 jars. Until a file's phase lands it keeps its current headers and the REUSE
annotation unchanged.

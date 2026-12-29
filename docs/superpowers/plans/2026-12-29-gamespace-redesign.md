# GameSpace Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Redesign `com.crdroid.gamespace` into an OriginOS dark-glass + ASUS Armoury Crate/Game Genie console launcher and wide landscape in-game cockpit overlay, portable across AxionOS, MistOS, crDroid, LineageOS, Evolution-X, and other AOSP custom ROMs.

**Architecture:** Refactor on top of the existing Jetpack Compose + Material 3 Expressive + Hilt + Soong (`Android.bp`) core. Isolate all optional LineageOS/vendor/crDroid APIs behind a reflection-based `PlatformCompat` layer and `res/values/config.xml` flags, introduce a shared obsidian + mode-reactive `GameAccentPalette` theme and `MemoryMonitor` helper, split the 1,739-line `GamePanelCard.kt` into focused tab composables under `gamebar/panel/`, and replace the plain `SettingsScreen` list with an adaptive landscape/portrait console hub.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3 Expressive, Hilt, `PlatformComposeSceneTransitionLayout`, Android Soong (`Android.bp`, `platform_apis: true`).

**Spec:** `docs/superpowers/specs/2026-12-29-gamespace-redesign-design.md`

## Global Constraints

- Primary build system is AOSP Soong (`app/src/main/Android.bp`): `platform_apis: true`, `privileged: true`, `system_ext_specific: true`, `certificate: "platform"`.
- Zero hard imports of `lineageos.*`, `vendor.lineage.*`, `com.android.crdroid.utils.*`, or `com.android.internal.R.color.*` anywhere in `app/src/main/kotlin/`.
- Keep `BuildFlags.MAPPER_ENABLED = false` and do not alter game-session restore semantics, call-overlay routing, danmaku engine, or `SurfaceFlinger` FPS collection logic.
- Keep all existing `AppSettings` and `SystemSettings` preference keys backward-compatible (including `KEY_FPS_GRAPH_ENABLED` used by `SessionService.kt` and `ax_gaming_gesture_lock` / `persist.sys.ax_touch_boost`).
- Preserve all 5 `TileEditPanel` visibility toggles (`Boost Memory`, `FPS Graph`, `Profiles`, `Brightness`, `Music`) with clean column reflow when hidden.
- No continuous blur shaders (`RenderEffect`) or background polling loops while the overlay panel is closed or launcher is paused.
- Primary landscape overlay controls fit above the fold on `~360–412dp` tall × `~780–915dp` wide screens.
- Mode-reactive accent colors: Battery = `#22C55E`, Balanced = `#38BDF8`, Performance = `#F97316` / `#EF4444`.
- Tabular numerals (`fontFeatureSettings = "tnum"`) on FPS, latency, RAM, battery, and temperature readouts.
- Quick Start fallback order: `com.libremobileos.freeform.START_FREEFORM` → Android native `ActivityOptions` `WINDOWING_MODE_FREEFORM` → standard `startActivity`.
- Verification environment note: this machine has `java`, `javac`, `python3`, and `xmllint`, but no `kotlinc`, `gradle`, or full AOSP ROM tree. Every task uses concrete static verification (XML validity, banned-import checks, brace/symbol consistency); final Soong compilation (`m GameSpace`) must be run inside the target ROM tree (AxionOS/MistOS).

## Review Focus

- **Non-Lineage ROM missing optional classes/HALs at runtime:** `PlatformCompat` must catch `ClassNotFoundException`, `NoSuchMethodException`, `LinkageError`, and `SecurityException` (not just `Exception`) and cache lookups so unsupported toggles return `false` once without spamming logs or crashing.
- **Hidden `Tools` cards leaving dead half-columns:** When a user disables `Boost Memory`, `FPS Graph`, `Profiles`, `Brightness`, or `Music` in `TileEditPanel`, the landscape 2-column `Tools` tab must collapse/reflow cleanly (and hide an empty column if all cards in it are off) rather than leaving blank gaps.
- **Quick Start fallback crash on Android freeform-disabled ROMs:** Calling `setLaunchWindowingMode(WINDOWING_MODE_FREEFORM)` or `startActivity` from a Service context (`GameSideBar`) requires `FLAG_ACTIVITY_NEW_TASK` and a fallback `try/catch` to plain `startActivity` so tapping a Quick Start icon never silently fails or throws `AndroidRuntimeException`.
- **Overlay orientation change or extreme cutout/scaling:** Switching between landscape and portrait while the panel is open, or running at `360dp` height with a punch-hole cutout, must recompute `panelWidth`/`panelMaxHeight` cleanly without clipping the header or bottom strip.
- **SettingsActivity launch from overlay while already on top:** Tapping the overlay **Settings** button must dismiss the panel cleanly and pass `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TOP` without leaking the `WindowManager` overlay view.

---

## File Structure

- **Create:** `app/src/main/kotlin/com/crdroid/gamespace/utils/PlatformCompat.kt` — reflection wrappers for optional LineageOS/Health/LiveDisplay/PowerShare APIs, `config.xml` capability checks, and raw string keys for ROM-specific settings.
- **Create:** `app/src/main/kotlin/com/crdroid/gamespace/data/MemoryMonitor.kt` — `MemorySnapshot` + `ActivityManager.MemoryInfo` poller scoped to active composition lifecycle + GB formatter.
- **Create:** `app/src/main/kotlin/com/crdroid/gamespace/ui/theme/GameAccentPalette.kt` — shared obsidian base tokens and mode-reactive accent palettes (`Battery`, `Balanced`, `Performance`).
- **Create:** `app/src/main/kotlin/com/crdroid/gamespace/gamebar/panel/PanelWidgets.kt` — shared glass container, tabular telemetry chips, mode pills, sliders, `rememberBatteryInfo`, `rememberDrawablePainter`, `launchQuickStartApp` (with `2A` fallback), `GameMode` enum helpers.
- **Create:** `app/src/main/kotlin/com/crdroid/gamespace/gamebar/panel/PanelToolsTab.kt` — mode selector, FPS sparkline card, brightness slider, RAM/Boost Memory card, crosshair quick card, music controls card, quick toggles + Quick Start strip (landscape 2-column & portrait 1-column with visibility reflow).
- **Create:** `app/src/main/kotlin/com/crdroid/gamespace/gamebar/panel/PanelAimTab.kt` — crosshair studio (live preview, 8 styles, colors, size, opacity, X/Y offset, reset) + high touch polling & gesture lock quick toggles.
- **Create:** `app/src/main/kotlin/com/crdroid/gamespace/gamebar/panel/PanelSystemTab.kt` — wide tile grid, quick-start strip, refresh-rate/bypass/heat summary row, full Settings link, and `TileEditPanel` integration.
- **Modify:** `app/src/main/res/values/config.xml` — add the 5 `config_supports_*` booleans.
- **Modify:** `app/src/main/Android.bp` — remove `com.crdroid.apps.resources` and `commonutils`; document optional Lineage libs.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/data/SystemSettings.kt` — route Lineage/LiveDisplay/Health/pulse-bass calls through `PlatformCompat`.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/data/GameSession.kt` — replace `FastChargeMode` constants with `PlatformCompat`.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/data/GameOptimizationManager.kt` — return freed bytes from `boostMemory(exclude: String?): Long`.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/data/AppSettings.kt` — add `KEY_DIRECT_PANEL_OPEN` (`directPanelOpen`, default `true`).
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/gamebar/tiles/SystemToggles.kt` — route `LineageHardwareManager`/`LineageSettings` through `PlatformCompat`.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/gamebar/tiles/TileRepository.kt` — route `LineageHardwareManager`/`IPowerShare` and `config_supports_*` flags through `PlatformCompat`; add `onBoostMemoryComplete` callback / `lastFreedBytes` state.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/ui/preferences/Preferences.kt` — remove `commonutils`/`IconTinterUtils` and `IconStyleKeys` observer; render crisp monochrome console icons inside styled dark preference rows.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/ui/theme/Theme.kt` — switch `GameSpaceTheme` to obsidian console dark palette with optional `GameAccentPalette` provider.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/gamebar/OverlayTheme.kt` — replace `com.android.internal.R.color.*`, `Cam`, and `dynamicDarkColorScheme` with self-contained obsidian glass tokens tinted by `GameAccentPalette`.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/res/values/strings.xml` — add minimal English strings for tabs, launcher nav, RAM card, direct panel open, and Quick Start fallback hints.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/gamebar/GameBarView.kt` — support `directPanelOpen` (single-tap straight to `onShowPanel`, skipping `VerticalPill`).
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/gamebar/GameSideBar.kt` — pass `directPanelOpen`, `onOpenSettings`, and compute adaptive landscape/portrait panel bounds safely inside cutout/nav insets.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/gamebar/GamePanelCard.kt` — slim shell hosting persistent header, `Tools / Aim / System` tab bar, `TileEditPanel` transition, and responsive orientation dispatch to `gamebar/panel/*`.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/ui/viewmodel/SettingsViewModel.kt` — route `highTouchPollingSupported` and `bypassChargeSupported` through `PlatformCompat`; add `setPreferredMode(packageName: String, mode: Int)`.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/settings/GameCarousel.kt` — upgrade to large console cover-art showcase with focused scaling and palette-tinted backdrop support.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/settings/SettingsScreen.kt` — adaptive landscape (top HUD bar + Library showcase + bottom action bar) and portrait (top telemetry strip + bottom nav bar) hub with `Library / Tuning / Overlay` tabs, 2-column wide preference grids, empty library state, and `directPanelOpen` switch.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/settings/SettingsActivity.kt` — pass dark edge-to-edge system bar style cleanly.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/settings/PerAppSettingsActivity.kt` — dark console layout with palette-tinted header, Play button, visual 3-mode selector cards, ANGLE option (when available), and destructive Remove action.
- **Modify:** `app/src/main/kotlin/com/crdroid/gamespace/settings/AppSelectorActivity.kt` — align containers/search pill to dark glass console palette.

---

### Task 1: Cross-ROM Compatibility Layer, `config.xml`, and `Android.bp` Cleanup

**Files:**
- Create: `app/src/main/kotlin/com/crdroid/gamespace/utils/PlatformCompat.kt`
- Modify: `app/src/main/res/values/config.xml`
- Modify: `app/src/main/Android.bp`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/data/SystemSettings.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/data/GameSession.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/tiles/SystemToggles.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/tiles/TileRepository.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/ui/viewmodel/SettingsViewModel.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/ui/preferences/Preferences.kt`

**Interfaces:**
- Produces in `com.crdroid.gamespace.utils.PlatformCompat`:
  - `const val SETTING_PULSE_BASS_HAPTICS = "pulse_bass_haptics"`
  - `const val SETTING_DOUBLE_TAP_SLEEP = "double_tap_sleep_gesture"`
  - `const val SETTING_HIGH_TOUCH_POLLING = "high_touch_polling_rate_enable"`
  - `const val SETTING_BYPASS_CHARGE = "bypass_charge_enabled"`
  - `const val FAST_CHARGE_NONE = 0` / `FAST_CHARGE_ON = 1` (resolved reflectively from `vendor.lineage.health.FastChargeMode` if present)
  - `fun hasLineageSettings(): Boolean`
  - `fun isProfilesSupported(context: Context): Boolean`
  - `fun isSmartPixelsSupported(context: Context): Boolean`
  - `fun isDoubleTapSleepSupported(context: Context): Boolean`
  - `fun isPulseBassHapticsSupported(context: Context, hasVibrator: Boolean): Boolean`
  - `fun isBypassChargeSupported(context: Context): Boolean`
  - `fun isHighTouchPollingSupported(context: Context): Boolean`
  - `fun isReadingEnhancementSupported(context: Context): Boolean`
  - `fun isOutdoorModeSupported(context: Context): Boolean`
  - `fun getAutoOutdoorMode(context: Context): Boolean` / `setAutoOutdoorMode(context: Context, enabled: Boolean)`
  - `fun isFastChargeSupported(context: Context): Boolean`
  - `fun getFastChargeMode(context: Context): Int` / `setFastChargeMode(context: Context, mode: Int)`
  - `fun getPowerShareHandle(): PowerShareHandle?` (interface with `isEnabled(): Boolean`, `setEnabled(enabled: Boolean)`)
  - `fun getLineageSystemInt(resolver: ContentResolver, key: String, default: Int): Int` / `putLineageSystemInt(resolver: ContentResolver, key: String, value: Int)`

- [ ] **Step 1: Add capability booleans to `app/src/main/res/values/config.xml`**
  Add:
  - `config_supports_profiles` (`false`)
  - `config_supports_smart_pixels` (`false`)
  - `config_supports_double_tap_sleep` (`false` — `PlatformCompat.isDoubleTapSleepSupported` returns `true` if either this bool is `true` OR `hasLineageSettings()` is `true`)
  - `config_supports_pulse_bass_haptics` (`false`)
  - `config_supports_bypass_charge` (`false`)

- [ ] **Step 2: Create `app/src/main/kotlin/com/crdroid/gamespace/utils/PlatformCompat.kt`**
  Implement all listed methods with cached `Class.forName(...)` / `Method` reflection, catching `Throwable` (`ClassNotFoundException`, `NoSuchMethodException`, `LinkageError`, `SecurityException`, `RuntimeException`) so missing Lineage/vendor classes never crash or spam logs. Use `Build.MANUFACTURER.equals("Google", ignoreCase = true) || SystemProperties.getBoolean("persist.sys.battery_bypass_supported", false) || config_supports_bypass_charge` for `isBypassChargeSupported`.

- [ ] **Step 3: Refactor all 6 Kotlin consumers to use `PlatformCompat`**
  - `SystemSettings.kt`: remove `lineageos.*` and `vendor.lineage.*` imports; replace `Settings.Secure.PULSE_BASS_HAPTICS` with `PlatformCompat.SETTING_PULSE_BASS_HAPTICS`, `LineageSettings` with `PlatformCompat.getLineageSystemInt/putLineageSystemInt`, `LiveDisplayManager` with `PlatformCompat.isOutdoorModeSupported/getAutoOutdoorMode/setAutoOutdoorMode`, `HealthInterface`/`FastChargeMode` with `PlatformCompat.isFastChargeSupported/getFastChargeMode/setFastChargeMode`.
  - `GameSession.kt`: remove `vendor.lineage.health.FastChargeMode`; use `PlatformCompat.FAST_CHARGE_NONE` and `PlatformCompat.FAST_CHARGE_ON`. Also guard `pulseBassHaptics`, `doubleTapToSleep`, and `highTouchPollingRate` writes behind their `PlatformCompat.is*Supported` checks so unsupported ROM keys are never written.
  - `SystemToggles.kt`: remove `lineageos.*` imports; route `READING_MODE` / `SMART_PIXELS` / `PROFILES` toggles through `PlatformCompat` (safely returning `false` on unsupported ROMs).
  - `TileRepository.kt`: remove `LineageHardwareManager` and `IPowerShare` imports; gate `READING_MODE`, `POWER_SHARE`, `PROFILES`, and `SMART_PIXELS` via `PlatformCompat`.
  - `SettingsViewModel.kt`: remove `LineageHardwareManager` import; compute `highTouchPollingSupported`, `bypassChargeSupported`, `doubleTapSleepSupported`, and `pulseBassHapticsSupported` via `PlatformCompat`.
  - `Preferences.kt`: remove `com.android.crdroid.utils.IconTinterUtils`, `IconStyleKeys`, `LocalIconStyleVersion`, and `ProvideIconStyle`; render `PreferenceIcon` with `GameSpaceIcon(icon, contentDescription = null, tint = ...)` inside a subtle rounded surface badge.

- [ ] **Step 4: Clean up `app/src/main/Android.bp`**
  Remove `"com.crdroid.apps.resources"` and `"commonutils"` from `static_libs`. Keep `"org.lineageos.platform.internal"` and `"vendor.lineage.powershare-V1-java"` with a brief comment noting they can be removed on non-Lineage ROMs with zero Kotlin changes.

- [ ] **Step 5: Verify no banned hard imports remain and XML is valid**
  Run:
  ```bash
  xmllint --noout /home/shu/android/packages_apps_GameSpace/app/src/main/res/values/config.xml && ! grep -rnE "^import (lineageos\.|vendor\.lineage\.|com\.android\.crdroid\.utils\.)" /home/shu/android/packages_apps_GameSpace/app/src/main/kotlin && ! grep -nE "crdroid\.apps\.resources|commonutils" /home/shu/android/packages_apps_GameSpace/app/src/main/Android.bp
  ```
  Expected: exit code `0` with no matches.

- [ ] **Step 6: Commit**
  ```bash
  git -C /home/shu/android/packages_apps_GameSpace add -- app/src/main/Android.bp app/src/main/res/values/config.xml app/src/main/kotlin/com/crdroid/gamespace/utils/PlatformCompat.kt app/src/main/kotlin/com/crdroid/gamespace/data/SystemSettings.kt app/src/main/kotlin/com/crdroid/gamespace/data/GameSession.kt app/src/main/kotlin/com/crdroid/gamespace/gamebar/tiles/SystemToggles.kt app/src/main/kotlin/com/crdroid/gamespace/gamebar/tiles/TileRepository.kt app/src/main/kotlin/com/crdroid/gamespace/ui/viewmodel/SettingsViewModel.kt app/src/main/kotlin/com/crdroid/gamespace/ui/preferences/Preferences.kt
  git -C /home/shu/android/packages_apps_GameSpace commit -m "feat: add PlatformCompat layer and drop crDroid-only couplings"
  ```

---

### Task 2: Obsidian + Mode-Reactive Theme, `MemoryMonitor`, `AppSettings`, and Strings

**Files:**
- Create: `app/src/main/kotlin/com/crdroid/gamespace/ui/theme/GameAccentPalette.kt`
- Create: `app/src/main/kotlin/com/crdroid/gamespace/data/MemoryMonitor.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/ui/theme/Theme.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/OverlayTheme.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/data/AppSettings.kt`
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Produces in `com.crdroid.gamespace.ui.theme.GameAccentPalette`:
  - `@Immutable data class GameAccentColors(val primary: Color, val primaryGlow: Color, val container: Color, val onContainer: Color, val edge: Color)`
  - `object ConsolePalette` (`Canvas = Color(0xFF0B0E14)`, `Surface = Color(0xFF121722)`, `SurfaceElevated = Color(0xFF192030)`, `Edge = Color(0x1AFFFFFF)`, `TextPrimary = Color(0xFFF1F5F9)`, `TextSecondary = Color(0xFF94A3B8)`, `Alert = Color(0xFFEF4444)`)
  - `fun accentForGameMode(systemMode: Int): GameAccentColors` (`GAME_MODE_BATTERY` → `#22C55E`, `GAME_MODE_PERFORMANCE` → `#F97316` with `#EF4444` glow, default/`GAME_MODE_STANDARD` → `#38BDF8`)
  - `val LocalGameAccent = staticCompositionLocalOf<GameAccentColors>`
  - `fun tabularTextStyle(base: TextStyle): TextStyle` (`base.copy(fontFeatureSettings = "tnum")`)
- Produces in `com.crdroid.gamespace.data.MemoryMonitor`:
  - `data class MemorySnapshot(val usedBytes: Long, val totalBytes: Long, val availableBytes: Long)` with `val usedFraction: Float` (clamped `0f..1f`, `0f` if `totalBytes <= 0`) and `fun formatGb(): String` (e.g. `"4.2 / 8.0 GB"`)
  - `fun readMemorySnapshot(context: Context): MemorySnapshot`
  - `@Composable fun rememberMemoryInfo(intervalMs: Long = 2000L): MemorySnapshot` (polls only while composed, cancels cleanly on dispose)
- Produces in `AppSettings`:
  - `const val KEY_DIRECT_PANEL_OPEN = "gamespace_direct_panel_open"`
  - `var directPanelOpen: Boolean` (default `true`)

- [ ] **Step 1: Create `GameAccentPalette.kt`**
  Define `ConsolePalette`, `GameAccentColors`, `accentForGameMode(systemMode: Int)`, `LocalGameAccent`, and `tabularTextStyle(base: TextStyle)`.

- [ ] **Step 2: Create `MemoryMonitor.kt`**
  Read `ActivityManager.MemoryInfo` (`totalMem`, `availMem`, `usedBytes = (totalMem - availMem).coerceAtLeast(0L)`). Format GB with `Locale.US` or default single-decimal (`String.format(Locale.US, "%.1f / %.1f GB", ...)`). In `rememberMemoryInfo`, use `LaunchedEffect` + `delay(intervalMs)` so polling stops automatically when disposed/dismissed.

- [ ] **Step 3: Update `Theme.kt` and `OverlayTheme.kt`**
  - `Theme.kt`: update `GameSpaceTheme(gameMode: Int = GameManager.GAME_MODE_STANDARD, content: @Composable () -> Unit)` to build a `darkColorScheme` anchored on `ConsolePalette` (`Canvas`, `Surface`, `SurfaceElevated`) + animated `accentForGameMode(gameMode)`, providing `LocalGameAccent`.
  - `OverlayTheme.kt`: remove all `com.android.internal.R.color.*`, `com.android.internal.graphics.cam.Cam`, and `dynamicDarkColorScheme` imports. Build `OverlayColors` for `DEFAULT`, `GLASS`, and `TINTED` using explicit obsidian dark-glass ARGB tokens tinted by `accentForGameMode(gameMode)`. Keep `legible()` contrast check using pure `ColorUtils`. Export `OverlayTheme(gameMode: Int = GameManager.GAME_MODE_STANDARD, content: @Composable () -> Unit)`.

- [ ] **Step 4: Add `KEY_DIRECT_PANEL_OPEN` to `AppSettings.kt` and strings to `res/values/strings.xml`**
  Add concise English strings for:
  - Launcher nav: `nav_library` (`Library`), `nav_tuning` (`Tuning`), `nav_overlay` (`Overlay`), `empty_library_title` (`No games yet`), `empty_library_summary` (`Add a game to unlock per-game profiles and the in-game cockpit.`), `configure_game` (`Configure`), `play_game` (`Play`)
  - Overlay tabs: `panel_tab_tools` (`Tools`), `panel_tab_aim` (`Aim`), `panel_tab_system` (`System`)
  - Memory & settings: `ram_label` (`RAM`), `direct_panel_open_title` (`Open cockpit directly`), `direct_panel_open_summary` (`Skip the quick pill and open the full panel on tap`), `open_gamespace_settings` (`GameSpace settings`), `cd_open_settings` (`Open settings`), `quick_controls` (`Quick controls`), `aim_preview` (`Live preview`), `focus_controls` (`Focus controls`), `heat_status_label` (`Heat alert at %1$d°C`)

- [ ] **Step 5: Verify no `com.android.internal.R.color` or `Cam` imports remain and `strings.xml` is valid**
  Run:
  ```bash
  xmllint --noout /home/shu/android/packages_apps_GameSpace/app/src/main/res/values/strings.xml && ! grep -rnE "com\.android\.internal\.R\.color|com\.android\.internal\.graphics\.cam\.Cam|dynamicDarkColorScheme" /home/shu/android/packages_apps_GameSpace/app/src/main/kotlin
  ```
  Expected: exit code `0` with no matches.

- [ ] **Step 6: Commit**
  ```bash
  git -C /home/shu/android/packages_apps_GameSpace add -- app/src/main/kotlin/com/crdroid/gamespace/ui/theme/GameAccentPalette.kt app/src/main/kotlin/com/crdroid/gamespace/data/MemoryMonitor.kt app/src/main/kotlin/com/crdroid/gamespace/ui/theme/Theme.kt app/src/main/kotlin/com/crdroid/gamespace/gamebar/OverlayTheme.kt app/src/main/kotlin/com/crdroid/gamespace/data/AppSettings.kt app/src/main/res/values/strings.xml
  git -C /home/shu/android/packages_apps_GameSpace commit -m "feat: add obsidian theme, mode-reactive accents, MemoryMonitor, and direct-open pref"
  ```

---

### Task 3: Edge Handle Direct-Open Flow & Adaptive Overlay Bounds

**Files:**
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/GameBarView.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/GameSideBar.kt`

**Interfaces:**
- Consumes: `AppSettings.directPanelOpen`, `OverlayTheme(gameMode)`, `GameModeUtils.activeGame?.mode`
- Modifies `GameBarView(...)`: adds `directPanelOpen: Boolean` parameter; when `true`, tapping `PillTab` invokes `onShowPanel()` directly instead of transitioning to `GameBarScenes.VerticalPill`.
- Passes to `GamePanelCard(...)` (built in Task 4):
  - `panelWidth: Dp`
  - `maxHeight: Dp`
  - `isLandscape: Boolean`
  - `onOpenSettings: () -> Unit` (dismisses panel cleanly and launches `SettingsActivity` with `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TOP`)

- [ ] **Step 1: Add `directPanelOpen` support in `GameBarView.kt`**
  When `directPanelOpen == true`, `PillTab`'s `onTap` calls `onShowPanel()` directly. When `false`, retain the existing `SceneTransitionLayout` transition to `VerticalPill`.

- [ ] **Step 2: Update `GameSideBar.kt` sizing, theme mode, and Settings shortcut**
  - Pass `directPanelOpen = appSettings.directPanelOpen` to `GameBarView`.
  - Pass `gameMode = gameModeUtils.activeGame?.mode ?: GameManager.GAME_MODE_STANDARD` to `OverlayTheme`.
  - In `PanelContent()`: compute `bounds = wm.maximumWindowMetrics.bounds` and `isLandscape = bounds.width() > bounds.height()`.
    - Landscape: `panelWidth = (screenWidthDp - 48.dp).coerceIn(320.dp, 620.dp)`, `panelMaxHeight = (screenHeightDp - 24.dp - navBottomDp).coerceIn(260.dp, 360.dp)`, vertically centered on the docked edge (`AbsoluteAlignment.CenterLeft` / `AbsoluteAlignment.CenterRight`).
    - Portrait: `panelWidth = (screenWidthDp - 24.dp).coerceIn(280.dp, 360.dp)`, `panelMaxHeight = (screenHeightDp - 96.dp - navBottomDp).coerceIn(260.dp, 560.dp)`, preserving top/bottom edge alignment near the handle.
  - Add `openSettings()`: calls `requestDismissPanel()` and posts an `Intent(context, SettingsActivity::class.java)` with `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TOP` wrapped in `runCatching`.
  - On `onConfigurationChanged()`, close any open panel cleanly via `forceRemovePanel()` so metrics/insets recompute on reopen without clipping.

- [ ] **Step 3: Verify references and balanced braces in modified files**
  Run:
  ```bash
  python3 -c '
  for p in ["app/src/main/kotlin/com/crdroid/gamespace/gamebar/GameBarView.kt", "app/src/main/kotlin/com/crdroid/gamespace/gamebar/GameSideBar.kt"]:
      s = open("/home/shu/android/packages_apps_GameSpace/" + p).read()
      assert s.count("{") == s.count("}"), p
      assert s.count("(") == s.count(")"), p
  print("OK")
  '
  ```
  Expected: `OK`

- [ ] **Step 4: Commit**
  ```bash
  git -C /home/shu/android/packages_apps_GameSpace add -- app/src/main/kotlin/com/crdroid/gamespace/gamebar/GameBarView.kt app/src/main/kotlin/com/crdroid/gamespace/gamebar/GameSideBar.kt
  git -C /home/shu/android/packages_apps_GameSpace commit -m "feat: add direct cockpit open flow and adaptive landscape overlay bounds"
  ```

---

### Task 4: Split `GamePanelCard.kt` into Modular Cockpit Overlay (`gamebar/panel/`)

**Files:**
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/data/GameOptimizationManager.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/tiles/TileRepository.kt`
- Create: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/panel/PanelWidgets.kt`
- Create: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/panel/PanelToolsTab.kt`
- Create: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/panel/PanelAimTab.kt`
- Create: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/panel/PanelSystemTab.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/gamebar/GamePanelCard.kt`

**Interfaces:**
- `GameOptimizationManager.boostMemory(exclude: String?): Long` (returns freed bytes; keeps existing toast).
- `TileRepository.lastFreedMemoryBytes: MutableState<Long?>` and `fun boostMemory()` updates it on main thread via `Handler(Looper.getMainLooper())`.
- `PanelWidgets.kt` exposes: `GameMode`, `toSystemGameMode()`, `fromSystemGameMode()`, `AppInfo`, `BatteryInfo`, `GlassCard`, `TelemetryChip`, `ModeSelectorRow`, `QuickStartAppStrip`, `launchQuickStartApp(context: Context, packageName: String): Boolean` (LMOFreeform → `ActivityOptions.setLaunchWindowingMode(WINDOWING_MODE_FREEFORM)` → plain `startActivity`, always with `FLAG_ACTIVITY_NEW_TASK` and `runCatching`), `rememberBatteryInfo()`, `rememberCurrentTime()`, `rememberDrawablePainter()`, `BrightnessSlider`, `TileButton`, `PageIndicator`, `SettingToggleRow`.
- `GamePanelCard(...)` accepts `panelWidth: Dp`, `maxHeight: Dp`, `isLandscape: Boolean`, `onOpenSettings: () -> Unit`, plus existing interactor/repo/utils params, and dispatches cleanly across `PanelTab { Tools, Aim, System }` and `editing: Boolean` (`TileEditPanel`).

- [ ] **Step 1: Add freed-bytes return to `GameOptimizationManager.kt` and state to `TileRepository.kt`**
  Update `boostMemory(exclude: String?): Long` to return `freed` bytes (keep toast message). In `TileRepository`, add `val lastFreedMemoryBytes = mutableStateOf<Long?>(null)` and update it after `optimizationManager.boostMemory(game)` completes.

- [ ] **Step 2: Create `gamebar/panel/PanelWidgets.kt`**
  Move shared helpers from `GamePanelCard.kt` cleanly into `PanelWidgets.kt`. Implement `launchQuickStartApp` following the exact 3-step `2A` fallback:
  1. Check `queryBroadcastReceivers` for `com.libremobileos.freeform.START_FREEFORM`; if non-empty, send broadcast and return `true`.
  2. Otherwise resolve `pm.getLaunchIntentForPackage(packageName)?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }`. Try `context.startActivity(intent, ActivityOptions.makeBasic().apply { setLaunchWindowingMode(WindowConfiguration.WINDOWING_MODE_FREEFORM) }.toBundle())`.
  3. On any exception, fall back to `context.startActivity(intent)`. Return `true` if started.
  Apply `tabularTextStyle(...)` to `TelemetryChip` and numeric readouts.

- [ ] **Step 3: Create `gamebar/panel/PanelToolsTab.kt`**
  Build both landscape 2-column and portrait 1-column views using `rememberMemoryInfo()`:
  - **Left column candidates** (only rendered when visible): `ModeSelectorRow` (`isProfilesVisible`), `FpsGraphCard` (`isFpsGraphVisible`), `BrightnessSlider` (`isBrightnessVisible`).
  - **Right column candidates**: `MemoryBoostCard` (`isBoostMemoryVisible` — shows used/total GB bar, tabular text, one-tap Boost button, brief inline freed-MB confirmation when `lastFreedMemoryBytes != null`), `CrosshairQuickCard` (always shown — toggle switch + current crosshair icon + click navigates to `Aim` tab), `MusicControlsCard` (`isMusicControlsVisible`).
  - **Column reflow rule:** filter out hidden cards per column; if either column becomes empty in landscape, let the remaining column fill the full width with no empty hole.
  - **Bottom pinned strip:** 1-row horizontally scrollable quick tiles (`tileRepository.tiles`, compact pills/icons) + `QuickStartAppStrip` when `apps.isNotEmpty()`.

- [ ] **Step 4: Create `gamebar/panel/PanelAimTab.kt`**
  Dedicated Crosshair Studio + Focus controls (2 columns in landscape, stacked in portrait):
  - Left: live preview box showing the active crosshair drawable tinted with selected color/opacity/size, enable toggle, **Focus controls** (`High Touch Polling Rate` when `PlatformCompat.isHighTouchPollingSupported(context)` is `true`, plus `Lock Gestures` toggle via `onToggleLock`).
  - Right: 8-style grid (4×2), 6 color swatches, Size slider, Opacity slider, X/Y offset sliders + Reset Position button.

- [ ] **Step 5: Create `gamebar/panel/PanelSystemTab.kt`**
  - Wide tile grid (5 columns in landscape, 4 columns in portrait) with `HorizontalPager` + `PageIndicator`.
  - Quick status row showing active `Refresh Rate Lock` (if `rates.size > 1`), `Bypass Charging` (if `PlatformCompat.isBypassChargeSupported`), `Heat Warning` threshold, and a prominent **Open GameSpace Settings** button (`onOpenSettings`).
  - Export `TileEditPanel` adapted cleanly to `panelWidth` (keeps all 5 visibility toggle rows + drag-and-drop active/available grids intact).

- [ ] **Step 6: Rewrite `GamePanelCard.kt` as the slim cockpit shell**
  Persistent top header: game icon, name, clock (compact in landscape), tabular telemetry chips (battery %, temp °C alerting red at `>= heatWarningTemp`, ping ms alerting red at `>= 150ms`, active mode badge), **Settings** icon button (`onOpenSettings`), **Edit** button, and **Close** button. Below header: sleek 3-segment tab strip (`Tools` / `Aim` / `System`) with `AnimatedContent` switching tabs or `TileEditPanel`. Wire `QuickStartAppIcon` to call `launchQuickStartApp` and `onDismiss()`.

- [ ] **Step 7: Verify file structure, balanced delimiters, and key symbols**
  Run:
  ```bash
  python3 -c '
  import glob
  files = ["app/src/main/kotlin/com/crdroid/gamespace/gamebar/GamePanelCard.kt"] + sorted(glob.glob("/home/shu/android/packages_apps_GameSpace/app/src/main/kotlin/com/crdroid/gamespace/gamebar/panel/*.kt"))
  for f in files:
      p = f if f.startswith("/") else "/home/shu/android/packages_apps_GameSpace/" + f
      s = open(p).read()
      assert s.count("{") == s.count("}"), p
      assert s.count("(") == s.count(")"), p
  print("OK:", len(files), "files")
  '
  ```
  Expected: `OK: 5 files`

- [ ] **Step 8: Commit**
  ```bash
  git -C /home/shu/android/packages_apps_GameSpace add -- app/src/main/kotlin/com/crdroid/gamespace/data/GameOptimizationManager.kt app/src/main/kotlin/com/crdroid/gamespace/gamebar/tiles/TileRepository.kt app/src/main/kotlin/com/crdroid/gamespace/gamebar/GamePanelCard.kt app/src/main/kotlin/com/crdroid/gamespace/gamebar/panel/
  git -C /home/shu/android/packages_apps_GameSpace commit -m "feat: redesign GamePanelCard into modular landscape/portrait cockpit overlay"
  ```

---

### Task 5: Console Launcher Hub Redesign (`SettingsScreen`, `GameCarousel`, `SettingsActivity`)

**Files:**
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/ui/viewmodel/SettingsViewModel.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/settings/GameCarousel.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/settings/SettingsScreen.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/settings/SettingsActivity.kt`

**Interfaces:**
- Consumes: `GameSpaceTheme`, `ConsolePalette`, `accentForGameMode`, `rememberMemoryInfo`, `rememberBatteryInfo`, `PlatformCompat`, `AppSettings.KEY_DIRECT_PANEL_OPEN`.
- Adds to `SettingsViewModel`: `fun setPreferredMode(packageName: String, mode: Int)` calling `gameModeUtils.setGameModeFor(packageName, systemSettings, mode)` and updating `_games.value` immediately; also exposes `doubleTapSleepSupported: Boolean` and `pulseBassHapticsSupported: Boolean`.
- Adds to `GameCarousel.kt`: `onFocusedGameChange: (RegisteredGame?) -> Unit` callback so `SettingsScreen` can tint the backdrop with the focused game's extracted `Palette` color and sync the anchored action bar (`Play`, `Configure`, inline 3-mode selector).

- [ ] **Step 1: Update `SettingsViewModel.kt`**
  Add `setPreferredMode(packageName: String, mode: Int)` updating both `gameModeUtils.setGameModeFor(...)` and the matching item in `_games`. Add `doubleTapSleepSupported` and `pulseBassHapticsSupported` from `PlatformCompat`.

- [ ] **Step 2: Upgrade `GameCarousel.kt` into the Console Cover-Art Showcase**
  Keep `HorizontalMultiBrowseCarousel` (or `HorizontalPager` with centered focused scaling) sized dynamically for landscape (`~190–220dp` tall hero cards) vs portrait (`~220dp`). Highlight the focused card with a mode-reactive hairline border (`accentForGameMode(game.mode).edge`), extracted `Palette` gradient fill, bold icon, title, and mode badge. Emit `onFocusedGameChange(game)` as the user scrolls or taps a card. Include the **Add Game** card at the end.

- [ ] **Step 3: Redesign `SettingsScreen.kt` as the Adaptive Console Hub**
  Enum `LauncherTab { Library, Tuning, Overlay }`. Check `isWideLandscape = configuration.screenWidthDp >= 600 && configuration.screenWidthDp > configuration.screenHeightDp`.
  - **Landscape (`isWideLandscape == true`):**
    - Top HUD bar: `GAMESPACE` title mark, segmented nav pills (`Library` / `Tuning` / `Overlay`), compact tabular telemetry strip (battery %, temp °C, RAM used/total from `rememberMemoryInfo()`), and back/close button.
    - `Library` tab: subtle radial/vertical backdrop tinted from `focusedGame.color` over `ConsolePalette.Canvas`, centered `GameCarousel` (or inviting empty state with **Add Game** CTA if `games.isEmpty()`), anchored bottom action bar with focused game title, inline 3-mode pills (`Battery` / `Balanced` / `Performance`), **Configure** button (`onConfigureGame`), and bold accent **Play** button (`launchGame`, hidden if `!launchable`).
    - `Tuning` / `Overlay` tabs: responsive 2-column grid of dark glass `PreferenceGroup` cards (`ConsolePalette.Surface` + `1dp` `ConsolePalette.Edge`).
  - **Portrait:**
    - Compact top brand + telemetry strip (`94% · 37°C · 4.2/8.0 GB`).
    - Bottom navigation bar (`Library` / `Tuning` / `Overlay`).
    - `Library`: `GameCarousel` + focused game action sheet directly below + optional compact game chips/grid when `games.size > 2`.
    - `Tuning` / `Overlay`: single-column dark glass preference cards.
  - Wire `PlatformCompat` gating on `Double-Tap to Sleep` (`viewModel.doubleTapSleepSupported`) and `Pulse Bass Haptics` (`viewModel.pulseBassHapticsSupported`).
  - Add `Direct panel open` switch (`AppSettings.KEY_DIRECT_PANEL_OPEN`, default `true`) in `Overlay`.
  - Add `Auto-detect games` toggle cleanly in `Overlay` (or bottom of `Library` action area / `Tuning`).

- [ ] **Step 4: Update `SettingsActivity.kt`**
  Use `enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT), navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))` so system bar icons stay crisp over the obsidian canvas. Pass active/focused mode or default `GameSpaceTheme`.

- [ ] **Step 5: Verify balanced delimiters & key hooks**
  Run:
  ```bash
  python3 -c '
  for p in [
      "app/src/main/kotlin/com/crdroid/gamespace/ui/viewmodel/SettingsViewModel.kt",
      "app/src/main/kotlin/com/crdroid/gamespace/settings/GameCarousel.kt",
      "app/src/main/kotlin/com/crdroid/gamespace/settings/SettingsScreen.kt",
      "app/src/main/kotlin/com/crdroid/gamespace/settings/SettingsActivity.kt",
  ]:
      s = open("/home/shu/android/packages_apps_GameSpace/" + p).read()
      assert s.count("{") == s.count("}"), p
      assert s.count("(") == s.count(")"), p
  print("OK")
  '
  ```
  Expected: `OK`

- [ ] **Step 6: Commit**
  ```bash
  git -C /home/shu/android/packages_apps_GameSpace add -- app/src/main/kotlin/com/crdroid/gamespace/ui/viewmodel/SettingsViewModel.kt app/src/main/kotlin/com/crdroid/gamespace/settings/GameCarousel.kt app/src/main/kotlin/com/crdroid/gamespace/settings/SettingsScreen.kt app/src/main/kotlin/com/crdroid/gamespace/settings/SettingsActivity.kt
  git -C /home/shu/android/packages_apps_GameSpace commit -m "feat: redesign GameSpace launcher into adaptive dark console hub"
  ```

---

### Task 6: Per-Game Settings & App Selector Styling + Final Cross-ROM Audit

**Files:**
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/settings/PerAppSettingsActivity.kt`
- Modify: `app/src/main/kotlin/com/crdroid/gamespace/settings/AppSelectorActivity.kt`

**Interfaces:**
- Consumes: `GameSpaceTheme(gameMode = viewModel.preferredMode)`, `ConsolePalette`, `accentForGameMode`, `GameSpaceIcon`.

- [ ] **Step 1: Redesign `PerAppSettingsActivity.kt`**
  Use dark `enableEdgeToEdge` bar styles and `GameSpaceTheme(gameMode = viewModel.preferredMode)`. Render a palette-tinted dark header card containing game icon, title, package subtitle, and **Play** button (when `pm.getLaunchIntentForPackage(pkg) != null`). Replace the plain mode `ListPreference` with a visual 3-card mode selector (`Battery` / `Balanced` / `Performance`) whose active border animates with `accentForGameMode`. Keep `ANGLE` driver selector (when `angleFeatureAvailable`) and bottom destructive Remove card.

- [ ] **Step 2: Align `AppSelectorActivity.kt` to dark console styling**
  Use dark `enableEdgeToEdge` bar styles, keep the existing search `TextField`, and style container/row backgrounds to `ConsolePalette.Surface` / `ConsolePalette.SurfaceElevated` with subtle hairline borders matching the hub.

- [ ] **Step 3: Run full repository static audit**
  Run:
  ```bash
  xmllint --noout /home/shu/android/packages_apps_GameSpace/app/src/main/res/values/config.xml /home/shu/android/packages_apps_GameSpace/app/src/main/res/values/strings.xml && ! grep -rnE "^import (lineageos\.|vendor\.lineage\.|com\.android\.crdroid\.utils\.)|com\.android\.internal\.R\.color|com\.android\.internal\.graphics\.cam\.Cam" /home/shu/android/packages_apps_GameSpace/app/src/main/kotlin && ! grep -nE "crdroid\.apps\.resources|commonutils" /home/shu/android/packages_apps_GameSpace/app/src/main/Android.bp && python3 -c '
  import glob
  for p in sorted(glob.glob("/home/shu/android/packages_apps_GameSpace/app/src/main/kotlin/**/*.kt", recursive=True)):
      s = open(p).read()
      assert s.count("{") == s.count("}"), p
      assert s.count("(") == s.count(")"), p
  print("ALL KOTLIN DELIMITERS OK")
  '
  ```
  Expected: exit code `0`, prints `ALL KOTLIN DELIMITERS OK`.

- [ ] **Step 4: Commit**
  ```bash
  git -C /home/shu/android/packages_apps_GameSpace add -- app/src/main/kotlin/com/crdroid/gamespace/settings/PerAppSettingsActivity.kt app/src/main/kotlin/com/crdroid/gamespace/settings/AppSelectorActivity.kt
  git -C /home/shu/android/packages_apps_GameSpace commit -m "feat: apply console styling to PerAppSettings and AppSelector"
  ```

---

## Self-Review Check
- **Spec coverage:** Every section covered — Visual system & mode-reactive accents (Task 2), Launcher landscape + portrait hub (Task 5), PerAppSettings & AppSelector (Task 6), Overlay edge handle + adaptive bounds (Task 3), Modular `gamebar/panel/*` cockpit with `Tools`/`Aim`/`System` tabs, RAM/Boost inline feedback, visibility reflow, and `2A` Quick Start fallback (Task 4), `PlatformCompat` + `config.xml` `1A` gating + `Android.bp` cleanup + `commonutils` removal (Task 1).
- **Type consistency:** `PlatformCompat`, `GameAccentColors`, `ConsolePalette`, `MemorySnapshot`, `rememberMemoryInfo`, `launchQuickStartApp`, `lastFreedMemoryBytes`, `KEY_DIRECT_PANEL_OPEN`, and `setPreferredMode` signatures match across producer and consumer tasks.
- **Honest verification:** Uses tools actually installed locally (`xmllint`, `grep`, `python3`) and explicitly states that Soong compilation (`m GameSpace`) runs inside the user's ROM tree.

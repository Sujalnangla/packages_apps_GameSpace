# GameSpace Redesign — Design Spec

**Date:** 2026-12-29  
**Repo:** `/home/shu/android/packages_apps_GameSpace` (forked from `crdroidandroid/android_packages_apps_GameSpace`, branch `17.0`, AxionOS-derived)  
**Target:** Privileged AOSP system app (`com.crdroid.gamespace`) portable across **AxionOS**, **MistOS**, **crDroid**, **LineageOS**, **Evolution-X**, and similar Android 16/17 custom ROMs.

---

## 1. Intent & Why

The current `GameSpace` 17.0 app already has strong underlying plumbing (Jetpack Compose, Material 3 Expressive, Hilt, `SurfaceFlinger` FPS tracking, refresh-rate lock, danmaku, freeform quick-start apps, hardware toggles, crosshair, music controls, rearrangeable tiles, and session restore), but its UI feels like a plain system Settings page with a cramped overlay:

- **In-game overlay (`GamePanelCard.kt`)** is locked to a `320dp` vertical scrolling column behind an extra vertical-pill tap. In landscape gaming, crosshair, memory boost, settings, FPS, modes, brightness, and tiles are buried below the fold.
- **Launcher (`SettingsScreen.kt` / `GameCarousel.kt`)** is a light/dark Material Settings list with a small `220dp` carousel instead of a dedicated gaming console hub.
- **Cross-ROM portability** has small, localized couplings to crDroid/LineageOS/SystemUI internals (`com.crdroid.apps.resources`, `org.lineageos.platform.internal`, `vendor.lineage.powershare-V1-java`, `vendor.lineage.health.FastChargeMode`, `com.android.internal.R.color.shade_panel_*`, `Settings.Secure.PULSE_BASS_HAPTICS`) that can break compilation or behavior on other ROMs such as AxionOS.

The goal is a cohesive redesign inspired by **ASUS Armoury Crate / Game Genie** and **OriginOS Game Space / Game Cube**: a dark, console-styled launcher plus a wide, glanceable landscape in-game cockpit with crosshair, settings link, live memory/boost, FPS/telemetry, performance modes, and quick toggles — while staying portable across custom ROMs.

---

## 2. Goals, Non-Goals, and Anti-Goals

### Goals
- **Landscape-first in-game cockpit** (`GamePanelCard` split into modular composables) showing telemetry, performance mode, FPS graph, live RAM + Boost Memory, crosshair controls, quick toggles, quick-start apps, brightness, music, and a direct **Settings** shortcut without heavy vertical scrolling.
- **Dedicated portrait overlay layout** that stays compact and usable on vertical games/screens.
- **Optional one-tap panel open** from the edge handle (`GameBarView`), while preserving the existing expandable quick-pill behavior as a toggleable preference.
- **Console-style GameSpace launcher** (`SettingsScreen`, `GameCarousel`, `PerAppSettingsActivity`) with adaptive landscape and portrait layouts, full-bleed cover-art showcase with palette-tinted backdrop, live system telemetry strip (battery, temperature, RAM, mode), focused-game action bar, and tabbed access to **Library**, **Tuning**, and **Overlay/Settings**.
- **Hybrid visual language:** OriginOS-inspired sleek dark translucent glass base paired with ASUS-inspired crisp telemetry readouts and mode-reactive accent colors (Battery = green, Balanced = cyan-blue, Performance = amber-crimson).
- **Cross-ROM portability layer** isolating optional LineageOS/crDroid/PowerShare/Health/LiveDisplay hooks and replacing fragile `com.android.internal.R.color` lookups with self-contained theme tokens so the app compiles and runs cleanly across AxionOS and other AOSP/Lineage-based ROMs.

### Non-Goals
- Rebuilding GameSpace as a standalone Gradle/Shizuku APK detached from AOSP privileged APIs.
- Enabling or redesigning the disabled key mapper (`BuildFlags.MAPPER_ENABLED = false`) — keep it cleanly behind its existing flag.
- Adding kernel/root-only CPU/GPU clock overclocking sliders or proprietary vendor tuning daemons.
- Changing underlying game-session restore semantics, call-overlay routing, danmaku engine, or `SurfaceFlinger` FPS collection logic.
- Full localization rewrite (keep existing strings and add only minimal English strings needed for new UI elements; existing `res/values-*` remain intact).

### Anti-Goals
- **No dead toggles:** hardware- or ROM-dependent controls (bypass charging, fast charge, high touch polling, outdoor mode, power share, reading mode, smart pixels, pulse bass haptics, double-tap-to-sleep) must never appear active or crash when unsupported on the host ROM/device.
- **No heavy background overhead in-game:** avoid continuous blur shaders or idle loops running behind fullscreen games; animate only during panel transitions/user interaction and stop polling when the panel closes.
- **No hidden vertical scroll trap in landscape:** primary controls (modes, FPS, RAM/boost, crosshair toggle, settings shortcut, key quick toggles) must fit above the fold on typical landscape phones (e.g. `~360–412dp` tall × `~780–915dp` wide).
- **No forced light mode in the console hub:** the launcher uses a dark gaming-console palette by default (overlay continues to support `Default / Glass / Tinted` styles on top of dark glass tokens).

---

## 3. Constraints

- **Build system:** AOSP Soong (`app/src/main/Android.bp`), `platform_apis: true`, `privileged: true`, `system_ext_specific: true`, `certificate: "platform"`.
- **UI stack:** Existing Jetpack Compose + Material 3 Expressive + Hilt + `PlatformComposeSceneTransitionLayout`.
- **Target ROMs:** Must work cleanly on **AxionOS** (already uses `ax_gaming_gesture_lock` and `persist.sys.ax_touch_boost`) and be easy to drop into **MistOS**, **crDroid**, **LineageOS**, **Evolution-X**, etc.
- **Existing API dependencies kept:** `MANAGE_GAME_MODE`, `ACCESS_FPS_COUNTER`, `SYSTEM_ALERT_WINDOW`, `WRITE_SECURE_SETTINGS`, `DELETE_CACHE_FILES`, `MEDIA_CONTENT_CONTROL`, `com.android.systemui.permission.SCREEN_RECORDING`, and existing `AndroidManifest.xml` services (`SessionService`, `ThreeFingerStateService`, `InGameCallRouteService`, `DanmakuServiceListener`).
- **Keep `app/build.gradle.kts` untouched or out of scope** unless small compile fixes are required — Soong `Android.bp` is the primary build target.

---

## 4. Approaches Considered

### Approach A — Reskin in place (Rejected)
Keep the existing vertical `SettingsScreen` list and `320dp` scrolling `GamePanelCard`, only swapping colors to dark/neon and adding a Settings icon + RAM chip.
- *Trade-off:* Fastest diff, but fails the core ask — still feels like a Settings app with a cramped scrollable overlay in landscape.

### Approach B — Cross-ROM Privileged System App Redesign *(Selected)*
Redesign both the launcher and in-game overlay directly on the existing Compose/Hilt/Soong core, split `GamePanelCard.kt` into focused composables, add a small `MemoryMonitor` helper and direct Settings launch action, replace `OverlayTheme.kt`'s `com.android.internal.R.color` dependencies with self-contained tokens, and wrap ROM-specific APIs behind an optional capabilities adapter.
- *Trade-off:* Delivers the full ASUS/OriginOS experience while keeping every native privileged hook intact and making the package portable across AxionOS, MistOS, crDroid, LineageOS, and similar ROMs.

### Approach C — Standalone Gradle APK with Shizuku (Rejected)
Start fresh without privileged platform APIs.
- *Trade-off:* Works on stock ROMs, but loses framework game detection, native `SurfaceFlinger` FPS, refresh-rate lock, bypass charging, high touch polling, danmaku, and SystemUI screen recording hooks.

---

## 5. Visual System & Theme (`ui/theme/Theme.kt`, `gamebar/OverlayTheme.kt`)

### Mode-Reactive Accent System
Define a shared `GameAccentPalette` consumed by both the launcher and the overlay:
- **Battery / Eco** (`GameManager.GAME_MODE_BATTERY`): Emerald green accent (e.g. `#22C55E` primary, subtle dark-green tinted surface glow).
- **Balanced / Standard** (`GameManager.GAME_MODE_STANDARD`): Cyan-blue accent (e.g. `#38BDF8` primary).
- **Performance / Monster** (`GameManager.GAME_MODE_PERFORMANCE`): Amber-crimson accent (e.g. `#F97316` → `#EF4444` highlight).

Mode changes smoothly animate accent color (`animateColorAsState`) across active pills, FPS sparkline glow, status badges, focused game card border, and top-strip indicator.

### Surface & Shape Language (OriginOS Glass + ASUS HUD)
- **Base surfaces:** Deep obsidian/slate (`#0B0E14` launcher canvas, `#121722` elevated card, `rgba(14, 19, 29, 0.88)` translucent overlay panel) with crisp `1dp` hairline borders (`rgba(255, 255, 255, 0.10)` or subtle mode-tinted edge `alpha 0.28`).
- **Corners:** Sleek rounded outer containers (`20dp–24dp` panels, `14dp–16dp` internal cards) with crisp, compact HUD-style numeric badges and monospace/tabular numerals (`fontFeatureSettings = "tnum"`) for FPS, latency, RAM, battery, and temperature so digits never jitter.
- **Self-contained `OverlayTheme.kt`:** *(Builder/design call)* Remove lookups to `com.android.internal.R.color.shade_panel_fg`, `shade_panel_bg`, `system_surface_effect_1_dark`, and `system_surface_effect_2_dark`, as well as `dynamicDarkColorScheme` / `com.android.internal.graphics.cam.Cam` wallpaper tinting inside the overlay. Preserve the three existing overlay style preferences (`DEFAULT`, `GLASS`, `TINTED`) using explicit obsidian dark-glass ARGB tokens tinted by the active `GameAccentPalette` so the panel always matches the active game mode cleanly across every ROM. Keep `legible()` contrast logic.
- **Performance rule:** No RenderEffect/window blur behind the in-game overlay unless opt-in and API-guarded; translucency + layered gradients + crisp 1dp border provide the glass feel at minimal GPU cost.

---

## 6. Launcher Redesign (Console Hub)

Applies to `SettingsActivity.kt`, `SettingsScreen.kt`, `GameCarousel.kt`, `PerAppSettingsActivity.kt`, and `AppSelectorActivity.kt`.

### Navigation Structure
Three top-level sections inside `SettingsScreen`:
1. **Library** (default) — cover-art showcase + Play/Configure focused game + Add Game tile.
2. **Tuning** — global game optimizations (Memory management, Cache management), In-Game Preferences (auto-brightness, outdoor mode if supported, stay awake, refresh rate lock, bypass charge, fast charge, pulse bass haptics, double-tap sleep, high touch polling, session summary, heat warning + threshold + auto-battery mode), and Calls & Notifications (danmaku, auto-DND, ringer mode, call overlay, auto-answer/reject + delay).
3. **Overlay** — edge handle behavior (direct panel open vs quick pill first), idle opacity, overlay style (`Default / Glass / Tinted`), gesture lock, three-finger screenshot disable, Quick Start apps picker, and auto-detect games toggle.

*(All existing preferences and keys in `AppSettings.kt` and `SystemSettings.kt` are preserved intact.)*

### Landscape Layout (`screenWidthDp >= 600` and landscape / wider aspect)
```text
+--------------------------------------------------------------------------+
|  GAMESPACE    [Library]  [Tuning]  [Overlay]    94%  37°C  4.2/8GB  [PF] |
+--------------------------------------------------------------------------+
|  (Blurred/gradient palette backdrop tinted from focused game icon)       |
|                                                                          |
|   +--------+   +--------------------+   +--------+   +--------+          |
|   | Game 1 |   |     [Big Icon]     |   | Game 3 |   |  +Add  |          |
|   +--------+   |     Game Title     |   +--------+   +--------+          |
|                +--------------------+                                    |
|                                                                          |
|   Focused: Game Title     [ ECO | BAL | *PERF* ]   [⚙ Game]  [▶ PLAY]   |
+--------------------------------------------------------------------------+
```
- Compact top HUD bar: brand mark, segmented nav pills (`Library` / `Tuning` / `Overlay`), live telemetry chips (battery %, temp °C, RAM used/total), and quick back/close button when launched from outside or in-game.
- **Library tab:** Full-bleed dark backdrop subtly tinted with the focused game's extracted `Palette` color (already computed in `SettingsViewModel.gameArt()`). Large horizontal cover/card carousel with clear focused scaling; anchored bottom action bar showing focused game title, inline 3-mode selector (updates per-game preferred mode immediately via `GameModeUtils` / `SystemSettings`), **Configure** button (opens `PerAppSettingsActivity`), and bold **Play** CTA (launches game). Includes an **Add Game** card at the end of the carousel and a clean centered empty state when no games are registered.
- **Tuning / Overlay tabs:** Two-column card grid on wide screens (grouped dark glass cards with hairline borders and tabular value chips) so settings remain scannable without huge full-width rows.

### Portrait Layout
- Same top branding + live compact telemetry strip (`94% · 37°C · 4.2/8 GB`).
- Bottom navigation bar (`Library` / `Tuning` / `Overlay`).
- Vertical Library: large hero carousel card + focused game action sheet (mode pills + Configure + Play) directly underneath + quick-glance library grid below if >2 games.
- Tuning / Overlay tabs: clean single-column stacked dark glass cards.

### Per-Game Settings (`PerAppSettingsActivity.kt`) & App Selector (`AppSelectorActivity.kt`)
- Styled in the same dark console theme (`GameSpaceConsoleTheme` with mode-reactive accent).
- `PerAppSettingsActivity` shows a palette-tinted header card with game icon, label, Play button, visual 3-mode card selector (replacing the plain dialog list), ANGLE graphics driver selector (when available), and a bottom-aligned destructive Remove button.
- `AppSelectorActivity` adopts the same dark theme, search/filter bar (builder's call if helpful), and dark glass rows.

---

## 7. In-Game Overlay Redesign

Applies to `GameSideBar.kt`, `GameBarView.kt`, `GameBarScenes.kt`, and `GamePanelCard.kt` (split into modular files under `gamebar/panel/`).

### Edge Handle & Open Flow (`GameBarView.kt`, `GameSideBar.kt`)
- Keep the existing docked translucent notch / optional live FPS circle on the left or right edge, draggable vertically, auto-dimming to `iconIdleAlpha` when idle.
- Add preference `KEY_DIRECT_PANEL_OPEN` (`directPanelOpen`, default `true`):
  - When `true` (ASUS Game Genie / OriginOS feel): tapping the edge handle opens the full cockpit panel immediately in one tap.
  - When `false`: preserves the existing two-step `Pill -> VerticalPill -> Panel` flow.
- Keep gesture-lock and FPS toggle accessible directly inside the cockpit panel (and inside `VerticalPill` when enabled).
- Note on `GameSideBar.kt`: remove the unconditional `Process.setProcessGroup(..., THREAD_GROUP_SYSTEM)` / `BACKGROUND` thrashing if not required? **Builder's call:** keep existing priority tweak only if validated safe; do not regress responsiveness.

### Landscape Cockpit Layout (`orientation == ORIENTATION_LANDSCAPE` or `width >= 560dp`)
Dynamic panel size computed from window bounds inside `GameSideBar.kt`:
- Target width: `minOf(screenWidthDp - 48.dp, 620.dp)` (typically `580dp–620dp` on modern phones).
- Target max height: `minOf(screenHeightDp - 24.dp, 360.dp)` (fits comfortably above the fold without clipping into status bar/cutout or nav gesture bar).
- Anchored cleanly to the docked edge (or vertically centered on the left/right side, opposite edge untouched so gameplay remains visible; tap outside dismisses).

```text
+----------------------------------------------------------------------+
| [Icon] Game Name   98%  39°C  28ms   [PERF]   [Settings] [Edit] [✕]  |
+----------------------------------------------------------------------+
| [Tools]   [Aim]   [System]                                           |
+-------------------------+--------------------------------------------+
| ECO | BAL | *PERF*      |  RAM   4.2 / 8.0 GB        [Boost Memory]  |
|                         |  [========----------]                      |
| 120 FPS   97% stab      |                                            |
| ~~~ sparkline graph ~~~ |  [Crosshair: ON]  [Size 36 · Green · ⊕]   |
| Min 104  Avg 118  Max120|                                            |
|                         |  Music: Track Title         [⏮] [▶] [⏭]   |
| [☀ =======o----] [Auto] |                                            |
+-------------------------+--------------------------------------------+
| [DND] [Calls] [Danmaku] [TouchLk] [120Hz] [Bypass] [Shot] [Record]   |
| Quick Apps:  (Discord) (Telegram) (Browser)  ...                     |
+----------------------------------------------------------------------+
```

**Tab breakdown (no endless vertical scroll):**
1. **`Tools` (default tab):**
   - Left column: Mode selector (Battery / Balanced / Performance — accent reactive), compact live FPS card (numeric FPS, stability %, min/avg/max, smooth sparkline), and Brightness slider + Auto button.
   - Right column: **Memory card** (live used/total GB bar from `MemoryMonitor` + one-tap **Boost Memory** button with brief inline feedback showing freed MB), **Crosshair quick card** (toggle switch + current preview icon + tap jumps straight to `Aim` tab), and compact **Music card** (shown when `isMusicControlsVisible`).
   - *(Builder/design call)* **Visibility toggle compatibility:** Honor all 5 existing `TileEditPanel` visibility toggles (`isBoostMemoryVisible`, `isFpsGraphVisible`, `isProfilesVisible`, `isBrightnessVisible`, `isMusicControlsVisible`) and their `AppSettings` keys (including `KEY_FPS_GRAPH_ENABLED` used by `SessionService.kt`). Each column reflows cleanly when a card is hidden so there are no empty gaps.
   - Bottom pinned strip: Horizontally scrollable or 1-row quick toggles (`tileRepository.tiles` — DND, heads-up, rotation, refresh rate, bypass charge, screenshot, screen record, etc.) + Quick Start floating apps row (if configured).
2. **`Aim` tab (Crosshair & Focus):**
   - Dedicated crosshair studio: live center preview badge, enable toggle, 8-style grid, color swatches, size slider, opacity slider, X/Y offset sliders + Reset button — all visible cleanly in two columns without expanding a giant card.
   - Also surfaces **High Touch Polling Rate** quick toggle when supported, and **Quick Lock / Gesture Lock**.
3. **`System` tab (Tiles & Controls):**
   - Full paged/grid view of all active `tileRepository.tiles` (4–5 columns wide in landscape) with **Edit Tiles** action transitioning to the existing drag-and-drop `TileEditPanel` adapted to wide width.
   - Quick links to **Refresh Rate Lock**, **Bypass Charging**, **Heat Warning status**, and **Open Full GameSpace Settings**.

**Header bar (persistent across tabs):**
- Game icon + name + live clock (optional/compact)
- Telemetry chips with tabular numerals: Battery %, Battery Temp °C (turns red when `>= heatWarningTemp`), Ping ms (turns red when `>= 150ms`), Active Mode badge.
- Action icon buttons: **Settings** (launches `SettingsActivity` with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP` and dismisses overlay), **Edit Tiles**, and **Close**.

### Portrait Overlay Layout
- Width: `minOf(screenWidthDp - 24.dp, 360.dp)`, max height `(screenHeightDp - 96.dp).coerceAtMost(560.dp)`.
- Same header, mode-reactive glass aesthetic, **Settings** shortcut, live **RAM + Boost** card, and `Tools / Aim / System` tabs — stacked in a clean single column so each tab fits comfortably with minimal scrolling.

### Modular File Structure
Split `GamePanelCard.kt` (currently 1,739 lines) into focused files under `gamebar/panel/`:
- `GamePanelCard.kt` — outer shell, header, tab bar, animated transitions, orientation switch.
- `PanelToolsTab.kt` — mode selector, FPS sparkline card, brightness slider, RAM/Boost card, crosshair quick card, music card, quick strip.
- `PanelAimTab.kt` — crosshair studio (style grid, color, size, opacity, offsets, reset) + touch/gesture focus toggles.
- `PanelSystemTab.kt` — wide tile grid, quick-start strip, tile editor integration (`TileEditPanel`).
- `PanelWidgets.kt` — shared telemetry chips, mode pills, glass card container, compact sliders, drawable painter, battery/latency helpers.

---

## 8. Cross-ROM Portability & Capabilities Layer

Create a focused abstraction `data/PlatformCompat.kt` (or `utils/PlatformCompat.kt`) so the app compiles cleanly across **AxionOS**, **MistOS**, **crDroid**, **LineageOS**, **Evolution-X**, etc.

### Coupling Audit (from repo inspection)
| Current Location | Coupling | Action |
|---|---|---|
| `app/src/main/Android.bp` | `com.crdroid.apps.resources` | Remove (not imported anywhere in Kotlin; verify XML doesn't reference it). |
| `app/src/main/Android.bp` & `ui/preferences/Preferences.kt` | `commonutils` (`com.android.crdroid.utils.IconTinterUtils` + settings observers for `settings_icon_style` / `settings_icon_random_colors` / `settings_icon_corner_style`) | *(Builder/design call)* Drop `commonutils` / `IconTinterUtils` completely and use clean monochrome console icons across all ROMs so non-crDroid ROMs compile cleanly. |
| `app/src/main/Android.bp` | `org.lineageos.platform.internal`, `vendor.lineage.powershare-V1-java` | Keep optional via `PlatformCompat` reflection so source files never hard-fail on ROMs lacking Lineage Health/PowerShare/LiveDisplay AIDL/classes; document the two-line `Android.bp` removal for non-Lineage ROMs. |
| `data/SystemSettings.kt` & `data/GameSession.kt` | `LiveDisplayManager`, `HealthInterface`, `FastChargeMode`, `LineageSettings`, `Settings.Secure.PULSE_BASS_HAPTICS` | Access via `PlatformCompat` using reflection / string setting keys (`"pulse_bass_haptics"`, `"double_tap_sleep_gesture"`, `"high_touch_polling_rate_enable"`). Every `is*Supported` property safely returns `false` when the class/feature/HAL is absent. |
| `gamebar/tiles/SystemToggles.kt` & `TileRepository.kt` | `LineageHardwareManager`, `LineageSettings`, `IPowerShare` | Route through `PlatformCompat`; hide Reading Mode, Smart Pixels, Power Share, High Touch Polling, Fast Charge, Auto Outdoor Mode tiles/settings automatically when unsupported. |
| `ui/viewmodel/SettingsViewModel.kt` | `LineageHardwareManager` | Route `highTouchPollingSupported` through `PlatformCompat`. |
| `gamebar/OverlayTheme.kt` | `com.android.internal.R.color.shade_panel_*`, `system_surface_effect_*`, `com.android.internal.graphics.cam.Cam`, `dynamicDarkColorScheme` | Replace with self-contained obsidian dark-glass ARGB tokens tinted by `GameAccentPalette`. |
| `gamebar/GamePanelCard.kt` | `com.libremobileos.freeform.START_FREEFORM` (Quick Start apps) | *(User decision — 2A)* Try LMOFreeform broadcast if a receiver is installed; otherwise fall back to Android native `ActivityOptions` `WINDOWING_MODE_FREEFORM` launch (or standard `startActivity` if freeform windowing isn't supported) and dismiss the overlay. |
| `gamebar/GameSideBar.kt` | `"ax_gaming_gesture_lock"` | Keep as-is (native on AxionOS, harmless no-op on ROMs that ignore it). |
| `gamebar/tiles/TileRepository.kt` | `persist.sys.ax_touch_boost` | Keep as-is (already gated by prop). |

### Setting-Key-Only ROM Feature Gating (`res/values/config.xml`)
*(Our call — Option 1A)* Features without a standard runtime `isSupported()` API (`Profiles`, `Smart Pixels`, `Double-Tap to Sleep`, `Pulse Bass Haptics`, `Bypass Charging`) are gated by explicit boolean flags in `app/src/main/res/values/config.xml` (easy for ROMs to override via RRO) combined with existing hardware/property checks:
- `config_supports_profiles` (default `false`)
- `config_supports_smart_pixels` (default `false`)
- `config_supports_double_tap_sleep` (default `true` only if `LineageSettings` class is present via `PlatformCompat`, else `false`)
- `config_supports_pulse_bass_haptics` (default `false`, also requires `hasVibrator`)
- `config_supports_bypass_charge` (default `false`, OR-ed with `Build.MANUFACTURER.equals("Google", ignoreCase = true)` or `persist.sys.battery_bypass_supported`)

This avoids silent dead toggles on non-crDroid/AxionOS ROMs while letting any ROM enable supported nodes with a tiny RRO overlay.

### Build Compatibility Note
Because `GameSpace` still builds with Soong against AOSP private APIs (`platform_apis: true`), `PlatformCompat` uses safe reflection (`Class.forName(...)` + `runCatching`) for LineageOS/vendor optional APIs (`LineageHardwareManager`, `LiveDisplayManager`, `HealthInterface`, `FastChargeMode`, `IPowerShare`). That way, removing `org.lineageos.platform.internal` and `vendor.lineage.powershare-V1-java` from `Android.bp` on non-Lineage ROMs works **with zero Kotlin source edits**, while ROMs that include them (LineageOS, crDroid, MistOS, AxionOS builds with Lineage SDK) automatically light up the full feature set at runtime.

---

## 9. Small New Helpers & Settings Keys

- **`data/MemoryMonitor.kt`:** Lightweight helper exposing `MemorySnapshot(usedBytes, totalBytes, availableBytes)` via `ActivityManager.getMemoryInfo()`, polled only while the launcher is visible or the overlay panel is open (e.g. every `2000ms`), formatted cleanly as `4.2 / 8.0 GB`. Stopped on dispose/dismiss so there is zero background polling during gameplay.
- **`AppSettings.KEY_DIRECT_PANEL_OPEN` (`"gamespace_direct_panel_open"`, default `true`):** Controls whether tapping the edge handle opens the cockpit panel directly or expands `VerticalPill` first.
- **Direct Settings launch:** `GamePanelCard` header button sends `Intent(context, SettingsActivity::class.java)` with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP` and dismisses the overlay.
- **Boost Memory feedback:** Keep existing `tileRepository.boostMemory()` action; also expose/update a short-lived UI state (or toast + inline `"Freed XXX MB"` pulse on the RAM card) so the user immediately sees the memory bar respond.

---

## 10. Edge Cases & Error Handling

- **Orientation switch while overlay panel is open:** `GameSideBar.onConfigurationChanged()` already updates screen metrics and removes/restores overlay cleanly; ensure `GamePanelCard` reads current `LocalConfiguration.current.orientation` and `safeWidth/safeHeight` dynamically so it switches seamlessly between landscape cockpit and portrait layout.
- **Small landscape screens / display cutouts:** Panel size is clamped against `wm.maximumWindowMetrics.bounds` minus cutout/system bar insets (`WindowInsets` / `statusbarHeight` + `navigation_bar_height`). Content inside each tab remains scrollable as a safety net for extreme font/display scaling.
- **Empty game library:** Show an inviting dark console empty state with a prominent **Add Game** CTA and clear hint about auto-detection.
- **Unlaunchable package / missing icon:** Handle gracefully (hide Play button if `launchable == false`, fallback icon).
- **Missing hardware/ROM support:** Hide unsupported toggles in both Launcher (`Tuning`) and Overlay (`System`/`Tools`) cleanly; never display disabled mystery switches.
- **Overlay opened over SettingsActivity:** Tapping the **Settings** shortcut in the overlay safely brings `SettingsActivity` to front (`FLAG_ACTIVITY_CLEAR_TOP`) and dismisses the panel.
- **Crosshair preview & live sync:** Changing crosshair style/color/size/opacity/offset inside the `Aim` tab immediately updates the active `CrosshairController` overlay via `AppSettings` (same mechanism as today).

---

## 11. What's Left to the Builder

- Exact spacing, typography scale fine-tuning, and subtle motion durations/curves within Material 3 Expressive (`MotionScheme.expressive()`).
- Exact drawable/icon reuse from existing `app/src/main/res/drawable/` (only add minimal vector drawables if an existing icon doesn't fit, e.g. a dedicated settings gear if missing).
- Exact `res/values/strings.xml` additions for new labels (`Tools`, `Aim`, `System`, `Library`, `Tuning`, `Overlay`, `Direct panel open`, `RAM`, `Settings`).
- Checking whether `res/xml` or themes reference `com.crdroid.apps.resources` before removing that line from `Android.bp`.
- Whether to keep or remove the `Process.setProcessGroup` priority calls in `GameSideBar.kt` (validate no jank on target device).
- Optional search bar inside `AppSelectorActivity` if helpful when picking from many installed apps.
- Exact `Boost Memory` inline feedback animation (keep existing toast fallback if desired).
- Verification: checking Kotlin/Compose syntax and verifying against an actual ROM build environment (note: full AOSP Soong compilation requires the ROM source tree, which is not present in `/home/shu`).

---

## 12. Verification Criteria (once implemented)

- Zero hard imports of `lineageos.*`, `vendor.lineage.*`, `com.android.crdroid.utils.*`, or `com.android.internal.R.color.*` outside `PlatformCompat` reflection strings.
- `Android.bp` cleanly drops `com.crdroid.apps.resources` and `commonutils` (verified no XML references) and documents optional Lineage libs clearly.
- Quick Start apps work on ROMs with LMOFreeform and fall back gracefully to native freeform / standard launch on ROMs without it.
- All 5 `TileEditPanel` visibility toggles continue working in the `Tools` tab with clean column reflow when hidden.
- Both Launcher (`SettingsScreen`, `GameCarousel`, `PerAppSettingsActivity`, `AppSelectorActivity`) and Overlay (`GameBarView`, `GamePanelCard` tabs) have responsive landscape and portrait layouts with zero overlapping/clipped content at `360×800`, `800×360`, `412×915`, and `915×412` dp equivalents.
- Mode switching dynamically updates accent colors across both launcher and overlay.
- RAM monitor polls only while visible and stops cleanly on pause/dismiss.
- Direct panel open toggle switches cleanly between 1-tap open and `VerticalPill` flow.
- All existing preference keys in `AppSettings.kt` and `SystemSettings.kt` remain backward-compatible.

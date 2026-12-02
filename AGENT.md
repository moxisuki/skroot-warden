# AGENT.md

Instructions for AI coding agents and human contributors working on **SKRoot Warden**.

This document is intentionally written in English. User-facing application copy is Simplified Chinese and should remain consistent with the existing UI unless a feature explicitly targets another language.

---

## 1. Project at a glance

- **Product:** Android management UI for the SKRoot Pro kernel root environment.
- **Application ID:** `dev.skroot.warden`
- **SDK:** minSdk 26, targetSdk 36, compileSdk 37
- **Language/toolchain:** Kotlin 2.4.20, JVM toolchain 21, AGP 9.4.0
- **UI:** Jetpack Compose + Miuix 0.9.4
- **DI:** Hilt 2.60.1
- **SKRoot native ABI:** `arm64-v8a` (the APK must stay arm64-primary; see 6.4)
- **Entry point:** `dev.skroot.warden.MainActivity` → `WardenApp()`

There is currently **no automated test suite**. Verification is done with debug builds and on-device checks (see section 9).

---

## 2. Golden rules

Read these before changing anything.

1. **Features never call the native bridge directly.** UI and feature modules depend on `contract` ports; `core` adapters own all JNI.
2. **Never edit `upstream/`.** It is vendored source. Build-time glue belongs in `platform/upstream`; SDK adaptation belongs in `core`.
3. **All native calls return `WardenResult` and run off the main thread.** Do not call `NativeBridge` from composables or on the main dispatcher.
4. **Keep JNI symbol names and the arm64 packaging intact.** Do not remove the `NativeBridge` keep rule, the arm64 ABI filters, or the x86/x86_64 JNI-lib exclusions.
5. **UI state has a single source.** Screens render from an immutable `UiState`; do not hold screen state in ad-hoc composable variables when it affects the feature.
6. **Do not add settings that are not backed by a real operation.** No demo toggles, no fake values, no placeholder buttons.
7. **Surface native errors.** Do not silently swallow failures; map them to state and show the receipt or error text.
8. **Build before declaring a task done.** The project defines debug and release Gradle builds; a change is not verified until at least `:app:assembleDebug` passes.

---

## 3. Architecture

### 3.1 Module graph

| Module | Type | Responsibility |
|---|---|---|
| `:app` | Android application | Single Activity, Compose shell, bottom navigation, secondary routes, theme store, Hilt entry point, release/config packaging |
| `:contract` | Kotlin/JVM library | Pure models, ports, `WardenResult`, shared enums. No Android, no native |
| `:core` | Android library | Port implementations, JNI access, JSON DTOs, keystore-backed key storage, Hilt bindings |
| `:designsystem` | Android library | Miuix/Compose theme, `ThemeMode`, semantic status colors, shared UI primitives such as `SearchField` |
| `:navigation` | Kotlin/JVM library | Typed `AppRoute` definitions reserved for a future typed-nav migration; the current shell uses string routes |
| `:feature:onboarding` | Android library | Placeholder module (manifest only); onboarding is not wired yet |
| `:feature:home` | Android library | Environment status, key configuration, installation, system status/device card |
| `:feature:su` | Android library | SU authorization list, app picker, grant/revoke, clear |
| `:feature:module` | Android library | Installed modules, market, download/install/uninstall, WebUI, source link |
| `:feature:settings` | Android library | Settings, theme sub-page, log viewer, About, uninstall |
| `:platform:upstream` | Android library | Vendored SKRoot Pro Java + native SDK, CMake build, filtered Java sources |
| `:platform:apksig` | Android library | Vendored Android apksig; used by the upstream repack code, which is not currently exposed |

### 3.2 Dependency direction

```
:app
 ├── :core ──────────────▶ :contract
 │    └──────────────────▶ :platform:upstream
 ├── :feature:* ─────────▶ :contract, :designsystem, :navigation
 ├── :designsystem
 ├── :navigation
 └── :contract
```

Rules:

- Feature modules **must not** depend on `:core`, `:platform:upstream`, or `platform` native classes.
- `:core` may depend on `:contract` and `:platform:upstream`; the reverse is forbidden.
- `:contract` and `:navigation` are pure JVM modules. Do not add Android or Compose dependencies there.
- Cross-feature communication is not allowed. Shared behavior belongs in `:contract`, `:core`, or `:designsystem`.

### 3.3 Runtime layering

```
Compose screen
  │  emits events / callbacks
  ▼
ViewModel (StateFlow<UiState>)
  │  calls suspend port methods
  ▼
contract ports
  │  implemented by
  ▼
core adapters
  │  JNI / Android APIs
  ▼
NativeBridge → SKRoot kernel SDK
```

Android-only concerns are confined to `:app`, `:core`, and the feature modules. The native SDK contract is expressed by `contract` ports and models.

---

## 4. MVI-lite conventions

The project uses a deliberately small MVI variant, not a framework.

### 4.1 Shape

Every feature follows this pattern:

- **State:** immutable `data class XxxUiState`, exposed as `StateFlow<XxxUiState>`.
- **Events:** a sealed `XxxEvent` interface, or explicit action methods when the surface is small.
- **Screen:** a stateless composable that receives state and an event callback; it derives all visible branches from state.
- **ViewModel:** `@HiltViewModel`, mutates state via `MutableStateFlow.update`, launches work in `viewModelScope`.

Reference implementation: `feature/home/.../HomeViewModel.kt` with `HomePhase`, `HomeDialog`, `HomeEvent`, and `InstallOutcome`.

### 4.2 State rules

- State is the single source of truth for loading, errors, dialogs, selections, progress, and results.
- Dialogs are modeled as state (`HomeDialog`, `ModuleDialog`, `SuDialog`), not as imperative navigation calls from the ViewModel.
- One-shot results are held as nullable state and cleared by an explicit dismiss event. There is no `Channel`/`SharedFlow` event bus.
- Stable phases are enums or sealed values. Do not expose raw native strings to the UI; map them in the adapter or ViewModel.
- Derived UI values (labels, enabled flags, summaries) should be computed from state in the composable; do not duplicate them as mutable state.

### 4.3 Async and thread rules

- ViewModels launch coroutines in `viewModelScope`.
- Port implementations are `suspend`; `NativeSupport.nativeCall` switches to `Dispatchers.IO`.
- JNI calls are synchronous/blocking. Never call them from the main thread.
- Long-running download/install operations expose progress in state and support cancellation where the underlying operation allows it.
- A ViewModel must not call another ViewModel. Share through a repository/port or hoist the state to the app shell.

### 4.4 Error rules

- Port calls return `WardenResult.Success<T>` or `WardenResult.Failure(WardenError)`.
- `WardenError` is limited to `MissingKey`, `Native`, and `Parse`; do not grow it without a UI mapping.
- A failed native call must be visible: an error message, an unknown phase with the raw error, or an operation receipt. Do not convert failures into empty lists without a reason.
- Command-style SDK replies are classified by `commandReport`: the SDK convention treats a reply containing `OK` as success.

### 4.5 Adding a feature

1. Add or extend models and ports in `:contract`.
2. Implement the port in `:core`; keep JNI and JSON parsing there.
3. Bind it in `core/di/CoreModule.kt`.
4. Add `UiState`, events, ViewModel, and screen in the feature module.
5. Wire the route in `app/.../WardenApp.kt` and add the dependency in `app/build.gradle.kts`.
6. Rebuild and test the relevant state branches on a device.

---

## 5. Communication and data flow

### 5.1 UI ↔ ViewModel

- The screen emits events (`onEvent(event)`) or invokes methods; the ViewModel owns transitions.
- Composables must not parse native output, fetch the market, or read/write the root key directly.
- For app-level concerns (theme mode, navigation), state is hoisted in the app shell and passed down explicitly.

### 5.2 ViewModel ↔ native SDK

- `RootKeyProvider.currentKey()` supplies the key to `nativeCall`.
- `nativeCall` returns `Failure(MissingKey)` when no key is present.
- `nativeCallKeyless` is used only for operations that truly do not need a key (SDK version, system status).
- DTOs live in `core/support/Dtos.kt`; wire fields are mapped with `kotlinx.serialization`.
- SDK strings may be URL-encoded; use the shared decoding helper rather than ad-hoc decoding.
- Environment state strings are mapped by `EnvAdapter.toEnvState`: `NotInstalled` → `NOT_INSTALLED`, `Fault` → `FAULT`, `Running` → `RUNNING`, otherwise `UNKNOWN`.

### 5.3 Key storage

- The root key is an SKRoot credential (normally a 48-character string).
- Persistence uses `KeystoreKeyStorage`: AES-256-GCM with a non-exportable AndroidKeyStore key.
- `RootKeyHolder` caches the key for the process; missing/empty means "not configured".
- The key must never be logged, placed in an Intent, or sent to analytics.
- The app has `allowBackup=false`; do not add unencrypted key persistence.

### 5.4 Module market and downloads

- `ModuleRepository` fetches the upstream `module_market.json` and downloads module ZIPs into `cacheDir/modules`.
- Download progress is surfaced through a state callback; cancellation disconnects the active `HttpURLConnection`.
- Installation is performed through `ModulePort`; the UI never calls HTTP or copies ZIPs itself.
- `source_url` is optional. Show the "View source" action only when non-empty; open it via the system browser.
- The repository deliberately uses `HttpURLConnection`; do not introduce a networking library without a project-wide decision.

### 5.5 Theme and settings

- `ThemeStore` (app module) persists `ThemeMode` (`SYSTEM`, `LIGHT`, `DARK`) in SharedPreferences and exposes a `StateFlow`.
- `MainActivity` observes it, applies `WardenTheme`, and syncs status/navigation bar icon appearance.
- Feature screens receive the theme mode/callback from the shell; do not create a second theme store.
- Settings operations are native-backed: boot-fail protection, forced ADB-off, kernel logging, and environment uninstall. Do not add switches without a port operation.

### 5.6 Navigation

- The current shell uses string routes in `WardenApp.kt` (`home`, `su`, `modules`, `settings`) and secondary routes (`log`, `settings/theme`, `settings/about`).
- Secondary routes keep the bottom bar and map to the Settings tab; they show a back arrow and their own title.
- `:navigation` currently defines typed `AppRoute` values but is not used by the shell. If migrating, do it consistently; do not mix both systems mid-screen.

---

## 6. Upstream integration

### 6.1 Location and rule

- Vendored source: the `Pro...` tree under `upstream/` (the exact path is defined in `platform/upstream/build.gradle.kts`).
- Gradle module: `:platform:upstream`
- Namespace: `com.linux.permissionmanager`
- **Never edit files under `upstream/`.** Re-vendor instead. Build configuration and adaptation belong in `platform/upstream` and `core`.

### 6.2 How the library is built

`platform/upstream/build.gradle.kts`:

- Exposes `BuildConfig.VERSION_NAME` as `4.7.1`.
- Configures CMake with C++20 and `arm64-v8a`.
- Uses NDK `27.3.13750724` and CMake `3.22.1`.
- Points CMake at the upstream `app/src/main/cpp/CMakeLists.txt`.
- Builds `libpermissionmanager.so` and `libdfroot.so`.
- Includes upstream Java through a generated copy at `build/generated/upstreamJava`.

The generated Java copy **excludes** `MainActivity.java`, `EntryActivity.java`, and `fragment/HomeFragment.java`. Those UI classes do not compile as a library because they switch on non-final `R.id` constants. Do not add them back. The library is a native/data layer, not the upstream UI.

`syncUpstreamJava` must run before Java/Kotlin/annotation/lint tasks; this is already wired. Do not remove those dependencies.

### 6.3 Native boundary

- The JNI entry class is `com.linux.permissionmanager.bridge.NativeBridge`.
- Its class and method names are part of the JNI symbol contract. `app/proguard-rules.pro` keeps the class and all members; do not weaken it.
- Java methods are synchronous and return strings/JSON; `core` adapters convert them to domain types.
- Native libraries are arm64-only.

### 6.4 ABI trap (important)

The application APK excludes `lib/x86/**` and `lib/x86_64/**`. This is intentional:

- Compose's `graphics-path` dependency ships x86/x86_64 libraries.
- On x86_64 hosts with arm64 translation, those libraries cause the installer to choose `primaryCpuAbi=x86_64`.
- The SKRoot native library exists only for arm64, so the app then fails with `dlopen failed: library "libpermissionmanager.so" not found`.
- Excluding x86/x86_64 leaves arm64 as the primary ABI and lets the arm64 native libraries load under translation.

Do not add x86 native libraries or remove the packaging exclusions unless the entire native SDK is also built for that ABI.

### 6.5 Prebuilt upstream libraries

The upstream app ships additional prebuilt libraries for local ADB, hot-load exploit helpers, resetprop, and config JSON. The `platform/upstream` module currently packages only the CMake-built libraries. Do not assume those optional features work; the corresponding Java launchers are not exposed in this app.

### 6.6 apksig

`:platform:apksig` vendors Android apksig for upstream APK generation/repack code. The upstream fake-app UI is excluded, so apksig is currently a build dependency with no active UI flow. Treat it as reserved infrastructure.

---

## 7. UI and product conventions

- Use Miuix components and the project design system; do not mix a second component library into the same screen.
- Cards, `SmallTitle`, and preference-style rows are the established settings vocabulary.
- Status semantics follow upstream:
  - SELinux permissive → red/failure presentation.
  - Seccomp disabled or strict → red; filter mode → green.
  - ADB enabled → red; disabled → green.
- Home status is phase-driven:
  - `KEY_MISSING` → set key.
  - `NOT_INSTALLED` → install.
  - `FAULT` → reinstall.
  - `RUNNING` → refresh; if core version differs from SDK → upgrade.
  - `UNKNOWN` → retry, not install.
- The status card action belongs on the right of the title block; keep the card compact.
- Device/system information and system status are merged into the "Device & system" card on Home. Keep them there rather than reintroducing separate cards.
- About is intentionally minimal: app identity, one upstream project link, and open-source licenses. Do not add device info, chat groups, docs, or "powered by" footers without an explicit product request.
- User-facing copy is Simplified Chinese. Use concise, neutral wording. Do not introduce English labels into the Chinese UI unless the product asks for it.
- Do not add non-functional rows. If a capability is not implemented, do not show a switch or button for it.

---

## 8. Development conventions

### 8.1 Code

- Kotlin only; no Java in app/feature code.
- Names and comments: English identifiers; comments may be Chinese or English, but keep them factual.
- Keep state models immutable (data classes, `val`); update via `copy`.
- Prefer small composables and named private helpers over giant screen functions.
- Keep android-specific types out of `contract`; keep feature code free of `NativeBridge`.
- Use `WardenResult` for port boundaries. Do not throw across ports.
- Use `Dispatchers.IO` for blocking work via the existing adapter helpers.
- Avoid new dependencies for small tasks. Use the existing Compose, Miuix, Hilt, coroutines, serialization, and standard `HttpURLConnection`.
- Do not edit generated build directories or `build/generated/upstreamJava`.

### 8.2 State and lifecycle

- Do not read Android `Context` in a ViewModel unless it is injected application context and genuinely required.
- Collect flows with `collectAsStateWithLifecycle` in screens.
- Clear dialog/outcome state when dismissed; do not leave stale one-shot state.
- Keep ViewModels scoped to their feature route; do not create activity-scoped duplicates.

### 8.3 Security

- Never log the root key or full JNI arguments that contain it.
- Do not persist the key outside `KeystoreKeyStorage`.
- Keep cleartext traffic disabled and `allowBackup=false`.
- Do not add exported components unless required and explicitly reviewed.

### 8.4 Release and R8

- Release builds enable minification and resource shrinking.
- `NativeBridge` must remain unobfuscated. Verify the mapping after enabling new keep rules.
- The project has no built-in release signing config. `assembleRelease` produces an unsigned APK; sign it with the project's release keystore (or a debug keystore for internal testing only).
- Do not commit keystores or passwords.

### 8.5 Versioning and channels

- Version values live in `app/version.properties`; Gradle reads and validates them. Do not hardcode `versionName` or `versionCode` in `build.gradle.kts`.
- Format: `MAJOR.MINOR.PATCH-beta.N` for beta, `MAJOR.MINOR.PATCH-rc.N` for release candidates, and `MAJOR.MINOR.PATCH` for stable releases.
- Channel order is beta -> rc -> release. RC is feature-frozen and accepts only release-blocking fixes.
- `versionCode` is an independent, monotonically increasing build counter. Increment it for every distributed build, including rebuilds of the same `versionName`; never reuse a code.
- Published beta, rc, and release builds share the same `applicationId` and signing key so Android can upgrade between channels. Debug builds are local only and are not published.
- Android decides updates by `versionCode`; never rely on `versionName` for ordering.

---

## 9. Build, run, and verify

Run from the repository root on Windows:

```bat
gradlew.bat :app:assembleDebug
gradlew.bat :app:assembleRelease
```

Install and inspect:

```bat
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell dumpsys package dev.skroot.warden | findstr primaryCpuAbi
```

Expected ABI on a working build:

```
primaryCpuAbi=arm64-v8a
```

Useful checks:

- Environment state should not stay `UNKNOWN` when the native library is loaded.
- The Home card should show install/reinstall/upgrade/retry according to the phase.
- A missing key must produce `KEY_MISSING`, not a native crash or an install prompt.
- Theme switching must update the whole UI and system bar icon appearance immediately, and persist across process restarts.
- Alternate/packaged shell builds may be tested with `adb -s <serial>`; do not hardcode a device serial in code.

There is no automated test suite. If you add non-trivial pure logic (state mapping, JSON parsing, filtering), add focused unit tests in the relevant module and keep them deterministic. Do not add tests that merely assert wiring or constants.

---

## 10. Known gaps

These are intentionally incomplete; do not present them as finished features:

- `:feature:onboarding` is empty. First-run key entry is handled by the Home key dialog, not a dedicated onboarding flow.
- Hot-load installation lacks the upstream `1.h` script import, LocalADB launcher flow, and the optional prebuilt exploit/ADB libraries.
- The typed `:navigation` routes are not yet used by `WardenApp`.
- Release signing is not configured in Gradle.
- The theme page supports System/Light/Dark only; Monet/dynamic color, accent-color selection, and custom backgrounds are not implemented.
- The upstream console/test-root/run-command UI is not ported; only the data/native layer is reused.
- No automated tests exist yet.

---

## 11. Source map

```
app/
  MainActivity.kt              Activity, theme observation, system bars
  WardenApp.kt                 Shell, routes, bottom navigation
  ThemeStore.kt                Persisted ThemeMode
  proguard-rules.pro           JNI keep rule

contract/src/main/kotlin/dev/skroot/warden/contract/
  WardenResult.kt              Result/error vocabulary
  model/Models.kt              Domain models and enums
  port/Ports.kt                Native/device ports

core/src/main/kotlin/dev/skroot/warden/core/
  adapter/                     Port implementations (JNI/JSON)
  support/NativeSupport.kt     nativeCall, keyless call, commandReport
  support/Dtos.kt              Wire DTOs
  di/                          Hilt bindings, key holder, keystore storage

designsystem/src/main/kotlin/dev/skroot/warden/ds/
  Theme.kt                     Miuix theme, ThemeMode, status colors
  SearchField.kt               Shared search field

feature/home/                  Environment status, key, install, device/system card
feature/su/                    SU auth list/picker
feature/module/                Installed modules, market, download, source links
feature/settings/              Settings, theme, log, About, licenses

platform/upstream/             Vendored SKRoot Pro SDK/native build
platform/upstream/build.gradle.kts  Java sync, CMake, ABI, task dependencies
platform/apksig/               Vendored apksig

upstream/Pro.../src/PermissionManager/
                               Read-only upstream source
```

---

## 12. Definition of done

A change is complete only when:

1. It respects the module boundaries and does not call JNI from feature/UI code.
2. All visible states have a defined render branch and a real backing operation.
3. Native failures are surfaced, not swallowed.
4. `:app:assembleDebug` passes.
5. The affected screens and state transitions have been exercised on a device (including the failure/empty states you touched).
6. No temporary seeds, debug markers, hardcoded device serials, or test keys remain in the source.

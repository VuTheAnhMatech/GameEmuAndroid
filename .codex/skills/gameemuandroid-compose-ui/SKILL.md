---
name: gameemuandroid-compose-ui
description: Build, edit or polish GameEmuAndroid (ProjMaker) Compose screens, tabs, shared components, theme tokens, icons, images, fonts and strings, plus their ViewModel wiring. Use figma-ui when an exact Figma node is given; use iap-flow for paywall screens.
---

# GameEmuAndroid Compose UI

Follow README "Tạo màn hình mới" and "Theme và tài nguyên".

## Inspect

- Theme: `<app>/ui/theme/Color.kt` (`LightColors`/`DarkColors`, `AppColors` for
  success/warning/info), `Type.kt` (`AppFontFamily`, `AppTypography`), `Theme.kt` (`AppShapes`, `AppTheme`).
- Components: `<app>/ui/components/AppButton.kt` (Primary/Secondary/Outline), `LoadingView.kt`.
- Tabs: `<app>/ui/screen/main/` (`MainTab`, slots passed from `AppNavigation`).
- Player: `ui/screen/player/`, `ui/components/PlayerControls.kt` and `PlayerColors` in `ui/theme/Color.kt`. Keep the 240×160 surface and lifecycle pause/resume behavior.

## Implement

- One package per screen under `ui/screen/<name>/`; it imports only `ui/components`,
  `ui/theme`, `domain`, `utils`. Inject use cases into the ViewModel. Embedded content arrives as a
  `@Composable () -> Unit` slot.
- Screens collect `uiState` with `collectAsStateWithLifecycle()`, use `Scaffold` insets,
  and center content with `widthIn(max = 600.dp)` like the samples.
- Only tokens in screens: `MaterialTheme.colorScheme/typography/shapes`, `AppTheme.colors`.
  New brand colors: export from Material Theme Builder into `Color.kt`; changing
  `background` also changes `window_background` in `res/values*/colors.xml`.
- Fonts: copy into `res/font`, change `AppFontFamily` in `Type.kt`.
- Drawables: `ic_*` 24dp vector, white `fillColor`, tinted in code (Material Symbols or
  Vector Asset); `img_*` illustrations (vector first, photos as WebP).
- Every string lives in `values/strings.xml` and `values-vi/strings.xml`
  (`LocalizationKeysTest` fails otherwise).
- Reuse `AppButton`/`LoadingView` before creating components; new shared components go in `ui/components`.

## Verify

Quick compile; run `:app:lintDevDebug` and `:app:testDevDebugUnitTest` when strings or resources changed.

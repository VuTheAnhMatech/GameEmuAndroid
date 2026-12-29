---
name: gameemuandroid-figma-ui
description: Implement high-fidelity GameEmuAndroid Compose UI from an exact Figma node via Figma MCP, keeping ProjMaker's screen structure and theme tokens. Default is one screen, one compile, no emulator.
---

# GameEmuAndroid Figma UI

## Read the design

1. Fetch only the given node (design context + screenshot) from Figma MCP.
2. Note sizes, spacing, colors, type, radii and states. Map Figma px to `dp`/`sp` 1:1.

## Implement

- Follow README “Tạo màn hình mới” and “Theme và tài nguyên”. Use the four-step screen
  pattern, slots for embedded content, and theme tokens.
- Design colors map to the nearest M3 role; a recurring brand color becomes a token in
  `Color.kt` (M3 role) or `AppColors` (semantic). Corner radii map to `AppShapes`.
- Icons: SVG → Vector Asset → `res/drawable/ic_*.xml` (24dp, white fill, tint in code).
  Illustrations/photos: `img_*` as vector or WebP in `drawable-xxhdpi`.
- Fonts: `res/font` + `AppFontFamily`. Text becomes string resources in every locale.
- Paywall designs belong to `gameemuandroid-iap-flow` (they render `PaywallBinding`).

## Verify

One quick compile. Compare with the Figma screenshot only when the user asks; never boot an emulator unprompted.

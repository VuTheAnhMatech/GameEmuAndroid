---
name: gameemuandroid-sdk-integration
description: Turn on, configure or upgrade the internal SDKs in a GameEmuAndroid (ProjMaker) app - FlowKit, AdKit with AdMob and/or AppLovin MAX, PaymentKit - via mtSdks git tags, build profiles, assets, manifest and Remote Config wiring. Use iap-flow for paywall content and position rules.
---

# GameEmuAndroid SDK Integration

Sources of truth: README "SDK nội bộ" and "FlowKit, AdKit" (table of files), and each
SDK's README on GitHub (Matech-Android2/FlowKit, AdKit-Core, AdKit-Admob, AdKit-AppLovin,
PaymentKit). Use JDK 21, Kotlin 2.5+, compileSdk 37.1 and minSdk 26. Use SSH for SDK builds.

## Required SDKs for IAP and IAA

Use the five Matech-Android2 repositories listed above for all monetization, including
UI migrations. FlowKit evaluates positions and Remote Config rules. Its PaymentKit
dependency handles purchases, restore and verified entitlements. AdKit-Core and
the AdKit-Admob and AdKit-AppLovin adapters handle ad delivery and reward results.

- Keep app changes to UI, configuration and calls through the existing SDK adapters.
  Never implement parallel flow rules, billing, entitlement checks or ad delivery in
  the app. Never bypass the SDKs with direct Play Billing, AdMob or MAX calls.
- If a pinned SDK lacks a capability, report the gap and the affected feature.
  Do not simulate it in production or write a replacement. Keep existing sandbox
  stores, sample prices and simulated trials confined to debug and tests.

## Profiles and wiring

- Read the README and available guides at the selected tags before changing the integrations.
- `settings.gradle.kts` pins FlowKit and both AdKit adapters. Share one `coreBuild` using
  the same tag. Use `flow.payment` for PaymentKit. Never modify `.sdks/`.
- `app/build.gradle.kts` selects Kotlin source sets. Default debug uses `src/sandbox/`,
  Google test ads and a memory store. Default release and CI (`-PmtMonetization=off`)
  use `src/offline/`. Test SDK changes with the default debug profile.
- Play release requires `-PmtMonetization=play` and four client assets in ignored
  `app/monetization/` per README. Never copy those assets into templates or log their contents.
  Never mix sandbox products, ad IDs or test devices into release.
- `di/SdkModule.kt` includes `platformModule`. Under `app/src/monetization/java/`,
  `di/PlatformModule.kt` eagerly creates one AdKit and FlowKit before Firebase activation.
  Keep SDK types outside `domain/`. Use the adapters in `data/sdk/`.
- Keep `admob.app_id` aligned with the manifest placeholder for UMP, configure Privacy &
  Messaging, and keep both arrays in `adkit_placements.json`. MAX routes by `placement_ids`.
  Keep rewarded interstitial on AdMob. Start on each resume and observe privacy revisions.
- Use the IAP flow skill for position rules and paywall content. Keep exactly one root host.
- Run the full check from AGENTS.md. Device checks require the user's go-ahead.

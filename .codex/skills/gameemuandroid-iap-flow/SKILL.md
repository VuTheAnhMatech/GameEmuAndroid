---
name: gameemuandroid-iap-flow
description: Build or edit GameEmuAndroid paywalls and monetized positions with FlowKit - position JSON rules (frequency, limited, funnels, reward dialogs, ad types), screen JSON, PaywallScreen UIs, presenter ad mapping, triggers, restore and Remote Config overrides. Primary skill for all IAP and per-position ad UI. Requires the SDKs to be on (see sdk-integration).
---

# GameEmuAndroid IAP Flow

Sources of truth: FlowKit README (sections 2-5) and `templates/README.md` (JSON fields and scenarios).

## Positions

- Add the key to `RemoteConfigKey.Position` (enum name = key) **and** to
  `app/src/monetization/assets/position_config_defaults.json` (`null` = remote-only). Keep the `SdkPosition` alias. Map `AccessPoint` in `SDKFeatureAccess`. Never to `remote_config_defaults.xml`.
- Start from a template scenario (`paywall-every-tap`, `free-then-buy`, `buy-required`,
  `reward-unlock`, `ads-queue`, `time`, `dialog-reward.*`, `funnel-*`, `off`).
- Remember the merge rule: a remote JSON without `limited` clears the default limit; send
  `limited` explicitly when the paywall must stay hard. Register the funnel target in defaults.
  Passing null to update removes the override. Use the FlowKit schemas to check local JSON.

## Trigger

- Call `FeatureAccess.authorize(point)` from `viewModelScope` only (rotation must not cancel it);
  open the feature only when it returns `true`. `FlowBadgePreview.preview` previews without counting.
- `PaywallHost()` must be composed (MainActivity root) or `trigger` waits forever.

## Paywall screens

- One instance implementing `PaywallScreen` per screen ID (`IAP02` → `assets/screens/config_iap_02.json`),
  registered in `SdkPresenter`. Render via `SDKPaywallSession` and `PaywallContent`: products, `isBusy`, `paymentError`,
  `isPaymentPending`, `canClose` (also blocks Back), `canWatchAd`, `restore()`.
- Use theme tokens and string resources for fixed UI text; marketing text comes from screen JSON.
- Products: every id in screen JSON must be in the matching sandbox or Play catalog. Use the store display price and
  verified entitlements. PaymentKit selects base pricing. Choose `basePlanIds` for multiple plans
  in standalone PaymentKit. Handle pending, cancelled, already subscribed and on-hold outcomes.
  Restore via `flowKit.payment.restorePurchases()` outside the paywall. Check snapshot `isStale`.

## Ads per position

`SdkPresenter.showAd` maps `FlowAdType` to AdKit calls. Rewarded types count only when watched;
only `REWARDED` counts. Test unavailable and incomplete ads too. Avoid app-open on every foreground return (AdMob policy); use a `time` position.

## Verify

Run default debug tests including `FlowIntegrationTest`. CI skips the SDK profile. Purchases and ads need a device, Play test tracks and the user's go-ahead.

---
name: gameemuandroid-security-review
description: Audit GameEmuAndroid (ProjMaker) security/privacy boundaries - token refresh, Room, Firebase config, purchase verification, ad consent, backups, logs, intents, permissions, manifest exports and SDK data. Use for dedicated audits; use compose-review for general quality.
---

# GameEmuAndroid Security Review

## Inspect

- Auth and transport in `core/network/`. Check same-origin bearer headers, public endpoints,
  Keystore-backed storage, one retry, logout races and transient failures.
- Check Room cache isolation and ensure credentials stay out of DataStore and Room.
- Manifest: exported components, permissions, `allowBackup` and `xml/data_extraction_rules.xml`, `backup_rules.xml`.
- Firebase: `app/src/{debug,release}/google-services.json` (Dev vs Prod projects; build check in `app/build.gradle.kts`).
- Purchases (when on): `src/play/` reads public verification material from `app/monetization/billing.json`; consumable `finish()` flow.
- Ads (when on): UMP consent via `adKit.start()`, privacy options entry point, `adkit_adapter_info.json`.
- Intents: `utils/UrlHelper.kt` (scheme allow-list, `ActivityNotFoundException`).
- Logs: `android.util.Log` calls in `RemoteConfigService`, `MainActivity`.

## Check

- No secrets or personal data in source, assets, logs or Remote Config defaults.
- Purchases are verified (correct licensing key, or backend) before granting; tokens never logged.
- No ad request before consent; privacy options reachable when `privacyOptionsRequired`; no `test_device_ids` in release.
- Backups stay disabled while PaymentKit/FlowKit keep local state.
- Exported components are intentional; `UrlHelper` keeps rejecting non-web schemes.
- New permissions are justified and requested at the point of use.

Report findings by severity with `file:line`, exploit scenario and fix.

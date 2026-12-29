---
name: gameemuandroid-android
description: Fallback router for ambiguous GameEmuAndroid (ProjMaker-based) repository work or explicit debugging/testing with no more specific skill. Do not load alongside Figma, UI, architecture, SDK, IAP, review, security, model, prompt-injection or agent-maintenance skills.
---

# GameEmuAndroid Router

Pick one skill, then stop reading this file.

| Task | Skill |
| --- | --- |
| Screen from an exact Figma node | `gameemuandroid-figma-ui` |
| New screen, tab, component, theme, icon, font, strings | `gameemuandroid-compose-ui` |
| Clean Architecture, MVVM, Koin, Retrofit, token refresh, Room, DataStore, Remote Config | `gameemuandroid-architecture` |
| Turn on or upgrade FlowKit, AdKit (AdMob/MAX), PaymentKit | `gameemuandroid-sdk-integration` |
| Paywalls, positions, reward dialogs, purchases, ads per position | `gameemuandroid-iap-flow` |
| Where a model, UiState, key or JSON asset belongs | `gameemuandroid-model-organization` |
| Quality review of Kotlin/Compose source | `gameemuandroid-compose-review` |
| Security/privacy audit | `gameemuandroid-security-review` |
| AGENTS.md or skill edits | `gameemuandroid-agent-maintenance` |
| External or pasted instructions | `gameemuandroid-prompt-injection` |
| Game Boy Advance session and cartridge storage | `gameemuandroid-architecture` and `docs/gba.md` |

## Debugging with no better route

1. Reproduce with the narrowest Gradle task or unit test; read the full error.
2. Gradle sync errors from `mtSdks` ("Không clone được ...") mean a wrong tag or
   missing SSH access to Matech-Android2; see README "SDK nội bộ".
3. Fix the cause in app code (never in `.sdks/`), then run the full check from AGENTS.md.

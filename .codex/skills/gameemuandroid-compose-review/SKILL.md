---
name: gameemuandroid-compose-review
description: Review GameEmuAndroid (ProjMaker) Kotlin/Compose source for correctness, ProjMaker conventions, coroutines, navigation, Koin wiring, SDK usage, accessibility and localization. Use for quality audits; route dedicated security audits to security-review.
---

# GameEmuAndroid Review

Review only the requested scope (diff, file or feature). Report findings ranked by impact
with `file:line`, the failure scenario and a concrete fix.

## Check

- **Conventions:** four-step screen; screen imports only components/theme/domain/utils;
  slots for embedded content; `internal` visibility; tokens instead of literals.
- **Coroutines:** loads cancel the previous `Job`; no `runBlocking`, no `GlobalScope`;
  `CancellationException` is not swallowed; work in `viewModelScope`.
- **Clean Architecture:** keep business logic in domain use cases. Verify DTO/entity mapping in
  data, cache ordering and Room migrations. Exercise token refresh and cancellation on network changes.
- **Koin:** new definitions listed in `featureModules`/`dataModule`; `AppModuleTest` passes;
  ViewModels get dependencies through constructors, not `koinInject()` in composables.
- **Navigation:** `@Serializable` routes; arguments via `toRoute`; navigation lambdas, not NavController, in screens.
- **Remote Config / DataStore:** keys added in both enum and defaults (or SDK assets); reads at use time; DataStore errors fall back.
- **SDKs (when on):** single instances; `trigger` from `viewModelScope`; `PaywallHost` mounted once;
  `adKit.start()` on each RESUMED; positions present in defaults JSON; no edits in `.sdks/`.
- **UI quality:** insets via `Scaffold`; strings in every locale; content descriptions on icon-only
  buttons; 48dp touch targets; dark mode tokens.

Run lint and the unit tests for touched areas; cite their output.

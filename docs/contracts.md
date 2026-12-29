# Cross-platform contracts

This file is the handoff boundary between BaseSwiftUI and GameEmuAndroid. Platform
implementations may differ, while these behaviors stay aligned.

## Architecture

`Presentation → ViewModel/Container → UseCase → Repository → Service`

- Presentation owns rendering and user intents.
- ViewModel/Container owns screen state and one-shot effects.
- Domain owns entities and use-case rules.
- Repository owns data-source selection and mapping.
- Service owns HTTP, persistence and platform APIs.

## Network behavior

- Relative endpoint paths are required.
- Base URLs reject credentials, query strings and fragments.
- Staging and production require HTTPS.
- Public endpoints opt out of authorization explicitly and never trigger a refresh.
- A request retries after 401 at most once.
- Concurrent refreshes share one refresh operation.
- A refresh response without a refresh token keeps the current refresh token.
- Transient refresh failures preserve local credentials.
- `invalidGrant`, `revoked` and `expired` clear credentials and emit a session-expired event.
- Business failures are surfaced as typed errors.

## Domain behavior

`LoadHomePostsUseCase` removes blank titles and duplicate IDs while preserving
server order. Cancellation is allowed to stop work before state publication.

When the server is unreachable, repositories may serve cached data in server
order and must flag it as cached so the UI can show an offline notice.

## UI behavior

- Loading, content, empty, error and offline states are explicit.
- Error messages are localized; raw exception text is never shown.
- A refresh failure while content is shown keeps the content and reports the
  failure as a one-shot message instead of replacing the screen.
- The user can choose the app language or follow the system language.
- Interactive elements expose a semantic label and a touch target of at least
  44pt on iOS or 48dp on Android where the platform convention applies.
- Localization keys are stable across platforms. Translated values live in the
  platform resource system.

## Verification

Every platform should provide offline contract tests for URL validation,
refresh classification, duplicate filtering and localization key presence.
Network integration tests belong in CI and use mocked transport or a controlled
staging service.

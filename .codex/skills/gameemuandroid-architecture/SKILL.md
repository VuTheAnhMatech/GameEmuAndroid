---
name: gameemuandroid-architecture
description: Build or refactor GameEmuAndroid Clean Architecture + MVVM, Retrofit, OkHttp, Moshi, token refresh and Room - Koin modules, routes and AppNavigation, ViewModels and UiState, data repositories, AppPreferences (DataStore), Remote Config keys, splash startup work - without Figma. Use compose-ui for views, sdk-integration for FlowKit/AdKit/PaymentKit.
---

# GameEmuAndroid Architecture

Follow README "Cấu trúc", "Clean Architecture + MVVM", "Tạo màn hình mới" and "Firebase".

## Inspect

- DI: `<app>/di/` - `AppModule.kt` (root), `DataModule.kt` (shared, declared once),
  `FeatureModules.kt` (one `val` per screen, listed in `featureModules`), `SdkModule.kt` (includes the selected `platformModule`).
- Navigation: `<app>/ui/navigation/Screen.kt` (`@Serializable` routes),
  `AppNavigation.kt` (NavHost, `koinViewModel()` per destination, slots for embedded content).
- Startup: `<app>/MainApp.kt` (Koin, Remote Config), `<app>/ui/screen/splash/`.
- Domain: `<app>/domain/{model,repository,usecase}/`. Keep Android, DI and transport types outside domain.
- Network: `core/network/NetworkClient.kt`, `AuthInterceptor.kt`, `AuthRefreshCoordinator.kt`,
  `SessionManager.kt`, `SecureTokenStore.kt`. See `AuthRefreshCoordinatorTest`.
- Data: `<app>/data/` - `AppPreferences`, `RemoteConfigService`, `RemoteConfigKey`, repositories.
- Screens: `ui/screen/home/`, `ui/screen/main/` (tabs), `ui/screen/player/` (GBA).
- For GBA check `docs/gba.md`, `domain/usecase/OpenCartridgeUseCase.kt`,
  `data/CartridgeRepository.kt`, `ui/components/PlayerSessionFactory.kt` and `:emulator`.
  Retain the session in PlayerViewModel, close onCleared and preserve existing save paths.

## Implement

- Every screen gets all four steps from README "Tạo màn hình mới": UiState + ViewModel,
  Screen taking the ViewModel as a parameter, Koin module, route. Data screens use sealed
  `Loading/Content/Error`; state-only screens use a `data class` (dialogs/sheets live in it).
- ViewModels expose `uiState` from a private `MutableStateFlow`, cancel the previous load
  `Job` before starting another, and receive dependencies through the constructor
  (`viewModelOf(::X)` or `viewModel { X(get()) }`; route args via `parametersOf`).
- Inject domain use cases into ViewModels. Bind domain interfaces to concrete repositories in
  `dataModule` or the owning feature module. Keep one shared Retrofit and Room database.
- Declare relative paths in `data/remote/`, use Moshi codegen and mark public calls `@PublicEndpoint`.
  Keep refresh isolated from auth and redirects. Retry a private request at most once.
- Keep Room entities and DAOs in `data/local/`, map to domain in `data/`. On schema changes
  supply migrations and retain versioned schemas in `app/schemas/`. Propagate cancellation.
- DataStore: read with `Flow`, write with `suspend`; need a value before the first screen?
  go through `PrepareAppUseCase` and `AppStartupRepository`. Never `runBlocking`.
- Remote Config: add the key to the matching `RemoteConfigKey` enum and to
  `res/xml/remote_config_defaults.xml` (except `Position`/`Ad` keys, whose defaults live in
  SDK assets). Read keys at the moment of use.
- Same screen with another animation: add a route parameter.
- Navigate from the tab host through `navigateFromHome` so double taps do not stack screens.
- Keep `internal` visibility for app classes, as ProjMaker does.

## Verify

`AppModuleTest` must still resolve every definition; add a ViewModel test beside the
existing ones when the screen has logic. Then run the full check from AGENTS.md.

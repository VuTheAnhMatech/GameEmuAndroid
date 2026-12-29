---
name: gameemuandroid-model-organization
description: Create, move or review GameEmuAndroid (ProjMaker) models - UiState, overlay enums, repository results, preference keys, Remote Config keys, SDK JSON assets and fake data. Use whenever model placement or ownership changes.
---

# GameEmuAndroid Model Organization

Use Clean Architecture + MVVM. The ProjMaker `ui/` package is presentation.

| Kind | Location | Rules |
| --- | --- | --- |
| Screen state, overlay enum | Screen's `XViewModel.kt` | `internal`; sealed `Loading/Content/Error` or `data class` |
| Tab or route model | `ui/screen/main/MainViewModel.kt`, `ui/navigation/Screen.kt` | Routes are `@Serializable`; parameters are primitives |
| Business models and results | `domain/model/` | Pure Kotlin |
| Repository contracts and use cases | `domain/repository/`, `domain/usecase/` | No Android or transport types |
| API interfaces and DTOs | `data/remote/` | Retrofit and generated Moshi adapters |
| Cache entities and DAOs | `data/local/` | Room with schema history |
| Repository implementations | `data/repository/` | Map storage and network types into domain |
| Session and refresh payloads | `core/network/` | Secure token storage only |
| Preference keys | `data/AppPreferences.kt` | One key + one `Flow` + one `suspend` setter |
| Remote Config keys | `data/RemoteConfigKey.kt` | Enum name = Firebase key; defaults in `remote_config_defaults.xml`, except `Position`/`Ad` |
| FlowKit positions, screens | `assets/position_config_defaults.json`, `assets/screens/` | Every `RemoteConfigKey.Position` entry needs a default |
| AdKit units, placements | `assets/adkit_adapter_info.json`, `assets/adkit_placements.json` | Keep both files even when unused |
| Fake data | Repository or `@Preview` | Never in production paths that ship real data |

- `@StringRes`/`@DrawableRes` belong to UI types (`MainTab`, overlays), not to `data`.
- After moving a model, fix imports and run the quick compile.

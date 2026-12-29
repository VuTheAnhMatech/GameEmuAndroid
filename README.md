# GameEmuAndroid

Trong tab **Game**, chọn **+ → Nhập từ tệp**, chọn một hoặc nhiều ROM đã giải nén rồi mở thẻ game trong thư viện. Xem [các hệ máy, cách build và kết quả kiểm thử](docs/gba.md).

Giữ nguyên ba application ID để mỗi biến thể đọc được dữ liệu cũ. Prod dùng `com.vutheanh.gameemuandroid`, Dev thêm `.dev` và Staging thêm `.staging`. Bản release bật R8 và chưa có cấu hình ký phát hành.

Kotlin · Jetpack Compose · Material 3 · JDK 21 · minSdk 26

## Git submodule cho các hệ máy

Thư mục `cores/` chứa 8 submodule. Cần quyền đọc các repo private `matechios/GameEmu-*` qua SSH. Sau khi clone hoặc đổi commit của app, tải cả các engine con theo đúng commit đã ghim.

```sh
git submodule update --init --recursive --jobs 4 -- cores
git submodule status --recursive -- cores
```

| Thư mục trong `cores/` | Mã nguồn | Nhánh |
|---|---|---|
| `vba-m` | Game Boy Advance, lấy trực tiếp engine VBA-M | `android-engine-vba-m` |
| `GBCMTCore` | Game Boy và Game Boy Color, Gambatte | `android` |
| `NESMTCore` | NES, Nestopia | `android` |
| `SNESMTCore` | SNES, Snes9x | `android` |
| `GPGXMTCore` | Mega Drive / Genesis, Genesis Plus GX | `android` |
| `N64MTCore` | Nintendo 64, Mupen64Plus và các plugin | `android` |
| `MelonDSMTCore` | Nintendo DS, melonDS | `android` |
| `MTCore` | Thư viện dùng chung của iOS, dùng để đối chiếu khi port | `android` |

Module `:emulator` biên dịch 7 engine cho Android. Cần tải đủ submodule trước khi build. Khi nâng cấp một core, kiểm tra commit trên nhánh Android tương ứng rồi ghi nhận commit mới của submodule trong repo app. Lệnh cập nhật thông thường dùng commit đã ghim, tránh thêm `--remote` khi dựng lại bản build.

## Cấu trúc

```text
app/src/
├── main/java/<namespace>/
│   ├── MainApp.kt                  # Application, khởi động Koin và Remote Config
│   ├── core/network/               # OkHttp, Moshi, token và refresh
│   ├── domain/                     # model, repository (interface), usecase
│   ├── di/                         # Koin modules
│   ├── ui/                         # Presentation theo MVVM
│   │   ├── MainActivity.kt         # Theme, NavHost
│   │   ├── screen/splash/          # Màn đầu: chờ Remote Config, đọc lần mở đầu
│   │   ├── screen/main/            # Tab bar (Home, Search, Settings), nội dung tab qua slot
│   │   ├── screen/home/, search/   # Mỗi màn một package: Screen + UiState + ViewModel
│   │   ├── screen/settings/        # Ngôn ngữ app, cài đặt app, phiên bản
│   │   ├── screen/player/          # Trình chơi game, vòng đời GameSession
│   │   ├── navigation/             # Screen (route), AppNavigation (NavHost), AppPresenter (FlowKit)
│   │   ├── components/             # AppButton, LoadingView
│   │   └── theme/                  # Color.kt, Type.kt, Theme.kt
│   ├── data/                       # DataStore, Remote Config
│   │   ├── remote/                 # Retrofit API và DTO
│   │   ├── local/                  # Room, DAO, entity
│   │   └── repository/             # Triển khai interface của domain
│   └── utils/                      # AppInfo, UrlHelper
├── main/res/values-vi/             # Tiếng Việt, đủ key như values/
├── main/res/xml/remote_config_defaults.xml
├── debug/google-services.json      # Firebase Dev
├── release/google-services.json    # Firebase Prod
└── test/                           # Unit test JVM
gradle/libs.versions.toml           # Version thư viện và plugin
settings.gradle.kts                 # SDK nội bộ (mtSdks)
```

## Đã tích hợp

- **Koin**: `DataModule` (dùng chung), module của các màn trong `FeatureModules.kt`, gom ở `AppModule`.
- **Navigation Compose** type-safe, Splash → Main → Player.
- **Firebase** Crashlytics, Remote Config (Dev cho debug, Prod cho release).
- **SDK nội bộ** từ git theo tag.
- **DataStore** (`AppPreferences`): đọc bằng `Flow`, ghi bằng `suspend`, không chặn main thread. Splash gọi `PrepareAppUseCase` để đọc lần mở đầu qua `AppStartupRepository`. Không dùng `runBlocking`.
- **Tiện ích**: `AppInfo`, `UrlHelper`.

## Clean Architecture + MVVM

`ui/` đảm nhiệm tầng presentation. Mỗi màn có một ViewModel riêng, phát `StateFlow<UiState>` và nhận use case qua constructor. Màn chỉ có trạng thái giao diện có thể tự quản lý trong ViewModel.

- `domain/` chứa model nghiệp vụ, interface repository và use case Kotlin thuần. Ví dụ `PrepareAppUseCase` phối hợp tải cấu hình và ghi nhận lần mở đầu.
- `data/` triển khai các interface đó. Luồng mẫu `LoadHomePostsUseCase` → `HomePostRepository` → `RoomHomePostRepository` gọi `GET posts`, lưu theo thứ tự vào Room và dùng cache khi mất mạng hoặc lỗi 5xx. Luồng này chỉ chạy khi được gọi.
- `di/` nối các tầng bằng Koin. `utils/` giữ các tiện ích Android. Đăng ký dependency dùng chung trong `DataModule.kt`, dependency riêng màn trong `FeatureModules.kt`.
- Room dùng `BaseDatabase` phiên bản 2. Giữ lịch sử `app/schemas/`, thêm migration khi thay đổi schema. DataStore tiếp tục lưu tùy chọn ứng dụng.

### API và phiên đăng nhập

Đặt Gradle property `apiBaseUrl` theo backend, ví dụ `-PapiBaseUrl=https://api.example.com/v1/`. Mặc định `https://api.invalid/` là địa chỉ giữ chỗ. Dùng HTTPS và đường dẫn tương đối. Thay hợp đồng mẫu trong `core/network/NetworkApi.kt` và `data/remote/` theo server thực tế.

1. Sau đăng nhập, gọi `SessionRepository.signIn(accessToken, refreshToken)`. Khi đăng xuất gọi `signOut()`. Token được mã hóa AES-GCM với khóa Android Keystore, lưu trong file riêng ngoài vùng sao lưu.
2. Retrofit dùng OkHttp và Moshi qua Koin. `@PublicEndpoint` bỏ qua xác thực. Request riêng chỉ nhận Bearer ở cùng origin với API.
3. Khi nhận 401, client riêng gọi `POST auth/refresh` với `refreshToken`. Phản hồi cần `accessToken`, có thể kèm `refreshToken` mới. Các request đồng thời dùng chung kết quả thành công và chỉ thử lại một lần.
4. Refresh trả 400, 401 hoặc 403 sẽ xóa phiên và phát `SessionRepository.expired` để Activity thông báo. Lỗi mạng và lỗi 5xx giữ nguyên phiên. Xác nhận các mã từ chối với backend trước khi phát hành.

## Bổ sung so với ProjMaker

Koin, Firebase và `mtSdks` theo ProjMaker. Phần kết nối các engine nằm trong `:emulator`, mã nguồn của từng hệ máy nằm trong `cores/`. Các điểm riêng của app gồm

| Thêm | Ở đâu |
|---|---|
| Splash là màn đầu: `awaitFetch()` Remote Config, ghi lần mở đầu, gọi FlowKit `position_show_inapp_intro` | `ui/screen/splash/`, `Screen.Splash` |
| Màn chính có tab bar (Home, Search, Settings). Nội dung tab là slot từ `AppNavigation` | `ui/screen/main/`, `Screen.Main` |
| Màn Settings: ngôn ngữ riêng của app (Android 13+), cài đặt app, phiên bản, nâng cấp, khôi phục và quyền riêng tư | `ui/screen/settings/` |
| Tiếng Việt cho mọi chuỗi, `generateLocaleConfig`, test bắt thiếu key | `res/values-vi/`, `LocalizationKeysTest` |
| Tắt sao lưu và chuyển máy (giữ đúng journal PaymentKit, bộ đếm FlowKit) | `AndroidManifest.xml`, `res/xml/*_rules.xml` |
| CI build, lint, test | `.github/workflows/android.yml` |
| Skill cho AI agent theo kiến trúc này | `AGENTS.md`, `.codex/skills/` |

## Tạo màn hình mới

Bắt buộc với mọi màn, kể cả màn không tải dữ liệu: đủ 4 bước dưới đây. Mỗi màn một package `ui/screen/<màn>/`, chỉ import từ `ui/components`, `ui/theme`, `domain`, `utils`; không import package của màn khác.

`PlayerViewModel` đọc ROM qua `OpenCartridgeUseCase`. `PlayerSessionFactory` cấp phiên native riêng cho từng màn Player.

Mẫu tab Home gồm `HomeScreen`, `HomeViewModel`, `homeModule`. Màn toàn màn hình dùng route riêng như `Screen.Player`.

Ví dụ màn **Profile** giả định đã có `LoadProfileUseCase` trong domain và binding `UserRepository` trong `dataModule`.

**1. UiState và ViewModel** (`ui/screen/profile/ProfileViewModel.kt`)

```kotlin
internal sealed interface ProfileUiState {
    data object Loading : ProfileUiState
    data class Content(val user: User) : ProfileUiState
    data object Error : ProfileUiState
}

internal class ProfileViewModel(private val loadProfile: LoadProfileUseCase, private val userId: String) : ViewModel() {
    private val _uiState = MutableStateFlow<ProfileUiState>(ProfileUiState.Loading)
    val uiState = _uiState.asStateFlow()

    fun retry() { /* Gọi loadProfile(userId) trong viewModelScope rồi cập nhật _uiState */ }
}
```

**2. Screen** (`ui/screen/profile/ProfileScreen.kt`), nhận ViewModel qua tham số

```kotlin
@Composable
internal fun ProfileScreen(viewModel: ProfileViewModel, onNavigateUp: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Vẽ UI theo uiState.
}
```

**3. Koin module** (`di/FeatureModules.kt`): mỗi màn một `val`, thêm vào `featureModules`. Repo dùng chung đặt ở `DataModule`.

```kotlin
// di/FeatureModules.kt
internal val profileModule = module {
    factory { LoadProfileUseCase(get()) }
    viewModel { (userId: String) -> ProfileViewModel(get(), userId) }
}

// Thêm profileModule vào danh sách featureModules hiện có, giữ nguyên các module khác.
```

**4. Route** (`ui/navigation/`)

```kotlin
// Screen.kt
@Serializable
data class Profile(val userId: String) : Screen

// AppNavigation.kt, trong NavHost
composable<Screen.Profile> { entry ->
    val userId = entry.toRoute<Screen.Profile>().userId
    ProfileScreen(koinViewModel { parametersOf(userId) }) { navController.navigateUp() }
}

// Mở từ Home
navigateFromHome(Screen.Profile(userId = "42"))
```

- ViewModel không tham số: `viewModelOf(::XxxViewModel)` và `koinViewModel()`.
- Màn không tải dữ liệu: `UiState` là `data class` thay cho sealed `Loading/Content/Error`. Trạng thái dialog hay sheet đang mở cũng nằm trong `UiState`.
- Cùng một màn chỉ khác animation: thêm tham số vào route rồi kiểm tra trong transition, không tạo thêm route.
- Nhúng nội dung của màn khác (sheet, tab): màn chứa nhận slot `@Composable () -> Unit`, `AppNavigation` truyền vào. Ví dụ `MainScreen` nhận `settings = { SettingsScreen(koinViewModel()) }`.

Màn trong tab: thêm entry vào `MainTab` (`ui/screen/main/MainViewModel.kt`), thêm slot vào `MainScreen` và truyền màn vào từ `AppNavigation`.

## Theme và tài nguyên

Mỗi dự án chỉ sửa giá trị, giữ nguyên cách gọi:

| Cần đổi | Sửa ở |
|---|---|
| Màu M3 | `ui/theme/Color.kt`: thay `LightColors`, `DarkColors` bằng bản export Kotlin của [Material Theme Builder](https://material-foundation.github.io/material-theme-builder/). Đổi `background` thì sửa cả `window_background` trong `res/values*/colors.xml` |
| Màu success, warning, info | `AppColors` trong `ui/theme/Color.kt`. Gọi qua `AppTheme.colors.success` |
| Font | Chép file vào `res/font`, sửa `AppFontFamily` trong `ui/theme/Type.kt` |
| Cỡ, độ đậm chữ | `AppTypography` trong `ui/theme/Type.kt` |
| Bo góc | `AppShapes` trong `ui/theme/Theme.kt` |

Chuỗi hiển thị: thêm vào cả `values/strings.xml` và `values-vi/strings.xml`.

Trong màn hình chỉ dùng token, không viết cứng mã màu: `MaterialTheme.colorScheme.*`, `MaterialTheme.typography.*`, `MaterialTheme.shapes.*`, `AppTheme.colors.*`.

Tên tài nguyên trong `res/drawable`:

- `ic_*`: icon vector 24dp, `fillColor` trắng, tô màu bằng `tint` trong code. Lấy từ [Material Symbols](https://fonts.google.com/icons) hoặc import SVG bằng Vector Asset của Android Studio.
- `img_*`: ảnh minh họa. Ưu tiên vector; ảnh chụp dùng WebP.

## Firebase

1. Tạo project **Dev** và **Prod**, mỗi project phải đăng ký đủ ba application ID nếu build cả ba flavor.
2. Commit `google-services.json` của từng project:

   ```text
   app/src/debug/google-services.json      # Dev
   app/src/release/google-services.json    # Prod
   ```

3. Sync Gradle.

**Thêm key Remote Config:** thêm vào enum `RemoteConfigKey` (tên enum là key) và `remote_config_defaults.xml`.
Key JSON của SDK chỉ thêm vào enum, mặc định để trong assets của SDK: `Position` (FlowKit, `position_config_defaults.json`), `Ad` (AdKit, `adkit_placements.json`). `SdkRuntime` đẩy giá trị từ xa sang SDK.

```kotlin
val remoteConfig = koinInject<RemoteConfigService>()
remoteConfig.awaitFetch() // Ở splash
if (remoteConfig.boolean(RemoteConfigKey.General.config_dialog_push_update)) showUpdateDialog()
```

## SDK nội bộ

Gradle dùng tag trong `settings.gradle.kts` qua `mtSdks`. Dùng JDK 21, Kotlin 2.5+, SDK 37.1 và SSH có quyền đọc Matech-Android2 cho bản tích hợp. Đổi tag và sync khi nâng phiên bản. Giữ nguyên mã trong `.sdks/`.

| `-PmtMonetization` | Debug | Release |
|---|---|---|
| `sandbox` (mặc định) | FlowKit, cửa hàng thử nghiệm trong RAM và quảng cáo thử của Google | Tắt mua và quảng cáo |
| `off` | Tắt SDK nội bộ, dùng cho CI | Tắt SDK nội bộ |
| `play` | Giống sandbox | Google Play Billing và cấu hình quảng cáo riêng của app |

Khi chuyển sang `off`, plugin có thể dọn các bản SDK đã clone. Lần sync tiếp theo với SDK cần mạng. Bản sandbox mất giao dịch khi tiến trình kết thúc. Bản phát hành có thu phí cần chọn `-PmtMonetization=play` rõ ràng.

Đã đối chiếu với [ProjMaker](https://github.com/Matech-Android2/ProjMaker/tree/15a3880) và các README theo tag.

| README theo tag | Tích hợp |
|---|---|
| [FlowKit 1.0.7](https://github.com/Matech-Android2/FlowKit/tree/1.0.7) | Đã kèm PaymentKit. Dùng `flowKit.payment` để restore và đọc quyền. Xem [mẫu JSON](https://github.com/Matech-Android2/FlowKit/tree/1.0.7/templates). |
| [AdKit-Core 1.1.5](https://github.com/Matech-Android2/AdKit-Core/tree/1.1.5) | Adapter đã kèm Core. Nếu dùng cả hai, truyền cùng `coreBuild` từ AdMob cho cả hai adapter và dùng chung biến tag cho hai adapter và đường dẫn Core. |
| [AdKit-Admob 1.1.5](https://github.com/Matech-Android2/AdKit-Admob/tree/1.1.5) | `com.codez.adkit:adkit-admob`, `AdmobProvider`. Bỏ `test_device_ids` khi release. |
| [AdKit-AppLovin 1.1.5](https://github.com/Matech-Android2/AdKit-AppLovin/tree/1.1.5) | `com.codez.adkit:adkit-applovin`, `AppLovinProvider`. MAX vẫn cần AdMob App ID cho consent, không hỗ trợ rewarded interstitial. |
| [PaymentKit 1.0.4](https://github.com/Matech-Android2/PaymentKit/tree/1.0.4) | Dùng riêng với `com.codez:paymentkit` cho consumable. Thu sự kiện trước `start()`, lưu số lượng đã cấp đúng một lần theo token rồi mới `finish()`. |

### FlowKit, AdKit

- `di/SdkModule.kt` nạp `platformModule`. Trong `app/src/monetization/java/` Koin tạo một `SdkRuntime` khi mở app. `MainActivity` đặt một `PaywallHost` ở gốc và gọi AdKit khi `RESUMED`. Settings mở IAP02, khôi phục và hiện lựa chọn riêng tư khi UMP yêu cầu.
- `domain/` định nghĩa `FeatureAccess`, `GameLibraryAccess`, `FlowBadgePreview` và `PaywallSession`. ViewModel gọi `authorize` trong `viewModelScope` và chỉ mở tính năng khi được phép. `SDKFlowBadgePreview` dùng `scan` để xem trước mà không tăng bộ đếm. `SDKPaywallSession` dùng cùng `flow.payment`.
- 19 khóa `RemoteConfigKey.Position` khớp `app/src/monetization/assets/position_config_defaults.json`. `null` dành cho cấu hình từ xa. `SdkRuntime` áp dụng cấu hình đã lưu rồi cập nhật khi Firebase kích hoạt. Xóa override trả về mặc định. Muốn bắt buộc mua, gửi cả `limited: 0` trong JSON từ xa. Chỉ `REWARDED` được tính là hoàn tất quảng cáo thưởng.
- `config_show_status_data` là key thường trong XML. Ví dụ `{"game_library":[{"name":"All","item":[{"no":"1","type":"vip"},{"no":"others","type":"free"}]}]}`. Số thứ tự bắt đầu từ 1. Các loại `free`, `reward`, `vip` dùng chung ba vị trí funnel với skin. Mặc định miễn phí.
- `PlayerViewModel` áp dụng mục 1 cho khe ROM duy nhất, kể cả mở game gần nhất. Sau khi qua quy tắc thư viện, app kiểm tra `playing_game`. Lưu, tải và tiếp tục lần lượt dùng `save_state`, `history_state`, `resume`. Các tính năng chưa có giao diện chỉ đăng ký key.

### Bản Google Play

Cung cấp đúng bốn file JSON cho từng app trong `app/monetization/` đã được gitignore. Các file này sẽ nằm trong APK. Chỉ dùng thông tin dành cho client, giữ khóa riêng và tài khoản dịch vụ ngoài app.

| File | Cấu hình |
|---|---|
| `adkit_adapter_info.json` | Theo README adapter. `admob.app_id` cấp cho manifest và UMP. Dùng ad unit thật, bỏ `test_device_ids`. Cấu hình Privacy & Messaging. Tùy chọn thêm `applovin.sdk_key` và `applovin.placement_ids` theo định dạng, dùng tên position làm placement. MAX nhận các vị trí được khai báo, AdMob nhận phần còn lại và rewarded interstitial. |
| `billing.json` | `playPublicKey` từ Play Console, `products` là object ánh xạ ID sang `AUTO_RENEWABLE` hoặc `NON_CONSUMABLE`. `basePlanIds` tùy chọn ánh xạ ID sản phẩm sang gói cơ sở. |
| `screens/config_iap_01.json`, `screens/config_iap_02.json` | Theo mẫu trong `app/src/sandbox/assets/screens/`. Giữ `iap_id` tương ứng, thay danh sách `data.bundle_price.id` bằng ID đã đăng ký trong `products`. |

Build bằng `./gradlew -PmtMonetization=play :app:assembleProdRelease`. Kiểm tra consent, quảng cáo và mua/khôi phục trên track thử nghiệm của Google Play trước khi phát hành.

## AI agents

`AGENTS.md` là quy tắc chung; `.codex/skills/gameemuandroid-*` là skill theo việc (kiến trúc, màn Compose, Figma, bật SDK, IAP/FlowKit, model, review, bảo mật).

## Kiểm tra

```sh
./gradlew testDevDebugUnitTest lintDevDebug assembleDevDebug assembleProdRelease
```

CI thêm `-PmtMonetization=off`. Chạy cấu hình mặc định để kiểm tra cả `FlowIntegrationTest` với SDK thật và cửa hàng thử nghiệm.

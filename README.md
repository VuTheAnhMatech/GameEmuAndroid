# GameEmuAndroid

Trình giả lập đa hệ máy cho Android 8 trở lên. Trong tab **Game**, chọn **+ → Nhập từ tệp**, chọn ROM đã giải nén rồi mở thẻ game. Hai tab còn lại là **Skins** và **Trình duyệt**.

## Build và kiểm tra

JDK 21 · SDK 37.1 · NDK 27.2.12479018 · CMake 3.22.1. Cần quyền SSH đọc các core và SDK nội bộ.

```sh
git submodule update --init --recursive --jobs 4 -- cores
./gradlew :app:assembleDevDebug
./gradlew :core:model:test testDevDebugUnitTest lintDevDebug assembleDevDebug assembleProdRelease
```

Mặc định dùng `sandbox`. CI dùng `-PmtMonetization=off`; bản Google Play có thu phí cần `-PmtMonetization=play` và [cấu hình phát hành](docs/development.md#bản-google-play).

## Cấu trúc

- `app/`: Compose + MVVM, Koin (`di/`), `ui/`, `domain/`, `data/` và `core/network/`.
- `core/model/`: `Console` và `Key` dùng chung, Kotlin thuần.
- `emulator/`: phiên chơi, âm thanh, hình ảnh và JNI. `cores/`: 8 submodule, 7 engine Android.

[Hệ máy, bản lưu và smoke test](docs/gba.md) · [Thêm màn hình, Firebase và SDK](docs/development.md) · [Quy ước dữ liệu](docs/contracts.md)

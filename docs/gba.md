# GameEmuAndroid · Trình chơi game

## Tiến độ

Các hệ dưới đây dùng chung màn chơi và API `PlayerSession`. Bản Dev Debug và Prod Release đóng gói thư viện native cho arm64-v8a và x86_64. Phần tích hợp chỉ nằm trong GameEmuAndroid.

| Hệ | Tệp ROM | Tối đa | Engine | Kiểm thử trên Mac |
|---|---|---:|---|---|
| GBA | .gba | 32 MiB | VBA-M | Hình, âm thanh, phím A, SRAM, save/load |
| NES | .nes | 8 MiB | Nestopia | Hình, mẫu âm thanh, save/load |
| SNES | .sfc, .smc | 8 MiB | Snes9x | Hình, mẫu âm thanh, save/load |
| Genesis | .md, .gen, .bin có chữ ký SEGA | 10 MiB | Genesis Plus GX | Hình, mẫu âm thanh, save/load |
| GB và GBC | .gb, .gbc | 8 MiB | Gambatte | ROM GBC thử nghiệm, hình, mẫu âm thanh, save/load |
| Nintendo 64 | .z64, .v64, .n64 | 64 MiB | Mupen64Plus | CPU, ngắt dọc, mẫu âm thanh và save/load với video giả lập không hiển thị |
| Nintendo DS | .nds dạng DS thuần | 512 MiB | melonDS | Hai khung hình xếp dọc, mẫu âm thanh, save/load |

Smoke test chạy ROM tự tạo, mở và đóng hai lần trên mỗi engine, kiểm tra ô cũ, ô tự động và ô thủ công ngay khi mở lại. Số mẫu PCM kiểm tra luồng âm thanh. Chất lượng nghe, độ trễ, tốc độ, cảm ứng, đồ họa N64 và tương thích với game thực tế còn cần kiểm tra trên Android. Chưa thử trao đổi save với iOS.

## Build

Dùng JDK 21 hoặc JBR phù hợp với Gradle của dự án, SDK 37.1, NDK 27.2.12479018 và CMake 3.22.1. Cần quyền đọc 8 repo core private. GitHub Actions dùng secret `GAMEEMU_READ_TOKEN` có quyền đọc app và các core.

```sh
git submodule update --init --recursive --jobs 4 -- cores
./gradlew :core:model:test testDevDebugUnitTest lintDevDebug assembleDevDebug assembleProdRelease
```

Bản thử nghiệm nằm ở `app/build/outputs/apk/dev/debug/app-dev-debug.apk`. Bản Prod Release chưa ký. APK không kèm game của người dùng. Chỉ nhập ROM từ nguồn tin cậy mà bạn có quyền sử dụng. Trước khi phân phối, kiểm tra giấy phép từng engine và nghĩa vụ cung cấp mã nguồn, đặc biệt các điều khoản sử dụng phi thương mại của Genesis Plus GX và Snes9x.

## Sử dụng

- Chọn **+ → Nhập từ tệp** trong tab **Game** hoặc **Skins**. Có thể chọn cùng lúc nhiều ROM, ZIP chứa ROM, `.gemskin` và `.deltaskin`. Sau khi nhập, kiểm tra số game mới, skin mới, mục trùng và lỗi. Chọn **Mở Skins** để xem hệ máy của skin vừa nhập.
- Từ ứng dụng quản lý tệp, dùng **Mở bằng** hoặc **Chia sẻ** nếu GameEmu xuất hiện trong danh sách. Xác nhận nhập tại thư viện. Nếu đang chơi, tạm dừng và về thư viện trước. Các game vừa nhập không tự chạy.
- Tìm theo tên, đuôi tệp hoặc hệ máy. Chạm thẻ để mở thông tin game, xem bản lưu, quản lý mã cheat, chọn skin, đặt tốc độ, chơi hoặc chơi lại. Nhấn giữ để chọn và gỡ nhiều game. Gỡ game chỉ xóa bản ROM trong ứng dụng. Nhập lại đúng nội dung để dùng lại bản lưu cũ.
- Chạm nút menu trên tay cầm, chọn **Dừng** hoặc nhấn Back để mở menu. Chọn **Tạo bản lưu** cho mỗi mốc cần giữ. **Bản lưu** cho phép tải, đổi tên bản thủ công và xóa từng bản. **Chơi lại** khởi động lại ROM và giữ dữ liệu lưu trong game.
- Chọn **Tạm dừng và về thư viện** để giữ phiên chơi trong bộ nhớ. Chọn **Tiếp tục** ở thông tin game để quay lại phiên đó. Chỉ một phiên được giữ. Mở game khác, tải một mốc cụ thể, chơi lại hoặc chọn **Kết thúc phiên chơi** sẽ đóng phiên cũ.
- Sau khi đã chạy khung hình, app cập nhật ô tự động lúc tạm dừng, về nền hoặc mất bề mặt hiển thị. Khi không còn phiên trong bộ nhớ, **Tiếp tục** dùng ô tự động, sau đó mới đến ô cũ của phiên bản trước nếu thiếu ô tự động. Chọn bản lưu nhanh hoặc thủ công trong **Bản lưu**. Nên lưu thủ công trước các mốc quan trọng vì Android có thể dừng tiến trình đột ngột.
- Đặt **Tua nhanh** ở thông tin game hoặc menu tạm dừng. Mức 1×, 2×, 3×, 4× hoặc **Tối đa** được lưu riêng cho từng hệ máy, GB và GBC dùng chung. Âm thanh tắt trong lúc tua. Chọn 1× để trở về tốc độ gốc. Phím tua trên skin chỉ đổi tốc độ tạm thời.
- N64 có cần analog, D-pad, Z và các phím C. GLideN64 dùng OpenGL ES 3, RSP-HLE xử lý tác vụ RSP. Phiên bản này dùng trình thông dịch CPU.
- DS dùng BIOS nội bộ của melonDS, khởi động trực tiếp và chạm ở màn dưới. Chưa hỗ trợ DSi, camera, micro, mạng hay slot 2. ROM lớn cần đủ bộ nhớ thiết bị.

## Skins

- Chọn hệ máy trong tab **Skins**, chạm ảnh để xem dọc hoặc ngang, rồi chọn **Áp dụng**. Dùng trái tim để lọc theo **Yêu thích**. Có thể mở **Chọn skin** từ thông tin game hoặc khi tạm dừng. Lựa chọn được lưu trên máy cho mọi game cùng hệ, GB và GBC dùng chung.
- **+ → Nhập từ tệp** hỗ trợ nhiều tệp `.gemskin` và `.deltaskin`, tối đa 64 MiB mỗi tệp. Trong **Trình duyệt**, xác nhận tải rồi mở **Tệp tải xuống → Mở Skins** để đến đúng hệ máy. Chỉ nhập từ nguồn tin cậy. Nếu trùng mã skin, ứng dụng giữ bản đã có.
- Nếu tay cầm có phím lưu nhanh, mỗi lần bấm sẽ cập nhật một **Bản lưu nhanh** riêng cho game. Phím tải nhanh mở lại đúng bản này. Phím tua tạm thời tăng tốc khi giữ và trả về tốc độ cũ khi thả. Một số mẫu dùng phím bật/tắt tua.
- **Sửa** xuất hiện khi danh sách có skin tự nhập. Có thể chọn nhiều mục để gỡ. Gỡ skin đang dùng sẽ đưa hệ đó về mặc định. Tệp gốc và ROM vẫn giữ nguyên.
- Thư mục `app/src/main/assets/skins` chứa bản ngoại tuyến của danh mục iOS ngày 30/12/2026. Có 28 mẫu từ danh mục chính (GBA 4, GBC 4, N64 5, NDS 5, NES 5, SNES 5), 7 mẫu Standard và 7 mẫu dự phòng ẩn. Dữ liệu ảnh được chuyển sang WebP. Bố cục ưu tiên iPhone edgeToEdge, sau đó là standard. Khi khởi động tiến trình, ứng dụng kiểm tra [danh mục CDN của iOS](https://cdn.roku-universal-remote-tv.com/GEM/new/catalog.json) ở nền. Không cần chờ tải để mở thư viện hoặc chơi.
- Đồng bộ tải từng biến thể `standard` mới hoặc thay đổi. Mỗi gói phải khớp dung lượng, SHA-256, mã, tên và hệ máy trước khi thay thế. Bản đã có giữ nguyên nếu tải lỗi. Thư viện tự cập nhật và giữ lựa chọn cùng danh sách yêu thích theo mã skin. Không ghi đè skin nhập riêng, Standard và skin dự phòng.
- Nếu CDN không phản hồi, ứng dụng dùng danh mục đã lưu và các mẫu trên máy. Khi mở lại, ứng dụng kiểm tra tệp đã cài và thử lại những mẫu lỗi. Gói đã gỡ khỏi danh mục trên máy chủ vẫn được giữ trên máy như iOS.
- Mặc định là mẫu 01 nếu có, riêng Genesis dùng Standard. `gba_04` và `gbc_05` chỉ có chiều dọc. Khi xoay ngang, ứng dụng dùng mẫu dự phòng và giữ lựa chọn cũ khi quay lại. Chưa mô phỏng các bộ lọc Core Image, phản chiếu CRT hoặc bố cục Duo riêng của iOS.

## Tải game bằng trình duyệt

- Mở **Trình duyệt** hoặc chọn **+ → Tìm game mới**. Nhập địa chỉ HTTPS hoặc từ khóa tìm kiếm Google. Biểu tượng đồng hồ mở lịch sử cục bộ gồm tối đa 60 trang. Có thể tìm, mở lại, xóa một mục hoặc xóa cả danh sách. Thao tác này giữ nguyên cookie và dữ liệu trang của WebView.
- Khi mở liên kết ROM hoặc ZIP, kiểm tra tên tệp và tên miền trước khi xác nhận. Chỉ tải nội dung bạn có quyền sử dụng. App không yêu cầu quyền truy cập toàn bộ bộ nhớ. Chỉ gửi cookie của địa chỉ tải ở yêu cầu đầu tiên. Các liên kết yêu cầu đăng nhập lại, POST hoặc blob có thể không tải được.
- **Tệp tải xuống** hiển thị tiến độ, cho hủy khi chờ hoặc đang tải và thử lại nếu lỗi. Tối đa hai tác vụ chạy đồng thời. Có thể đổi tab trong lúc tải. Hàng đợi thuộc phiên ứng dụng và sẽ mất khi Android kết thúc tiến trình. Tệp tạm còn sót được dọn khi tải lần sau.
- ROM hợp lệ được thêm vào thư viện, không tự chạy. Game trùng nội dung giữ nguyên dữ liệu lưu. ZIP từ trình duyệt và trình chọn tệp hỗ trợ tối đa 512 mục, 32 ROM, 512 MiB tệp tải và 512 MiB tổng dữ liệu ROM sau giải nén. Mỗi ROM vẫn theo giới hạn ở bảng trên. App bỏ qua tệp khác và không mở ZIP lồng nhau. Chọn riêng tệp skin nếu muốn nhập cùng ROM.

## Công cụ trong menu tạm dừng

- **Mã cheat** lưu riêng theo nội dung ROM. Chọn **Thêm mã**, nhập tên, chọn loại và nhập một lệnh mỗi dòng. Mã mới được bật khi lưu. Có thể tắt, sửa hoặc xóa từng mã. Danh sách tối đa 64 dòng mỗi game. Gỡ rồi nhập lại đúng ROM vẫn giữ danh sách. Tạo bản lưu trước khi bật mã. Tắt mã sẽ dừng áp dụng, nhưng thay đổi đã ghi vào game có thể vẫn còn.
- **Giữ nút** dùng chính bố cục tay cầm của hệ máy. Chọn nhiều phím, nhấn **Áp dụng** rồi **Tiếp tục**. Để hủy, chọn **Thả tất cả** rồi áp dụng. Khi chọn hướng ngược lại, hướng cũ được bỏ chọn. Không giữ cần analog hay bút DS. Lựa chọn chỉ áp dụng trong phiên chơi, được xóa khi chơi lại hoặc thoát.
- **Chụp màn hình game** lưu PNG từ khung hình gần nhất, đúng kích thước nguồn và không có menu hay nút điều khiển. Android 10 trở lên lưu qua MediaStore vào `Pictures/GameEmu`. Android 8 và 9 mở trình chọn vị trí tạo tệp. Không cần quyền truy cập toàn bộ bộ nhớ.

### Dạng mã hỗ trợ

| Hệ máy | Dạng mã |
|---|---|
| GBA | CodeBreaker ghi trực tiếp 8 hoặc 16 bit, đầu 32, 33, 36, 82, 83 hoặc 86 |
| NES | Game Genie 6 hoặc 8 ký tự, Pro Action Rocky 8 ký tự |
| SNES | Game Genie và Action Replay |
| Genesis | Game Genie và Action Replay dạng XXXXXX:YYYY |
| GB / GBC | Game Genie 6 hoặc 9 ký tự và GameShark đầu 01 |
| DS | Action Replay ghi trực tiếp 8, 16 hoặc 32 bit vào RAM chính |
| N64 | GameShark đầu 80 hoặc 81, vùng RDRAM 8 MiB |

Game phải đúng phiên bản với mã. Kiểm tra cú pháp không xác nhận được tác dụng của mã trong từng game. Các mã điều kiện, lệnh lặp hoặc mã cần master code trên GBA, DS và N64 nằm ngoài các dạng trên.

## Lần mở đầu và hồ sơ

Sau Splash, bốn trang giới thiệu chỉ xuất hiện khi chưa hoàn thành hoặc bỏ qua. Hệ máy đã chọn đứng ngay sau bộ lọc **Tất cả**. Video cục bộ tắt tiếng và có ảnh tĩnh dự phòng. Khi mở thư viện lần đầu, hướng dẫn đánh dấu lần lượt nút nhập tệp nếu có, nút **+**, trình duyệt và dấu hỏi. Nút **?** mở ba bước thêm game, cho phép nhập tệp, mở trình duyệt hoặc xem lại hướng dẫn.

DataStore lưu riêng trạng thái hoàn thành Intro, hướng dẫn, tên hồ sơ, ảnh đại diện và cấu hình điều khiển. Tên từ 1 đến 24 điểm mã Unicode. Bảng xếp hạng dùng tên và ảnh trên thiết bị, các vị trí và thời gian vẫn là dữ liệu mẫu. Nội dung quyền riêng tư và điều khoản cho Android là bản dự thảo cần duyệt trước khi phát hành.

## Điều khiển

- Vào **Cài đặt** để chọn vị trí 1–4 cho cảm ứng và một tay cầm Bluetooth hoặc USB đã kết nối với Android. Chọn cùng vị trí để điều khiển chung. Với game hỗ trợ nhiều người chơi, có thể dùng hai vị trí khác nhau trên NES, SNES, Genesis hoặc N64. GBA, GB/GBC và DS luôn nhận cả hai nguồn ở vị trí 1.
- Khi quay về thư viện rồi đổi vị trí người chơi, **Tiếp tục** vẫn giữ các cổng của phiên đang chạy. Thoát hẳn phiên chơi rồi mở lại game để áp dụng thay đổi.
- D-pad hoặc cần trái điều hướng. Start, Select, A, B, X, Y, L1 và R1 dùng các nút tương ứng trên hệ có hỗ trợ. Trên Genesis, A/B/X điều khiển A/B/C và L1/Y/R1 điều khiển X/Y/Z. Trên N64, cần trái điều khiển analog, cần phải điều khiển nhóm C và L2 là Z.
- Độ đậm nút cảm ứng mặc định 70%. Khi đặt 0%, nút vẫn nhận thao tác. Rung nút bấm và rung cần analog dùng phản hồi xúc giác của Android, phụ thuộc phần cứng và cài đặt hệ thống. Bật **Theo chế độ im lặng** để tắt âm thanh game khi điện thoại chuyển sang rung hoặc im lặng.

## Luồng xử lý

Koin chỉ chia sẻ `PlayerSessionFactory`, không chia sẻ phiên chơi. Mỗi `PlayerViewModel` có một `PlayerSessionOwner` và một `PlayerSession`. Màn hình nhận `PlayerOutput` để điều khiển, hiển thị và tạm dừng khi mất foreground. Khi về thư viện, app đợi engine ghi xong bản lưu tự động rồi mới đọc lại lịch sử và cho phép giữ phiên. Tiếp tục từ entry còn trong bộ nhớ không mở lại ROM. Kết thúc phiên hoặc hủy ViewModel chỉ đóng phiên một lần.

`PreparePlayerUseCase` kiểm tra quyền và ô lưu trước khi mở ROM. Khi khôi phục sau khi tiến trình bị hủy, app ưu tiên ô tự động, rồi ô cũ `-1`, cuối cùng mới dùng ô được yêu cầu. `PlayerSessionOwner` gọi `OpenCartridgeUseCase`. `FileCartridgeRepository` đọc tệp theo luồng, kiểm tra định dạng và tính SHA-256. `RomFiles` liệt kê các ROM theo mã nội dung trong `files/roms/` và đọc cả `files/last.gba` từ bản cũ. Mỗi ROM mới có nhãn tên riêng. Sau khi engine mở thành công, app cập nhật thứ tự chơi gần đây và con trỏ `files/last.rom`. Thay game giữ các ROM đã nhập.

`RomIndex` lưu trong RAM theo mã nội dung, dùng chung cho nhập tệp, trình duyệt và Player. Lần đầu đọc hoặc khi thư mục ROM thay đổi bên ngoài, `RomFiles` dựng lại chỉ mục từ đĩa. Nhập thêm game cập nhật chỉ mục; gỡ game làm mất hiệu lực chỉ mục. Vị trí kiểm tra quyền vẫn theo thời gian nhập rồi mã nội dung, không theo thứ tự chơi gần đây. `game(id)` chỉ đọc tên và lịch sử của game cần tìm. Danh sách tệp lưu được kiểm tra lại để thấy các thay đổi từ native. Khi mở ROM, app vẫn kiểm tra header và SHA-256.

Trong `files/saves/`, bản lưu cũ là `<id>.state`, bản tự động là `<id>.0.state`, bản thủ công mới là `<id>.<slot>.state`. Nhãn `.name` và ảnh `.jpg` đi cùng từng ô. Tệp pin và thư mục dữ liệu của từng core giữ nguyên đường dẫn. Xóa dữ liệu ứng dụng cũng xóa các bản lưu.

Nếu chưa có thư mục lưu, game có thể bắt đầu với lịch sử trống. Nếu không liệt kê được thư mục đã tồn tại, Player báo lỗi thư viện và không mở ROM. Nếu engine dừng vì lỗi trong lúc tạm dừng để lưu, phiên chuyển sang trạng thái lỗi và không thể chơi tiếp.

`GameSession` giữ một phiên native hoạt động. Dùng `open`, `setActive`, `key`, `stick`, `touch`, `save`, `load` và `close`. Phiên nhận tốc độ khung hình và tần số âm thanh từ engine. GBA giữ surface 240 × 160 và tên JNI cũ. Bốn engine Libretro nằm trong thư viện riêng để tránh trùng tên hàm. Gambatte, melonDS và Mupen64Plus có phần kết nối riêng trong `emulator/src/main/cpp/`.

## Smoke test trên Mac

`PlayerViewModelTest` dùng `FakePlayerSession` trên JVM, không nạp JNI. Job `native-smoke` trên macOS kiểm tra riêng cả 7 engine bằng ROM thử. Để chạy tại máy, đặt CMake 3.22+ trên PATH rồi chạy từ thư mục gốc của GameEmuAndroid.

```sh
cmake -S emulator/src/main/cpp -B build/native-test
cmake --build build/native-test --parallel 4
ctest --test-dir build/native-test --output-on-failure
```

Chạy riêng từng ROM thử bằng `build/native-test/smoke nes`. Các tham số khác gồm `gba`, `sfc`, `md`, `gbc`, `nds`, `z64`. Bài thử N64 trên Mac dùng plugin video rỗng của Mupen để kiểm tra CPU và lưu trạng thái. Plugin GLideN64 và RSP-HLE chỉ được đóng gói cho Android.

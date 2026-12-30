# GameEmu Android · Đối chiếu với iOS ngày 30/12/2026

Đối chiếu 19 thư mục tính năng trong `GameSimulator/MT-Screens` (214 tệp Swift), các luồng Android trong `ui/screen`, `ui/components`, `ui/navigation`, phần xử lý dữ liệu, SDK và danh mục skin. Một thư mục có thể chứa nhiều màn, hộp thoại hoặc mã cũ. Kết quả dựa trên chức năng người dùng mở được.

## Nguồn và cách hiển thị skin

| Kiểm tra | Kết quả |
|---|---|
| Danh mục đang chạy | 28/28 mục từ [CDN dùng chung](https://cdn.roku-universal-remote-tv.com/GEM/new/catalog.json) khớp ID, phiên bản và SHA-256 nguồn của bản Android đóng gói. |
| Tệp trong dự án iOS | 7/7 gói Standard trong các core và 7/7 gói GameplayDefaults khớp SHA-256 nguồn. Các mẫu dự phòng ẩn khỏi lưới. |
| iPhone | 42 gói, 42 bố cục dọc và 40 bố cục ngang. Đã kiểm tra kích thước mapping và số phần tử điều khiển so với `iphone/edgeToEdge` gốc. Trên Android ảnh được chuyển sang WebP. Ưu tiên khi đọc gói mới là iPhone edgeToEdge, sau đó iPhone standard, cuối cùng iPad nếu thiếu. |
| Khác biệt danh mục | Bản JSON dự phòng của iOS ghi 31 mục. CDN hiện có 28. Không tự bổ sung `gba_05`, `gbc_04`, `nds_05` từ chỉ mục cũ. Không xóa skin cũ đã cài. |
| Tỷ lệ | Theo `SkinsScreenView.swift`, mỗi bên chừa 8 dp. Chiều cao ảnh dọc bằng (rộng − 16) × 1688 / 780 + 16. Ảnh ngang đảo tỷ lệ. Đặt giới hạn trên cửa sổ thấp để chừa chỗ cho thao tác và giữ nguyên tỷ lệ ảnh. |
| Xem tràn màn hình | Dùng nút mũi tên trên thẻ hoặc chạm ảnh trong màn chi tiết. Khi xem ngang trên điện thoại dọc, xoay vùng ảnh 90° như `SkinPreviewView.swift`. Nút đóng vẫn nằm trong vùng an toàn. |
| Skin cũ | Preview theo tỷ lệ ảnh gốc, bỏ vùng đệm gameplay ở các mẫu chỉ có tay cầm. `gba_04` và `gbc_05` thiếu ảnh ngang nên hiện tay cầm dự phòng có nhãn. Chọn hướng xem không đổi skin đang chơi. |
| Quyền truy cập | Theo `BuiltInSkinCatalog.swift`, 14 mã ưu tiên đứng trước Standard, tiếp theo là các mẫu còn lại theo tên và ID. Tính vị trí từng hệ máy trước khi ghim mẫu đang dùng và lọc yêu thích. Đọc `config_show_status_data.skins`, xử lý bí danh iOS và chuyển yêu cầu qua FlowKit khi áp dụng. |
| Phạm vi | Có 35 mẫu hiển thị ở 7 hệ máy. Android giữ tên và nút yêu thích dưới ảnh, dùng điều khiển Compose. Hiệu ứng Core Image, CRT, thiết kế Duo/iPad riêng và các tệp do người dùng tự nhập có thể khác. |

## Kiểm tra theo luồng

| Nhóm iOS | Android và bằng chứng | Còn cần kiểm chứng |
|---|---|---|
| Splash, EmulatorLaunch, EmulatorIntro | Splash, 4 bước giới thiệu, lưu máy yêu thích, phân biệt Intro, AfterIntro và ReopenApp. Kiểm tra nhánh lần đầu, mở lại, và sự kiện ResumeApp ở các tab chính khi process trở lại từ nền. | Video, xoay máy và lifecycle trên thiết bị. Việc hiện quảng cáo thực tế phụ thuộc cấu hình SDK. |
| Home, EmulatorHome | Game → Skins → Browser, cập nhật thứ tự hướng dẫn và kích thước thanh tab. | Kiểm chứng với cỡ chữ hệ thống lớn và máy gập. |
| EmulatorHelp, EmulatorTutorial | Hướng dẫn 5 bước và 3 trang cách tìm, tải, nhập game, mở được từ Skins. | Nội dung tệp theo Android, bỏ thao tác iTunes. |
| EmulatorGames, EmulatorImport | Bộ lọc dùng chung, SNES và Genesis dùng tông vàng khi chọn, tìm kiếm rỗng, thông tin game, nhập ROM, ZIP, skin, phát hiện trùng và từ chối tệp không hợp lệ. | Cần thử nhà cung cấp tài liệu thật và tệp lớn. |
| EmulatorSkins | Lưới dọc/ngang, xem toàn màn hình, áp dụng và đổi lại. Đã kiểm tra không đổi skin khi SDK từ chối và chống bấm lặp. | Chưa đo bộ nhớ hay tốc độ cuộn trên máy thật. |
| EmulatorBrowser | Trình duyệt, lịch sử, tải tệp và tạm ngừng ghi lịch sử trong phiên. | Chế độ này vẫn giữ cookie, dữ liệu trang web và tệp tải. Kiểm tra thêm WebView thật. |
| EmulatorPauseMenu, EmulatorFastForward | Mở ROM GBA thử nghiệm, đặt 2× từ Game Info, 3× từ Pause, quay lại cùng phiên, kết thúc, mở tự lưu và chuyển game với tốc độ tối đa. Kiểm tra mã cheat lưu riêng. | Chưa chơi thử từng core trên thiết bị Android. |
| EmulatorSettings, EmulatorControlled | Hồ sơ, avatar, điểm mở gói Premium, điều khiển cảm ứng, tay cầm, độ mờ và rung. | Chưa thử Bluetooth, nhiều người chơi hoặc các bảng tùy chỉnh phím chuyên sâu của iOS. Các màn cũ trong Settings iOS không mặc nhiên là luồng đang dùng. |
| EmulatorIAP | Giữ FlowKit, PaymentKit và AdKit của Matech. IAP01/IAP02 đi qua trình hiển thị có sẵn. Bổ sung điểm gọi cho mở app, quay lại tab chính sau khi app về nền, skin và kết thúc phiên. | Chưa thử giao dịch, khôi phục, quảng cáo thật hay toàn bộ vị trí native/banner. NextLevel chưa có sự kiện đáng tin cậy từ core. |
| Leaderboard | Bục top 3 và hồ sơ hiện tại, ghi rõ dữ liệu minh họa. | Chưa có bảng hạng Firebase thực và trao thưởng. |
| ScreenMirroring | Mở cài đặt truyền màn hình của Android từ Cài đặt hoặc Thông tin game, có hướng dẫn, cảnh báo và xử lý khi máy không hỗ trợ. | Phụ thuộc hệ điều hành và TV. Chưa có bộ chọn thiết bị trong app như ConnectSDK bên iOS. |
| EmuBot | Đối chiếu mã nguồn iOS dùng Apple Foundation Models. | Chưa có mô hình tương ứng được tích hợp trên Android. |

## Cách hiểu kết quả

Bộ test Gradle của dự án kiểm tra logic và tích hợp SDK sandbox. Kịch bản giao diện bổ sung chạy tạm bằng Robolectric API 35 với đồ họa native trên máy phát triển ở 320 × 640, 412 × 892 và 850 × 393 dp. Dùng tệp thử và kết quả cấp quyền mô phỏng cho các thao tác UI. Sự kiện process được mô phỏng bằng lifecycle registry. Ảnh là kết quả render Android, không phải ảnh chụp thiết bị. Vùng video, WebView hoặc màn game native có thể đen trong hình.

Dev Debug dùng sandbox. Prod Release mặc định không kèm SDK kiếm tiền và APK chưa ký phát hành. Không thay đổi JSON Remote Config, SDK, repo iOS, BaseAndroid hoặc các core.

## Kết quả xác minh

| Phép kiểm | Kết quả |
|---|---|
| Compile Dev Debug và 93 kiểm thử thuộc 29 lớp | Đạt, không có bài bị bỏ qua. Bao gồm kiểm thử FlowKit sandbox, nhánh từ chối áp dụng, thứ tự và tỷ lệ thẻ. |
| 5 kịch bản Robolectric bổ sung trong thư mục tạm | Đạt. Gồm lần đầu, luồng chính, điện thoại nhỏ, bố cục ngang và dựng toàn bộ skin. Bộ này không thêm phụ thuộc vào Gradle của dự án. |
| Ảnh skin | Đã dựng 84 trường hợp từ 42 mẫu × 2 hướng. 82 bố cục gốc và 2 trường hợp dùng dự phòng. Bảng ảnh dành cho người xem chỉ liệt kê 35 mẫu hiển thị. |
| Lint Dev Debug | 0 lỗi, 3 cảnh báo. Hai gợi ý nâng OkHttp và MockWebServer. Một cảnh báo WebView về onRenderProcessGone dù WebPage.kt đã ghi đè phương thức. |
| Đóng gói | Dev Debug và Prod Release đều thành công. Kiểm tra ZIP của cả hai APK, đủ 42 manifest skin và libgameemu.so cho arm64-v8a và x86_64. Chữ ký v2 của APK Dev Debug hợp lệ. |
| Ngôn ngữ và mã nguồn | 16 cặp chuỗi mới Anh – Việt khớp tham số. Đã kiểm tra khoảng trắng bằng git diff --check. |

Trên máy phát triển, mở `artifacts/ios-parity/index.html` để xem ảnh trước và sau, ảnh toàn màn hình, 35 mẫu ở hai hướng, màn hình nhỏ và ngang, hướng dẫn, cài đặt và phiên GBA. Tệp `skin-sources.csv` trong cùng thư mục liệt kê 82 bố cục theo gói gốc. Thư mục artifacts nằm ngoài Git theo cấu hình dự án.

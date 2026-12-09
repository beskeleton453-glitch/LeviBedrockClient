# LeviBedrock Client v3.0 (AIDE Pro)

Launcher + ClickGUI + `defineModule` Script Manager cho Minecraft Bedrock **1.26.52 - 1.26.62**, kết hợp thiết kế từ **LeviLauncher**, **Prime Client**, **Lunar Proxy** và **W Client**, biên dịch trực tiếp trên **AIDE Pro** (Java 7 + thuần Android SDK).

## Nâng cấp ở v3.0
- **Sửa triệt để lỗi HTTP 403 khi Login Microsoft/Xbox Live**: Chuyển sang luồng **Device Code Flow** (`client_id=00000000441cc96b`, `scope=service::user.auth.xboxlive.com::MBI_SSL`) + `RpsTicket: "t=" + access_token` để lấy đúng `Gamertag (gtg)` & `XUID (xid)` thật, hỗ trợ lưu & chuyển nhiều tài khoản.
- **Giao diện Launcher có Bottom Navigation 5 tab**: `Home`, `Modules`, `Scripts`, `Servers`, `Settings`.
- **ClickGUI Pop-up 2 cột**: Cột trái chọn danh mục (`Combat`, `Movement`, `Visual`, `Player`, `World`, `Scripts`, `Server`, `Mạng`), cột phải bật/tắt & chỉnh thông số module (`Mode`, `Range`).
- **23+ Modules tích hợp sẵn** + **HUD nổi** (hiển thị Ping, FPS, số module đang bật).

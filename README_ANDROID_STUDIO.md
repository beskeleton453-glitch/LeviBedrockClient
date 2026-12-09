# LeviBedrockClient — Phiên bản Android Studio (Gradle 8.9 + AGP 8.6.1 + Java 17)

## Thư viện đã tích hợp trong `app/build.gradle`
- `org.cloudburstmc.protocol:bedrock-connection:3.0.0.Beta14-SNAPSHOT` (CloudburstMC Protocol)
- `org.cloudburstmc.netty:netty-transport-nethernet:2.0.0.CR6-SNAPSHOT` (NetherNet WebRTC transport)
- `org.mozilla:rhino:1.7.15.1` (Mozilla Rhino JavaScript Engine thực thi `defineModule(...)` & `Prime.getPlayer()`)

## Cách mở và build trên Android Studio
1. Giải nén file ZIP và mở thư mục `LeviBedrockClient_AndroidStudio` bằng **Android Studio** (**File -> Open**).
2. Đảm bảo có kết nối Internet để Gradle tải thư viện từ `repo.opencollab.dev` và `Maven Central` (chỉ cần tải 1 lần).
3. Chọn **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** hoặc nhấn **Run** trực tiếp lên điện thoại qua USB/Wi-Fi Debugging.

## Lưu ý về Native WebRTC (`libdatachannel`) trên Android ARM64
- `netty-transport-nethernet` trên Android cần thư viện native C++ `libdatachannel.so` cho kiến trúc `arm64-v8a` (thư viện `dev.opencollab:libdatachannel-java-arch-detect` trên Maven chủ yếu đóng gói cho Windows/Linux/macOS desktop).
- Nếu bạn tự biên dịch hoặc có sẵn `libdatachannel.so` cho Android `arm64-v8a`, đặt vào `app/src/main/jniLibs/arm64-v8a/libdatachannel.so` để kích hoạt đầy đủ WebRTC/DTLS trực tiếp trên điện thoại.

# Kitty Pet (PYINCC-AIPET), Version 1, Android

Pet mèo 3D sống trong điện thoại. Đây là bản 1: chỉ có Home.

## Bản 1 có gì

- Home: phòng 3D của Pet, chạm, vuốt, nói chuyện bằng Mic hoặc chữ, Pet trả lời trên máy (offline trước).
- Pet ngoài Home: Pet đi lại, đứng, ngồi trên màn hình điện thoại; 10 phút không chạm thì ngủ, ngủ 5 phút thì về Home.
- Trang trí: đổi phòng (có phòng Tết), đồ trang trí, bộ lông. Miễn phí.
- Cài đặt: Mic, giọng Pet, ngôn ngữ (Việt, Anh, Trung), giờ ngủ 23 giờ đến 6 giờ, xoá điều Pet đã học.
- Hỏi Gemini qua Firebase khi Pet trên máy không trả lời được (cần cấu hình Firebase của bạn).

## Build APK

GitHub Actions: mở tab Actions, chọn "Kitty Pet - Android APK build", bấm Run workflow. APK nằm ở Releases.
Trên máy: JDK 17 và Android SDK, chạy `./gradlew assembleDebug`.

Secret tuỳ chọn của repo: `GOOGLE_SERVICES_JSON` (nội dung `google-services.json`, bật Gemini qua Firebase),
`DEBUG_KEYSTORE_BASE64` (khoá ký cố định để cài đè bản cũ). Không có thì app chạy offline, ký bằng khoá tạm.
Không đặt key nào trong mã: Firebase giữ key Gemini, App Check chặn app lạ.

## Bản quyền

- Mã nguồn: bản quyền thuộc chủ dự án PYINCC. Repo công khai để xem và build; chưa cấp phép dùng lại mã.
- Mesh 3D, hoạt ảnh và ảnh Pet trong `app/src/main/assets/pets/`: dùng miễn phí theo CC BY 4.0, phải ghi tên
  người làm: **PyinccStore**. Xem `ASSETS-LICENSE.md`.
- Thư viện bên thứ ba giữ giấy phép riêng (ví dụ `app/src/main/assets/webpet/vendor/LICENSE-model-viewer.txt`).

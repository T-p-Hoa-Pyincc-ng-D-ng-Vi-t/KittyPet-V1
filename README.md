# Kitty Pet (PYINCC-AIPET), Version 1, iPhone

Pet mèo 3D sống trong điện thoại. Đây là bản 1: chỉ có Home.

## Bản 1 có gì

- Home: phòng 3D của Pet, chạm, vuốt, nói chuyện bằng Mic hoặc chữ, Pet trả lời trên máy (offline trước).
- Pet ngoài Home: Pet đi lại, đứng, ngồi trên màn hình điện thoại; 10 phút không chạm thì ngủ, ngủ 5 phút thì về Home.
- Trang trí: đổi phòng (có phòng Tết), đồ trang trí, bộ lông. Miễn phí.
- Cài đặt: Mic, giọng Pet, ngôn ngữ (Việt, Anh, Trung), giờ ngủ 23 giờ đến 6 giờ, xoá điều Pet đã học.
- Hỏi Gemini qua Firebase khi Pet trên máy không trả lời được (cần cấu hình Firebase của bạn).

## Build cho iPhone

GitHub Actions: chọn "Build iOS simulator (thử)", bấm Run workflow (máy macOS của GitHub). Kết quả: bản cài
`.ipa` chưa ký trong Artifacts, cài bằng công cụ ký của bạn. Trên máy Mac: `brew install xcodegen`, vào `ios/`,
chạy `xcodegen generate` rồi mở `KittyPet.xcodeproj`.

Secret tuỳ chọn: `GOOGLE_SERVICE_INFO_PLIST` (nội dung `GoogleService-Info.plist`, bật Gemini qua Firebase).
Không có thì app chạy offline. Không đặt key nào trong mã.

## Bản quyền

- Mã nguồn: bản quyền thuộc chủ dự án PYINCC. Repo công khai để xem và build; chưa cấp phép dùng lại mã.
- Mesh 3D, hoạt ảnh và ảnh Pet trong `app/src/main/assets/pets/`: dùng miễn phí theo CC BY 4.0, phải ghi tên
  người làm: **PyinccStore**. Xem `ASSETS-LICENSE.md`.
- Thư viện bên thứ ba giữ giấy phép riêng (ví dụ `app/src/main/assets/webpet/vendor/LICENSE-model-viewer.txt`).

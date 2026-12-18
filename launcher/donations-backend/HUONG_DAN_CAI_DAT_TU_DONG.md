# Hướng dẫn bật tự động cập nhật Bảng "Lời cám ơn" (Miễn phí 100%)

Launcher Android đã tích hợp sẵn mã QR **MoMo · VietQR (`NGUYEN DUC DAT`)** và bảng **Lời cám ơn** tự đọc dữ liệu JSON từ kho GitHub `launcher/donations.json`.

Chỉ mất **3–5 phút** cài đặt 1 lần duy nhất để bảng **Lời cám ơn** tự động nhận **Tên người gửi, Số tiền, Thời gian** mỗi khi có người donate vào MoMo (tuyệt đối không lộ mật khẩu/OTP MoMo, ẩn hoàn toàn lời nhắn chuyển khoản để chống spam).

---

## Bước 1 · Tạo Google Sheet & dán mã Apps Script (2 phút)

1. Mở [Google Sheets](https://sheets.new) bằng tài khoản Gmail nhận thông báo MoMo của bạn, đặt tên file là **`Azur Promilia - Bang Loi Cam On`**.
2. Trên thanh menu chọn **Tiện ích mở rộng (Extensions) → Apps Script**.
3. Xoá hết mã mẫu trong `Code.gs`, dán toàn bộ nội dung tệp **`Code.gs`** trong thư mục này vào và bấm **Lưu (Ctrl+S)**.
4. Ở thanh công cụ phía trên, chọn hàm **`setupAndInstallTrigger`** rồi bấm **Chạy (Run)**.
5. Cấp quyền cho script (nếu Google hiện màn hình cảnh báo *"Ứng dụng chưa được xác minh"* → bấm **Nâng cao (Advanced)** → **Đi tới ... (không an toàn)** → **Cho phép**).
6. Mở **Nhật ký thực thi (Execution Log)** bên dưới để lưu lại mã **`WEBHOOK_SECRET`** (dùng ở Bước 4 nếu muốn nhảy thông báo tức thì 2 giây từ điện thoại).

> Sau bước này, Google Apps Script đã **tự động quét email biên lai nhận tiền MoMo (`no-reply@momo.vn`) trong Gmail mỗi 1 phút** và tự ghi vào trang tính **`Donations`**!

---

## Bước 2 · Xuất bản Web App URL (1 phút)

1. Trong Apps Script, bấm **Triển khai (Deploy) → Tùy chọn triển khai mới (New deployment)**.
2. Biểu tượng bánh răng chọn **Ứng dụng web (Web app)**:
   - **Thực thi dưới dạng (Execute as):** `Tôi (Me)`
   - **Ai có quyền truy cập (Who has access):** `Bất kỳ ai (Anyone)` *(chỉ trả về JSON công khai Tên + Số tiền + Thời gian, không lộ thông tin cá nhân)*
3. Bấm **Triển khai (Deploy)** và sao chép **URL ứng dụng web** có dạng:
   `https://script.google.com/macros/s/AKfycb.../exec`
4. Mở thử URL đó trên trình duyệt — nếu thấy JSON `{ "schema": 1, "donations": [...] }` là thành công 100%!

---

## Bước 3 · Kết nối vào Launcher Android (không cần build lại APK!)

Mở tệp **`launcher/donations.json`** trên kho GitHub `Airbone2107/AzurPromiliaVietnameseTranslation` (nhánh `main`) và dán URL Web App vào trường `"endpoint"`:

```json
{
  "schema": 1,
  "endpoint": "https://script.google.com/macros/s/AKfycb.../exec",
  "updated_at": "2026-12-18T10:30:00+07:00",
  "currency": "VND",
  "total_count": 0,
  "total_amount": 0,
  "donations": []
}
```

Ngay sau khi lưu file `launcher/donations.json`, **tất cả điện thoại đang dùng Launcher Android sẽ tự động tải dữ liệu thời gian thực** từ Google Apps Script của bạn mà **không cần cập nhật lại APK**!

*(Mẹo thử nhanh trước khi đẩy lên GitHub: bạn có thể dán tạm URL Apps Script vào mục **Cài đặt → Cài đặt nguồn tải (nâng cao) → Link bảng Lời cám ơn** ngay trong app để test trực tiếp.)*

---

## Bước 4 (Khuyên dùng) · Đẩy thông báo MoMo tức thì trong 2 giây qua MacroDroid

Vì MoMo đôi khi chỉ gửi thông báo đẩy trên điện thoại (không gửi email cho mọi giao dịch VietQR nhỏ), bạn nên cài thêm **MacroDroid** (miễn phí trên Play Store) trên chiếc điện thoại cài MoMo của bạn:

1. Mở **MacroDroid → Thêm Macro mới**:
   - **Trình kích hoạt (Trigger):** `Sự kiện thiết bị → Thông báo → Đã nhận thông báo`
     - Chọn ứng dụng: **MoMo** (`com.mservice.momotransfer`)
     - Nội dung chứa: *(để trống — script phía Google tự lọc đúng thông báo nhận tiền và bỏ qua mọi thông báo chi tiền/OTP/quảng cáo)*
   - **Hành động (Action):** `Ứng dụng web / Mạng → Yêu cầu HTTP (HTTP Request)`
     - **Phương thức:** `POST`
     - **URL:** dán URL Web App Apps Script ở Bước 2
     - **Content-Type:** `application/json`
     - **Nội dung (Content Body):**
       ```json
       {
         "secret": "DAN_MA_WEBHOOK_SECRET_O_BUOC_1",
         "title": "{not_title}",
         "text": "{notification}"
       }
       ```
2. Lưu Macro và bật quyền **Truy cập thông báo (Notification Access)** cho MacroDroid.

Xong! Từ giờ, cứ có ai quét mã QR MoMo ủng hộ:
- **2–3 giây sau**, MacroDroid gửi thông báo sang Apps Script → tự bóc tách **Tên người gửi · Số tiền · Thời gian**, tự che SĐT, bỏ hoàn toàn lời nhắn chuyển khoản → bảng **Lời cám ơn** trong Launcher tự cập nhật ngay lập tức!
- Nếu muốn **ẩn 1 dòng bất kỳ**, bạn chỉ cần mở Google Sheet và **bỏ dấu tick ở cột `H (visible)`** — dòng đó biến mất sau tối đa 15 giây!
- Nếu muốn **ghi nhận thủ công** (ví dụ ai đó chuyển khoản ngoài MoMo), chỉ cần nhập thẳng `name`, `amount`, `time` vào hàng mới trong Google Sheet và tick cột `visible`.

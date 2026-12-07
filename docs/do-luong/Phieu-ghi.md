# Phiếu ghi hiện trường — buổi đo hai laptop

> ## ⚠️ Phiếu này là PHƯƠNG ÁN DỰ PHÒNG
>
> Cách làm chính thức là **chạy [thu-thap.ps1](thu-thap.ps1)**, script tự lấy hết thông tin trong phiếu này. Chỉ dùng phiếu khi script không chạy được trên máy nào đó.
>
> Xem [Huong-dan-do.md § Phần D](Huong-dan-do.md#phần-d--cuối-buổi-một-lệnh-duy-nhất).

**Dành cho:** Huy và Khôi điền trong lúc đo *(chỉ khi không dùng được script)*. Mở trên điện thoại hoặc in ra.

> **Chỉ ghi những gì log không biết.** Mọi mốc thời gian, tốc độ, tỉ lệ đều do app tự ghi — không cần bấm đồng hồ, không cần đếm tin.

---

## Phần 1 — Ghi **một lần** cho cả buổi

| Thông tin | Giá trị |
|---|---|
| Ngày đo | |
| Commit **máy Huy** *(`git rev-parse --short HEAD`)* | |
| Commit **máy Khôi** | |
| Hai commit có trùng nhau? | ☐ Trùng  ☐ KHÔNG trùng → **dừng, đồng bộ lại** |
| Cách chạy app — máy Huy | ☐ Mã nguồn (`javafx:run`)  ☐ Bản cài MSI |
| Cách chạy app — máy Khôi | ☐ Mã nguồn  ☐ Bản cài MSI |
| Dòng đầu log có `debug=true`? Huy | ☐ Có  ☐ Không → **dừng, sửa** |
| Dòng đầu log có `debug=true`? Khôi | ☐ Có  ☐ Không → **dừng, sửa** |
| Đã tạo xong 3 file thử đúng kích thước? | ☐ Huy  ☐ Khôi |
| Đã làm bước "kết nối thử bỏ đi"? | ☐ Rồi |

---

## Phần 2 — Ghi cho **từng lần đo**

Copy khối dưới đây cho mỗi lần. Cần **9 khối** (TH1×3, TH2×3, TH3×3).

---

### Lần đo số: ____    Hoàn cảnh: ☐ TH1 cùng wifi  ☐ TH2 khác mạng  ☐ TH3 một máy 4G

| Ô | Giá trị |
|---|---|
| **Tên phòng** *(mã của lần đo, không dùng lại)* | `do-TH__-__` |
| Giờ bắt đầu *(xấp xỉ, chỉ để tìm đoạn log)* | |
| **Vai trò**: ai tạo phòng | ☐ Huy  ☐ Khôi |

**Mạng**

| | Máy Huy | Máy Khôi |
|---|---|---|
| Loại mạng *(wifi nhà / wifi trường / 4G…)* | | |
| IP nội bộ | | |
| IP public | | |
| Có ứng dụng nào chiếm mạng? | ☐ Không  ☐ Có: ______ | ☐ Không  ☐ Có: ______ |

**RTT**

| Ô | Giá trị |
|---|---|
| Cách đo | ☐ Ping trực tiếp IP nội bộ  ☐ Ping IP public  ☐ **Xấp xỉ** = ping TURN hai máy rồi cộng |
| RTT trung bình | ______ ms |
| Ping có mất gói? | ☐ 0%  ☐ ______% |

**Kết nối**

| Ô | Giá trị |
|---|---|
| Hai bên thấy nhau và app báo **đã xác thực**? | ☐ Được  ☐ KHÔNG được |
| Nếu không được: hiện tượng trên màn hình | |

**Nhắn tin** *(Khôi quan sát bên nhận)*

| Ô | Giá trị |
|---|---|
| Có tin nào hiện **hai lần** trên màn hình? | ☐ Không  ☐ Có: ______ tin, số thứ tự: ______ |
| Có tin nào **sai thứ tự** rõ rệt? | ☐ Không  ☐ Có: ______ |
| Có tin nào bị báo **chưa tới nơi / dấu đỏ**? | ☐ Không  ☐ Có: số thứ tự ______ |

**Truyền file** — chỉ ghi khi có **lỗi**; thành công thì log đã đủ

| Chiều | nho (0,05 MB) | vua (1 MB) | lon (10 MB) |
|---|---|---|---|
| Huy → Khôi | ☐ OK ☐ Lỗi: ____ | ☐ OK ☐ Lỗi: ____ | ☐ OK ☐ Lỗi: ____ |
| Khôi → Huy | ☐ OK ☐ Lỗi: ____ | ☐ OK ☐ Lỗi: ____ | ☐ OK ☐ Lỗi: ____ |

> Có ô "Lỗi" nào thì **chụp màn hình** — file truyền lỗi **không để lại dấu trong log**, chỉ hiện trên giao diện. Không có ảnh thì không chứng minh được.

**Sự cố / ghi chú khác**

```
(mất kết nối giữa lúc đo, app treo, banner "đang kết nối lại",
cảnh báo đỏ, phải khởi động lại app, mạng rớt, v.v.)
```

---

## Phần 3 — Kiểm tra trước khi gửi cho Huy

| ☐ | Thứ cần gửi |
|---|---|
| ☐ | `log-huy-<ngày>.zip` |
| ☐ | `log-khoi-<ngày>.zip` |
| ☐ | Kết quả ping *(ảnh hoặc text)* |
| ☐ | Hai mã commit |
| ☐ | Phiếu này đã điền |
| ☐ | Ảnh chụp mọi lỗi giao diện |
| ☐ | **Đã kiểm:** không bật `CHAT_P2P_LOG_SECRETS` / `-Dchat.logSecrets` trong buổi đo |

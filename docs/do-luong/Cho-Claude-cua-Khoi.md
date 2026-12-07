# Gửi Claude của Khôi

*(Khôi = vai A trong đồ án — phần mạng. Máy 2 trong buổi đo.)*

**Cách dùng:** Khôi mở Claude Code trong thư mục dự án trên máy mình, rồi **dán nguyên khối dưới đây** làm tin nhắn đầu tiên.

**Trước đó Khôi cần lấy code về:**

```
git fetch origin
git checkout docs-ke-hoach-do-luong
git pull
```

---

```
Mình là Khôi, làm đồ án tốt nghiệp "Ứng dụng chat P2P mã hoá đầu cuối trên Java"
cùng bạn mình là Huy. Hôm nay hai đứa đo số liệu đánh giá thực tế: Huy một laptop,
mình một laptop, hai mạng khác nhau.

Việc của bạn: giúp mình chuẩn bị và kiểm tra trên MÁY NÀY, theo đúng hướng dẫn có
sẵn trong repo. Hãy đọc trước hai file này rồi làm theo:

  docs/do-luong/Huong-dan-do.md     <- hướng dẫn từng bước
  docs/do-luong/thu-thap.ps1        <- script thu thập cuối buổi

Trong hướng dẫn, mình là "Khôi" / máy 2. Cụ thể bạn giúp mình:

1. Phần A — chuẩn bị:
   - Kiểm tra repo đang ở commit nào (git rev-parse --short HEAD) và báo mình,
     để mình đọc cho Huy xem có trùng không. Nếu không trùng thì git pull.
   - Build: mvn -q -DskipTests install
   - Bộ 3 file thử: Huy copy sang cho mình (USB hoặc Zalo). KHÔNG tự tạo file
     khác - hai máy phải dùng đúng cùng một bộ, nếu không thì tốc độ truyền
     file của hai chiều không so sánh được. Bạn kiểm giúp kích thước từng byte
     có trùng con số Huy báo không.

2. Phần B — mở app đúng cách, đây là bước quan trọng nhất. Làm lại Phần B
   mỗi khi bắt đầu một TRƯỜNG HỢP mới (TH1 cùng wifi / TH2 khác mạng /
   TH3 mình dùng 4G), không phải mỗi lần đo:
   - Dọn log cũ theo lệnh ở B1.
   - Mở app với biến môi trường, trong CÙNG một cửa sổ PowerShell:
        $env:JAVA_TOOL_OPTIONS = "-Dchat.debug=true"
        mvn -pl client-javafx -am javafx:run
   - Kiểm tra dòng đầu của ~/.chat-p2p-java/logs/client-0.log phải có debug=true.
     Nếu là debug=false thì DỪNG, sửa lại rồi mở app lại. Thiếu cờ này là mất
     2 trong 10 đại lượng, cả buổi đo phải làm lại.

3. Phần C — lúc đo: mình tự dùng app (vào phòng, nhắn qua lại với Huy khoảng
   4-5 phút - mỗi người ít nhất 50 tin, gõ gì cũng được, không cần đánh số,
   nhịp đều ~1 giây một tin, đừng dán hàng loạt; rồi nhận 3 file và gửi lại
   đúng 3 file đó). Mỗi trường hợp làm 3 lần liền nhau, KHÔNG đóng app,
   KHÔNG dọn log giữa các lần. Bạn không cần làm gì, chỉ nhắc mình nếu bỏ sót.

4. Phần D — cuối MỖI TRƯỜNG HỢP, chạy đúng một lệnh (chạy TRƯỚC khi mình
   đổi mạng, vì script đo RTT bằng ping):
        powershell -ExecutionPolicy Bypass -File docs\do-luong\thu-thap.ps1 -Ten khoi -TH TH1
   Đổi TH1 thành TH2 / TH3 tuỳ trường hợp vừa đo.
   Script in ra danh sách các lần đo tìm thấy trong log - kiểm giúp mình có
   đủ 3 phòng do-TH*-01/02/03 không. Thiếu thì bảo mình đo lại ngay.
   Rồi báo mình đường dẫn file zip để mình gửi cho Huy.

Ba trường hợp mạng sẽ đo, và việc của riêng mình trong từng cái:

- TH1 — hai máy cùng một wifi. Mình ngồi cùng chỗ với Huy, nối cùng wifi.
  Bạn kiểm giúp IP nội bộ của mình có cùng dải với máy Huy không (192.168.1.x).
- TH2 — mỗi người ở nhà mình, wifi riêng. Không phải làm gì thêm.
- TH3 — MÌNH là người dùng 4G. Việc của mình:
    1. bật điểm truy cập di động trên điện thoại
    2. ngắt wifi laptop, nối laptop vào wifi của điện thoại
    3. kiểm IP nội bộ đã đổi sang dải của điện thoại (thường 192.168.43.x)
    4. làm lại Phần B vì đã đổi mạng
  TH3 tốn khoảng 70 MB data cho 3 lần đo - bạn nhắc mình kiểm gói data trước.

Mỗi trường hợp: Phần B một lần, rồi 3 lần đo, rồi Phần D một lần.
Xong mỗi trường hợp mình gửi Huy 1 file zip, rồi mới chuyển sang trường hợp sau.

Mấy giới hạn bắt buộc, xin bạn tuân thủ:

- TUYỆT ĐỐI KHÔNG bật CHAT_P2P_LOG_SECRETS hay -Dchat.logSecrets. Bật là log sẽ
  chứa nội dung tin nhắn, mật khẩu, token thật — mà file log này sẽ gửi qua mạng.
- KHÔNG tự chạy test hay mở hai cửa sổ app trên máy này để tạo số liệu. Số liệu
  đánh giá chỉ được sinh ra từ hai laptop thật do hai người dùng. Bạn chỉ giúp
  chuẩn bị và kiểm tra, không tạo số đo.
- KHÔNG tự tính hay suy ra các đại lượng đánh giá. Phần đọc log và tính số liệu
  do Claude bên máy Huy làm, để cả hai chiều được tính theo cùng một cách.
- KHÔNG commit hay push gì nếu mình chưa đồng ý.
- Nếu app báo lỗi truyền file, nhắc mình chụp màn hình ngay — lỗi đó không được
  ghi vào log, ảnh là bằng chứng duy nhất.

Bắt đầu bằng việc đọc hai file trên và báo mình commit hiện tại.
```

---

## Toàn bộ lệnh cho máy Khôi

Phần này để **Khôi tự chạy**, không cần qua Claude. Giống hệt lệnh của máy Huy, chỉ khác `-Ten khoi`. Mọi lệnh dùng `$env:USERPROFILE` nên tự đúng với tên người dùng Windows của Khôi.

### Một lần, trước buổi đo

```powershell
# 1. Lay code - cung branch voi Huy la tu dong cung commit
git fetch origin
git checkout docs-ke-hoach-do-luong
git pull
git rev-parse --short HEAD        # doc chuoi nay cho Huy doi chieu

# 2. Build
mvn -q -DskipTests install

# 3. Kiem bo 3 file thu Huy copy sang (KHONG tu tao)
Get-ChildItem "$env:USERPROFILE\Desktop\file-thu" | Select-Object Name, Length
#    3 con so Length phai trung con so Huy bao

# 4. Chay thu script thu thap (chua co log nen no se bao thieu - binh thuong)
powershell -ExecutionPolicy Bypass -File docs\do-luong\thu-thap.ps1 -Ten khoi -TH thu
```

### Đầu **mỗi trường hợp** (TH1 / TH2 / TH3)

```powershell
# 0. Kiem IP noi bo, doc cho Huy de xac nhan dung hoan canh mang
ipconfig | Select-String "IPv4"
#    TH1: phai CUNG dai voi may Huy (vd ca hai 192.168.1.x)
#    TH2: khac dai la dung
#    TH3: phai la dai cua dien thoai, thuong 192.168.43.x

# 1. Dong app, don log cu (chuyen vao thu muc con, khong xoa)
$d = "$env:USERPROFILE\.chat-p2p-java\logs"
$cu = "$d\truoc-$(Get-Date -f yyyyMMdd-HHmm)"
New-Item -ItemType Directory -Force $cu | Out-Null
Move-Item "$d\*.log" $cu -Force

# 2. Mo app VOI co debug - phai dat bien trong CUNG cua so nay
$env:JAVA_TOOL_OPTIONS = "-Dchat.debug=true"
mvn -pl client-javafx -am javafx:run
```

```powershell
# 3. MO CUA SO POWERSHELL THU HAI roi kiem - dong dau phai co debug=true
Get-Content "$env:USERPROFILE\.chat-p2p-java\logs\client-0.log" -TotalCount 3
```

Thấy `debug=false` thì **đóng app, làm lại bước 2**. Thiếu cờ này là mất 2 trong 10 đại lượng và phải đo lại cả trường hợp.

### Cuối **mỗi trường hợp** — chạy trước khi đổi mạng

```powershell
powershell -ExecutionPolicy Bypass -File docs\do-luong\thu-thap.ps1 -Ten khoi -TH TH1
```

Đổi `TH1` thành `TH2` / `TH3` tuỳ trường hợp vừa đo. Rồi gửi Huy file zip script in ra.

### Riêng TH3 — Khôi là người dùng 4G

1. Bật điểm truy cập di động trên điện thoại
2. Ngắt wifi laptop, nối laptop vào wifi của điện thoại
3. Chạy lại **cả phần "Đầu mỗi trường hợp"** ở trên — bước 0 sẽ xác nhận IP đã đổi sang dải của điện thoại

Ba lần đo TH3 tốn khoảng **70 MB data**, kiểm gói trước.

---

## Ghi chú cho Huy

- Khối trên cố ý **không** nhắc tới đường dẫn `ĐATN` — đó là vấn đề riêng của máy bạn. Lệnh của Khôi dùng `$env:USERPROFILE` và đường dẫn tương đối nên tự đúng với máy bạn ấy.
- Phần "Toàn bộ lệnh cho máy Khôi" là bản đầy đủ, **bằng đúng số lệnh bạn có** — để Khôi chạy được dù Claude bên đó không đọc đúng file hướng dẫn.
- **Bạn phải copy 3 file thử sang cho Khôi.** Khối trên đã sửa thành "không tự tạo" — vì bộ file của bạn giờ cắt từ file CSV nên Khôi không thể sinh lại được. Nhớ báo cả 3 con số `Length` để bên đó kiểm chéo.
- Chỗ dễ sai nhất ở máy Khôi là **cờ `debug=true`**, nên khối trên nhấn mạnh và yêu cầu kiểm tra bằng chứng cứ (đọc dòng đầu log), không chỉ "chạy lệnh này".
- Khối trên nói rõ Claude bên Khôi **không** tính số liệu — để tránh hai bên tính theo hai cách khác nhau rồi số không khớp. Việc tính gom về một chỗ.

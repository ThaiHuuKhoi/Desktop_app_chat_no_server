# Hướng dẫn đo thực tế trên hai laptop — từng bước

**Dành cho:** Huy (máy 1) và Khôi (máy 2) thực hiện. Mỗi người mở file này trên máy mình.
**Mục tiêu:** sinh ra log chứa đủ **10 đại lượng** ở mục B0 của [Ke-hoach-danh-gia-thuc-te.md](../Ke-hoach-danh-gia-thuc-te.md).
**Nguyên tắc:** hai bạn chỉ *dùng app* và *gửi log*. Không ai phải bấm đồng hồ hay ghi thời gian — app đã ghi sẵn đến millisecond.

**Không phải điền phiếu.** Cuối mỗi buổi, mỗi máy chạy **một lệnh** ([thu-thap.ps1](thu-thap.ps1)) — script tự thu mọi thông tin mà log không có, rồi nén thành một file zip. Gửi đúng file zip đó.

Phiếu [Phieu-ghi.md](Phieu-ghi.md) chỉ còn là **phương án dự phòng** nếu script không chạy được, và một ô duy nhất vẫn nên ghi tay — xem [Phần D](#phần-d--cuối-buổi-một-lệnh-duy-nhất).

---

## Phần A — Chuẩn bị một lần *(làm trước buổi đo, mỗi máy tự làm, ~20 phút)*

### A1. Hai máy cùng một phiên bản code

Mỗi máy mở PowerShell tại thư mục dự án:

```powershell
git checkout main
git pull
git rev-parse --short HEAD
```

Đọc chuỗi 7 ký tự cuối cho nhau. **Hai máy phải trùng.** Không trùng thì máy nào cũ hơn `git pull` lại.

Ghi chuỗi đó vào phiếu (ô *Commit*).

> **Riêng máy Huy:** dự án nằm ở hai nơi. Phải chạy app từ bản đường dẫn **không có chữ Đ**:
> `C:\Users\huy\IdeaProjects\Desktop_app_chat_no_server`
> Bản `C:\Users\huy\ĐATN\...` build được nhưng **không chạy được app** (JVM con không đọc được chữ `Đ` trong đường dẫn). Nhớ `git pull` ở bản IdeaProjects.

### A2. Build và chạy thử app **có cờ debug**

```powershell
mvn -q -DskipTests install
```

Rồi mở app. **Bắt buộc đặt biến môi trường trước khi mở**, nếu không sẽ mất 2 trong 10 đại lượng:

```powershell
$env:JAVA_TOOL_OPTIONS = "-Dchat.debug=true"
mvn -pl client-javafx -am javafx:run
```

Nếu dùng bản đã cài (MSI) thì vẫn đặt biến trong PowerShell, rồi chạy file exe **trong đúng cửa sổ đó**:

```powershell
$env:JAVA_TOOL_OPTIONS = "-Dchat.debug=true"
& "$env:LOCALAPPDATA\ChatP2P\ChatP2P.exe"
```

**Kiểm tra ngay** — mở file log và xem dòng đầu:

```powershell
Get-Content "$env:USERPROFILE\.chat-p2p-java\logs\client-0.log" -TotalCount 5
```

Phải thấy `debug=true`:

```
2026-12-07 20:11:03.512 INFO   [ChatApplication] Khoi dong Chat P2P (Java 24, theme=..., debug=true)
```

Nếu thấy `debug=false` thì **dừng lại, sửa cho đúng**. Đo xong mới phát hiện thì phải đo lại toàn bộ.

**Những cách KHÔNG hoạt động** (đừng dùng):
- `mvn javafx:run -Dchat.debug=true` — cờ vào JVM của Maven, không vào app
- `setx JAVA_TOOL_OPTIONS ...` — dính vĩnh viễn vào máy, ảnh hưởng mọi chương trình Java khác
- Đặt biến ở cửa sổ này rồi mở app ở cửa sổ khác — biến không truyền sang

### A3. Tạo bộ 3 file thử

**Mỗi máy tự tạo** bằng đúng lệnh này. Nội dung khác nhau không sao, **kích thước phải giống nhau từng byte** — đó mới là điều kiện để so sánh tốc độ.

```powershell
$dir = "$env:USERPROFILE\Desktop\file-thu"
New-Item -ItemType Directory -Force $dir | Out-Null
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
foreach ($x in @(@("test-nho.bin",52428), @("test-vua.bin",1048576), @("test-lon.bin",10485760))) {
    $b = New-Object byte[] $x[1]
    $rng.GetBytes($b)
    [IO.File]::WriteAllBytes("$dir\$($x[0])", $b)
}
Get-ChildItem $dir | Select-Object Name, Length
```

Kết quả phải đúng:

| File | Kích thước |
|---|---|
| `test-nho.bin` | 52 428 byte *(0,05 MB)* |
| `test-vua.bin` | 1 048 576 byte *(1 MB)* |
| `test-lon.bin` | 10 485 760 byte *(10 MB)* |

Dùng **dữ liệu ngẫu nhiên** để file không nén được → tốc độ đo được là tốc độ thật.

> Dùng **đúng 3 file này** cho mọi lần đo, mọi mạng. Đổi cỡ file giữa các lần là lỗi khiến bảng số liệu cũ bị phê "không so sánh được".

### A4. Chạy thử script thu thập — **không cần đo RTT bằng tay**

App không ghi RTT, nhưng script tự lo: nó **đọc log để tìm địa chỉ IP của máy bên kia** (dòng `ICE remote candidate added`) rồi tự ping 10 gói, kèm cả server TURN.

Chạy thử một lần cho chắc:

```powershell
powershell -ExecutionPolicy Bypass -File docs\do-luong\thu-thap.ps1 -Ten huy
```

*(máy Khôi đổi `-Ten huy` thành `-Ten khoi`)*

Lần đầu chạy khi chưa có log thì script sẽ báo "khong tim thay dia chi nao trong log" — đúng như vậy, không sao. Mục đích chạy thử chỉ là xem script không báo lỗi và có tạo được file zip trên Desktop.

### A5. Kênh thoại

Gọi Zalo/Messenger và **giữ suốt buổi đo** — cần để điều phối từng bước. Gọi bằng **điện thoại**, không gọi bằng laptop, để không chiếm băng thông máy đang đo.

---

## Phần B — Trước **mỗi lần** đo *(~5 phút, cả hai máy làm song song)*

### B1. Đóng app và dọn log cũ

Nếu không dọn, log sẽ lẫn các lần chạy trước và mình không tách được số liệu.

```powershell
$d = "$env:USERPROFILE\.chat-p2p-java\logs"
$cu = "$d\truoc-$(Get-Date -f yyyyMMdd-HHmm)"
New-Item -ItemType Directory -Force $cu | Out-Null
Move-Item "$d\*.log" $cu -Force
```

Lệnh này **chuyển** log cũ vào thư mục con chứ không xoá — an toàn, lỡ cần vẫn còn.

### B2. Tắt mọi thứ chiếm mạng

YouTube, game, tải file, OneDrive, VPN, cập nhật Windows. Mở Task Manager → tab **Performance → Wi-Fi** xem đường biểu đồ có gần 0 chưa.

Có gì không tắt được thì **ghi vào phiếu** — ô đó sẽ bị loại khỏi so sánh chứ không được im lặng bỏ qua.

### B3. Mở app với cờ debug

Làm lại đúng lệnh ở **A2**, rồi kiểm tra lại dòng `debug=true`. Kiểm tra mỗi lần, không tin vào lần trước.

### B4. Chờ 1 phút, rồi **kết nối thử một lần bỏ đi**

Lần kết nối đầu tiên sau khi mở app gánh thêm ~9 giây khởi động thư viện ICE. Nếu để lẫn, một lần đó làm lệch toàn bộ kết luận về thời gian kết nối.

1. Mở app, đăng nhập, **chờ ≥ 1 phút**
2. Huy tạo một phòng tên `bo-di`, Khôi vào, thấy nhau rồi cả hai rời phòng
3. **Không ghi gì** về lần này — nó chỉ để làm nóng

Xong bước này mới bắt đầu đếm lần đo chính thức.

---

## Phần C — Trình tự một lần đo chính thức *(~15 phút)*

Huy đọc to từng bước qua kênh thoại. **Làm đủ 12 bước, đúng thứ tự.**

| Bước | Ai làm | Việc |
|---|---|---|
| 1 | Huy | Tạo **phòng mới**, tên theo mẫu `do-<TH>-<lần>`, ví dụ `do-TH1-01`. Đọc tên phòng cho Khôi |
| 2 | Khôi | Vào phòng đó |
| 3 | Cả hai | Chờ đến khi thấy tên nhau **và** app báo đã xác thực |
| 4 | Huy | Gửi **100 tin** đánh số `#001` → `#100`, **mỗi tin cách nhau khoảng 1 giây** |
| 5 | Huy | Gửi lần lượt 3 file: `test-nho` → `test-vua` → `test-lon`. **Khôi bấm Nhận ngay** khi hiện lời mời |
| 6 | Khôi | Gửi lại **đúng 3 file đó** từ máy mình. Huy bấm Nhận ngay |
| 7 | Cả hai | Nếu giao diện báo **lỗi truyền file** → **chụp màn hình** *(xem Phần D, đây là thứ duy nhất log không ghi)* |
| 8 | Cả hai | Rời phòng |

Không có bước nào phải ghi chép. Thông tin về mạng, RTT, vai trò, IP, commit — script ở Phần D tự lấy.

**Vài điểm dễ sai:**

- **Bước 1 — tên phòng là mã của lần đo.** Log có ghi tên phòng, nên đặt tên khác nhau giúp mình tách các lần rất nhanh. *(Nếu lỡ trùng tên, mình vẫn tách được bằng dấu thời gian — nhưng mất thêm thời gian soát.)*
- **Bước 4 — nhịp 1 giây.** Không cần chính xác, nhưng đừng dán cả 100 tin một lúc. Nhịp gửi là một phần định nghĩa của đại lượng #5.
- **Bước 6 — tin phải có số thứ tự.** Nhờ số thứ tự mà kiểm được thứ tự và tin trùng.
- **Bước 5, 6 — bấm Nhận ngay.** Đồng hồ đo tốc độ chạy từ lúc bấm Nhận, nên do dự 30 giây là làm tốc độ đo được tụt xuống. Code đã trừ phần "người nhận suy nghĩ" trước khi bấm, nhưng từ lúc bấm là tính.
- **Bước 6 — cả hai chiều đều phải gửi.** Chiều Huy→Khôi và Khôi→Huy là hai số liệu khác nhau, thiếu một chiều là mất nửa nhóm truyền file.

### Mỗi trường hợp làm **3 lần**

Lặp Phần B + Phần C ba lần cho mỗi hoàn cảnh mạng. Lấy trung vị 3 lần, không lấy trung bình — một lần dở sẽ không kéo lệch kết luận.

### Các hoàn cảnh mạng cần đo

| Mã | Hoàn cảnh | Kỳ vọng loại đường truyền |
|---|---|---|
| **TH1** | Hai máy cùng một wifi | Direct P2P |
| **TH2** | Hai máy khác mạng (wifi nhà mỗi người) | Direct hoặc TURN, tuỳ NAT |
| **TH3** | Một máy dùng 4G chia sẻ từ điện thoại | Thường TURN Relay |

3 hoàn cảnh × 3 lần = **9 lần đo**, mỗi lần ~15 phút ⇒ khoảng **2,5 giờ**. Chia làm hai buổi cũng được, miễn ghi rõ ngày từng lần.

**Ưu tiên nếu thiếu thời gian:** làm TH1 trước (dễ nhất, kiểm tra quy trình có chạy không), rồi TH3 (giá trị nhất cho đồ án — chứng minh TURN cứu được ca NAT đối xứng), cuối cùng TH2.

> **Lần đo đầu tiên của cả buổi nên coi là đo thử.** Làm xong gửi log cho mình kiểm trước. Mình soát xem log có đủ các dòng cần thiết không, phiếu có thiếu ô nào không. Đúng rồi mới đo 9 lần thật — tránh đo cả buổi xong mới phát hiện thiếu cờ debug.

---

## Phần D — Cuối buổi: một lệnh duy nhất

**Chạy ngay khi đo xong, khi hai máy VẪN CÒN ở mạng vừa đo** — script đo RTT bằng ping nên đổi mạng rồi thì số ping sai.

Máy Huy:

```powershell
powershell -ExecutionPolicy Bypass -File docs\do-luong\thu-thap.ps1 -Ten huy
```

Máy Khôi:

```powershell
powershell -ExecutionPolicy Bypass -File docs\do-luong\thu-thap.ps1 -Ten khoi
```

Script mất khoảng 1 phút *(chủ yếu là chờ ping và đo tải mạng nền)*, rồi in ra đường dẫn một file zip trên Desktop. **Gửi đúng file zip đó.** Xong.

### Script tự lấy những gì

| Thông tin | Cách lấy |
|---|---|
| Mã commit, branch, có thay đổi chưa commit hay không | `git rev-parse` trong thư mục repo |
| Tên máy, múi giờ, lệch đồng hồ so với NTP | hệ thống + `w32tm` |
| Card mạng, SSID wifi, IP nội bộ, IPv6 công khai | `Get-NetAdapter`, `netsh wlan`, `Get-NetIPAddress` |
| **RTT** | **đọc log tìm IP máy bên kia** *(dòng `ICE remote candidate added`)* rồi tự `ping -n 10`; ping cả server TURN |
| **Tải mạng nền** | lấy mẫu card mạng 2 lần cách nhau 5 s → KB/s, kèm cảnh báo nếu cao |
| Kiểm tra an toàn | soát xem có bật `CHAT_P2P_LOG_SECRETS` / `chat.logSecrets` không — nếu có thì **cảnh báo đừng gửi zip** |
| Toàn bộ log | nén cùng vào zip |

Kết quả nằm trong file `moi-truong-<tên>.txt` bên trong zip.

### Vẫn còn **đúng một** thứ phải làm bằng tay

**Ảnh chụp màn hình khi truyền file bị lỗi.** Nhánh SHA-256 không khớp trong code **không ghi log nào cả** ([FileTransferManager.java:568-587](../../client-javafx/src/main/java/com/datn/chatp2p/client/session/FileTransferManager.java#L568-L587)) — lỗi chỉ hiện trên giao diện rồi mất. Không có ảnh thì mình không phân biệt được "SHA sai" với "mất kết nối" hay "chưa bấm Nhận".

Ngưỡng của đại lượng #10 là 100% đạt, nên bình thường sẽ **không có lần nào** phải chụp. Chỉ chụp khi app báo lỗi.

> Muốn bỏ luôn việc này thì cần **thêm 2 dòng log** vào nhánh thất bại của `FileTransferManager`. Khi đó log tự ghi lý do và không còn gì phải làm bằng tay. Đổi lại: hai máy phải build lại và commit mới phải giống nhau. Bạn quyết định — mình làm được bất cứ lúc nào.

### Gửi gì

| # | Thứ cần gửi |
|---|---|
| 1 | `log-huy-<ngày-giờ>.zip` *(script tự tạo)* |
| 2 | `log-khoi-<ngày-giờ>.zip` *(script tự tạo)* |
| 3 | Ảnh chụp — **chỉ khi** có lỗi truyền file |

Hết. Không phiếu, không ghi chép.

---

## Phần E — Danh sách "đừng làm" *(mỗi dòng là một cách làm hỏng số liệu)*

| Đừng | Vì sao |
|---|---|
| ❌ Đo trên **một máy** mở hai cửa sổ app | Không có mất gói thật, không NAT, không trễ mạng → không phải số liệu đánh giá |
| ❌ Quên đặt `JAVA_TOOL_OPTIONS` | Mất đại lượng #6 và #7 |
| ❌ Quên dọn log trước khi đo | Lẫn số liệu các lần trước, không tách được |
| ❌ Dùng lại tên phòng cũ | Không phân biệt được các lần đo |
| ❌ Đổi cỡ file thử giữa các lần | Tốc độ không so sánh được |
| ❌ Chỉ gửi file một chiều | Mất #9 hoặc #8 của chiều còn lại |
| ❌ Chỉ thu log một máy | Mất #5, và mất #8 hoặc #9 |
| ❌ Để lần kết nối đầu sau khi mở app vào số liệu | ~9 s khởi động ICE làm lệch #2 |
| ❌ Vừa đo vừa xem YouTube / tải file | Băng thông bị chia, số liệu vô giá trị |
| ❌ Bật `CHAT_P2P_LOG_SECRETS` hay `-Dchat.logSecrets` | Log sẽ chứa **nội dung tin nhắn, mật khẩu, token, khoá phiên** — tuyệt đối không bật khi đo |
| ❌ Gọi thoại bằng laptop đang đo | Chiếm mạng của chính máy đang đo |

---

## Phần F — Lưu ý riêng tư

Log **không** chứa nội dung tin nhắn, mật khẩu, token (đã bị che thành số ký tự). Nhưng log **có** chứa:

- tên tài khoản đăng nhập và tên hiển thị
- tên phòng
- **IP nội bộ và IP public** của cả hai máy

Gửi cho nhau để tính số liệu thì không sao. Nhưng nếu đưa log vào **phụ lục đồ án** thì che IP public và tên tài khoản trước — IP public là thông tin định vị được.

---

## Tóm tắt một trang

1. **Chuẩn bị:** cùng commit → build → tạo 3 file thử → chạy thử script *(A1–A5)*
2. **Mỗi lần đo:** dọn log → tắt app mạng → mở app với `JAVA_TOOL_OPTIONS` → kiểm `debug=true` → chờ 1 phút → kết nối thử bỏ đi *(B1–B4)*
3. **Đo:** phòng tên mới → vào phòng → 100 tin đánh số cách 1 s → 3 file hai chiều *(C, 8 bước, không ghi chép)*
4. **Lặp:** 3 lần mỗi hoàn cảnh, 3 hoàn cảnh TH1/TH2/TH3
5. **Gửi:** mỗi máy chạy `thu-thap.ps1` một lần → gửi 2 file zip *(D)*

Phần còn lại — đọc log, tính 10 đại lượng, đối chiếu ngưỡng, viết báo cáo — là việc của mình.

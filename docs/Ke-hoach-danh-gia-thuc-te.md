# Kế hoạch đánh giá thực tế: tiêu chí, đại lượng và cách ghi số liệu

Tài liệu này trả lời nhận xét của giáo viên về [Ket-qua-do-xuyen-NAT.md](Ket-qua-do-xuyen-NAT.md):

> *"Chưa thống nhất những tiêu chí đánh giá chung, các đại lượng đánh giá chưa được thống nhất."*

Mục tiêu: **chốt một bộ đại lượng duy nhất, định nghĩa chính xác từng đại lượng, chuẩn hoá điều kiện đo, rồi đo lại và ghi số liệu theo một mẫu bảng dùng chung cho mọi trường hợp.**

Tài liệu gồm: phần A chẩn đoán chỗ chưa thống nhất; phần B bộ đại lượng đề xuất; phần C điều kiện đo chuẩn; phần D mẫu bảng ghi; phần E việc phải làm trước khi đo; phần F kế hoạch đo; phần G cách kết luận.

---

## A. Chẩn đoán: cụ thể chỗ nào chưa thống nhất

Rà soát [Ket-qua-do-xuyen-NAT.md](Ket-qua-do-xuyen-NAT.md) tìm được **10 điểm** làm số liệu giữa các trường hợp không so sánh được với nhau. Đây là cơ sở để biết phải sửa gì.

| # | Vấn đề | Dẫn chứng trong tài liệu cũ | Hệ quả |
|---|---|---|---|
| A1 | **"Thời gian ICE" có 3 định nghĩa khác nhau** | TH1 lần 1: từ `ICE create` tới `Running -> Completed`. TH1 lần 2: "gồm cả thu thập địa chỉ (~150 ms) và một vòng OFFER/ANSWER qua signaling (~190 ms)". TH3b: "298 ms từ lúc bắt đầu kiểm tra tới lúc chọn cặp" | Các số 335–582 ms, 627–696 ms, 918 ms, 298 ms **không cùng một đại lượng**, không được đặt cạnh nhau để so |
| A2 | **Mốc bắt đầu của "thời gian thấy nhau" không nhất quán** | TH2 lần 3: "3,0 s … 1,6 s từ lúc nhận OFFER". TH1 lần 3: "1,53 s từ lúc Huy vào phòng; 0,9 s từ lúc nhận OFFER" | Hai mốc khác nhau (vào phòng / nhận OFFER) bị trộn trong cùng một cột |
| A3 | **Phần khởi động ice4j lần đầu lúc gộp lúc tách** | TH1 lần 1 gộp ~9 s vào kết quả; TH1 lần 3 "app đã khởi động sẵn nên không còn phần chờ"; tài liệu tự ghi "dao động mạnh: ~9 s ở lần 1, ~1,1 s ở lần 2" | Biến nhiễu lớn hơn chính đại lượng cần đo |
| A4 | **Số lần đo khác nhau giữa các trường hợp** | TH1: 3 lần; TH2: 3 lần; TH3: 1 lần ("chỉ đo một lần"); TH3b: 1 lần (bảng còn 2 dòng trống); TH4: trống hoàn toàn | Không tính được tỉ lệ thành công có ý nghĩa thống kê; không so sánh được độ ổn định |
| A5 | **Kích thước file khác nhau giữa các trường hợp** | 14,37 MB (TH1, TH2) / 0,97 MB / 0,39 MB (TH2, TH3) / 0,54 MB (TH3b) / 0,06 MB (TH1) | Tốc độ MB/s **không so sánh được**: file nhỏ bị chi phối bởi thời gian bắt tay, file lớn mới phản ánh tốc độ ổn định |
| A6 | **Tỉ lệ mảnh gửi lại chỉ đo một chiều** | "không đo ở bên nhận" xuất hiện **4 lần**, ở mọi chiều về máy 1 | Nửa số liệu bị thiếu; không kết luận được chiều nào thật sự kém |
| A7 | **Điều kiện mạng nền không kiểm soát** | TH3b: chiều máy 2 → máy 1 đo lúc máy 1 "đồng thời nghe nhạc trực tuyến và chơi game"; tài liệu tự ghi "số này **không dùng để so sánh**" | Một ô số liệu bị bỏ, phải đo lại |
| A8 | **RTT chỉ đo ở một trường hợp, nhưng lại dùng để giải thích mọi trường hợp** | TH1 có ping 52 ms. TH2, TH3 không đo RTT mà **suy ngược từ tốc độ**: "0,16 MB/s ứng với vòng khứ hồi khoảng 200 ms" | Biến giải thích chính (RTT) không được đo → lập luận thành vòng tròn |
| A9 | **Tin nhắn gần như không có đại lượng nào** | TH1 lần 1: "1 gửi, 1 nhận, đều có ACK"; lần 2: "nhận 2 tin lịch sử". TH2, TH3, TH3b **không có cột tin nhắn** | Một trong ba khả năng cốt lõi của hệ thống **chưa được đánh giá thực tế** |
| A10 | **Không có ngưỡng đạt / không đạt** | Không đại lượng nào có ngưỡng; kết luận dùng chữ "nhanh", "chậm hơn 2–5 lần" | Không trả lời được câu "hệ thống có đạt yêu cầu hay không" |

Ngoài ra: số liệu "lấy từ log máy 1", nhưng máy 1 **có lúc là bên gửi OFFER, có lúc là bên trả lời ANSWER** (TH1 lần 1 vs lần 2) — hai vai trò này có thời gian khác nhau về bản chất.

**Kết luận phần A:** nhận xét của giáo viên đúng. Vấn đề không phải thiếu số liệu, mà là **các số liệu đã có không cùng thước đo**, nên không thể tổng hợp thành một đánh giá.

---

## B. Bộ đại lượng thống nhất *(đề xuất để chốt với giáo viên)*

Nguyên tắc chung cho mọi đại lượng:

1. **Mỗi đại lượng có một định nghĩa duy nhất**, nêu rõ **mốc bắt đầu** và **mốc kết thúc**.
2. **Nêu rõ đo ở máy nào** và **đọc dòng log nào**. Không suy ngược từ đại lượng khác.
3. **Đo theo vai trò, không theo tên máy**: luôn ghi bên *gửi OFFER* và bên *trả lời ANSWER* riêng, vì hai vai trò khác nhau về thời gian.
4. **Mỗi chiều truyền đọc log ở bên gửi của chính chiều đó** → phải thu log **cả hai máy**, không chỉ máy 1 (sửa A6).
5. Đại lượng nào **chưa đo được bằng log hiện có** thì ghi rõ là "cần bổ sung log", không ước lượng.
6. **Mỗi đại lượng chỉ được tính từ hai mốc nằm trên CÙNG MỘT MÁY.** Đo trên hai laptop thì đồng hồ hai máy lệch nhau (thường vài trăm ms tới vài giây), nên mọi đại lượng kiểu *"sự kiện ở máy A → sự kiện ở máy B"* đều sai không kiểm soát được. Xem [phần I](#i-quy-trình-đo-trên-hai-laptop) để biết cách tách.

7. **Mọi số liệu trong báo cáo phải đến từ HAI LAPTOP RIÊNG, hai mạng riêng.** Tuyệt đối **không** dùng làm số liệu đánh giá: số đo trên localhost, hai cửa sổ app trên cùng một máy, hay test tự động (JUnit) chạy trong một JVM. Những cách đó không có mất gói thật, không có NAT, không có độ trễ mạng — chúng là test hồi quy của phần mềm, **không phải đánh giá thực tế**. Ô nào chưa đo được trên hai máy thì **để trống**.

> **Bảng nguồn số chính thức** — ánh xạ từng đại lượng sang **đúng dòng log đang có trong code** nằm ở [mục I.2](#i2-bảng-nguồn-số-chính-thức-đã-đối-chiếu-code). Khi có xung đột, lấy mục I.2 làm chuẩn.

### B0. **Bộ 10 đại lượng CHỐT ĐỂ ĐO** *(quyết định ngày 2026-12-07)*

Đây là bộ **duy nhất** đưa vào báo cáo đánh giá. Các đại lượng ở B1–B3 không nằm trong bảng này được giữ lại làm khung tham khảo và **không bắt buộc đo**; nếu log tình cờ có thì ghi nhận thêm, không có thì bỏ qua.

#### Nhóm 1 — Kết nối và bảo mật

| # | Đại lượng | Mốc bắt đầu *(dòng log)* | Mốc kết thúc *(dòng log)* | Đơn vị | Đọc ở log máy | Ngưỡng đạt | Mã cũ |
|---|---|---|---|---|---|---|---|
| **1** | Tỷ lệ kết nối thành công | — *(đếm)* | — | % | Cả hai | **100%** khi mạng không chặn UDP | K1 |
| **2** | Thời gian thiết lập kết nối | `ICE create: stunServers=` | `ICE state changed: Running -> Completed` | ms | **Bên ANSWER** | ≤ 1500 ms (warm) | K5 |
| **3** | Loại đường truyền | — *(phân loại)* | — | Direct / TURN | Bên ANSWER | ghi nhận, không có ngưỡng | K2 |
| **4** | Thời gian xác thực bảo mật | `Gui public key ECDH toi peer` | `Da xac thuc danh tinh <tên>, fingerprint` | ms | **Bên ANSWER** | ≤ 1200 ms | K7+K8 |

- **#1 thành công** = hai bên thấy nhau **và** cả hai đều có dòng `Da xac thuc danh tinh`. Thiếu xác thực thì tính là **thất bại**, kể cả khi ICE đã Completed.
- **#2 chốt đo ở bên ANSWER** (máy có dòng `ICE create answer: ufrag=`). Đọc ở bên OFFER sẽ ra đại lượng khác — đúng lỗi A1 của bảng cũ.
- **#3**: `typ host` / `srflx` / `prflx` → **Direct P2P**; `typ relay` → **TURN Relay**. Đối chiếu chéo với dòng `Duong truyen toi <tên>: truc tiep` / `qua TURN relay`.
- **#4 gộp K7 + K8** thành một đại lượng "bảo mật" duy nhất: bao trọn trao khoá ECDH **và** kiểm chữ ký `PEER_IDENTITY`.

#### Nhóm 2 — Nhắn tin

| # | Đại lượng | Định nghĩa chính xác | Đơn vị | Đọc ở log máy | Ngưỡng đạt | Mã cũ |
|---|---|---|---|---|---|---|
| **5** | Tỷ lệ gửi tin thành công | Nhắn qua lại **đều tay, mỗi tin cách khoảng 1 s**, mỗi chiều **ít nhất 50 tin**. = (số `id` khác nhau có trong `Nhan tin`) / (số `id` trong `Gui tin`), **tính riêng từng chiều** | % | Mẫu số ở **máy gửi**, tử số ở **máy nhận** | **100%** | T1 |
| **6** | Độ trễ ACK | `Gui tin ... id=X` → `Nhan ACK id=X`, **cùng `id`, cùng log máy gửi** | ms | **Máy gửi**, cần `-Dchat.debug=true` | ≤ 2 × RTT + 200 ms | T3 |
| **7** | Tỷ lệ tin nhắn trùng lặp | (số dòng `Bo qua ban trung id=`) / (số tin nhận được) | % | **Máy nhận**, cần `-Dchat.debug=true` | ghi nhận | T5 |

- **#5 không cần số tin chính xác và không cần đánh số tin.** Cả tử số và mẫu số đều đếm từ log, ghép theo `id` nội bộ chứ không theo nội dung tin. Điều kiện duy nhất là **đủ nhiều** — với N tin thì mức mất tin nhỏ nhất phát hiện được là `1/N`, nên N ≥ 50 mỗi chiều; dưới 30 thì kết luận quá yếu.
- **#6 là khứ hồi** (gửi → ACK về), **không phải** thời gian tin đến máy bên kia. Không đo được một chiều vì hai mốc nằm ở hai máy → dính lệch đồng hồ. Báo cáo phải ghi đúng là "độ trễ ACK".
- **#7 đo hai con số từ cùng một phép đếm:**
  - *Gói trùng mạng gửi tới* = số dòng `Bo qua ban trung id=` → **ghi nhận**, đây là bằng chứng cơ chế chống trùng **hoạt động**.
  - *Tin trùng lọt lên giao diện* = số `id` xuất hiện **>1 lần** trong `Nhan tin` → ngưỡng **0**. Đây mới là tiêu chí đạt/không đạt.

#### Nhóm 3 — Truyền file

| # | Đại lượng | Định nghĩa chính xác | Đơn vị | Đọc ở log máy | Ngưỡng đạt | Mã cũ |
|---|---|---|---|---|---|---|
| **8** | Tốc độ truyền file | Dung lượng / thời gian, thời gian từ lúc bên nhận bấm "Nhận" → kiểm SHA-256 xong. App tự tính bằng `System.nanoTime()` | MB/s | **BÊN NHẬN** — trường `MB/s` trong `Nhan file xong tu` | theo loại đường #3, xem bảng B3 | F1 |
| **9** | Tỷ lệ chunk truyền lại | (số mảnh gửi lại) / (tổng số mảnh), của **chính chiều đang đo** | % | **BÊN GỬI** — trường `gui lai N manh` trong `Gui file xong toi` | ≤ 10% | F2 |
| **10** | Tính toàn vẹn file | SHA-256 bên nhận khớp bên gửi | đạt/không | Bên nhận | **100% đạt** | F3 |

- **#8 và #9 đọc ở hai máy khác nhau.** Chiều Huy → Khôi: #9 lấy ở log Huy, #8 lấy ở log Khôi. Dòng `Nhan file xong tu` **không có** trường `gui lai` (code truyền `-1`). Đây là cách sửa lỗi A6.
- **#8 không có một ngưỡng duy nhất** — phụ thuộc #3, vì tốc độ bị chặn bởi cửa sổ gửi 32 KB mỗi vòng khứ hồi (`32 KB / RTT`). So tốc độ qua TURN với ngưỡng của LAN là so sai.

#### Biến điều kiện tối thiểu *(vẫn bắt buộc)*

Bỏ bớt đại lượng thì được, nhưng **không bỏ được 5 biến này** — thiếu chúng thì 10 con số trên không giải thích và không so sánh được:

| Mã | Biến | Con số nào phụ thuộc |
|---|---|---|
| **C1** | RTT giữa hai máy *(ping 10 gói)* | **#6, #8** — không có RTT thì không biết số đo tốt hay dở |
| **C3** | Mạng mỗi bên: tên mạng, IP nội bộ, IP public, có IPv6 công khai không | **#2, #3, #8** |
| **C5** | Vai trò: máy nào OFFER, máy nào ANSWER | **#2, #4** chỉ hợp lệ khi đọc ở bên ANSWER |
| **C6** | Trạng thái app: cold hay warm | **#2** — lần kết nối **đầu tiên** sau khi mở app gánh thêm ~9 s khởi động ice4j |
| **C7** | Mã commit của **từng máy** | toàn bộ — hai máy khác phiên bản thì số liệu không ghép được |

> **Hệ quả của việc bỏ K9/K10:** bộ 10 không còn cột tách cold/warm, nên **lần kết nối đầu tiên sau khi mở app phải loại khỏi #2** (hoặc ghi riêng, có chú thích). Nếu không, một lần ~9 s sẽ làm lệch toàn bộ kết luận. Cách làm: mở app, chờ ≥ 1 phút, kết nối thử **một lần bỏ đi**, rồi mới bắt đầu đếm 3 lần đo chính thức.

> **File thử:** #8 chỉ so sánh được giữa các trường hợp nếu dùng **cùng 3 file cố định** (kích thước byte bằng nhau mọi lần, mọi mạng). Đây là cách sửa lỗi A5.

---

### B1. Nhóm kết nối *(khung tham khảo — chỉ #1, #2, #3, #4 ở mục B0 là bắt buộc đo)*

| Mã | Đại lượng | Định nghĩa (mốc đầu → mốc cuối) | Đơn vị | Nguồn số | Đo ở | Ngưỡng đạt *(đề xuất)* |
|---|---|---|---|---|---|---|
| K1 | **Tỉ lệ kết nối thành công** | Số lần hai bên thấy nhau và trao khoá xong / tổng số lần thử | % | Đếm theo nhật ký đo | Cả hai | **100%** ở mạng không chặn UDP |
| K2 | **Loại đường được chọn** | Giá trị `typ` của cặp được chọn: `host` / `srflx` / `prflx` / `relay` | phân loại | Dòng `ICE selected pair` | Bên ANSWER | Ghi nhận, không có ngưỡng |
| K3 | **Thời gian thu thập địa chỉ** `T_gather` | `ICE create` → thu thập xong địa chỉ cục bộ | ms | Log client | Từng bên, ghi riêng | ≤ 500 ms |
| K4 | **Thời gian kiểm tra kết nối** `T_check` | Bắt đầu gửi gói kiểm tra → `ICE state changed: Running -> Completed` | ms | Log client | Bên ANSWER | ≤ 1000 ms |
| K5 | **Thời gian ICE tổng** `T_ice` | `ICE create` → `Running -> Completed`. **Bằng K3 + K4.** Đây là đại lượng duy nhất được gọi là "thời gian ICE" | ms | Log client | **Bên ANSWER** (chốt cố định) | ≤ 1500 ms |
| K6 | **Thời gian qua signaling** `T_signal` | Bên OFFER gửi `OFFER` → bên OFFER nhận `ANSWER` | ms | Log client | Bên OFFER | ≤ 500 ms |
| K7 | **Thời gian trao khoá** `T_ecdh` | Đường thông → ECDH xong | ms | Log client | Bên ANSWER | ≤ 200 ms |
| K8 | **Thời gian xác thực danh tính** `T_identity` | ECDH xong → chữ ký `PEER_IDENTITY` xác thực xong | ms | Log client | Bên ANSWER | ≤ 1000 ms |
| K9 | **Thời gian tới khi tin được peer** `T_trust` | `ICE create` → `Da xac thuc danh tinh <peer>`. **Cả hai mốc trên cùng một máy**, nên không phụ thuộc lệch giờ. Bao trọn ICE + ECDH + xác thực chữ ký | s | Log client | **Bên đã ở trong phòng** | ≤ 3 s (warm) |
| K10 | **Như K9 nhưng app vừa mở** `T_trust_cold` | Định nghĩa y hệt K9, chỉ khác trạng thái app, **đo riêng** để tách biến ice4j khởi động lần đầu (sửa A3) | s | Log client | Bên đã ở trong phòng | ≤ 15 s, ghi nhận riêng |
| K11 | **Có lấy được cổng relay hay không** | Mỗi bên có candidate `typ relay` hay không | có/không | Danh sách candidate trong log | Từng bên | Ghi nhận (theo dõi lỗi đã biết) |

**Quy ước quan trọng cho K5:** cố định đo ở **bên trả lời ANSWER**, vì bên này nhận OFFER rồi mới tạo ICE nên mốc đầu rõ ràng. Thời gian của bên OFFER được ghi riêng ở K3 + K6, **không trộn vào K5** (sửa A1).

### B2. Nhóm tin nhắn *(khung tham khảo — chỉ #5, #6, #7 ở mục B0 là bắt buộc đo)*

Đây là nhóm **yếu nhất** hiện nay (A9). Bộ đại lượng đề xuất:

| Mã | Đại lượng | Định nghĩa | Đơn vị | Nguồn số | Ngưỡng đạt *(đề xuất)* |
|---|---|---|---|---|---|
| T1 | **Tỉ lệ tin tới nơi, gửi lẻ** | Gửi 100 tin, mỗi tin cách nhau 1 s: số tin bên kia nhận được / 100 | % | Đếm trên giao diện + log | **100%** |
| T2 | **Tỉ lệ tin tới nơi, gửi dồn** | Gửi **100 tin liên tiếp không nghỉ** trên **hai laptop thật**: số tin bên kia nhận / 100 | % | Đếm `Gui tin id=` ở máy gửi và `Nhan tin id=` ở máy nhận | **≥ 95%** |
| T3 | **Độ trễ tin nhắn khứ hồi** `T_msg` | `Gui tin ... id=X` → `Nhan ACK id=X`, **cùng `id`, cùng log máy gửi** | ms | Log máy gửi, cần `-Dchat.debug=true` (dòng ACK ở mức `FINE`). Cách tính: [I.2](#i2-bảng-nguồn-số-chính-thức-đã-đối-chiếu-code) | ≤ 2 × RTT + 200 ms |
| T4 | **Đúng thứ tự** | Thứ tự hiện trên giao diện bên nhận có trùng thứ tự gửi | đạt/không | Quan sát 100 tin có số thứ tự | **Đạt** |
| T5 | **Không trùng lặp** | Số tin hiện nhiều hơn một lần | số tin | Quan sát 100 tin có số thứ tự | **0** |
| T6 | **Tin nhắn dài** | Gửi tin 4000 ký tự: tới đủ, không cắt | đạt/không | Quan sát | **Đạt** |
| T7 | **Lịch sử khi vào sau** | Người thứ ba vào phòng nhận đủ lịch sử đã chia sẻ | số tin | Quan sát | Đủ theo thiết kế |

**Lý do chọn 100 tin có đánh số:** cùng một phép đo cho ra được T1, T4 và T5 — rẻ mà bao được ba đại lượng.

**T2 đo trên hai laptop thật, không dùng test tự động.** Bài `PeerConnectionBurstThroughputTest` chạy hai đầu nối trong **cùng một JVM trên một máy** — ở đó gần như không mất gói, không có NAT, không có độ trễ mạng, nên kết quả của nó **không phải số liệu đánh giá thực tế** và **không được đưa vào báo cáo này**. Nó chỉ là test hồi quy của phần mềm.

Cách đo T2 thật: Huy gửi liên tiếp **100 tin không nghỉ** (gõ/dán nhanh liên tục, không chờ 1 s như T1), rồi đếm từ log hai máy như T1. So T2 với T1 cho thấy app chịu tải dồn tốt đến đâu **trên mạng thật**.

### B3. Nhóm truyền file *(khung tham khảo — chỉ #8, #9, #10 ở mục B0 là bắt buộc đo)*

| Mã | Đại lượng | Định nghĩa | Đơn vị | Nguồn số | Ngưỡng đạt *(đề xuất)* |
|---|---|---|---|---|---|
| F1 | **Tốc độ hiệu dụng** | Dung lượng / thời gian, thời gian tính từ **lúc bên nhận bấm "Nhận"** → **lúc bên nhận kiểm SHA-256 xong**. Code tính bằng `System.nanoTime()` nên **không phụ thuộc lệch giờ hai máy** | MB/s | Trường `MB/s` trong dòng **`Nhan file xong tu`**, đọc ở **log BÊN NHẬN** | Theo đường: xem bảng dưới |
| F2 | **Tỉ lệ mảnh phải gửi lại** | Số mảnh gửi lại / tổng số mảnh, **của chính chiều đang đo** | % | Trường `gui lai N manh` trong dòng **`Gui file xong toi`**, đọc ở **log BÊN GỬI**. Dòng `Nhan file xong tu` **không có** trường này (code truyền `-1`) | ≤ 10% |
| F3 | **Toàn vẹn** | SHA-256 bên nhận khớp bên gửi | đạt/không | Log bên nhận | **100% đạt** |
| F4 | **Tỉ lệ hoàn tất** | Số file tới đủ / số file gửi | % | Đếm | **100%** |

**Ngưỡng tốc độ tách theo loại đường** (vì tốc độ bị chặn bởi cửa sổ gửi 32 KB mỗi vòng khứ hồi — đã phân tích ở tài liệu cũ, công thức `32 KB / RTT`):

| Đường | Ngưỡng F1 *(đề xuất)* | Căn cứ |
|---|---|---|
| Đi thẳng, cùng LAN | ≥ 0,4 MB/s | RTT ~50 ms → trần lý thuyết 0,6 MB/s |
| Đi thẳng qua IPv6, Internet | ≥ 0,2 MB/s | RTT ~100 ms → trần ~0,3 MB/s |
| Qua TURN | ≥ 0,1 MB/s | RTT ~200 ms → trần ~0,16 MB/s |

Ngưỡng đặt ở khoảng **65% trần lý thuyết** để chấp nhận mất gói và dao động mạng.

### B4. Biến điều kiện **bắt buộc ghi kèm mỗi lần đo**

Không có các biến này thì số liệu không giải thích được (sửa A7, A8):

| Mã | Biến | Cách lấy |
|---|---|---|
| C1 | **RTT** giữa hai máy | Ping 10 gói (nếu thông), hoặc độ trễ gói kiểm tra ICE đầu tiên trong log. **Bắt buộc**, vì F1 phụ thuộc trực tiếp |
| C2 | **Loại NAT mỗi bên** | Script STUN tới Google / Cloudflare / TURN dự án, so địa chỉ public |
| C3 | **Mạng mỗi bên** | Tên mạng, IP nội bộ, IP public, có IPv6 công khai hay không |
| C4 | **Tải mạng nền** | Khai báo: không chạy ứng dụng mạng nào khác. Nếu có thì ghi rõ và **loại ô đó khỏi so sánh** |
| C5 | **Vai trò** | Máy nào gửi OFFER, máy nào trả lời ANSWER |
| C6 | **Trạng thái app** | Vừa mở (cold) hay đã mở sẵn ≥ 1 phút (warm) |
| C7 | **Phiên bản code** | Mã commit của **từng máy** (tài liệu cũ có ca hai máy khác phiên bản — TH3b) |

---

## C. Điều kiện đo chuẩn hoá

Để số liệu so sánh được giữa các trường hợp, mọi lần đo dùng **cùng một bộ dữ liệu thử**:

| Hạng mục | Chuẩn chốt | Lý do |
|---|---|---|
| **File thử** | **3 file cố định**: `nho.jpg` ~0,05 MB, `vua.pdf` ~1 MB, `lon.mp4` ~10 MB. Dùng **đúng 3 file này** ở mọi trường hợp | Sửa A5. File lớn đo tốc độ ổn định, file nhỏ đo chi phí bắt tay |
| **Tin nhắn thử** | 100 tin có đánh số thứ tự `#001`…`#100`, cách nhau 1 s; thêm 1 tin 4000 ký tự | Một phép đo ra T1, T4, T5 |
| **Số lần lặp** | **3 lần cho mỗi trường hợp**, mỗi lần một **phòng mới** | Sửa A4. Báo cáo trung vị, kèm nhỏ nhất–lớn nhất |
| **Trạng thái app** | Đo chính ở trạng thái **warm** (app mở sẵn ≥ 1 phút). Riêng K10 đo **cold** 1 lần | Sửa A3, tách biến ice4j |
| **Tải nền** | Hai máy **không chạy ứng dụng mạng khác**. Kiểm tra trước bằng Task Manager | Sửa A7 |
| **Thu log** | Thu `~/.chat-p2p-java/logs/client-0.log` của **cả hai máy**, đặt tên `<TH>-<lần>-<tên máy>.log` | Sửa A6 |
| **Thứ tự trong một lần đo** | ① đo C1–C3 → ② vào phòng (K) → ③ 100 tin (T) → ④ 3 file hai chiều (F) | Cố định để không lẫn ảnh hưởng |

---

## D. Mẫu bảng ghi số liệu dùng chung

**Dùng đúng mẫu này cho mọi trường hợp.** Mỗi lần đo một khối.

### D1. Điều kiện

| | Máy A | Máy B |
|---|---|---|
| Mạng (C3) | | |
| IP nội bộ / public | | |
| IPv6 công khai | | |
| Loại NAT (C2) | | |
| Commit (C7) | | |
| Vai trò (C5) | | |
| Trạng thái app (C6) | | |
| Tải nền (C4) | | |
| **RTT (C1)** | | |

### D2. Kết nối

| Lần | Phòng | K2 đường | K3 `T_gather` A / B | K4 `T_check` | K5 `T_ice` | K6 `T_signal` | K7 `T_ecdh` | K8 `T_identity` | K9 `T_visible_warm` | K11 relay A / B | Thành công |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | | | | | | | | | | | |
| 2 | | | | | | | | | | | |
| 3 | | | | | | | | | | | |
| **Trung vị** | | | | | | | | | | | **K1 = …%** |

### D3. Tin nhắn

| Lần | T1 lẻ (%) | T3 `T_msg` trung vị (ms) | T4 thứ tự | T5 trùng | T6 tin dài |
|---|---|---|---|---|---|
| 1 | | | | | |
| 2 | | | | | |
| 3 | | | | | |

### D4. Truyền file

| Lần | Chiều | File | Dung lượng | Thời gian (s) | **F1** (MB/s) | **F2** gửi lại (%) | **F3** SHA-256 |
|---|---|---|---|---|---|---|---|
| 1 | A → B | nho.jpg | 0,05 MB | | | | |
| 1 | A → B | vua.pdf | 1 MB | | | | |
| 1 | A → B | lon.mp4 | 10 MB | | | | |
| 1 | B → A | nho.jpg | 0,05 MB | | | | |
| 1 | B → A | vua.pdf | 1 MB | | | | |
| 1 | B → A | lon.mp4 | 10 MB | | | | |

*(lặp cho lần 2, lần 3)*

### D5. Đối chiếu ngưỡng

| Đại lượng | Ngưỡng | Kết quả | Đạt? | Ghi chú |
|---|---|---|---|---|
| K1 | 100% | | | |
| K5 | ≤ 1500 ms | | | |
| K9 | ≤ 3 s | | | |
| T1 | 100% | | | |
| T2 | ≥ 95% | | | |
| F1 | theo đường | | | |
| F2 | ≤ 10% | | | |
| F3 | 100% | | | |

---

## E. Việc phải làm **trước** khi đo

**Cập nhật sau khi soát code:** **không có việc nào chắn buổi đo đầu tiên.** Mọi đại lượng K, T, F đều lấy được từ log sẵn có, miễn chạy app với `-Dchat.debug=true`. Ba việc dưới đây chỉ làm **chất lượng số liệu tốt hơn**, không bắt buộc.

| Mã | Việc | Vì sao cần | Khối lượng |
|---|---|---|---|
| **E1** | ~~Thêm log độ trễ ACK~~ — **không còn cần thiết**. T3 tính được bằng cách trừ dấu thời gian `Gui tin id=X` và `Nhan ACK id=X` trên cùng log bên gửi | Nếu vẫn muốn: log sẵn một dòng `… da nhan sau <ms> ms` đỡ phải trừ tay khi có hàng trăm tin | Nhỏ, **tuỳ chọn** |
| **E2** | Ghi log **mốc `T_gather` tách khỏi `T_check`** | K3 và K4 hiện phải suy từ nhiều dòng log; tách ra thì K5 = K3 + K4 kiểm tra chéo được | Nhỏ |
| **E3** | Script thu thập: gom log hai máy + sinh bảng D2–D4 tự động | Làm tay 3 lần × 4 trường hợp × 2 máy rất dễ sai và dễ bỏ sót | Trung bình |

**E1 và E2 là phần của B (Bảo mật & Ứng dụng)** — không chạm vào `PeerConnection.java` của A. Cần thống nhất với A nếu phải sửa tầng `p2p-core`.

---

## F. Kế hoạch đo

### F1. Ma trận trường hợp

| TH | Mạng máy A | Mạng máy B | Đường dự kiến | Số lần | Trạng thái |
|---|---|---|---|---|---|
| 1 | Wi-Fi trường | Wi-Fi trường | Đi thẳng `host` | 3 | **Đo lại** theo chuẩn mới |
| 2 | Wi-Fi trường | 4G Viettel | Qua TURN | 3 | **Đo lại** |
| 3 | 4G Vinaphone | 4G Viettel (tắt IPv6) | Qua TURN | 3 | **Đo lại** (cũ chỉ 1 lần) |
| 3b | 4G Vinaphone | 4G Viettel (bật IPv6) | Đi thẳng IPv6 | 3 | **Đo lại** (cũ chỉ 1 lần, 1 ô bị loại) |
| 4 | Wi-Fi nhà | Wi-Fi nhà khác | `srflx`/`prflx` hoặc TURN | 3 | **Chưa đo** |
| 5 | Mạng chặn UDP | bất kỳ | Không kết nối được | 1 | **Chưa đo** — kiểm chứng giới hạn |

Tổng: **16 lần đo**, mỗi lần ~15 phút → khoảng **4 giờ làm việc**, chia 2–3 buổi theo điều kiện mạng.

### F2. Thứ tự ưu tiên

1. **TH1 trước tiên** — dễ nhất, đo **1 lần thử nghiệm** để kiểm tra: app có chạy đúng cờ `-Dchat.debug=true` không, log có đủ các dòng ở mục I.2 không, mẫu phiếu có thiếu ô nào không. Sửa xong mới đo thật.
2. **TH1 đủ 3 lần.**
3. **TH3b và TH3** — cặp quan trọng nhất về mặt luận điểm: *cùng hai mạng 4G, IPv4 phải đi vòng TURN còn IPv6 đi thẳng*.
4. **TH2**.
5. **TH4** — cần sắp xếp hai địa điểm.
6. **TH5** — chỉ cần 1 lần, kiểm chứng giới hạn đã nêu.

### F3. Phân công *(cần thống nhất với A)*

| Việc | Người |
|---|---|
| E1, E2, E3 | B |
| Chạy đo, thu log hai máy | A và B cùng |
| Tổng hợp bảng, viết kết luận | B |

---

## G. Cách kết luận

Với mỗi đại lượng: báo cáo **trung vị của 3 lần**, kèm **khoảng nhỏ nhất–lớn nhất**. Không báo cáo một con số đơn lẻ từ một lần đo.

Kết luận theo ba mức:

- **Đạt** — trung vị đạt ngưỡng ở cả 3 lần.
- **Đạt có điều kiện** — đạt ở phần lớn trường hợp, nêu rõ điều kiện không đạt (ví dụ *"qua TURN tới máy dùng 4G Viettel: F2 vượt ngưỡng"*).
- **Không đạt** — kèm nguyên nhân đã xác định và hướng cải thiện.

Cuối cùng gom thành **một bảng đánh giá tổng** theo ba nhóm K / T / F, kèm các giới hạn đã biết của hệ thống (cửa sổ gửi cố định 32 KB mỗi vòng khứ hồi; TURN chỉ chạy UDP).

---

## H. Số liệu cũ: giữ lại phần nào

Không bỏ toàn bộ tài liệu cũ. Phần vẫn dùng được:

| Giữ lại | Lý do |
|---|---|
| **Loại đường được chọn của 8 lần đo** (K2) | Là quan sát phân loại, không phụ thuộc định nghĩa thời gian → vẫn đúng |
| **Kết quả toàn vẹn 11/11 file đúng SHA-256** (F3) | Đạt/không đạt, không phụ thuộc cách đo thời gian |
| **Kết quả đo loại NAT** (C2) của ba mạng | Phép đo độc lập, vẫn giá trị |
| **Phát hiện: IPv4 qua TURN, IPv6 đi thẳng cùng hai mạng 4G** | Kết luận định tính, rất quan trọng, chỉ cần lặp thêm cho đủ số lần |
| **Phân tích trần tốc độ `32 KB / RTT`** | Là lập luận thiết kế, nay thành **căn cứ đặt ngưỡng** ở B3 |

| Phải đo lại | Lý do |
|---|---|
| Mọi số **thời gian** (ICE, thấy nhau) | A1, A2, A3 — không cùng định nghĩa |
| Mọi số **tốc độ file** | A5 — file khác cỡ, không so sánh được |
| Mọi số **tỉ lệ gửi lại** | A6 — chỉ có một chiều |
| Toàn bộ phần **tin nhắn** | A9 — gần như chưa có |

---

## I. Quy trình đo trên hai laptop

Đo giữa **máy Huy** và **máy Khôi**, hai laptop riêng, hai mạng riêng. **Huy chịu trách nhiệm ghi nhận số liệu**; Khôi chạy app và gửi lại log.

### I.0. Nguyên tắc gốc: lệch giờ hai máy

Hai laptop **không bao giờ cùng giờ chính xác**. Lệch vài trăm ms tới vài giây là bình thường. Vì vậy:

| Loại đại lượng | Có đo được không | Ví dụ |
|---|---|---|
| Hai mốc **cùng một máy** | ✅ **Dùng được, không cần đồng bộ giờ** | K5 (`ICE create` → `Completed`), K9, F1, F2 — tất cả đều cùng máy |
| Hai mốc **khác máy** | ❌ **Không dùng**, sai số không kiểm soát | "Khôi bấm vào phòng" → "máy Huy hiện peer" |

**Toàn bộ đại lượng ở phần B đã được định nghĩa lại để chỉ dùng mốc cùng một máy.** Đây là lý do K9 được đổi từ *"người thứ hai bấm vào phòng → bên kia thấy"* thành *`ICE create` → `Da xac thuc danh tinh`* — cùng máy, cùng ý nghĩa thực tế.

Vẫn **đồng bộ giờ hai máy trước mỗi buổi đo**, nhưng chỉ để **ghép hai file log lại cho dễ đọc**, không dùng để tính đại lượng:

```powershell
w32tm /resync
w32tm /stripchart /computer:time.windows.com /samples:5 /dataonly
```

Ghi lại độ lệch còn lại vào phiếu (ô "lệch giờ"). Nếu sau này cần một số liệu xuyên máy, ít nhất biết sai số là bao nhiêu.

### I.1. Chuẩn bị trước buổi đo

**Làm một lần, cả hai máy:**

| # | Việc | Ai | Kiểm tra bằng |
|---|---|---|---|
| 1 | Hai máy **cùng một commit** | Cả hai | `git rev-parse --short HEAD` → báo cho nhau, phải trùng |
| 2 | Build xong, mở app chạy thử được | Cả hai | App mở, đăng nhập được |
| 3 | **Bộ 3 file thử giống nhau từng byte** | Huy tạo, gửi Khôi | `certutil -hashfile <file> SHA256` → hai máy phải ra cùng mã |
| 4 | Đồng bộ giờ + ghi độ lệch | Cả hai | Lệnh ở mục I.0 |
| 5 | Có kênh thoại để điều phối | Cả hai | Gọi Zalo/Messenger, giữ suốt buổi |
| 6 | Tắt ứng dụng mạng khác (YouTube, game, tải file, VPN) | Cả hai | Task Manager → tab Network |
| 7 | **BẮT BUỘC: chạy app với `-Dchat.debug=true`** | Cả hai | Dòng đầu log ghi `debug=true` |

**Vì sao bước 7 bắt buộc:** dòng `Nhan ACK id=...` ở mức `FINE`, mà `ConsoleLogging:49` chỉ bật `FINE` khi có cờ `chat.debug`. Không có cờ này thì **mất toàn bộ T3 (độ trễ tin nhắn)**. Cách chạy:

```powershell
# Cach chac chan nhat - dung cho CA HAI kieu chay.
# JAVA_TOOL_OPTIONS duoc MOI JVM doc, ke ca JVM con do javafx:run sinh ra.
$env:JAVA_TOOL_OPTIONS = "-Dchat.debug=true"

# Kieu 1: chay tu ma nguon (chay trong CUNG cua so PowerShell vua set bien tren)
mvn -pl client-javafx -am javafx:run

# Kieu 2: chay ban da cai (MSI) - cung trong cua so do
& "$env:LOCALAPPDATA\ChatP2P\ChatP2P.exe"
```

> **Không** dùng `mvn javafx:run -Dchat.debug=true` — cờ đó vào JVM của Maven, **không** vào JVM của app. Cũng **không** dùng `setx` (biến sẽ dính vĩnh viễn vào máy). Đặt biến trong cửa sổ PowerShell rồi chạy app trong **đúng cửa sổ đó**; đóng cửa sổ là biến mất.

Kiểm tra ngay sau khi mở app: dòng đầu trong `client-0.log` phải có `debug=true`. Nếu ghi `debug=false` thì **dừng lại, chạy lại cho đúng** — đo xong mới phát hiện thì phải đo lại toàn bộ.

**Tạo bộ 3 file thử** (Huy tạo một lần, rồi gửi cho Khôi để hai bên giống nhau từng byte):

| File | Cỡ chính xác | Lệnh PowerShell |
|---|---|---|
| `test-nho.bin` | 0,05 MB = 52 428 byte | `$b=New-Object byte[] 52428; (New-Object Random).NextBytes($b); [IO.File]::WriteAllBytes("test-nho.bin",$b)` |
| `test-vua.bin` | 1 MB = 1 048 576 byte | `$b=New-Object byte[] 1048576; (New-Object Random).NextBytes($b); [IO.File]::WriteAllBytes("test-vua.bin",$b)` |
| `test-lon.bin` | 10 MB = 10 485 760 byte | `$b=New-Object byte[] 10485760; (New-Object Random).NextBytes($b); [IO.File]::WriteAllBytes("test-lon.bin",$b)` |

Dùng **dữ liệu ngẫu nhiên** để không bị nén, nên tốc độ đo được là tốc độ thật.

**Làm trước mỗi buổi đo, cả hai máy — dọn log cũ** (quan trọng, nếu không sẽ lẫn số liệu buổi trước):

```powershell
# Luu log cu roi don sach
$d="$env:USERPROFILE\.chat-p2p-java\logs"
Move-Item "$d\*.log" "$d\truoc-$(Get-Date -f yyyyMMdd-HHmm)" -Force
```

### I.2. Bảng nguồn số chính thức *(đã đối chiếu code)*

Mọi dòng dưới đây **đã kiểm tra là có thật** trong code tại commit `9ddb51b`. Log nằm ở `~/.chat-p2p-java/logs/client-0.log`, đều ở mức `INFO` nên mặc định đã ghi.

| Dòng log (tìm bằng Ctrl+F) | Vị trí trong code | Dùng làm |
|---|---|---|
| `ICE create: stunServers=` | `IceP2pConnectionEstablisher:171` | **Mốc đầu** của K3, K5, K9 |
| `ICE create offer: ufrag=` | `:230` | Máy này là **bên OFFER**; mốc cuối K3 |
| `ICE create answer: ufrag=` | `:248` | Máy này là **bên ANSWER**; mốc cuối K3 |
| `ICE state changed: ... -> Running` | `:380` | **Mốc đầu** K4 |
| `ICE state changed: Running -> Completed` | `:380` | **Mốc cuối** K4, K5 |
| `ICE selected pair: local=` | `:403` | **K2** (đọc `typ host/srflx/prflx/relay`), **K11** |
| `Duong truyen toi <tên>: qua TURN relay` / `truc tiep` | `P2pChatSession:579` | Kiểm tra chéo K2 |
| `Gui public key ECDH toi peer <id> (bat dau trao khoa)` | `PeerConnection:156` | **Mốc đầu** K7 |
| `Trao khoa ECDH xong voi peer <id>` | `PeerConnection:275` | **Mốc cuối** K7, **mốc đầu** K8 |
| `Nguoi moi trong phong: <tên> - hien len giao dien` | `P2pChatSession:593` | Thời điểm peer hiện lên giao diện |
| `Da xac thuc danh tinh <tên>, fingerprint` | `P2pChatSession:1031` | **Mốc cuối** K8, **mốc cuối K9** |
| `Gui file xong toi <peer>: X MB, N manh, T s, V MB/s, gui lai M manh` | `FileTransferManager:301` | **F2** = `M / N`. Chỉ có ở **bên gửi** |
| `Nhan file xong tu <peer>: X MB, N manh, T s, V MB/s` | `FileTransferManager:581` | **F1** = `V`, **F3**. Chỉ có ở **bên nhận**, **không có** trường `gui lai` |
| `Gui tin NHOM id=<id> <N> ky tu` | `P2pChatSession:247` | Đếm số tin đã gửi (**T1** mẫu số); **mốc đầu T3**; `<N> ky tu` → **T6** |
| `Gui tin RIENG id=<id> <N> ky tu` | `:272` | Như trên, cho chat riêng |
| `Nhan tin NHOM` / `Nhan tin RIENG` | `:661` | Đếm số tin đã nhận (**T1** tử số), **T4** thứ tự, **T5** trùng lặp |
| `Nhan ACK id=<id> tu <tên>` | `:700` — **mức `FINE`** | **Mốc cuối T3**. Chỉ có khi chạy `-Dchat.debug=true` |
| `Bo qua ban trung id=<id> tu <tên> (da ACK lai)` | `:658` — **mức `FINE`** | **T5**: app đã phát hiện và loại bản trùng. Đếm số dòng này = số lần mạng nhân đôi gói mà app chặn được |
| `Gui lai <n> tin chua toi noi cho <tên> sau khi ket noi lai` | `:430` | Dấu hiệu mất kết nối giữa buổi đo → ghi vào ô "sự cố" |

**Cách tính T3:** trên **log bên gửi**, tìm cặp dòng có **cùng `id`**:

```
16:40:12.118 INFO [P2pChatSession] Gui tin NHOM id=a1b2c3d4 12 ky tu ...
16:40:12.317 FINE [P2pChatSession] Nhan ACK id=a1b2c3d4 tu khoi
                                   → T3 = 317 - 118 = 199 ms
```

Hai mốc **cùng một máy** nên đúng nguyên tắc I.0, không dính lệch giờ. Dấu thời gian trong log có độ chính xác **milli-giây**, đủ dùng.

**Hai điểm phải nhớ khi đọc log:**

1. **Mỗi chiều truyền file cần CẢ HAI file log**: chiều Huy → Khôi thì F2 đọc ở log Huy, F1 đọc ở log Khôi. Đây là cách sửa lỗi A6 ("không đo ở bên nhận").
2. **K5 chỉ đọc ở máy có dòng `ICE create answer`** (bên ANSWER). Nếu đọc ở máy có `ICE create offer` thì ra đại lượng khác — chính là lỗi A1 của tài liệu cũ.

### I.3. Trình tự một lần đo

Mỗi lần đo khoảng 15 phút. Huy đọc to từng bước qua kênh thoại.

| Bước | Ai làm | Việc | Ghi vào phiếu |
|---|---|---|---|
| 1 | Cả hai | Chạy script đo NAT (STUN tới Google / Cloudflare / TURN) | C2 loại NAT, C3 mạng, IP |
| 2 | Huy | Ping sang máy Khôi 10 gói (nếu thông) | **C1 RTT** |
| 3 | Cả hai | Mở app, đăng nhập, **chờ ≥ 1 phút** (trạng thái warm) | C6 = warm |
| 4 | Huy | Tạo **phòng mới**, đọc tên phòng cho Khôi | **Tên phòng** = mã của lần đo |
| 5 | Huy | Ghi **giờ đồng hồ** ngay trước khi Khôi vào phòng | Giờ bắt đầu |
| 6 | Khôi | Vào phòng | — |
| 7 | Cả hai | Chờ tới khi thấy nhau và hiện "đã xác thực" | K1 thành công/thất bại |
| 8 | Huy | Gửi **100 tin** `#001`…`#100`, cách nhau 1 s | T1, T4, T5 |
| 9 | Huy | Gửi 1 tin **4000 ký tự** | T6 |
| 10 | Huy | Gửi 3 file thử theo thứ tự nhỏ → vừa → lớn | F (chiều Huy → Khôi) |
| 11 | Khôi | Gửi lại **đúng 3 file đó** | F (chiều Khôi → Huy) |
| 12 | Cả hai | Rời phòng | — |

Lặp **3 lần**, mỗi lần **phòng mới**. Lần thứ 4 (chỉ 1 lần/trường hợp): cả hai **tắt app rồi mở lại**, làm bước 4–7 để lấy **K10 (cold)**.

### I.4. Thu log sau buổi đo

| Ai | Việc |
|---|---|
| **Khôi** | Nén **cả thư mục** `%USERPROFILE%\.chat-p2p-java\logs` → gửi Huy. **Không sửa, không cắt, không lọc file** |
| **Huy** | Nén cả thư mục log của mình |
| **Huy** | Đặt tên `TH<số>-khoi.zip` / `TH<số>-huy.zip`, lưu vào `docs/do-luong/TH<số>/`, **kèm phiếu ghi ở mục I.5** |

**Phải lấy cả thư mục, không chỉ `client-0.log`:** `ConsoleLogging:67` cấu hình `client-%g.log`, **tối đa 5 file × 5 MB, xoay vòng**. Một buổi đo có 100 tin + 6 lần truyền file ở mức `FINE` rất dễ vượt 5 MB, khi đó phần đầu buổi nằm ở `client-1.log`. Lấy thiếu file là mất số liệu.

**Về bảo mật log — đã kiểm tra code, log chia sẻ được:**

```java
// SecretLogging.java:53  — mac dinh ENABLED = false
return ENABLED ? "\"" + value + "\"" : value.length() + " ky tu";
```

Mặc định log chỉ ghi **số ký tự** của tin nhắn, **không ghi nội dung**. Mật khẩu, token, khoá phiên đều ra `***`.

⚠️ **Tuyệt đối không bật `CHAT_P2P_LOG_SECRETS=true` (hay `-Dchat.logSecrets=true`)** trong buổi đo — cờ đó ghi **nguyên văn tin nhắn, mật khẩu, token, khoá phiên** vào log, mà log này sẽ được gửi qua mạng cho nhau. Cờ đó chỉ dùng cho demo bảo mật, trên máy mình, và xoá log ngay sau đó.

**Lưu ý phân biệt hai cờ — rất dễ lẫn:**

| Cờ | Tác dụng | Trong buổi đo |
|---|---|---|
| `-Dchat.debug=true` | Bật mức `FINE` → có dòng `Nhan ACK` | ✅ **BẮT BUỘC BẬT** |
| `CHAT_P2P_LOG_SECRETS=true` | Ghi bản rõ tin nhắn, mật khẩu, khoá | ❌ **BẮT BUỘC TẮT** |

### I.5. Phiếu ghi kết quả

**Phân công ghi nhận:**

| Việc | Ai làm |
|---|---|
| Chạy kết nối, nhắn tin, gửi file | **Huy + Khôi** |
| Ghi phiếu hiện trường (những thứ **không có trong log**) | **Huy, ngay trong lúc đo** |
| Đọc log, tính K/T/F, điền bảng D1–D5, viết báo cáo cuối | **Claude** |

Phiếu hiện trường chỉ cần những ô mà **log không có**, nên rất ngắn — Huy điền ngay trong lúc đo, đừng để sau mới nhớ lại:

| Ô bổ sung | Ghi gì |
|---|---|
| Lệch giờ hai máy | Kết quả `w32tm /stripchart` |
| Tên phòng từng lần | Để tra lại trong log |
| Giờ đồng hồ bắt đầu từng lần | Để khoanh vùng trong log |
| Ai gửi OFFER / ai trả lời ANSWER | Đọc từ `ICE create offer` / `answer` |
| Sự cố bất thường | Mất mạng, app treo, phải thử lại… |

### I.6. Đại lượng **chưa** đo được trong buổi đầu

| Đại lượng | Vì sao | Xử lý |
|---|---|---|
| **T3 — độ trễ tin nhắn** | ~~Chưa đo được~~ → **ĐO ĐƯỢC NGAY**, không cần sửa code. Trừ dấu thời gian hai dòng `Gui tin … id=X` và `Nhan ACK id=X` trên cùng log bên gửi (xem I.2) | **Điều kiện duy nhất: chạy app với `-Dchat.debug=true`** (bước 7 mục I.1). Thiếu cờ này thì mất T3 |
| **K3 chính xác** | Dùng `ICE create` → `ICE create offer/answer` làm **xấp xỉ** cho "thu thập địa chỉ xong" | Chấp nhận xấp xỉ ở buổi đầu, ghi rõ là xấp xỉ. Muốn chính xác thì làm **E2** |

---

## Tóm tắt

| Nhận xét của giáo viên | Cách giải quyết trong kế hoạch này |
|---|---|
| Chưa thống nhất tiêu chí đánh giá chung | Phần **B0**: **10 đại lượng chốt** chia 3 nhóm (kết nối–bảo mật / nhắn tin / truyền file), mỗi đại lượng có định nghĩa mốc đầu–mốc cuối, nguồn số là **dòng log cụ thể**, máy đọc log, và **ngưỡng đạt**. B1–B3 giữ làm khung tham khảo |
| Các đại lượng chưa được thống nhất | Phần A chỉ ra 10 chỗ lệch; phần B chốt một định nghĩa duy nhất cho mỗi đại lượng (nổi bật: `T_ice` chỉ còn **một** nghĩa, đo cố định ở bên ANSWER) |
| Số liệu chưa so sánh được | Phần C: cùng 3 file thử, cùng 100 tin, cùng 3 lần lặp, cùng trạng thái warm, thu log cả hai máy |
| Chưa ghi nhận có hệ thống | Phần D: một mẫu bảng duy nhất D1–D5 dùng cho mọi trường hợp |
| Chưa biết đạt hay không | Phần G: trung vị 3 lần, đối chiếu ngưỡng, kết luận ba mức |

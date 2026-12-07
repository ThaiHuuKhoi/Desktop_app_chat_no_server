# Gửi Claude của Khôi

**Cách dùng:** Khôi mở Claude Code trong thư mục dự án trên máy mình, rồi **dán nguyên khối dưới đây** làm tin nhắn đầu tiên.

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
   - Tạo bộ 3 file thử bằng đúng lệnh PowerShell trong Phần A3
     (kích thước phải đúng 52428 / 1048576 / 10485760 byte).

2. Phần B — mở app đúng cách, đây là bước quan trọng nhất:
   - Dọn log cũ theo lệnh ở B1.
   - Mở app với biến môi trường, trong CÙNG một cửa sổ PowerShell:
        $env:JAVA_TOOL_OPTIONS = "-Dchat.debug=true"
        mvn -pl client-javafx -am javafx:run
   - Kiểm tra dòng đầu của ~/.chat-p2p-java/logs/client-0.log phải có debug=true.
     Nếu là debug=false thì DỪNG, sửa lại rồi mở app lại. Thiếu cờ này là mất
     2 trong 10 đại lượng, cả buổi đo phải làm lại.

3. Phần C — lúc đo: mình tự dùng app (vào phòng, nhận tin, nhận file, gửi lại
   3 file đó). Bạn không cần làm gì, chỉ nhắc mình nếu mình bỏ sót bước nào.

4. Phần D — cuối buổi, chạy đúng một lệnh (chạy TRƯỚC khi mình đổi mạng):
        powershell -ExecutionPolicy Bypass -File docs\do-luong\thu-thap.ps1 -Ten khoi
   Rồi báo mình đường dẫn file zip để mình gửi cho Huy.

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

## Ghi chú cho Huy

- Khối trên cố ý **không** nhắc tới đường dẫn `ĐATN` — đó là vấn đề riêng của máy bạn.
- Chỗ dễ sai nhất ở máy Khôi là **cờ `debug=true`**, nên khối trên nhấn mạnh và yêu cầu kiểm tra bằng chứng cứ (đọc dòng đầu log), không chỉ "chạy lệnh này".
- Khối trên nói rõ Claude bên Khôi **không** tính số liệu — để tránh hai bên tính theo hai cách khác nhau rồi số không khớp. Việc tính gom về một chỗ.

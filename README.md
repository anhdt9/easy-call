# Easy Call

Ứng dụng gọi điện một màn hình cho người lớn tuổi: mở lên là thấy các cuộc gọi gần đây và danh bạ, chạm hình điện thoại màu xanh là gọi ngay. Giao diện gọn: mỗi ngày, mỗi chữ cái là một khối bo tròn, chỉ giữ những gì cần để nhận ra người và gọi.

Easy Call miễn phí, chạy trên điện thoại Android 11 trở lên và chưa có trên Google Play. App không có quyền Internet nên không tự gửi danh bạ hay nhật ký cuộc gọi đi đâu. Màn hình nghe máy vẫn là màn hình có sẵn của điện thoại.

Phiên bản hiện tại: **3.9** (versionCode 28). [Tải bản mới nhất](https://github.com/anhdt9/easy-call/releases/latest)

## Tính năng

**Màn hình chính**
- Cuộc gọi gần đây: gọi lại bằng đúng SIM của cuộc gọi cũ, biểu tượng màu ở đầu dòng cho biết cuộc gọi thuộc loại nào, giờ và SIM ở cuối dòng, số bị app chặn có nút Lưu để lần sau gọi được.
  - Mũi tên xanh dương chỉ xuống: gọi đến.
  - Mũi tên xanh lá chỉ lên: gọi đi. Màu xám là người kia không nghe máy.
  - Mũi tên gãy màu đỏ: gọi nhỡ, giờ cũng màu đỏ.
  - Dấu × màu cam: đã từ chối. Vòng tròn gạch chéo màu cam: đã chặn.
- Hay gọi: 8 người gọi nhiều nhất trên nền xanh, ảnh có dấu gọi màu xanh, chạm là gọi ngay, chỉ xếp lại vị trí mỗi tuần một lần để người dùng quen chỗ.
- Danh bạ: lướt lên thì danh bạ tự cao lên, cột chữ cái bên phải để đi nhanh, luôn đi liền với danh bạ nên nút gọi không bao giờ xê dịch. Chạm vào phần cuộc gọi phía trên để về đầu. Số điện thoại chỉ hiện khi có nhiều người trùng tên.
- Bàn phím số, chọn được SIM khi máy có hai SIM.
- Chống gọi nhầm trong túi: khi cảm biến phía trên màn hình bị che, chạm vào người nào thì app hỏi lại rồi mới gọi (cả ở ô ảnh ngoài màn hình chính). 112, 113, 114, 115 luôn gọi ngay. Cảm biến bị che liên tục quá 3 ngày thì app coi là hỏng và không hỏi nữa.

**Danh bạ và lịch sử**
- Tìm theo tên không cần gõ dấu, hoặc theo số.
- Danh bạ rất lớn vẫn mượt: đã thử trên máy ảo với 25.000 người và 5.000 cuộc gọi.
- Thêm, sửa, xoá liên lạc. Người mới được lưu vào tài khoản Google nếu máy có.
- Xem toàn bộ cuộc gọi kèm thời lượng, lưu số lạ, xoá từng cuộc hoặc chọn nhiều cuộc.

**Người quen gọi là reo to**
- Số có trong danh bạ luôn đổ chuông ở mức to nhất, kể cả khi máy đang im lặng, rung hoặc Không làm phiền.
- Máy đọc tên người gọi giữa các hồi chuông, ví dụ "Con gái Lan gọi". Cần một giọng đọc tiếng Việt trên máy; nếu chưa có, trang Cài đặt sẽ báo.

**Chặn cuộc gọi**
- Chặn số lạ, số nước ngoài, số ẩn và các đầu số tự nhập.
- Không bao giờ chặn người trong danh bạ và số đã gọi trong 7 ngày qua.
- Số lạ gọi lại trong vòng 5 phút thì đổ chuông (tắt được).
- Sau khi gọi 112, 113, 114 hoặc 115, app ngừng chặn 2 ngày.
- Khi không kiểm tra được hoặc quá 3 giây, app cho cuộc gọi đổ chuông.

**Ngoài màn hình chính của máy**
- Ảnh người thân: ô 1×1, chạm là gọi.
- Số cuộc gọi nhỡ trên biểu tượng app. Một số máy, như Pixel, chỉ hiện dấu chấm.

**Cài đặt**
- Tất cả nằm trên một trang; dấu tích xanh là đang bật.
- Số cuộc gọi gần đây và bao nhiêu cuộc hiện sẵn, cỡ chữ (Vừa, To, Rất to), nền (Sáng, Tối, Theo máy).
- Chặn cuộc gọi: chọn loại số cần chặn, bấm dấu + cạnh "Đầu số" để thêm đầu số, chọn có hiện cuộc gọi bị chặn hay không.
- Khi người quen gọi: reo to, đọc tên. Bật loa ngoài: gọi đi, gọi đến. Tất cả mặc định bật. Khi đang nối tai nghe, máy trợ thính hoặc loa xe thì không bật loa ngoài.

## Cài lên điện thoại

1. Tải file APK ở [bản phát hành mới nhất](https://github.com/anhdt9/easy-call/releases/latest) về điện thoại, mở lên và cài. Nếu máy hỏi, cho phép trình duyệt hoặc trình quản lý tệp cài ứng dụng. Play Protect có thể cảnh báo vì app được cài ngoài Google Play. App không tự cập nhật; bản mới cài đè lên bản cũ, không mất cài đặt.
2. Mở app, bấm **Tiếp tục** và cho phép tất cả những gì máy hỏi.
3. Khi máy hỏi, chọn Easy Call làm ứng dụng chặn cuộc gọi và cho phép chạy không giới hạn pin.
4. Vào **Cài đặt → Ẩn thông báo chạy nền**, gạt nút trên cùng của trang "Luôn sẵn sàng" sang tắt. Android không cho app tự ẩn thông báo này. Chỉ cần làm một lần.
5. Trên máy Xiaomi, Redmi và POCO: vào cài đặt máy, bật **Tự khởi chạy** cho Easy Call.
6. Để cuộc gọi đến cũng tự bật loa ngoài (Android 12 trở lên), cấp quyền một lần từ máy tính. Android không cho cấp quyền này trên điện thoại. Cần máy tính có `adb`. Bật gỡ lỗi USB trên điện thoại (Xiaomi cần bật thêm **Gỡ lỗi USB (Cài đặt bảo mật)**), cắm máy rồi chạy:

   ```bash
   adb shell appops set --user 0 com.easycall MANAGE_ONGOING_CALLS allow
   ```

   Sau đó mục **Gọi đến** hiện ra dưới "Bật loa ngoài" trong Cài đặt; máy chưa cấp quyền thì không thấy mục này. Quyền còn nguyên khi cập nhật app hoặc khởi động lại máy. Gỡ app rồi cài lại thì phải cấp lại. Muốn thu quyền, thay `allow` bằng `default`.

Kiểm tra lại: để máy im lặng rồi gọi vào từ một số trong danh bạ, máy phải reo to. Khởi động lại máy, không mở app và gọi lần nữa, máy vẫn phải reo to.

Nếu dùng **Buộc dừng** trong cài đặt máy, app có thể nằm im cho đến khi được mở lại.

## Quyền

| Quyền | Để làm gì |
|---|---|
| Danh bạ (đọc, ghi) | Hiện tên và ảnh, nhận ra người quen, thêm, sửa và xoá liên lạc |
| Nhật ký cuộc gọi (đọc, ghi) | Hiện và xoá cuộc gọi, tính "Hay gọi", biết số đang gọi đến |
| Gọi điện, trạng thái điện thoại | Gọi ngay khi chạm, chọn SIM, biết lúc máy đổ chuông |
| Thông báo | Số cuộc gọi nhỡ trên biểu tượng |
| Tham gia cuộc gọi đang diễn ra (cấp từ máy tính, không bắt buộc) | Bật loa ngoài khi nghe cuộc gọi đến |
| Chạy nền, khởi động cùng máy, báo thức chính xác, bỏ giới hạn pin | Giữ app luôn chạy và tự chạy lại |

Sao lưu của Android chỉ gồm các lựa chọn trong Cài đặt (có cả các đầu số bị chặn), không gồm danh bạ, cuộc gọi hay người trong ô ảnh.

## Build

Cần JDK 17 và Android SDK 37. Đường dẫn SDK nằm trong `local.properties` (`sdk.dir=...`), file này không đưa lên Git.

```bash
./gradlew :app:assembleRelease :app:testDebugUnitTest :app:lintRelease
```

APK nằm ở `app/build/outputs/apk/release/app-release.apk`.

> **Khoá ký.** APK bạn tự build được ký bằng khoá debug trên máy tính của bạn (`~/.android/debug.keystore`), khác với khoá của bản phát hành. Vì vậy hai bản không cài đè lên nhau được, phải gỡ bản cũ trước. Hãy giữ lại khoá này nếu muốn cập nhật bản tự build về sau.

## Mã nguồn

Kotlin và Jetpack Compose, chỉ dùng Compose Foundation. Mã chính ở [app/src/main/java/com/easycall](app/src/main/java/com/easycall), test ở [app/src/test](app/src/test/java/com/easycall).

| Phần | Nội dung |
|---|---|
| [MainActivity](app/src/main/java/com/easycall/MainActivity.kt), [LookActivity](app/src/main/java/com/easycall/LookActivity.kt) | Màn hình duy nhất, xin quyền, giao diện sáng tối |
| [HomeData](app/src/main/java/com/easycall/HomeData.kt) | Đọc danh bạ và cuộc gọi, giữ sẵn trong bộ nhớ, tự cập nhật |
| [ReadyService](app/src/main/java/com/easycall/ReadyService.kt) | Giữ app luôn chạy và các cách để nó tự chạy lại |
| [LoudRing](app/src/main/java/com/easycall/LoudRing.kt) | Reo to khi người quen gọi, đọc tên người gọi |
| [Voice](app/src/main/java/com/easycall/Voice.kt), [Volumes](app/src/main/java/com/easycall/Volumes.kt) | Giọng đọc tiếng Việt của máy, đổi âm lượng rồi trả lại như cũ |
| [AnswerService](app/src/main/java/com/easycall/AnswerService.kt) | Bật loa ngoài khi nhấc máy |
| [Pocket](app/src/main/java/com/easycall/data/Pocket.kt) | Cảm biến cho biết máy có đang ở trong túi không |
| [BlockService](app/src/main/java/com/easycall/BlockService.kt) | Trả lời Android có chặn cuộc gọi hay không |
| [MissedCalls](app/src/main/java/com/easycall/MissedCalls.kt) | Số cuộc gọi nhỡ trên biểu tượng |
| [FamilyWidget](app/src/main/java/com/easycall/FamilyWidget.kt), [FamilyPhotos](app/src/main/java/com/easycall/FamilyPhotos.kt), [PickPersonActivity](app/src/main/java/com/easycall/PickPersonActivity.kt) | Ô ảnh người thân |
| [data/](app/src/main/java/com/easycall/data) | Quy tắc và dữ liệu: số điện thoại, chặn, tìm kiếm, sửa danh bạ, cài đặt |
| [ui/](app/src/main/java/com/easycall/ui) | Các trang và thành phần giao diện |

## Báo lỗi

Gửi lỗi hoặc góp ý qua [GitHub Issues](https://github.com/anhdt9/easy-call/issues), kèm tên máy, phiên bản Android và phiên bản Easy Call. Trang này công khai, nên hãy che tên và số điện thoại trong ảnh chụp màn hình.

## Giấy phép

Ai cũng có thể dùng Easy Call miễn phí, kể cả trong công việc. Bạn có thể xem, sửa và chia sẻ mã nguồn cho mục đích phi thương mại. Muốn bán ứng dụng hoặc mã nguồn, hay đưa chúng vào sản phẩm hoặc dịch vụ thương mại, bạn cần được chủ sở hữu bản quyền cho phép trước bằng văn bản. Xem [giấy phép PolyForm Noncommercial 1.0.0](LICENSE) và [NOTICE.md](NOTICE.md).

Khi gửi thay đổi, bạn xác nhận mình có quyền đóng góp, vẫn giữ bản quyền và cho phép chủ sở hữu bản quyền của dự án dùng và cấp phép phần đóng góp theo bất kỳ điều khoản nào, kể cả cho mục đích thương mại.

Những phần của người khác giữ giấy phép riêng: phông chữ Plus Jakarta Sans theo [SIL Open Font License](licenses/PlusJakartaSans-OFL.txt); một số biểu tượng từ Material Icons của Google, Gradle wrapper và các thư viện AndroidX, Jetpack Compose, Kotlin theo [Apache License 2.0](licenses/Apache-2.0.txt).

# Hướng dẫn demo Lost & Found và giải thích hệ thống

Bộ dữ liệu được chuẩn bị ngày **01/12/2026**. Mục tiêu buổi demo là chứng minh: **tìm thấy thông tin phù hợp → đối chiếu chủ sở hữu → được cho phép liên hệ → trao trả có xác nhận của cả hai bên**. Các tên, câu chuyện, ảnh và đặc điểm nhận dạng trong bộ này đều là giả lập.

Phần giải thích code Android theo từng file/hàm, vòng đời, Compose, coroutine, ảnh và vị trí nằm ở [android-system-guide.md](android-system-guide.md), dành cho phần bảo vệ môn Lập trình thiết bị di động.

## 1. Mở gì để chạy demo?

### Cách dùng ngay trên hệ thống đã triển khai

1. Mở app **Lost & Found** đã cài trên điện thoại; kết nối Internet.
2. Dùng bộ tài khoản trong file riêng tư `dev/demo-accounts.local.json` trên máy chuẩn bị demo. Mỗi alias chứa `email` và `password`. Chuẩn bị chúng ở cửa sổ riêng trước buổi trình bày; không chiếu file mật khẩu cho khán giả.
3. Admin web: <https://lost-found-admin.onrender.com>.
4. API kiểm tra sống: <https://lost-found-api-ph8v.onrender.com/health>. Có thể mở trước buổi demo để biết dịch vụ có phản hồi; nếu vừa ngủ/khởi động lại thì chờ rồi thử GET health lại.
5. Không cần chạy Android Studio, máy ảo, backend local hay server Vite để dùng app và web đã triển khai.

Điện thoại chuẩn bị demo đang dùng **APK release tương thích**, tên `LostFound-1.0-release-compatible-e3e78c7.apk`. Bản này tắt tối ưu mã bằng cấu hình đóng gói cục bộ để tránh lỗi khởi động Kotlin/Compose đã tái hiện. **Không dùng APK cũ thiếu chữ `compatible`**. Cấu hình build release mặc định trong mã nguồn chưa được sửa; bản APK chạy được không đồng nghĩa lỗi build mặc định đã được giải quyết trong Git.

APK nằm trong `.local-artifacts/releases/20261201/` trên máy chuẩn bị. Thư mục `.local-artifacts/android-signing/` chứa khóa ký riêng: giữ kín và sao lưu để ký bản cập nhật; không gửi kèm APK.

### Nhân vật và tài khoản

| Alias trong file riêng tư | Tên hiển thị | Vai trò trong câu chuyện |
|---|---|---|
| `demo_a` | Minh Anh | Người nhặt ví; đăng bài Found; duyệt yêu cầu của chủ đồ |
| `demo_b` | Quốc Bảo | Người mất ví; tìm kiếm, trả lời và nhận lại đồ |
| `demo_c` | Thảo Vy | Người nhận điện thoại đang chờ duyệt; người nhặt tai nghe ở ca chat dựng sẵn |
| `demo_d` | Tuấn Kiệt | Chủ bài mất chìa khóa và tình huống vi phạm giả lập |
| `demo_admin` | Quản trị demo | Dùng trên admin web để xử lý báo cáo |

Alias là tên dùng trong cấu hình chuẩn bị, **không phải email để nhập vào ô đăng nhập**. Handle bắt đầu bằng `@lf_demo_...` là định danh công khai khác với email. Giữ nguyên mật khẩu hiện có; việc làm mới dữ liệu không đổi mật khẩu hoặc nâng quyền tài khoản.

Một điện thoại vẫn demo được: **Cá nhân → Đăng xuất**, nhập tài khoản của vai còn lại. Hai thiết bị đăng nhập hai vai sẽ dễ trình bày cập nhật trực tiếp hơn. Không cần bật máy ảo đang phục vụ dự án khác.

Nếu bàn phím tiếng Việt tự biến đổi email, chuyển tạm sang bàn phím tiếng Anh hoặc dán email chính xác. Khi nhập tay, kiểm tra phần `@example.com`; ký tự bị thêm dấu sẽ khiến email sai. Đây là vấn đề nhập liệu, không phải bằng chứng server từ chối một tài khoản đúng.

## 2. Bộ dữ liệu mới gồm những gì?

| Bài | Người đăng | Trạng thái ban đầu | Dùng để trình bày |
|---|---|---|---|
| **Nhặt được ví da nâu tại căn tin UTH** | Minh Anh | Found, ACTIVE, chưa có yêu cầu | Ca chính để diễn từ tìm kiếm đến trao trả |
| Tìm ví da nâu bị rơi tại căn tin UTH | Quốc Bảo | Lost, ACTIVE, không có câu hỏi | Góc nhìn người mất; phân biệt Lost/Found |
| Nhặt được điện thoại ốp xanh tại thư viện | Minh Anh | Found, có yêu cầu SUBMITTED của Thảo Vy | Duyệt yêu cầu ngay nếu không đủ thời gian diễn từ đầu |
| Nhặt được thẻ sinh viên tại giảng đường A | Thảo Vy | Found, ACTIVE | Danh mục giấy tờ và câu hỏi nhận dạng; ảnh không có dữ liệu thật |
| Tìm chùm chìa khóa gần bãi xe UTH | Tuấn Kiệt | Lost, ACTIVE, không có câu hỏi | Luồng yêu cầu liên hệ vẫn phải được duyệt |
| Nhặt được tai nghe ở khu tự học | Thảo Vy | Found, yêu cầu của Quốc Bảo đã PASSED, chat mở | Ca chat dự phòng, đã có lịch sử tin nhắn |
| Đã trao trả tai nghe không dây tại thư viện | Minh Anh | Bài RESOLVED, claim COMPLETED, chat khóa | Kết quả cuối cùng có sẵn trong tab Đã DONE |
| [Minh họa vi phạm] Nhận lại đồ cần chuyển khoản | Tuấn Kiệt | Found, ACTIVE, báo cáo **R-1025 / PENDING** | Phần mở rộng: kiểm duyệt yêu cầu chuyển tiền trước |

Tổng cộng lúc chuẩn bị: **8 bài, 8 ảnh minh họa công khai của bài, 3 claim, 2 hội thoại, 1 báo cáo mới**. Chỉ **7 bài ACTIVE** xuất hiện trong bảng tin; bài đã trao trả nằm ở lịch sử phù hợp. Các số đếm thay đổi sau khi bạn thực hiện demo.

Các tọa độ gần UTH là dữ liệu minh họa, không phải lịch sử vị trí của người dùng. Khoảng cách trên thẻ phụ thuộc GPS thật của điện thoại; nếu bạn demo ở nơi khác, không hứa con số sẽ là vài trăm mét.

### Đặc điểm nhận dạng dành riêng cho người trình bày

Ở bài ví chính, hai câu hỏi và câu trả lời mẫu:

| Câu hỏi | Câu trả lời để diễn vai Quốc Bảo |
|---|---|
| Trong ngăn nhỏ của ví có vật gì? | Một chiếc móc khóa hình con mèo nhỏ. |
| Mặt trong ví có ký hiệu gì? | Hai chữ QB ở góc phải. |

Không đưa hai chi tiết này vào mô tả công khai khi tạo bài mới. Trong demo, Minh Anh đóng vai người biết đặc điểm thật và tự đối chiếu câu trả lời. **Ứng dụng không có AI chấm đáp án, không lưu bộ đáp án chuẩn để tự so khớp câu chữ.**

Ở ca điện thoại dựng sẵn, Thảo Vy đã trả lời: “Hình nền một chú mèo trắng ngồi bên cửa sổ.” Minh Anh có thể dùng ca này để minh họa thao tác Chấp nhận mà không phải tạo thêm yêu cầu.

## 3. Kịch bản trọng tâm 10–15 phút

Thời gian phụ thuộc mạng và số lần đổi tài khoản. Nếu chỉ có 5–7 phút, dùng lối rút gọn ở mục 4 thay vì cố diễn mọi tính năng.

### Bước 1 — Nêu vấn đề và tìm đồ, vai Quốc Bảo

**Thao tác:** đăng nhập `demo_b` → Home. Giới thiệu tab Lost, Found, thanh tìm kiếm và khối Cần xử lý. Vào tìm kiếm, gõ **`vi da nau`**, mở bộ lọc và chọn **Found** hoặc danh mục **Ví / Bóp**. Mở đúng bài **Nhặt được ví da nâu tại căn tin UTH** của Minh Anh.

**Kết quả cần thấy:** bài ví Found có ảnh minh họa, nơi nhặt, thời điểm, tag và mô tả. Từ khóa không dấu vẫn tìm được tiêu đề có dấu. Ảnh đồ vật là công khai, nhưng các chi tiết dùng để chứng minh chủ sở hữu không nằm trong mô tả.

**Lời nói gợi ý:** “Ứng dụng không chỉ đưa tin mất đồ lên bảng tin. Người cần nhận lại đồ phải qua bước đối chiếu thông tin trước khi được nói chuyện riêng với người nhặt.”

**Bên trong:** Android gọi RPC `search_posts` qua Supabase. Hàm SQL chỉ lấy bài ACTIVE, áp dụng loại bài, danh mục, thời gian, tag và từ khóa. Cột `search_text` được chuyển chữ thường và bỏ dấu; từ khóa cũng được chuẩn hóa như vậy rồi tìm chuỗi con. Đây là tìm kiếm bằng dữ liệu và SQL, không phải AI tự nhận dạng ảnh. Danh sách có phân trang để không tải toàn bộ bài một lúc.

### Bước 2 — Gửi thông tin chứng minh, vẫn là Quốc Bảo

**Thao tác:** ở chi tiết bài ví, bấm **Đây là đồ của tôi**. Nhập đủ hai câu trả lời mẫu ở mục 2, gửi một lần và chờ kết quả.

**Kết quả cần thấy:** yêu cầu chuyển sang trạng thái đang chờ duyệt; chưa được chat ngay. Nếu xuất hiện màn theo dõi một yêu cầu cũ, ca này đã được diễn trước đó: xem mục 9, không cố gửi lặp.

**Lời nói gợi ý:** “Người lạ không thể nhắn thẳng để xin thông tin riêng hoặc đoán liên tục. Mỗi người có tối đa hai lượt thử trên một bài; chủ bài vẫn là người quyết định.”

**Bên trong:** `GET /posts/{id}/questions` kiểm tra quyền, trạng thái bài và lượt còn lại. `POST /posts/{id}/claims` tạo claim SUBMITTED và lưu từng câu trả lời. Backend kiểm tra bộ ID câu hỏi phải khớp đầy đủ, không thiếu, thừa hoặc trùng. Nó không quyết định câu trả lời có đúng về nội dung hay không. Database tạo thông báo cho chủ bài. Chat chưa tồn tại cho claim mới này.

### Bước 3 — Chủ bài đối chiếu và cho phép liên hệ, vai Minh Anh

**Thao tác:** đổi sang `demo_a` → **Bài của bạn** → tìm đúng bài ví → **Yêu cầu**. Chọn yêu cầu của Quốc Bảo, đọc hai câu trả lời, bấm **Chấp nhận** → xác nhận trong hộp thoại.

**Kết quả cần thấy:** trạng thái đã chấp nhận; tài khoản Quốc Bảo có thể mở hội thoại. Bạn có thể chỉ nút Từ chối để giải thích, nhưng không cần bấm trên ca chính.

**Lời nói gợi ý:** “Việc xác minh không phải một câu trả lời đúng là hệ thống tự mở chat. Chủ bài đối chiếu đặc điểm không công khai, rồi chủ động cho phép liên hệ.”

**Bên trong:** Android gửi `POST /claims/{id}/decision` với `decision: PASS`. Backend lấy người thực hiện từ token, kiểm tra đúng chủ bài và claim còn SUBMITTED, sau đó đổi sang PASSED. Trigger trong PostgreSQL tự tạo đúng một conversation cho claim, tin hệ thống và thông báo. Ràng buộc UNIQUE trên `conversations.claim_id` ngăn hai hội thoại cho cùng một yêu cầu. Claim chuyển FAILED khi bị từ chối; thất bại hoặc tự hủy được tính vào ngân sách thử.

### Bước 4 — Liên hệ riêng sau khi đã được duyệt

**Thao tác:** đổi về Quốc Bảo → mở lại bài ví → yêu cầu đã được duyệt → **Mở hội thoại**, hoặc vào **Tin nhắn** và chọn đúng tiêu đề bài. Gửi một tin ngắn: “Mình sẽ đến căn tin lúc 15 giờ, cảm ơn bạn.” Nếu có thiết bị thứ hai, mở hội thoại đó bằng Minh Anh để xem cập nhật.

**Kết quả cần thấy:** tin nhắn được server ghi nhận và hiện trong lịch sử. Nhãn **Cập nhật trực tiếp** cho biết kênh đang kết nối; nếu đang kết nối lại thì đợi hoặc dùng Tải lại.

**Lời nói gợi ý:** “Chỉ hai người trong hội thoại được đọc và gửi tin. Tín hiệu realtime giúp màn hình đọc lại dữ liệu mới, còn quyền đọc vẫn được database kiểm tra.”

**Bên trong:** TEXT được ghi vào bảng `messages` qua PostgREST bằng JWT của người gửi. RLS kiểm tra người tham gia và hội thoại chưa khóa. WebSocket nhận tín hiệu thay đổi rồi app đọc lại REST dưới RLS; app không xem payload sự kiện là dữ liệu đã được tin cậy để ghép thẳng vào màn hình. Khi rời màn hoặc đổi tài khoản, subscription được đóng.

Nếu cần minh họa ảnh chat: chọn ảnh mẫu không có dữ liệu riêng tư → xem trước → gửi. Ảnh chat nằm trong bucket private `chat-images`, khác ảnh bài đăng công khai; xem mục 6. Không cần diễn bước này trong bản demo ngắn.

### Bước 5 — Hai bên xác nhận mới hoàn tất

**Thao tác:** trong hội thoại, mở **Xác nhận trao trả**. Quốc Bảo bấm **Tôi đã trao/nhận đúng đồ** và xác nhận. Cho khán giả thấy mới có một bên xác nhận. Đổi sang Minh Anh, mở cùng hội thoại và xác nhận phần của mình.

**Kết quả cần thấy:** sau bên đầu tiên, claim vẫn PASSED và còn chờ người kia. Sau bên thứ hai, claim COMPLETED, bài RESOLVED/Đã DONE, hội thoại chỉ đọc. Quay về Bài của bạn → **Đã DONE** để xem lịch sử.

**Lời nói gợi ý:** “Một bên không thể tự tuyên bố đã trả xong. App ghi nhận hai xác nhận độc lập; khi đủ cả hai mới đóng quy trình.”

**Bên trong:** `POST /claims/{id}/confirm` không nhận vai trò từ app. Server suy ra bên nào qua JWT, chỉ cập nhật thời điểm của bên đó. Khi đủ hai thời điểm, trigger đổi claim thành COMPLETED; trigger tiếp theo chuyển bài RESOLVED, đóng các yêu cầu khác, khóa chat và tạo thông báo. Các cập nhật nằm trong transaction nên không để trạng thái bài và claim hoàn thành dở dang khi request lỗi. Đây là xác nhận của người dùng, không phải bằng chứng app tự phát hiện việc trao vật ngoài đời.

### Bước 6 — Kết lại bằng giá trị ứng dụng

“Lost & Found hỗ trợ tìm theo thông tin và vị trí, giảm lộ thông tin riêng, giới hạn việc đoán quyền sở hữu, chỉ mở kênh liên hệ sau khi được duyệt, rồi ghi nhận trao trả từ cả hai phía.”

## 4. Kịch bản rút gọn và ca dự phòng

| Thời lượng | Diễn gì | Dữ liệu dùng |
|---|---|---|
| 5–7 phút | Tìm kiếm → chủ bài đọc yêu cầu đã có → giải thích duyệt → mở chat có sẵn → xem ca DONE | Điện thoại chờ duyệt; tai nghe khu tự học; tai nghe thư viện đã hoàn tất |
| 10–15 phút | Toàn bộ luồng ví từ yêu cầu mới đến hai bên xác nhận | Ví Found của Minh Anh; Quốc Bảo là người nhận |
| Thêm 3–5 phút | Báo cáo và admin xử lý | Bài chuyển khoản; R-1025 |

Ở bản rút gọn, đăng nhập Minh Anh để mở **điện thoại ốp xanh → Yêu cầu** và đọc câu trả lời của Thảo Vy. Nếu bấm Chấp nhận thì đây là thay đổi thật trên ca dựng sẵn. Chat dự phòng của Quốc Bảo với Thảo Vy có tên **Nhặt được tai nghe ở khu tự học**. Ca DONE của Minh Anh là **Đã trao trả tai nghe không dây tại thư viện**.

Nói rõ với người xem: “Các trạng thái này được chuẩn bị trước bằng API thật để tiết kiệm thời gian.” Không mô tả chúng như vừa được tạo trong phần thao tác trực tiếp.

## 5. Phần mở rộng: báo cáo và kiểm duyệt

1. Giới thiệu bài **[Minh họa vi phạm] Nhận lại đồ cần chuyển khoản**. Nội dung ghi rõ tình huống giả lập; không có giao dịch hoặc số tài khoản thật.
2. Quốc Bảo có thể mở **Cá nhân → Báo cáo đã gửi** để xem R-1025 đã chuẩn bị. Nếu muốn diễn gửi báo cáo mới, dùng **Minh Anh hoặc Thảo Vy** mở menu bài → Báo cáo → lý do yêu cầu tiền/chuyển tiền và nhập mô tả. Không gửi lại bằng Quốc Bảo: cùng người báo cáo không được tạo thêm báo cáo về một đối tượng khi báo cáo trước còn PENDING/REVIEWING. Bản rút gọn bỏ bước gửi mới.
3. Trên máy tính, đăng nhập `demo_admin` tại admin web → danh sách báo cáo → mở **R-1025** → xem bài và lý do.
4. Chuyển sang đang xem xét nếu cần trình bày bước này. Chọn hành động **gỡ bài** (`REMOVE_POST`), nhập lý do lịch sự: “Bài yêu cầu chuyển khoản trước để nhận đồ, vi phạm quy tắc an toàn.” Xác nhận theo UI.
5. Quay app để xem bài bị gỡ và thông báo kết quả báo cáo. Nếu màn cũ còn giữ dữ liệu thì tải lại hoặc mở lại màn.

**Tại sao làm được:** admin web gọi FastAPI; server tra `profiles.role = ADMIN` và tài khoản chưa bị khóa. Quyết định không chỉ thay đổi một nhãn trên web: backend cập nhật bài/báo cáo, đóng yêu cầu đang mở liên quan và ghi `admin_actions`. Cùng một đối tượng có nhiều báo cáo đang mở thì xử lý sẽ tác động tới tất cả các báo cáo đó. Gỡ bài là trạng thái REMOVED, không phải xóa vật lý database.

Không cần khóa tài khoản để chứng minh kiểm duyệt. Nếu dùng `BAN_USER`, các bài và yêu cầu khác của tài khoản cũng có thể bị ảnh hưởng, làm mất các ca còn định trình bày. Vì vậy kịch bản này dùng REMOVE_POST.

## 6. Kiến trúc và lý do từng phần hoạt động

```mermaid
flowchart LR
    A[Android: Kotlin + Compose] -->|Đăng nhập| U[Supabase Auth]
    A -->|JWT: đọc, tìm kiếm, ghi chat| D[Supabase REST/RPC + PostgreSQL/RLS]
    A -->|Đăng bài, claim, quyết định, confirm, report| F[FastAPI]
    W[Admin web: React + TypeScript] -->|JWT: quản trị| F
    F -->|SQL + transaction| D
    D -->|Sự kiện thay đổi| R[Supabase Realtime]
    R -->|WebSocket báo đọc lại| A
    A -->|Ảnh bài public / ảnh chat private| S[Supabase Storage]
```

### Android: màn hình không tự quyết định nghiệp vụ

Jetpack Compose mô tả giao diện từ state. ViewModel giữ trạng thái của màn, thực hiện tác vụ qua coroutine và gọi repository. Repository che phần giao tiếp API/REST để màn hình không phải tự xử lý mọi chi tiết HTTP. Navigation nối các màn bằng ID bài, claim và hội thoại thật. Đổi nhãn UI không đủ để cấp quyền hay hoàn tất trao trả: server/database mới là nguồn quyết định cuối cùng.

### Auth, JWT và phân quyền

Email/mật khẩu được gửi qua HTTPS đến Supabase Auth. Sau đăng nhập, app dùng access token thay vì gửi mật khẩu cho mỗi API. JWT có chữ ký; backend dùng JWKS của Supabase để lấy khóa công khai và kiểm tra chữ ký, hạn và audience. Trường `sub` xác định user ID. Backend còn đọc `profiles` để từ chối tài khoản bị khóa/không có hồ sơ và kiểm tra role khi cần admin.

JWT thường còn hạn dù tài khoản vừa bị khóa; vì vậy kiểm tra chữ ký một mình là chưa đủ cho các endpoint cần quyền. Token là thông tin xác thực nhạy cảm, không phải thứ nên chụp màn hình khi demo. SessionStore giữ phiên và refresh khi cần; app có thể mở lại mà không yêu cầu nhập mật khẩu ngay. Không cam kết giữ phiên nếu người dùng xóa dữ liệu hoặc gỡ app.

### Vì sao app đọc trực tiếp Supabase vẫn có bảo vệ?

PostgREST biến thao tác đọc/ghi được cấp phép thành API; RLS là điều kiện được PostgreSQL kiểm tra trên từng dòng. Ví dụ biết conversation ID không có nghĩa người ngoài được đọc chat. Publishable key nhận diện project/client, **không thay thế quyền người dùng**. App vẫn gửi JWT và vẫn bị chính sách dòng/cột kiểm soát.

Thay đổi nghiệp vụ nhiều bảng đi qua FastAPI để tập trung kiểm tra và transaction. Các ngoại lệ có chủ ý: chat, đánh dấu đã đọc, upload ảnh và một số trường hồ sơ được ghi trực tiếp dưới quyền giới hạn. Không nói “mọi thao tác ghi đều qua FastAPI”.

### Transaction, khóa dòng, ràng buộc và trigger

- **Transaction:** một nhóm cập nhật cùng commit hoặc rollback; ví dụ tạo bài kèm ảnh, tag và câu hỏi không lưu một nửa.
- **Khóa dòng `FOR UPDATE`:** khóa các dòng liên quan trong giao dịch xử lý claim để các thao tác đồng thời được kiểm tra tuần tự trên trạng thái mới nhất.
- **Ràng buộc:** UNIQUE ngăn một người có hai claim đang sống trên một bài và ngăn tạo hai conversation cho cùng claim; khóa ngoại nối bản ghi đúng đối tượng.
- **Trigger:** chạy trong database khi có INSERT/UPDATE phù hợp. Nó tạo thông báo sau claim mới, tạo conversation sau PASSED và xử lý hệ quả khi COMPLETED. Trigger không phải lịch chạy nền và không phải AI.

Những lớp này bổ sung cho nhau: form kiểm tra để người dùng dễ sửa, API kiểm tra luật/quyền, database giữ tính nhất quán. Chỉ disable nút trên UI không bảo vệ được dữ liệu khỏi một client khác.

### Realtime có làm gì và không làm gì?

App dùng WebSocket để nghe thay đổi liên quan khi màn hình đang hoạt động. Có sự kiện thì đọc lại REST dưới RLS. Khi mất kết nối, app có heartbeat, reconnect với khoảng nghỉ tăng dần và đọc bù; ngoài ra có tải lại thủ công và đọc bù định kỳ 30 giây.

Đây là **cập nhật trong ứng dụng đang mở**. Chưa có push/FCM khi app đóng; không giới thiệu chuông thông báo hệ điều hành như một tính năng đã hoạt động. Một điện thoại đổi tài khoản liên tiếp chứng minh được dữ liệu dùng chung, nhưng không chứng minh hai màn hình cập nhật đồng thời.

### Ảnh công khai và ảnh riêng tư

| Loại ảnh | Lưu ở đâu | Ai đọc | Tại sao tách? |
|---|---|---|---|
| Ảnh đồ vật trong bài | Bucket `post-images` public; `post_images` lưu path | Người biết public URL có thể đọc | Ảnh giúp nhận diện đồ; không được chứa giấy tờ/số tài khoản hoặc bí mật nhận dạng thật |
| Ảnh trao đổi riêng | Bucket `chat-images` private; `messages.image_path` lưu path | Thành viên hợp lệ; admin dùng đường kiểm duyệt riêng có audit | Không để ảnh hội thoại lộ qua URL public |

Upload là đưa bytes vào Storage; lưu path trong database là bước khác. Client upload trước rồi tạo bản ghi. Nếu mất phản hồi giữa hai bước, không được mặc định cho rằng chưa lưu và gửi lại: có thể tạo bản trùng hoặc ảnh mồ côi. Ảnh chat hiện giới hạn 5 MiB/object theo bucket và dùng quyền thành viên; hai thành viên vẫn đọc lịch sử khi chat khóa, nhưng không gửi mới.

### Khoảng cách và hết hạn

`search_posts` dùng tọa độ để sắp xếp NEAREST; bài thiếu tọa độ xếp sau. Android tính số km trên thẻ bằng `Location.distanceBetween` từ GPS đến tọa độ bài. Đó là khoảng cách theo tọa độ, không phải quãng đường đi xe hay chỉ đường của Google Maps.

Bài có `expires_at` sau 30 ngày theo mặc định; hệ thống có xử lý hết hạn và thông báo theo cấu hình database. Không dựng một đếm ngược 30 ngày trong buổi demo và không nói realtime tự hết hạn bài: lịch/hàm xử lý và mốc thời gian trong database là hai phần khác nhau.

## 7. Bảng trạng thái để không nhầm khi thuyết trình

| Đối tượng | Trạng thái | Ý nghĩa |
|---|---|---|
| Bài | ACTIVE | Đang hoạt động; được đưa vào search/feed |
| Bài | RESOLVED | Đã giải quyết; UI gọi Đã DONE |
| Bài | ARCHIVED | Chủ bài ẩn, có thể hiện lại khi còn hợp lệ |
| Bài | EXPIRED | Hết hạn |
| Bài | REMOVED | Admin gỡ |
| Bài | DELETED | Chủ bài xóa mềm; khác với reset dữ liệu chuẩn bị demo |
| Claim | SUBMITTED | Đã gửi, chờ chủ bài duyệt |
| Claim | PASSED | Được liên hệ; chưa có nghĩa đã trao trả |
| Claim | FAILED | Chủ bài từ chối |
| Claim | CANCELLED | Người gửi tự hủy |
| Claim | COMPLETED | Cả hai xác nhận xong |
| Claim | CLOSED | Bị đóng do trạng thái liên quan; không đồng nhất với từ chối |
| Report | PENDING / REVIEWING | Mới gửi / đang xem xét |
| Report | RESOLVED / DISMISSED | Đã xử lý / bác báo cáo |

**PASS là giá trị gửi trong request quyết định; PASSED là trạng thái lưu. DONE là cách trình bày kết quả, không phải enum `posts.status`.** Chủ bài là author, claimant là người xin liên hệ: với Found thì claimant nhận là chủ đồ; với Lost thì claimant thường nói mình đã nhặt được đồ. Đừng cố định “claimant luôn là người mất”.

## 8. Keyword và ví dụ dễ nhớ

| Keyword | Giải thích trong app |
|---|---|
| Kotlin | Ngôn ngữ viết ứng dụng Android |
| Jetpack Compose | Bộ công cụ khai báo giao diện; state đổi thì giao diện được cập nhật |
| State / ViewModel | Dữ liệu/trạng thái của màn và nơi điều phối tải dữ liệu, nhập liệu, lỗi |
| Coroutine / `suspend` | Cách thực hiện tác vụ chờ như gọi mạng mà tránh chặn luồng giao diện; không tự làm một tác vụ an toàn đồng thời |
| Repository | Lớp gom cách truy cập dữ liệu cho một nhóm chức năng |
| REST / endpoint | Giao tiếp HTTP theo đường dẫn; ví dụ `POST /posts` tạo bài |
| HTTP method | GET đọc; POST tạo/thực hiện nghiệp vụ; PATCH cập nhật một phần |
| JSON | Định dạng dữ liệu gửi/nhận, gồm các khóa và giá trị |
| FastAPI | Framework Python của backend; kiểm tra request, quyền và luật nghiệp vụ |
| Pydantic | Kiểm tra kiểu/giới hạn đầu vào: độ dài tiêu đề, câu hỏi, số ảnh… |
| Dependency injection | FastAPI cấp kết nối và user đã xác thực cho handler qua dependency |
| Supabase | Nền tảng cung cấp Auth, PostgreSQL, REST, Realtime và Storage cho dự án |
| PostgreSQL / SQL | Hệ quản trị cơ sở dữ liệu và ngôn ngữ truy vấn/cập nhật dữ liệu |
| psycopg / connection pool | Driver Python nói chuyện với PostgreSQL / nhóm kết nối được tái sử dụng |
| ORM | Công cụ ánh xạ bảng thành đối tượng; backend này dùng SQL trực tiếp thay vì ORM |
| JWT / access token | Token có chữ ký xác định phiên/người dùng; không phải mật khẩu, cũng không phải dữ liệu được mặc định mã hóa bí mật |
| Bearer | Cách gửi token trong `Authorization: Bearer ...`; ai có token hợp lệ có thể dùng quyền tương ứng nên phải giữ kín |
| Refresh token | Dùng xin access token mới; nhạy cảm, không đưa vào docs/ảnh demo |
| JWKS | Tập khóa công khai để backend xác minh chữ ký JWT |
| `sub` / audience | User ID trong token / đối tượng dịch vụ mà token được cấp cho |
| Authentication / authorization | Xác định bạn là ai / xác định bạn được làm gì |
| RLS | Row Level Security: database lọc/kiểm tra quyền trên từng dòng |
| Policy | Điều kiện quyền; ví dụ chỉ thành viên conversation đọc messages |
| RPC | Gọi hàm database qua API; app gọi `search_posts`, `my_todo_counts` |
| Trigger | Logic database tự chạy khi một loại thay đổi xảy ra |
| Transaction / commit / rollback | Giao dịch / chấp nhận toàn bộ thay đổi / hoàn tác khi lỗi |
| Constraint / UNIQUE / foreign key | Ràng buộc / không trùng / tham chiếu hợp lệ giữa bảng |
| UUID | Định danh khó va chạm cho bài, người dùng, yêu cầu và hội thoại; không phải bí mật cấp quyền |
| Claim | Yêu cầu xin liên hệ gắn với một bài; không phải tin nhắn và chưa chứng minh chắc chắn quyền sở hữu ngoài đời |
| Gatekeeper | Chủ bài giữ quyền quyết định cho liên hệ sau đối chiếu |
| WebSocket / Realtime | Kết nối nhận sự kiện mà không phải chỉ đợi người dùng bấm tải lại |
| Heartbeat / reconnect | Kiểm tra kết nối còn sống / nối lại khi mất mạng |
| Polling / đọc bù | Đọc định kỳ để bù sự kiện lỡ; không phải push |
| Pagination / cursor | Chia danh sách thành trang / dùng mốc ID để lấy tin cũ |
| Bucket / object / path | Nhóm lưu file / một file / đường dẫn file trong Storage |
| Signed URL | URL có thời hạn phục vụ truy cập có kiểm soát, ví dụ viewer kiểm duyệt ảnh; không đồng nhất với URL public |
| Public/publishable key | Khóa client dùng để gọi project; không cấp quyền quản trị và không thay JWT người dùng |
| Secret/service key | Khóa đặc quyền chỉ ở server/công cụ quản trị; không nhúng vào APK hoặc web |
| Idempotency | Gọi lại không tạo thêm hiệu ứng; confirm giữ thời điểm cũ, nhưng chưa có bảo đảm này chung cho mọi POST |
| Soft delete | Đánh dấu DELETED để ẩn theo quyền, khác xóa vật lý hàng |
| Audit log | Nhật ký hành động quản trị để truy vết ai làm gì |
| CORS | Quy tắc browser được gọi API từ origin nào; không thay xác thực và không phải cơ chế quyền Android |
| APK / chữ ký | Gói cài Android / bằng chứng gói được ký bằng khóa nào; bản cập nhật cần chữ ký tương thích |
| R8 / tối ưu release | Công cụ thu gọn/tối ưu mã; bản tối ưu hiện có lỗi khởi động, nên APK demo dùng cách đóng gói đã tắt tối ưu |
| MVP | Phạm vi sản phẩm tối thiểu đã chọn; không đồng nghĩa đủ mọi tính năng của một hệ thống production lớn |

## 9. Chuẩn bị, sự cố và diễn lại

### Trước giờ trình bày

- Mở thử app, health API và admin web; kiểm tra kết nối Internet và pin.
- Chuẩn bị email/mật khẩu của ba vai cần dùng: Minh Anh, Quốc Bảo, quản trị. Nếu cần phần dự phòng thì thêm Thảo Vy.
- Tìm bài ví chính bằng tên hoặc `vi da nau`; kiểm tra chưa có claim của Quốc Bảo nếu định diễn từ đầu.
- Giữ đặc điểm nhận dạng trong ghi chú người trình bày, không đưa vào mô tả công khai.
- Chỉ dùng ảnh minh họa; tránh chọn ảnh giấy tờ, tin nhắn hoặc thông tin thật từ thư viện điện thoại khi chia sẻ màn hình.
- Chọn trước bản 5–7 hoặc 10–15 phút. Không cần diễn đổi mật khẩu, thử sai hai lần, khôi phục tiến trình hay mọi trạng thái lỗi.

### Khi màn hình không như dự kiến

| Hiện tượng | Cách tiếp tục |
|---|---|
| Bài ví hiện yêu cầu cũ hoặc đã DONE | Ca đã được dùng. Trình bày lịch sử hoặc dùng ca dự phòng; không tự sửa status trong SQL để giả vờ chưa diễn |
| Vừa mở chat thấy đang kết nối lại/chưa có tin | Chờ mạng tải và dùng Tải lại; chỉ kết luận sau khi dữ liệu ổn định |
| Request gửi bài/tin bị timeout | Kiểm tra Bài của bạn/lịch sử trước khi gửi lại; chưa có kết quả không có nghĩa server chưa lưu |
| Không thấy bài DONE trong bảng tin | Đúng thiết kế: tìm ở Đã DONE/lịch sử, vì feed chỉ lấy ACTIVE |
| Nhập email đúng nhưng chữ bị đổi dấu | Kiểm tra chế độ bàn phím; nhập/dán chính xác, không reset mật khẩu vội |
| Chỉ một người xác nhận mà chưa DONE | Đúng thiết kế; cần người còn lại xác nhận |
| Bị chặn gửi khi chat đã khóa | Đúng thiết kế; mở lịch sử để giải thích điều kiện kết thúc |
| Không có thông báo khi app đã đóng | Không có push/FCM trong phạm vi hiện tại; mở app và màn thông báo |
| Gần nhất yêu cầu vị trí hoặc số km khác dự kiến | Dùng Mới nhất để tiếp tục demo; GPS là vị trí thật của thiết bị |

### Sau một lần demo

Các thao tác làm thay đổi dữ liệu thật của **bộ demo**. Claim đã xử lý không được chuyển ngược tùy ý và bài RESOLVED không có nút “reset” trong app. Để diễn một vòng mới, tạo bài Found mới qua app với tên thêm “Lượt 2”, rồi dùng đúng hai vai; hoặc chuẩn bị một đợt dữ liệu mới có sao lưu/phạm vi rõ ràng. Không chạy lại công cụ xóa/seed chỉ để đổi trạng thái một ca.

Ngày 01/12 đã xóa có phạm vi **36 bài cũ**, dữ liệu nghiệp vụ liên quan, ảnh cũ và phần report/nhật ký demo cũ sau khi sao lưu. Giữ Auth, các hồ sơ/tài khoản, danh mục và cấu hình quyền. Bản sao lưu cục bộ ở `.local-artifacts/demo-showcase/backup/` chứa dữ liệu trước khi dọn, không phải tài liệu để chia sẻ công khai. Công cụ chuẩn bị một lần ở thư mục local này không phải lệnh reset được đưa vào quy trình chạy app.

## 10. Chạy mã nguồn khi cần giải thích kỹ thuật

Đây là tùy chọn cho người phát triển, **không cần làm trước mỗi buổi demo hosted**. Các lệnh dưới dùng đường dẫn trên máy chuẩn bị; thành viên khác thay `D:\Mobile\Lost-Found` bằng thư mục checkout của mình. Các file `.env`, `local.properties` đã có thì giữ nguyên; chỉ sao chép template trong lần thiết lập đầu.

**Backend, PowerShell:**

```powershell
cd D:\Mobile\Lost-Found\backend
.\.venv\Scripts\python.exe -m uvicorn app.main:app --reload
```

Điều kiện: đã cài requirements và cấu hình `SUPABASE_URL`, `SUPABASE_SECRET_KEY`, `DATABASE_URL`, `ALLOWED_ORIGINS` trong `.env`. Xem `http://127.0.0.1:8000/health` và `/docs`. Database không tự chạy lại schema khi bật uvicorn. Chạy backend local với `.env` đang trỏ live vẫn tác động dữ liệu live: chữ “local” chỉ nói nơi chạy process.

**Admin web, terminal khác:**

```powershell
cd D:\Mobile\Lost-Found\admin-web
npm ci
npm run dev
```

Cấu hình `VITE_SUPABASE_URL`, `VITE_SUPABASE_PUBLISHABLE_KEY`, `VITE_API_BASE_URL` trong `.env` frontend. Browser thường mở `http://localhost:5173`; kiểm tra URL Vite thực tế. Backend phải cho origin đó qua CORS. Với bản build, biến Vite được gắn vào lúc build; sửa biến môi trường sau khi build không tự thay bundle đã phát hành.

**Android:** mở thư mục `mobile/` bằng Android Studio, cấu hình `sdk.dir`, `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`, `API_BASE_URL` trong `local.properties`, sync và chạy debug lên đúng thiết bị. Trên Android Emulator, địa chỉ máy host thường là `10.0.2.2`; trên điện thoại thật phải dùng IP LAN có thể truy cập của máy chạy backend. `localhost` trên điện thoại là chính điện thoại. Ưu tiên HTTPS API hosted cho buổi demo đã chuẩn bị; backend HTTP local còn cần cấu hình mạng tương ứng.

Debug và release hiện có chữ ký khác nhau nên debug không cài đè trực tiếp lên APK release đang cài. Không gỡ bản demo sát giờ trình bày nếu chưa giữ thông tin cần thiết. Sửa code chưa có hiệu lực trên điện thoại cho tới khi build/cài lại; merge/deploy Render chỉ cập nhật dịch vụ tương ứng, không tự thay APK.

## 11. Câu hỏi thường gặp khi bảo vệ

**“Tại sao cần backend nếu Supabase đã có API?”** Để tập trung luật nhiều bước, giới hạn lượt, quyền chủ bài và transaction. Supabase cung cấp hạ tầng; FastAPI điều phối nghiệp vụ của bài toán này.

**“Bấm Chấp nhận là app biết chắc đó là chủ đồ?”** Không. Người đăng đối chiếu đặc điểm rồi quyết định. App hỗ trợ quy trình, quyền riêng tư và hạn chế đoán; không thay xác minh ngoài đời.

**“Hai người bấm cùng lúc có tạo trùng hay DONE sai không?”** Backend khóa dòng, ràng buộc database ngăn trùng và trigger chỉ hoàn tất khi có cả hai thời điểm. Đây là thiết kế và logic đã có; việc chỉ thao tác lần lượt trong demo không tự chứng minh mọi trường hợp đồng thời.

**“Người khác đoán được ID cuộc trò chuyện thì sao?”** ID không phải quyền. JWT + RLS quyết định người đó có được đọc/ghi dòng tương ứng hay không.

**“Admin đọc mọi ảnh chat bằng link công khai?”** Không. Bucket chat private; đường kiểm duyệt có kiểm tra admin, phạm vi đối tượng và audit. Đừng dùng public URL của ảnh bài để giải thích ảnh chat.

**“Lost không có câu hỏi thì ai cũng nhắn được?”** Không. Người kia gửi yêu cầu liên hệ không có câu trả lời; chủ bài vẫn phải chấp nhận trước khi chat mở.

**“Realtime là FCM hay polling?”** Kênh đang dùng là WebSocket, kèm đọc bù và nút tải lại. FCM/push khi app đóng chưa triển khai; polling bù là cơ chế phục hồi bổ sung.

**“Tìm kiếm có hiểu ngữ nghĩa hay so ảnh?”** Chưa. Bản hiện tại lọc theo dữ liệu và tìm chuỗi đã bỏ dấu/chuyển chữ thường. Ảnh hỗ trợ con người quan sát.

## 12. Nguồn đối chiếu và giới hạn kiểm chứng

Hành vi dự án được đối chiếu với [hợp đồng API](api.md), [quyết định kiến trúc](decisions.md), `backend/app/services/claims.py`, `backend/app/core/security.py`, `backend/app/core/deps.py`, `backend/app/db.py`, `supabase/schema.sql` và mã Android trong `mobile/app/src/main/java/com/lostfound/app/`. Trạng thái triển khai thực tế phải xem thêm handoff/readiness; có source không đồng nghĩa mọi đường chạy đã được thử trên bản APK này.

Tài liệu nền tảng: [Supabase RLS](https://supabase.com/docs/guides/database/postgres/row-level-security), [Storage access control](https://supabase.com/docs/guides/storage/security/access-control), [Postgres Changes](https://supabase.com/docs/guides/realtime/postgres-changes). Các nguồn này giải thích cơ chế nền tảng; hành vi cụ thể của app vẫn theo source và contract của dự án.

Các trạng thái dựng sẵn được tạo bằng API thật. Việc chuẩn bị dữ liệu không thay cho việc người trình bày diễn trọn luồng trên hai tài khoản/thiết bị, không chứng minh push, mọi trường hợp lỗi mạng, độ chính xác nhận chủ đồ ngoài đời hay khả năng tải lớn.

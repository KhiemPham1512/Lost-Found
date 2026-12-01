# Giải thích code Android Lost & Found

Tài liệu phục vụ môn **Lập trình thiết bị di động**, tập trung vào cách ứng dụng Android chạy và cách đọc mã nguồn để giải thích khi bảo vệ. Kịch bản thao tác trên bộ dữ liệu demo nằm riêng ở [demo-guide.md](demo-guide.md).

Các đoạn code dưới trích hoặc rút gọn từ mã hiện tại; chỗ có `...` là lược phần không liên quan, không phải đoạn có thể chép nguyên để thay file. Khi cần xem đủ import, nhánh lỗi và điều kiện, mở file được dẫn. Tài liệu không sửa ứng dụng, cấu hình build hay dữ liệu demo.

## 1. Trình bày dự án theo góc nhìn môn Android

Có thể mở đầu như sau:

> “Ứng dụng của nhóm được viết bằng Kotlin, giao diện Jetpack Compose và điều hướng trong một Activity. Nhóm xử lý trạng thái giao diện, tác vụ mạng bằng coroutine, lưu phiên trên thiết bị, xin quyền vị trí, chọn và nén ảnh, khôi phục một số bản nháp và cập nhật dữ liệu theo vòng đời màn hình. Supabase và FastAPI là các dịch vụ mà Android kết nối tới để lưu dữ liệu và thực hiện nghiệp vụ.”

Các nội dung Android có thể chỉ ngay trong app:

| Nội dung môn học | Biểu hiện trong app | Nơi xem code |
|---|---|---|
| Điểm vào ứng dụng | Chạm icon → Splash → Login/Home | `LostFoundApp`, `MainActivity`, `AppNavHost` |
| UI và sự kiện | Nhập tiêu đề, chọn Lost/Found, bấm đăng | `CreatePostScreen`, `CreatePostViewModel` |
| Trạng thái và vòng đời | Đổi cấu hình, trở về màn, bản nháp chưa gửi | `ViewModel`, `rememberSaveable`, `SavedStateHandle` |
| Điều hướng | Home → chi tiết → xác minh → chat | `Routes`, `AppNavHost` |
| Bất đồng bộ | Hiện loading khi tải bài; không chặn main thread ở lớp HTTP | `Http.execute`, `viewModelScope` |
| Lưu cục bộ | Mở lại app còn phiên đăng nhập | `SessionStore` / SharedPreferences |
| Tích hợp hệ thống | Chọn ảnh bằng picker, xin quyền và lấy vị trí | `CreatePostScreen`, `LocationHelper` |
| Xử lý tài nguyên | Giảm kích thước ảnh trước upload | `ImageCompressor` |
| Mạng và dữ liệu | HTTP, JSON, JWT, phân trang, xử lý lỗi | `BackendApi`, `SupabaseRest`, repository |
| Cập nhật theo lifecycle | Chỉ nghe realtime khi màn RESUMED | `rememberRealtimeRefresh` |

Không trình bày đây là app XML + nhiều Activity/Fragment, app Room offline hay app đã có FCM. Những mô tả đó không đúng mã hiện tại.

## 2. Bản đồ source: mở file nào để giải thích?

Thư mục gốc Android là `mobile/`, module ứng dụng là `mobile/app/`.

```text
mobile/app/src/main/
├── AndroidManifest.xml             khai báo Application, Activity, quyền
├── res/                            icon, chuỗi, theme XML, quy tắc backup
└── java/com/lostfound/app/
    ├── LostFoundApp.kt              khởi tạo SessionStore
    ├── MainActivity.kt              setContent, theme, AppNavHost
    ├── ui/
    │   ├── navigation/             Routes, AppNavHost, BridgeScreens
    │   ├── auth/                   đăng nhập, đăng ký, mật khẩu
    │   ├── home/, search/, feed/   bảng tin và tải trang
    │   ├── post/                   form đăng bài và ViewModel
    │   ├── report/                 form báo cáo và saved state
    │   ├── chat/                   inbox, viewer ảnh chat
    │   ├── components/             thành phần dùng lại, realtime refresh
    │   └── theme/                  màu, typography, theme Compose
    ├── core/
    │   ├── session/                phiên đăng nhập cục bộ
    │   ├── network/                HTTP và lỗi
    │   ├── api/                    gọi nghiệp vụ FastAPI
    │   ├── supabase/               Auth, REST/Storage, Realtime
    │   ├── image/, location/       nén ảnh, lấy vị trí
    │   └── util/                   định dạng ngày, khoảng cách, lỗi
    ├── data/
    │   ├── model/                  cấu trúc dữ liệu
    │   ├── repository/             thao tác theo chức năng
    │   └── remote/                 đường API xác minh hiện có
    ├── VerifyApiScreen.kt          điều phối lấy câu hỏi/theo dõi claim
    ├── VerifyScreen.kt             UI nhập và giữ câu trả lời nháp
    ├── ClaimReviewScreen.kt        chủ bài xem và duyệt
    ├── ChatScreen.kt               chat theo conversation ID
    └── HandoverScreen.kt           xác nhận trao trả
```

`java/` là tên thư mục source set quen thuộc của Android; bên trong vẫn có thể chứa file **Kotlin `.kt`**. Không vì tên thư mục này mà nói dự án viết bằng Java.

App có hướng phân lớp UI → state holder/ViewModel → repository → lớp mạng. Tuy nhiên, **không phải mọi màn đã được chuẩn hóa thành một mô hình MVVM giống hệt nhau**: `CreatePostScreen` dùng ViewModel rõ ràng; `ChatScreen`, `VerifyApiScreen` còn quản lý một phần state và coroutine trực tiếp trong composable. Đó là cách code đang tổ chức, không nên vẽ thêm UseCase, Hilt hoặc tầng domain không có trong dự án.

## 3. Từ lúc chạm icon đến màn hình đầu tiên

### 3.1 AndroidManifest.xml là hợp đồng với hệ điều hành

Xem [AndroidManifest.xml](../mobile/app/src/main/AndroidManifest.xml). Những dòng quan trọng:

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />

<application android:name=".LostFoundApp" ...>
    <activity android:name=".MainActivity"
              android:exported="true"
              android:windowSoftInputMode="adjustResize" ...>
        <intent-filter>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LAUNCHER" />
        </intent-filter>
    </activity>
</application>
```

- `INTERNET`: cho app giao tiếp mạng; quyền này không có hộp thoại xin cấp lúc chạy như vị trí.
- `COARSE` và `FINE`: khai báo vị trí gần đúng/chính xác. Khai báo trong manifest chưa có nghĩa người dùng đã đồng ý; còn bước runtime permission.
- `.LostFoundApp`: chỉ định lớp Application riêng. Android tạo lớp này khi khởi động process ứng dụng, trước Activity đầu tiên trong luồng thông thường.
- `MAIN` + `LAUNCHER`: cho launcher biết Activity nào mở khi chạm icon.
- `exported="true"`: Activity launcher có thể được thành phần bên ngoài mở theo cấu hình; không có nghĩa người ngoài được đọc dữ liệu riêng trong app.
- `adjustResize`: yêu cầu điều chỉnh vùng cửa sổ khi bàn phím hiện; trong Compose còn có `imePadding()` và padding thanh hệ thống.

Manifest chỉ khai báo một Activity của ứng dụng. Phần lớn “màn hình” bạn chuyển qua là các **navigation destination/composable**, không phải mỗi màn tạo một Activity mới. App vẫn có XML cho tài nguyên/cấu hình; giao diện chính được dựng bằng Kotlin/Compose.

### 3.2 LostFoundApp nạp phiên trước

Trong [LostFoundApp.kt][application]:

```kotlin
class LostFoundApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SessionStore.init(this)
    }
}
```

`Application()` là lớp nền cấp ứng dụng; `onCreate` là callback Android gọi. `super.onCreate()` giữ hành vi khởi tạo của lớp cha. `SessionStore.init(this)` dùng application context để mở SharedPreferences và nạp phiên đã lưu vào state trong bộ nhớ. Vì vậy khi giao diện bắt đầu, nó đã có thể biết máy đang có phiên nào.

Không hiểu đoạn này là “tạo database trên server” hoặc “đăng nhập lại bằng mật khẩu”. Nó chỉ nạp dữ liệu phiên cục bộ; việc token còn dùng được sẽ được kiểm tra tiếp.

### 3.3 MainActivity gắn cây Compose

Trong [MainActivity.kt][activity]:

```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LostFoundTheme {
                AppNavHost()
            }
        }
    }
}
```

| Dòng/khối | Ý nghĩa | Vì sao cần |
|---|---|---|
| `ComponentActivity` | Activity có tích hợp các thành phần AndroidX | Làm host cho Compose và lifecycle |
| `savedInstanceState: Bundle?` | Trạng thái Android có thể cung cấp khi tái tạo | Nhắc rằng Activity có thể bị tạo lại; không phải mọi dữ liệu nằm mãi trong một instance |
| `enableEdgeToEdge()` | Cho nội dung vẽ theo cơ chế edge-to-edge | Các màn phải xử lý insets để tránh thanh hệ thống |
| `setContent` | Điểm gắn giao diện Compose | Thay vai trò dựng layout chính bằng `setContentView` của cách XML truyền thống |
| `LostFoundTheme` | Cấp màu/kiểu chữ/shape trong cây UI | Thành phần con dùng `MaterialTheme` để nhất quán |
| `AppNavHost()` | Dựng bộ điều hướng và destination đầu | Activity không chứa toàn bộ logic của từng chức năng |

### 3.4 Splash quyết định Login hay Home

[AuthScreens.kt][auth-ui] có `SplashScreen`. Nó dùng `LaunchedEffect(Unit)` để thực hiện kiểm tra khi effect vào composition:

1. `SessionStore.current == null` → gọi `onLoggedOut`.
2. Có phiên → gọi `SessionStore.validAccessToken()`; token sắp hết hạn thì thử refresh.
3. Token/refresh không còn hợp lệ và phiên bị xóa → Login.
4. Có lỗi mạng/server tạm thời → vẫn cho vào app; các màn sẽ hiện lỗi và cho tải lại.

Điểm 4 không có nghĩa app đã có dữ liệu offline đầy đủ. Nó chỉ tránh bắt người dùng đăng nhập lại vì một lỗi mạng tạm thời.

### 3.5 Vòng đời Activity liên quan thế nào đến code này?

| Callback/khái niệm | Ý nghĩa khi giải thích |
|---|---|
| `onCreate` | Tạo instance Activity và thiết lập giao diện; MainActivity override callback này |
| `onStart` | Activity bắt đầu có thể nhìn thấy |
| `onResume` | Activity vào trạng thái tương tác foreground phù hợp |
| `onPause` | Activity mất trạng thái tương tác cao nhất; không đồng nghĩa process đã chết |
| `onStop` | Activity không còn nhìn thấy theo lifecycle thông thường |
| `onDestroy` | Instance Activity bị hủy; không được dùng như cam kết luôn có callback cuối trước khi process bị hệ thống kết thúc |
| Configuration change | Android có thể tái tạo Activity, ví dụ đổi cấu hình màn hình; ViewModel theo scope phù hợp có thể được giữ |
| Process death | Toàn bộ object trong RAM mất; phải dựng lại từ saved state/lưu cục bộ/dịch vụ theo khả năng của từng loại dữ liệu |

Đây là các khái niệm Android để đọc code, **không phải app đang override tất cả callback trong bảng**. Compose destination cũng có lifecycle owner qua Navigation; `LocalLifecycleOwner` tại màn được dùng để gắn tác vụ realtime với owner ở vị trí đó, thay vì tự gọi mọi thứ trong các callback Activity. Rời một destination có thể hủy/dừng công việc của màn dù MainActivity vẫn đang tồn tại.

## 4. Compose: giải thích vì sao đổi state thì UI đổi

### 4.1 `@Composable`, state và recomposition

Một hàm đánh dấu `@Composable` mô tả UI từ dữ liệu đầu vào. Ví dụ ở màn đăng bài:

```kotlin
val s by vm.state.collectAsState()
```

- `vm.state` là StateFlow do ViewModel công bố.
- `collectAsState()` quan sát flow và biểu diễn nó thành Compose State.
- `by` là cú pháp delegated property; đọc `s` thay vì phải viết `.value` ở mọi chỗ.
- Khi giá trị được quan sát đổi, Compose có thể chạy lại phần composable cần cập nhật. Đó là **recomposition**.

Recomposition không phải khởi động lại app hay tạo Activity mới. Không đặt thao tác mạng trực tiếp trong thân composable rồi kỳ vọng nó chỉ chạy một lần: phần thân có thể được thực thi lại.

Đây là ý tưởng state-driven UI mà [tài liệu Compose](https://developer.android.com/develop/ui/compose/state) mô tả. Trong dự án hiện tại nhiều màn dùng `collectAsState()`; không nói code đã thay toàn bộ bằng `collectAsStateWithLifecycle()`. Việc quản lý lifecycle cho kết nối realtime được xử lý riêng ở mục 11.

### 4.2 State đi xuống, sự kiện đi lên

Ở form đăng bài, UI đọc `s.title`; khi nhập chữ thì gọi `vm.setTitle(...)`. Luồng là:

```text
Người dùng nhập
  → callback onValueChange
  → ViewModel cập nhật state
  → StateFlow phát giá trị mới
  → Compose đọc state mới
  → TextField/lỗi/nút hiển thị lại
```

Nội dung ô nhập không phải một biến độc lập nằm kín trong widget như một hộp đen. UI nhận `value` và gửi sự kiện để nơi giữ state cập nhật.

### 4.3 Các khối layout trong code

| Thành phần | Cách hiểu |
|---|---|
| `Column`, `Row`, `Box` | Xếp dọc, xếp ngang, xếp chồng/định vị trong một vùng |
| `Scaffold` | Khung chứa top bar, bottom bar và vùng nội dung |
| `Modifier` | Chuỗi cấu hình kích thước, padding, nền, click…; thứ tự modifier có thể ảnh hưởng kết quả |
| `dp` | Đơn vị bố cục độc lập mật độ điểm ảnh |
| `sp` | Đơn vị chữ có xét tỷ lệ font người dùng |
| `weight(1f)` | Phân phần không gian còn lại theo trọng số trong layout phù hợp |
| `verticalScroll` | Cho một cột nội dung cuộn |
| `LazyColumn` | Danh sách dựng nội dung theo vùng cần hiển thị, phù hợp nhiều phần tử |
| `imePadding`, `navigationBarsPadding` | Chừa không gian cho bàn phím/thanh điều hướng hệ thống |
| `contentDescription` | Mô tả ảnh/icon cho công cụ hỗ trợ tiếp cận; không phải chữ bắt buộc phải nhìn thấy |

`LazyColumn` và phân trang là hai việc khác nhau: LazyColumn giảm chi phí dựng UI; phân trang giảm lượng dữ liệu tải từ server.

## 5. ViewModel và StateFlow: đọc kỹ form đăng bài

Xem [CreatePostViewModel.kt][create-vm] và [CreatePostScreen.kt][create-ui]. Đây là ví dụ rõ nhất để trình bày cách tách UI khỏi điều phối dữ liệu.

### 5.1 `CreatePostState` là ảnh chụp trạng thái của form

Những trường quan trọng trong `data class CreatePostState`:

| Trường | Dùng làm gì |
|---|---|
| `type`, `title`, `description` | Dữ liệu người dùng đang nhập |
| `images: List<Uri>` | Các ảnh đã chọn trên thiết bị; chưa phải URL đã upload |
| `categoryId`, `tags`, `questions` | Danh mục, tag và câu hỏi cần gửi |
| `locationText`, `location` | Địa điểm người dùng đọc được và tọa độ nếu có |
| `eventTime` | Thời điểm mất/nhặt được, có múi giờ |
| `errors: Map<String, String>` | Lỗi theo ô: title, location, questions… |
| `error` | Lỗi chung của tác vụ |
| `locating`, `submitting` | Có đang lấy vị trí/gửi bài không |
| `progress` | Đang chuẩn bị, tải ảnh, đăng bài… |
| `createdPostId` | ID thật server trả về sau tạo thành công |

`data class` giúp tạo state mới bằng `copy`, thay vì phân tán nhiều biến khó theo dõi. `isFound` là thuộc tính tính từ `type == "FOUND"`, không phải một trạng thái server riêng.

### 5.2 Vì sao `_state` private nhưng `state` public?

```kotlin
private val _state = MutableStateFlow(CreatePostState())
val state = _state.asStateFlow()
```

`MutableStateFlow` cho phép sửa giá trị. Giấu nó trong ViewModel để UI không tự thay state tùy ý. `asStateFlow()` cung cấp góc nhìn chỉ đọc cho bên quan sát; đây không phải bản sao lưu xuống ổ đĩa và không phải cơ chế bảo mật server.

Ví dụ cập nhật:

```kotlin
fun setTitle(v: String) = edit("title") { it.copy(title = v) }
```

1. `v` là giá trị mới từ UI.
2. `edit("title")` bỏ lỗi cũ của trường title, chuẩn bị state nền.
3. Lambda `it.copy(title = v)` tạo state mới với tiêu đề mới; giữ các trường còn lại.
4. Hàm `edit` cập nhật flow và xóa lỗi chung cũ phù hợp.
5. UI đang quan sát nhận state mới.

### 5.3 Validate không đồng nghĩa bảo mật

`validate(s)` kiểm tra tiêu đề 3–120 ký tự, đã chọn danh mục, địa điểm 2–200 ký tự, mô tả tối đa 2000, thời gian không vượt mức cho phép, câu hỏi phù hợp Lost/Found. `submit` nhận map lỗi và đưa lại UI nếu chưa hợp lệ.

Mục đích: phản hồi ngay cạnh ô, tránh một request chắc chắn bị từ chối. Backend vẫn kiểm tra lần nữa vì client có thể bị thay đổi hoặc request được gửi từ công cụ khác.

### 5.4 Đọc từng giai đoạn của `submit(context)`

```kotlin
val s = _state.value
if (s.submitting) return
...
val errors = validate(s)
if (errors.isNotEmpty()) {
    _state.update { it.copy(errors = errors, error = "...") }
    return
}
...
_state.update { it.copy(submitting = true, ...) }
val appContext = context.applicationContext
viewModelScope.launch {
    try {
        val id = PostRepository.createPost(appContext, draft) { step ->
            _state.update { it.copy(progress = step) }
        }
        _state.update { it.copy(submitting = false, progress = null, createdPostId = id) }
    } catch (...) {
        ...
    }
}
```

- `val s = _state.value`: lấy dữ liệu form cho lượt gửi này; không để người dùng đổi ô giữa chừng rồi payload tự biến thành một bộ khác.
- `if (s.submitting) return`: chặn lần bấm lặp trong trạng thái UI hiện tại. Nó không thay thế idempotency trên server.
- Phần tag đang gõ dở được chuẩn hóa và ghép vào danh sách nếu hợp lệ, dù người dùng chưa bấm Thêm.
- `validate` lỗi → đưa map lỗi vào state và dừng trước upload.
- `PostDraft(...)`: gom dữ liệu cần gửi thành một đối tượng; `categoryId!!` ở đây dựa vào kiểm tra category trước đó. `!!` không tự làm dữ liệu an toàn: nếu bỏ validation thì có nguy cơ lỗi null.
- `submitting = true`: UI có thể khóa nút và hiển thị tiến trình; chưa phải đăng thành công.
- `applicationContext`: dùng context cấp app cho công việc ảnh thay vì giữ tham chiếu Activity có thể bị tái tạo.
- `viewModelScope.launch`: khởi chạy coroutine theo đời của ViewModel.
- Callback `step`: repository báo tiến trình để UI cập nhật mà không phải biết chi tiết upload.
- Chỉ khi có `id` server trả về mới ghi `createdPostId` và kết thúc trạng thái gửi thành công.
- Nhánh `ApiException` dịch lỗi nghiệp vụ; riêng `429` có thông báo đạt giới hạn đăng bài. Nhánh khác hiện lỗi chung và mở lại khả năng thao tác.

Trong `CreatePostScreen`:

```kotlin
LaunchedEffect(s.createdPostId) {
    s.createdPostId?.let(onCreated)
}
```

Khi ID chuyển từ null sang ID thật, effect gọi callback. `AppNavHost` nhận callback để mở chi tiết đúng bài. Form không tự đoán ID hoặc mở một bài mẫu.

Theo [Android ViewModel](https://developer.android.com/topic/libraries/architecture/viewmodel), ViewModel giữ state qua thay đổi cấu hình trong phạm vi tồn tại phù hợp. **ViewModel đơn thuần không sống qua việc hệ điều hành hủy process**; `CreatePostViewModel` hiện không có SavedStateHandle cho toàn bộ form đăng bài.

## 6. Coroutine, luồng giao diện và HTTP

### 6.1 Tại sao không gọi mạng trực tiếp trên main thread?

Main thread xử lý sự kiện và vẽ UI. Nếu chặn nó chờ mạng, màn có thể đơ và có nguy cơ ANR. Coroutine cho phép tổ chức công việc bất đồng bộ dễ đọc, nhưng **không phải cứ thêm `suspend` là code tự chạy ở luồng nền**. Điều quyết định còn là dispatcher và implementation của hàm được gọi. Xem [hướng dẫn coroutine Android](https://developer.android.com/kotlin/coroutines).

Trong [Http.kt][http]:

```kotlin
suspend fun execute(request: Request): HttpResult = withContext(Dispatchers.IO) {
    try {
        client.newCall(request).execute().use { response ->
            HttpResult(response.code, response.body?.string().orEmpty())
        }
    } catch (e: IOException) {
        ...
        throw ApiException(0, "Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.")
    }
}
```

| Đoạn | Giải thích |
|---|---|
| `suspend fun` | Hàm được gọi từ coroutine/hàm suspend, cho phép phối hợp việc chờ |
| `withContext(Dispatchers.IO)` | Chuyển khối chờ I/O sang dispatcher dành cho tác vụ I/O |
| `client.newCall(request)` | Tạo lời gọi OkHttp; client chung tái sử dụng tài nguyên kết nối |
| `.execute()` | Gọi đồng bộ trong khối IO, không phải trên main thread ở đường này |
| `.use { ... }` | Đóng response sau khi đọc, kể cả khi khối kết thúc vì lỗi |
| `HttpResult` | Tách HTTP status và body để lớp cao hơn diễn giải |
| `ApiException(0, ...)` | Mã 0 do client quy ước cho lỗi mạng; không phải HTTP status do server trả |

`Http.client` đặt connect timeout 20 giây, read/write timeout 60 giây. Dự án còn một `ApiClient` dùng HttpURLConnection với read timeout 30 giây; không nói mọi lời gọi dùng cùng timeout hoặc cùng OkHttp.

### 6.2 `launch`, scope và hủy công việc

| API | Vai trò trong dự án |
|---|---|
| `viewModelScope.launch` | Công việc do ViewModel điều phối; hủy khi ViewModel bị clear |
| `rememberCoroutineScope()` | Scope gắn với vị trí composable trong composition; dùng cho click gửi/tải lại ở chat |
| `LaunchedEffect(key)` | Coroutine effect được quản lý theo composition; key đổi thì effect cũ bị hủy và chạy effect mới |
| `async` / `await` | Trong `PostRepository.enrich`, tải nhóm thông tin ảnh/tag/tác giả/danh mục độc lập rồi ghép |
| `Mutex.withLock` | Không cho nhiều coroutine cùng thực hiện một đoạn cần tuần tự, ví dụ refresh token hoặc tải lịch sử chat |

Hủy Job không có nghĩa server hoàn tác một POST đã nhận. Lời gọi mạng đồng bộ đang chờ cũng không được bảo đảm lập tức đóng socket chỉ vì coroutine bị hủy. Vì vậy các thao tác gửi bài/tin/báo cáo có quy tắc kiểm tra kết quả chưa rõ, không chỉ dựa vào `cancel()`.

## 7. Repository và hai đường gọi dịch vụ

```mermaid
flowchart TD
    UI[Compose Screen] -->|sự kiện| VM[ViewModel hoặc state holder của màn]
    VM --> REPO[Repository]
    REPO -->|nghiệp vụ| API[BackendApi / ApiClient]
    API --> FAST[FastAPI]
    REPO -->|đọc, RPC, chat, Storage| REST[SupabaseRest]
    REST --> CLOUD[Supabase REST/Storage + RLS]
    REPO -->|kết quả| VM
    VM -->|StateFlow / Compose State| UI
```

Repository không phải một bản sao của database trên điện thoại. Ví dụ `PostRepository` biết tìm bài, ghép tên tác giả/ảnh, nén/upload ảnh và tạo bài. UI không cần tự tạo URL cho từng bảng.

### 7.1 BackendApi gửi nghiệp vụ thế nào?

Trong [BackendApi.kt][backend-api], `send(...)`:

1. Kiểm tra path bắt đầu bằng `/`.
2. Ghép `AppConfig.apiBaseUrl` với path.
3. Gắn `Accept: application/json`.
4. Nếu cần xác thực, lấy token qua `SessionStore.requireToken()` và gắn `Authorization: Bearer ...`.
5. Chuyển JSONObject thành request body; vài thao tác dùng body `oneShot`.
6. Gọi `Http.execute(...).orThrow()`; không phải 2xx thì đổi thành lỗi.
7. Đọc body thành JSONObject, hoặc object rỗng nếu body rỗng.

Ví dụ:

```kotlin
suspend fun submitClaim(postId: String, answers: JSONArray): JSONObject =
    send("POST", "/posts/$postId/claims",
         JSONObject().put("answers", answers), oneShot = true)
```

`postId` chọn bài; `answers` là dữ liệu người dùng cung cấp; **không gửi một user ID tùy ý để tự nhận vai**. Người thực hiện được server lấy từ token. `oneShot` báo body không phù hợp để tự phát lại, nhưng không phải một idempotency key hoặc chứng minh “exactly once” trên mạng.

### 7.2 SupabaseRest select/RPC/chat

Trong [SupabaseRest.kt][supabase-rest], `authed` lấy token hiện tại, gắn `apikey`, `Authorization` và `Accept`. `restUrl` dùng URL builder để mã hóa query parameter. `select` trả JSONArray; `rpc` gọi hàm SQL và trả JSON thô.

`insert` dùng header `Prefer: return=representation` và body one-shot; sau thành công đọc dòng server trả về. Nhờ vậy tin nhắn hiển thị với ID/timestamp thật, không tự tạo một bản ghi giả như thể server đã lưu.

Publishable key là cấu hình client được phép có; JWT xác định người dùng và RLS kiểm soát từng dòng. Không đặt secret/service key trong BuildConfig hoặc APK. “Có RLS” cũng không có nghĩa mọi điều kiện UI không cần kiểm tra; cả trải nghiệm phía client và quyền thật phía server đều có vai trò riêng.

### 7.3 Đường xác minh hiện có không hoàn toàn trùng đường mạng chung

[VerificationRepository.kt][verification-repo] dùng [ApiClient.kt][api-client] để lấy câu hỏi. `ApiClient` hiện dùng `HttpURLConnection`, thực hiện trong `Dispatchers.IO`, trả `Result<ApiResponse>`, đóng kết nối trong `finally`.

`Result.success(ApiResponse(...))` ở lớp này **không đồng nghĩa HTTP thành công**: status 4xx vẫn có thể nằm trong ApiResponse. Repository kiểm tra `isSuccessful` trước khi parse dữ liệu và trả `Result.failure` cho lớp UI khi cần. Khi giải thích code, phân biệt lỗi truyền tải, lỗi HTTP và lỗi parse JSON.

## 8. Đăng bài có ảnh: theo hết chuỗi gọi

Chuỗi thật để mở khi giảng viên hỏi “bấm Đăng bài thì code nào chạy?”:

```text
CreatePostScreen → CreatePostViewModel.submit
  → PostRepository.createPost
      → SessionStore.requireUserId
      → ImageCompressor.compress từng Uri
      → SupabaseRest.uploadImage
      → BackendApi.createPost
          → SessionStore.requireToken → Http.execute
      ← id của bài
  ← cập nhật createdPostId
CreatePostScreen effect → AppNavHost callback → detail/{postId}
```

Trong [PostRepository.createPost][post-repo], các biến quyết định:

```kotlin
val uid = SessionStore.requireUserId()
val uploaded = mutableListOf<String>()
var createRequested = false
```

- `uid`: thư mục ảnh phải thuộc người dùng hiện tại.
- `uploaded`: ghi lại path đã upload để xử lý dọn file khi đủ điều kiện.
- `createRequested`: phân biệt lỗi trước khi gửi tạo bài với lỗi sau khi server có thể đã nhận.

Với từng ảnh, repository nén Uri thành bytes, tạo path `$uid/${UUID.randomUUID()}.jpg`, upload rồi thêm vào `uploaded`. UUID tránh đặt trùng tên file thông thường; không phải quyền truy cập. JSON tạo bài chứa các path đã upload, tags, questions và dữ liệu form. Tọa độ được làm tròn 6 chữ số thập phân để khớp kiểu dữ liệu server.

Ngay trước gọi tạo bài, `createRequested = true`. Đây là lý do nhánh lỗi không thể đơn giản xóa mọi ảnh:

```kotlin
if (!createRequested || (e is ApiException && e.status in 400..499)) {
    SupabaseRest.removeImages(uploaded)
}
throw e
```

| Tình huống | Cách code xử lý | Lý do |
|---|---|---|
| Lỗi trước lúc gọi tạo bài | Thử dọn các ảnh đã upload | Bài chưa được yêu cầu tạo trong đường này |
| Server từ chối bằng 4xx | Thử dọn ảnh | Server đã phản hồi từ chối request |
| Timeout, 5xx, phản hồi không đọc được sau khi gửi | Giữ ảnh | Có thể bài đã lưu; xóa ảnh ngay có thể làm hỏng bài thật |

`removeImages` là best effort, bỏ qua lỗi dọn; không khẳng định mọi ảnh mồ côi đều đã được xóa. Storage và transaction tạo bài không phải một giao dịch xuyên hai dịch vụ.

## 9. Chọn ảnh và nén ảnh: phần tích hợp Android

### 9.1 Activity Result API và Uri

Trong `CreatePostScreen`:

```kotlin
val pickImages = rememberLauncherForActivityResult(
    ActivityResultContracts.PickMultipleVisualMedia(MAX_IMAGES)
) { uris -> if (uris.isNotEmpty()) vm.addImages(uris) }
```

1. Đăng ký launcher và callback theo cơ chế Activity Result.
2. Khi người dùng bấm chọn ảnh, launcher mở giao diện chọn của hệ thống theo contract.
3. Người dùng chọn xong, callback nhận danh sách `Uri`.
4. `vm.addImages` loại trùng và giới hạn tối đa 5 ảnh của form.

`Uri` là định danh nội dung, có thể là `content://...`; không được mặc định nó là đường dẫn file có thể mở bằng `File(uri.path)`. Code dùng `ContentResolver.openInputStream(uri)` để đọc dữ liệu được cấp quyền.

Luồng này không xin quyền đọc toàn bộ bộ nhớ/album trong manifest. Chat dùng contract chọn một ảnh; các cơ chế picker/fallback còn phụ thuộc phiên bản và dịch vụ trên thiết bị. App hiện không có luồng chụp camera riêng hay quyền CAMERA trong manifest; không trình bày chọn ảnh là đã viết tính năng camera.

### 9.2 ImageCompressor làm gì theo từng khối?

Xem [ImageCompressor.kt][compressor]:

1. **Đọc kích thước trước:** `inJustDecodeBounds = true` cho biết width/height mà chưa decode toàn bộ bitmap để hiển thị.
2. **Chọn `inSampleSize`:** tăng hệ số 1, 2, 4… để decode ảnh nhỏ hơn nếu ảnh gốc lớn. Điều này giảm bộ nhớ cần cho bitmap trung gian.
3. **Scale:** tính tỷ lệ theo cạnh dài; chỉ thu nhỏ khi cần để cạnh dài tối đa khoảng 1280 px, không phóng ảnh nhỏ lên vô ích.
4. **EXIF orientation:** đọc metadata và xoay các trường hợp 90/180/270 độ được code xử lý. Không khẳng định đã xử lý mọi biến thể EXIF lật gương.
5. **JPEG:** ghi vào `ByteArrayOutputStream` ở quality 80, trả ByteArray để upload.
6. **Recycle bitmap:** tránh giữ lại các bitmap trung gian không dùng nữa, với kiểm tra object để không recycle trùng.
7. Toàn bộ tác vụ ở `Dispatchers.IO` trong hàm này, tránh làm khối xử lý này trực tiếp trong callback main thread.

Ví dụ ảnh gốc 4000×3000 có bitmap chưa nén rất lớn so với file JPEG. Vì thế không chỉ “giảm vài KB upload”: đọc có sampling còn giúp tránh tăng RAM quá mức. Quality 80 không có nghĩa file luôn nhỏ hơn một dung lượng cố định; ảnh chat vẫn có kiểm tra giới hạn bytes trước gửi.

Coil (`AsyncImage`) phụ trách tải/hiển thị ảnh bất đồng bộ. Viewer ảnh chat dùng request có JWT và tắt memory/disk cache của request; đây là giảm lưu cache trong đường viewer này, không phải cam kết hệ điều hành không bao giờ giữ ảnh ở bất kỳ đâu.

## 10. Vị trí: từ quyền Android đến sắp xếp Gần nhất

Xem [LocationHelper.kt][location] và `rememberLocationRequester` trong [Feed.kt][feed].

### 10.1 Quyền khai báo và quyền runtime khác nhau

`LocationHelper.PERMISSIONS` chứa FINE và COARSE. `hasPermission` dùng `ContextCompat.checkSelfPermission` và `.any`: có một trong hai quyền thì đường lấy vị trí được phép thử. Vì vậy chỉ được quyền gần đúng vẫn có thể hoạt động, nhưng độ chính xác không giống FINE.

UI dùng Activity Result để xin quyền khi người dùng chọn tính năng cần vị trí. Nếu từ chối/tắt định vị/không lấy được dữ liệu, app có thông báo và vẫn cho nhập tên địa điểm hoặc dùng Mới nhất. Không cần xin vị trí ngay chỉ để đăng nhập.

### 10.2 Đọc `currentLocation(context)`

```kotlin
if (!hasPermission(context)) return null
val client = LocationServices.getFusedLocationProviderClient(context)
val fresh = withTimeoutOrNull(15_000) {
    suspendCancellableCoroutine<LatLng?> { cont ->
        val cancel = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancel.token)
            .addOnSuccessListener { loc ->
                cont.resume(loc?.let { LatLng(it.latitude, it.longitude) })
            }
            .addOnFailureListener { cont.resume(null) }
        cont.invokeOnCancellation { cancel.cancel() }
    }
}
```

- Chưa có quyền → null, không gọi bất chấp quyền.
- Fused Location Provider là API của Google Play services kết hợp nguồn vị trí phù hợp; không chỉ là tự viết code đọc GPS vệ tinh.
- `BALANCED_POWER_ACCURACY` chọn ưu tiên cân bằng điện năng/độ chính xác; không hứa độ chính xác tuyệt đối.
- `suspendCancellableCoroutine` chuyển API callback thành hàm có thể chờ trong coroutine.
- `resume(...)` trả kết quả cho coroutine khi Task hoàn thành.
- `invokeOnCancellation` hủy yêu cầu lấy fresh location khi coroutine bị hủy.
- `withTimeoutOrNull(15_000)` giới hạn **bước lấy vị trí mới**. Nếu không có kết quả, code còn thử `lastLocation`; không nói cả hàm luôn xong trong tối đa 15 giây.

Vị trí cache có thể cũ; code hiện không tự kiểm tuổi/độ chính xác của `lastLocation` để bảo đảm vị trí thật tại giây hiện tại. `addressOf` dùng Geocoder gợi ý địa chỉ, có thể trả null; tên địa điểm trong form vẫn có thể do người dùng nhập.

Tọa độ đưa vào tham số tìm kiếm NEAREST; số km trên thẻ dùng `Location.distanceBetween`. Đây không phải map dẫn đường, tính quãng đường giao thông hoặc theo dõi vị trí nền liên tục.

## 11. Chat và realtime gắn với lifecycle

### 11.1 Những state trong ChatScreen có ý nghĩa gì?

Xem [ChatScreen.kt][chat-screen]:

```kotlin
var chat by remember(conversationId) { mutableStateOf<Conversation?>(null) }
var messages by remember(conversationId) { mutableStateOf<List<ChatMessage>>(emptyList()) }
var draft by rememberSaveable(conversationId) { mutableStateOf("") }
var sending by remember(conversationId) { mutableStateOf(false) }
val loadMutex = remember(conversationId) { Mutex() }
```

- `chat`: thông tin đối tác, claim/bài liên quan và tình trạng khóa.
- `messages`: dữ liệu lịch sử đã tải; không phải database bền vững trên máy.
- Key `conversationId`: đổi cuộc trò chuyện thì tách state tương ứng.
- `draft` dùng saveable vì nội dung người dùng chưa gửi cần giữ qua khôi phục state được hỗ trợ.
- `sending`: chặn bấm gửi lặp trong UI và hiện tiến trình.
- `loadMutex`: các lần tải do mở màn, realtime hoặc nút Tải lại không cùng sửa cửa sổ lịch sử một lúc.

Hàm `load` đọc conversation, gọi `ChatRepository.history`, cập nhật `messages`/`older`, rồi đánh dấu đã đọc **các tin vừa tải phù hợp**. Lỗi đánh dấu đã đọc có thông báo riêng; không đồng nhất nó với mất toàn bộ lịch sử.

### 11.2 Gửi tin: chưa có phản hồi thì chưa tự kết luận thành công

Chuỗi gửi TEXT:

```text
Click Gửi → kiểm tra !sending và độ dài
  → scope.launch
  → ChatRepository.send(conversationId, content)
      → trim, kiểm 1–2000 code point
      → lấy người gửi từ SessionStore
      → kiểm tra hội thoại chưa khóa
      → SupabaseRest.insert messages
  ← dòng server trả về
  → xóa draft, tải lại cửa sổ lịch sử mới nhất
```

Nếu gửi ảnh, thay đường TEXT bằng nén ảnh → upload private → tạo dòng IMAGE. RLS là lớp quyền cuối cùng; việc UI không hiện nút gửi không đủ chống một client khác gửi trực tiếp.

Nếu timeout/không rõ kết quả, UI cảnh báo kiểm tra lịch sử trước khi gửi lại và giữ bản nháp phù hợp. Không có cơ chế idempotency chung bảo đảm gửi lại không trùng. Tin được sắp theo ID, chat tải từng cửa sổ 50 tin với cursor để lấy tin cũ; `LazyColumn(reverseLayout = true)` phối hợp hiển thị lịch sử mới ở phía dưới theo thiết kế.

### 11.3 Vì sao rời màn thì ngừng nghe?

Trong [RealtimeRefresh.kt][realtime-ui]:

```kotlin
LaunchedEffect(filters, lifecycle, owner) {
    if (filters.isEmpty() || owner == null) return@LaunchedEffect
    lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
        coroutineScope {
            val pending = Channel<Unit>(Channel.CONFLATED)
            ...
        }
    }
}
```

| Thành phần | Ý nghĩa thực tế |
|---|---|
| `filters` | Bảng/event/ID cần nghe, ví dụ messages INSERT theo conversation ID |
| `owner` | User hiện tại; đổi phiên thì effect cần được tạo lại |
| `LaunchedEffect` | Quản lý coroutine theo key/composition, không khởi tạo WebSocket tùy tiện mỗi recomposition |
| `repeatOnLifecycle(RESUMED)` | Chạy khối nghe khi lifecycle đạt RESUMED; rời trạng thái phù hợp thì hủy khối và tài nguyên liên quan |
| `Channel.CONFLATED` | Gom các tín hiệu đọc lại dồn dập; không xếp hàng một lần tải cho từng event khi đã có tín hiệu chờ |
| `rememberUpdatedState(refresh)` | Giữ callback refresh mới nhất để effect dùng callback hiện hành mà không buộc restart chỉ vì tham chiếu callback đổi |
| Kiểm tra `SessionStore.userId == owner` | Tránh lượt đọc lại tiếp tục theo người dùng cũ khi phiên đã đổi |

Khối khác nhận sự kiện từ `SupabaseRealtime().changes(filters)`, chuyển nhãn connected và đưa tín hiệu vào channel. Một coroutine đọc bù định kỳ 30 giây để phục hồi sự kiện lỡ. Luồng tiêu thụ channel mới gọi `latestRefresh()`; đó là **đọc lại dữ liệu thật qua REST/RLS**, không chèn payload WebSocket vào UI như một dòng đã được tin cậy.

`SupabaseRealtime.kt` dùng OkHttp WebSocket, protocol join/heartbeat, token hiện tại và reconnect. Màn chat nghe messages INSERT và claims UPDATE để biết khóa; inbox/thông báo có nhóm subscription riêng. Không có foreground/background Service để giữ kênh vĩnh viễn, không có FCM/push khi app đóng trong phần hiện tại.

## 12. Vòng đời và lưu trạng thái: đừng nhầm các cơ chế

| Cơ chế | Ví dụ thật | Giới hạn phải nói rõ |
|---|---|---|
| Biến Kotlin thường | Biến tạm trong một lần gọi hàm | Không tự giữ qua recomposition/tái tạo instance |
| `remember` | Chat metadata, cờ loading | Giữ qua recomposition khi vị trí/key còn phù hợp; không phải lưu bền qua Activity/process chết |
| ViewModel | Form đăng bài, SearchViewModel | Có thể sống qua thay đổi cấu hình; mất khi scope bị clear/process kết thúc |
| `rememberSaveable` | Draft chat; danh sách câu trả lời xác minh | Dùng saved-instance-state cho dữ liệu hỗ trợ, phụ thuộc task/state được Android khôi phục |
| `SavedStateHandle` | Lý do/mô tả/mã báo cáo của ReportViewModel | Lưu state nhỏ phục vụ khôi phục; không thay database hoặc hàng đợi gửi bền vững |
| SharedPreferences | SessionStore | Lưu cục bộ qua mở lại app thông thường; xóa dữ liệu/gỡ app làm mất |
| Database server | Bài, claim, tin đã lưu | Chỉ có sau khi server xử lý; cần mạng/quyền để đọc lại |

### 12.1 Câu trả lời xác minh được tách như thế nào?

Trong [VerifyScreen.kt][verify-ui]:

```kotlin
val answers = key(post.id, SessionStore.userId, questions) {
    rememberSaveable(saver = listSaver<SnapshotStateList<String>, String>(
        save = { it.toList() },
        restore = { it.toMutableStateList() }
    )) {
        mutableStateListOf<String>().apply {
            repeat(questions.size) { add("") }
        }
    }
}
```

1. `key(post.id, userId, questions)` gắn bản nháp với đúng bài, tài khoản và bộ câu hỏi; không dùng một danh sách nháp chung cho mọi bài.
2. `SnapshotStateList` là danh sách mà Compose quan sát được khi phần tử đổi.
3. `listSaver` định nghĩa cách chuyển state list thành danh sách String để lưu và dựng lại.
4. Lần đầu khởi tạo số ô trả lời bằng số câu hỏi, mỗi ô rỗng.
5. Khi Android khôi phục state phù hợp, lấy danh sách đã lưu, không tự gửi câu trả lời.

`VerifyApiScreen` đọc lại bài, claim hiện có và quyền lấy câu hỏi; nếu đã có claim đang xử lý thì hiện theo dõi trạng thái, không suy ra từ một lỗi rằng cần tự gửi thêm. ID câu hỏi từ server được ghép với từng câu trả lời trước submit.

### 12.2 Báo cáo dùng SavedStateHandle vì request có thể chưa rõ kết quả

Trong [ReportScreens.kt][report-ui], `ReportViewModel(savedState)` dựng state từ các khóa `reason`, `description`, `submissionUncertain`, `sentCode`. `setDescription(v)` ghi cả SavedStateHandle lẫn StateFlow: một nơi để khôi phục, một nơi để UI quan sát hiện tại.

Trước gửi, code lưu dấu `submissionUncertain = true`. Khi server trả thành công, ghi mã báo cáo và bỏ dấu chưa rõ. Nếu process kết thúc giữa chừng, không khôi phục thành “đang gửi” rồi tự phát lại: cần người dùng kiểm tra Báo cáo đã gửi. ViewModel được key theo user, loại đối tượng và target ID để không gán nháp đối tượng này sang đối tượng khác.

**Không hứa:** draft luôn còn sau force-stop, vuốt bỏ task, xóa app, reboot hay mọi tình huống thiếu bộ nhớ. Rotation, recomposition, Activity recreation, process death và force-stop là các tình huống khác nhau; phải nêu đúng ca đã kiểm chứng.

## 13. Phiên đăng nhập cục bộ và xử lý đổi tài khoản

Xem [SessionStore.kt][session]. Đây là phần rất phù hợp câu hỏi “app nhớ đăng nhập bằng cách nào?”.

### 13.1 SharedPreferences chứa gì?

`Session` có `accessToken`, `refreshToken`, `userId`, `email`, `expiresAt`. `init` mở `getSharedPreferences("lostfound_session", MODE_PRIVATE)` rồi `load`. `save` ghi chúng và cập nhật `_session`; `clear` xóa preferences của phiên và phát null.

Code hiện dùng **SharedPreferences trong sandbox app**, không phải Room, DataStore hoặc EncryptedSharedPreferences. Không khẳng định token đã được mã hóa bằng Android Keystore. `MODE_PRIVATE` giới hạn truy cập theo sandbox thông thường; không phải chứng minh chống mọi thiết bị root hoặc trích xuất dữ liệu.

Quy tắc `backup_rules.xml` và `data_extraction_rules.xml` loại file phiên khỏi các đường backup/transfer được cấu hình. Manifest vẫn có `allowBackup=true`; vì vậy cách giải thích đúng là **loại dữ liệu phiên cụ thể**, không phải “tắt mọi backup của app”.

### 13.2 Vì sao phải có Mutex và generation khi refresh?

`isFresh(s)` so `expiresAt - 60` với thời gian hiện tại: token còn hơn 60 giây được xem là còn mới để dùng. Khi cần refresh, `validAccessToken()`:

1. Chụp phiên hiện tại và `generation` trong vùng synchronized.
2. Token còn mới → trả ngay.
3. Vào `refreshLock.withLock` để các yêu cầu cùng phiên không refresh trùng cùng lúc.
4. Kiểm tra lại token; có thể coroutine trước đã refresh xong.
5. Kiểm tra generation: nếu logout/đổi phiên xảy ra thì không tiếp tục dùng kết quả phiên cũ.
6. Gọi SupabaseAuth.refresh, kiểm tra generation lần nữa rồi mới lưu token mới.
7. Refresh 4xx trừ 429 → xóa phiên hiện tại phù hợp; lỗi mạng/5xx/429 không mặc định xóa phiên.

`generation` tăng khi init/save phiên/clear; refresh xoay token cùng phiên không tự tăng generation. Nó giải quyết tình huống: request refresh của A đang chờ, người dùng logout rồi login B, phản hồi A về muộn. Không có bảo vệ này, app có thể lưu lại phiên A hoặc xóa nhầm phiên B vì lỗi của A.

`requireToken()` gọi đường kiểm tra trên; nếu không có token hợp lệ thì ném lỗi 401 ở client. `SessionStore.session` là StateFlow nên AppNavHost nhận biết phiên bị clear và điều hướng về Login. Chữ ký/quyền server vẫn được kiểm tra khi request thực sự tới server.

## 14. Navigation: bấm nút nào mở màn nào?

Xem [Routes.kt][routes] và [AppNavHost.kt][navigation]. Ví dụ:

```kotlin
const val DETAIL = "detail/{postId}"
fun detail(postId: String) = "detail/$postId"
```

`DETAIL` là mẫu destination; hàm `detail` tạo đường đi với ID thật. AppNavHost khai báo `navArgument("postId")`, lấy argument và truyền vào màn. Chi tiết bài không dựa vào vị trí số 0 của danh sách Home: danh sách đổi thứ tự thì vẫn mở đúng ID.

`rememberNavController()` giữ controller trong composition. `NavHost` chứa các destination; bottom bar chỉ hiện trên nhóm tab. Nút cộng mở CreatePost như một màn riêng, không phải tab thứ năm với danh sách riêng.

Hai hàm dễ được hỏi:

```kotlin
fun NavHostController.openTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
```

- `popUpTo(HOME)`: quản lý stack để Home là mốc chung.
- `saveState`/`restoreState`: cho cơ chế Navigation giữ/khôi phục state destination phù hợp khi chuyển tab; không biến mọi biến cục bộ thành lưu bền.
- `launchSingleTop`: tránh tạo thêm bản sao destination ở đỉnh stack trong trường hợp phù hợp.

`resetTo(route)` dùng `popUpTo(graph.id) { inclusive = true }` để xóa lịch sử điều hướng cũ khi login/logout. Nhờ vậy không dùng Back để quay lại màn tài khoản trước chỉ vì nó vẫn nằm trong back stack. Đây là kiểm soát điều hướng; quyền đọc dữ liệu vẫn do token/server.

Ở route báo cáo, `Uri.encode(title)` mã hóa tiêu đề đưa vào query string để dấu cách/ký tự đặc biệt không làm sai cấu trúc route. Không gửi mật khẩu hoặc token qua route.

## 15. Search, phân trang và tránh tải quá nhiều

[SearchViewModel trong SearchScreen.kt][search] có `onQuery(v)`:

```kotlin
_filters.update { it.copy(query = v) }
debounceJob?.cancel()
debounceJob = viewModelScope.launch {
    delay(400)
    feed.reload()
}
```

Ký tự mới cập nhật ô nhập ngay, nhưng việc tìm kiếm chờ 400 ms sau lần gõ cuối. Nếu gõ tiếp thì Job chờ cũ bị hủy; gọi là **debounce**. Mục đích là giảm số request khi người dùng nhập liên tục, không phải giới hạn bảo mật chống spam server.

[FeedLoader trong Feed.kt][feed] có các state khác nhau: `loading` trang đầu, `refreshing`, `loadingMore`, `error`, `loadMoreError`, `endReached`. Vì vậy lỗi tải trang tiếp có thể hiện nút thử lại ở cuối thay vì xóa danh sách đang xem.

- Trang đầu gọi `PostRepository.search(... offset = 0)`.
- Trang tiếp dùng offset theo số bài hiện có, page size 20 và loại ID đã biết trước khi nối.
- `endReached` được suy ra khi trang trả về ít hơn page size; không phải server đẩy toàn bộ database xuống máy.
- `reload` hủy Job cũ trước khi thay bộ lọc và tải trang đầu.
- `LazyColumn.items(... key = post.id)` cho Compose định danh ổn định từng bài, không dùng vị trí danh sách như danh tính.

`PostRepository.search` tạo tham số RPC, tra ID tag và gọi `search_posts`; hàm `enrich` ghép ảnh, tag, tác giả, danh mục bằng nhóm truy vấn độc lập. Có cache danh mục trong bộ nhớ process; đây chưa phải cache offline bền vững toàn bộ feed. Thuật toán tìm không dấu được thực hiện ở SQL phía server, Android gửi tiêu chí và hiển thị kết quả.

## 16. Android làm phần nào của xác minh và trao trả?

Đây là ranh giới cần nói rõ để không gán tính năng server thành tính năng Android:

| Android thực hiện | Dịch vụ/database quyết định |
|---|---|
| Dựng các ô trả lời, giữ draft, ghép question ID | Có được lấy câu hỏi không, còn lượt không, claim có hợp lệ không |
| Hiện câu trả lời cho chủ bài và gửi PASS/FAIL | Người gọi có là chủ bài không, trạng thái có cho phép không |
| Điều hướng vào conversation ID thật | Tạo conversation sau PASSED, quyền đọc/ghi chat |
| Hiện trạng thái hai bên và nút xác nhận | Người xác nhận là bên nào, đủ hai bên mới COMPLETED |
| Khóa nút/hiện chat chỉ đọc theo dữ liệu nhận được | RLS từ chối ghi khi hội thoại khóa |

[HandoverRepository.kt][handover-repo] gọi `BackendApi.confirmClaim(claimId)` và kiểm tra claim ID phản hồi khớp trước khi sử dụng. [HandoverScreen.kt][handover-ui] hỏi xác nhận rồi đọc lại trạng thái. Không gửi `isAuthor=true` hoặc `status=COMPLETED` để client tự hoàn tất.

Không có AI tự nhận dạng chủ đồ trong mã hiện tại. Android giúp nhập và hiển thị; người đăng bài đối chiếu thông tin rồi chấp nhận/từ chối. Vai trò của Android trong bài toán là xây dựng một luồng tương tác đúng, có state/lifecycle/network handling phù hợp với thiết bị di động.

## 17. Build, APK và công cụ Android

Xem [app/build.gradle.kts](../mobile/app/build.gradle.kts), [libs.versions.toml](../mobile/gradle/libs.versions.toml), `local.properties` riêng tư của máy:

| Khái niệm | Trong dự án |
|---|---|
| `applicationId` | `com.lostfound.app`: định danh gói cài trên thiết bị |
| `namespace` | Namespace cho mã/tài nguyên Android được sinh |
| `minSdk = 26` | Mức API thấp nhất khai báo hỗ trợ, tương ứng Android 8.0 |
| `targetSdk = 37` | Mức API mục tiêu để áp dụng hành vi tương thích liên quan; không phải máy bắt buộc chạy Android 37 |
| `compileSdk` | Bộ API dùng khi biên dịch; khác điều kiện thiết bị tối thiểu |
| `versionCode`, `versionName` | Số phiên bản cho hệ thống cập nhật / chuỗi phiên bản trình bày |
| Gradle / AGP | Hệ thống build / plugin bổ sung tác vụ Android |
| Compose BOM | Đồng bộ nhóm phiên bản thư viện Compose trong dependency graph |
| `BuildConfig` | Lớp sinh từ cấu hình build; không phải nơi giấu secret an toàn |
| `local.properties` | Đường SDK và cấu hình local được code build đọc; không commit giá trị riêng tư |
| Debug / release | Biến thể phục vụ phát triển / đóng gói phát hành; có thể khác chữ ký và tối ưu |
| APK signing | Ký gói bằng khóa; chữ ký tương thích cần cho cài cập nhật |
| ADB / Logcat | Giao tiếp máy tính–thiết bị / xem log phục vụ chẩn đoán |

Trên máy chuẩn bị demo, SDK ở `D:\Android\SDK`. Chọn đúng serial điện thoại khi chạy ADB, tránh tác động máy ảo của dự án khác. `adb devices -l` liệt kê thiết bị; `adb -s <serial> install -r <apk>` yêu cầu cài cập nhật tương thích. `-r` không vượt qua kiểm tra chữ ký. Gỡ app/xóa dữ liệu làm mất phiên và dữ liệu cục bộ.

Bản release tối ưu mặc định từng build thành công nhưng crash khi mở trên điện thoại với `AbstractMethodError` Kotlin/Compose. Bản `compatible` đang dùng tắt tối ưu bằng override local và đã mở được các màn chính. **Build pass không đồng nghĩa runtime pass**; bài học này nên nêu ở phần kiểm thử, không khẳng định nguyên nhân sâu trong R8 đã được sửa ở source. Tài liệu này không thay cấu hình build.

## 18. Kiểm thử nào phù hợp với phần Android?

| Loại kiểm tra | Kiểm được gì | Không tự chứng minh |
|---|---|---|
| Build và lint | Biên dịch, tài nguyên và một số vấn đề tĩnh | App không crash ở mọi đường chạy |
| Unit test JVM | Logic chạy ngoài thiết bị theo setup | Permission, picker, UI, lifecycle thật |
| Instrumentation/Compose UI | App chạy trên Android, thao tác và quan sát UI | Dịch vụ live đúng nếu test dùng mock boundary |
| HTTP boundary giả lập | Payload, lỗi, state UI trong tình huống kiểm soát | RLS và Auth live thật |
| Điện thoại + dịch vụ thật | APK thực tế kết nối được ở luồng đã thử | Mọi ROM, mọi mạng, tải lớn, mọi race condition |
| Activity recreation / process restore | Cơ chế state ở ca được tạo đúng | Force-stop và áp lực bộ nhớ tự nhiên là cùng một ca |

Các file `src/test/` là unit test, `src/androidTest/` là kiểm tra chạy trên Android. Nhiều test bổ sung hiện được giữ local theo chính sách repo, nên một checkout khác không mặc nhiên có đủ test như máy chuẩn bị. Không đưa số test cũ vào slide như thể vừa chạy lại trên APK mới.

Lượt smoke gần nhất đã kiểm tra login, mở lại giữ phiên, feed/lọc/tìm, chi tiết, form, inbox/chat, hồ sơ và thông báo ở phạm vi được ghi trong handoff. Với bộ demo mới, ca ví chính được giữ **chưa gửi claim** để trình bày từ đầu. Các trạng thái dự phòng đã tạo qua API thật không đồng nghĩa đã diễn toàn bộ thao tác bằng hai điện thoại.

## 19. Keyword Kotlin/Android dễ được hỏi khi đọc code

| Keyword | Cách giải thích đúng trong code này |
|---|---|
| `val` / `var` | Tham chiếu không gán lại / biến gán lại được; `val` không tự làm mọi object bên trong bất biến |
| `data class` / `copy` | Kiểu dữ liệu có hỗ trợ tiện ích; tạo bản với vài trường đổi |
| `object` | Singleton Kotlin, ví dụ SessionStore/PostRepository; không phải class phải khởi tạo nhiều instance |
| `String?`, `?.`, `?:`, `!!` | Nullable / truy cập khi khác null / giá trị dự phòng / ép khác null có thể crash nếu sai |
| Lambda, `it` | Hàm truyền như giá trị/callback và tên ngầm cho một tham số |
| `let`, `apply`, `use` | Xử lý một giá trị, cấu hình object, dùng tài nguyên rồi đóng theo contract tương ứng |
| `by` | Delegation; trong Compose thường đọc/ghi State qua property |
| `@Composable` | Hàm tham gia dựng cây Compose |
| Recomposition | Thực thi lại phần UI cần cập nhật từ state; khác tạo lại Activity |
| State hoisting | Chuyển nơi giữ state lên cấp phù hợp và truyền value/callback xuống |
| StateFlow / MutableStateFlow | Dòng trạng thái hiện tại có thể quan sát / bản cho phép cập nhật |
| `remember` / saveable | Giữ qua recomposition / bổ sung saved-state cho dữ liệu hỗ trợ |
| ViewModelStore | Nơi quản lý ViewModel theo owner/scope, không phải database |
| SavedStateHandle / Saver | Cơ chế state khôi phục của ViewModel / cách serialize state Compose phù hợp |
| `suspend`, coroutine | Cho phối hợp tác vụ có thể chờ; không tự đồng nghĩa một thread mới |
| Dispatcher / IO | Chọn nơi thực thi; IO phù hợp công việc chờ I/O trong đường HTTP đang dùng |
| Job / cancellation | Quản lý đời công việc; hủy không tự rollback request server |
| `Mutex` / synchronized | Phối hợp coroutine trong vùng khóa / đồng bộ đoạn truy cập dùng monitor; không phải khóa dữ liệu toàn server |
| Lifecycle / RESUMED | Đời của thành phần Android / trạng thái đang hoạt động tương tác phù hợp để nghe realtime |
| Application context | Context theo ứng dụng; tránh giữ Activity trong công việc dài khi không cần |
| Intent / launcher | Yêu cầu tương tác Android / điểm vào từ màn hình ứng dụng |
| Back stack / route | Lịch sử điều hướng / định danh destination và tham số |
| Activity Result Contract | Hợp đồng mở thao tác hệ thống và nhận kết quả như picker/permission |
| Uri / ContentResolver | Định danh nội dung / API đọc nội dung qua provider và quyền phù hợp |
| Bitmap / EXIF | Ảnh giải mã trong RAM / metadata ảnh như hướng xoay |
| Runtime permission | Người dùng cấp quyền lúc chạy; khác chỉ khai báo trong manifest |
| Fused Location / Geocoder | Lấy tọa độ từ dịch vụ vị trí / gợi ý địa chỉ từ tọa độ |
| Debounce / pagination | Chờ nhập tạm dừng rồi tìm / tải từng phần dữ liệu |
| Cache memory / offline database | Dữ liệu tạm trong RAM / dữ liệu bền vững có thiết kế offline; app chưa có tầng Room feed/chat |
| RLS / JWT | Quyền dòng phía server / token phiên mà Android gửi; không phải thuật toán Android tự cấp quyền |
| One-shot / idempotency | Body không phù hợp phát lại tự động / bảo đảm gọi lặp không tạo thêm hiệu ứng; hai khái niệm khác nhau |
| ANR / crash | App không phản hồi trong điều kiện hệ thống xác định / process gặp lỗi không xử lý; khác lỗi HTTP hiển thị trong UI |

## 20. Cách mở code và nói trong 5–8 phút khi bảo vệ

1. **Manifest → Application → MainActivity:** chỉ điểm vào, quyền và `setContent`; giải thích một Activity, nhiều destination.
2. **CreatePostScreen + ViewModel:** chỉ `collectAsState`, callback nhập tiêu đề, `copy`, validation và `submitting`.
3. **Http.execute:** chỉ `withContext(IO)`, `use`, parse status/body; trả lời vì sao UI không chờ blocking ở main thread trong đường này.
4. **PostRepository.createPost:** chỉ thứ tự nén/upload/tạo bài và `createRequested`; giải thích mất phản hồi chưa chắc là thất bại.
5. **ImageCompressor + LocationHelper:** chỉ ContentResolver, sampling/EXIF, quyền runtime và API callback chuyển sang suspend.
6. **ChatScreen + RealtimeRefresh:** chỉ draft, state, Mutex, lifecycle RESUMED và event → REST refresh.
7. **SessionStore:** chỉ SharedPreferences, StateFlow, refresh Mutex/generation; kết nối với hành vi mở lại app vẫn còn phiên.
8. **VerifyScreen hoặc ReportViewModel:** chỉ saved state và giới hạn; kết bằng điểm chưa làm như Room offline/FCM và tối ưu release mặc định.

Nếu giảng viên hỏi một dòng bất kỳ, trả lời theo bốn câu: **dữ liệu đầu vào là gì → khối này thay đổi/gọi gì → UI hoặc caller nhận gì → nếu lỗi/hủy/đổi màn thì sao**. Tránh chỉ đọc lại tên hàm hoặc nói chung “đây là MVVM nên nó chạy”.

## 21. Câu hỏi bảo vệ và câu trả lời ngắn

**“ViewModel có giữ dữ liệu khi process chết không?”** Không tự giữ. Nó hỗ trợ qua thay đổi cấu hình; muốn khôi phục state nhỏ dùng SavedStateHandle/rememberSaveable phù hợp, dữ liệu bền phải lưu ở nơi thích hợp. Form đăng bài hiện không lưu toàn bộ qua process death.

**“Tại sao có cả StateFlow lẫn remember?”** StateFlow dùng cho state holder có bên quan sát; remember giữ object/state ở vị trí UI qua recomposition. Đời và trách nhiệm khác nhau, không phải hai tên của một database.

**“Từ `suspend` đã đủ tránh ANR?”** Chưa. Phải xem công việc bên trong có blocking và chạy ở dispatcher nào. Đường Http.execute hiện chuyển sang IO; nén ảnh cũng được đưa vào khối ngoài main thread.

**“Tại sao không đưa Bitmap vào SavedStateHandle?”** Saved state dành cho lượng nhỏ dữ liệu có thể lưu phù hợp, không nên mang ảnh nặng; app giữ Uri/chuỗi ở các đường tương ứng và đọc lại nguồn khi cần, không serialize toàn bộ bitmap để giữ UI.

**“Mất mạng có gửi tin offline tự động không?”** Chưa có hàng đợi bền vững/WorkManager cho nghiệp vụ này. App giữ nháp và báo kiểm tra lịch sử; không hứa tự đồng bộ toàn bộ khi có mạng lại.

**“App đang chạy nền có nghe realtime không?”** Khối realtime gắn RESUMED sẽ bị hủy khi lifecycle không còn phù hợp. Không có push khi app đóng ở phần hiện tại.

**“Tại sao xin FINE mà vẫn dùng được khi chỉ cho approximate?”** Code kiểm có ít nhất COARSE/FINE; vị trí gần đúng vẫn có ích cho sắp xếp, nhưng không được quảng cáo độ chính xác tuyệt đối.

**“SharedPreferences có phải cơ sở dữ liệu của app?”** Là lưu key–value cục bộ cho phiên, không phải nơi chứa toàn bộ bài/tin. Database nghiệp vụ ở PostgreSQL trên dịch vụ; chưa dùng Room cho offline.

**“Đã chặn nút Gửi thì sao còn RLS?”** UI chỉ hỗ trợ người dùng. Client khác có thể gọi API; database/server phải kiểm quyền thật trên mỗi thao tác.

**“Vì sao build thành công mà mở app vẫn crash?”** Build kiểm tra và tạo gói, còn runtime chạy code trên thiết bị với thư viện/tối ưu cụ thể. Lỗi release tối ưu đã gặp là ví dụ phải kiểm APK thật; không được dùng kết quả debug để thay cho mọi kết quả release.

## 22. Chỗ đọc nguồn và giới hạn tài liệu

Các liên kết dưới dẫn tới source thật của dự án, không phải một kiến trúc đề xuất để triển khai sau. Các mô tả Android được đối chiếu thêm với [Compose state](https://developer.android.com/develop/ui/compose/state), [ViewModel](https://developer.android.com/topic/libraries/architecture/viewmodel) và [coroutine Android](https://developer.android.com/kotlin/coroutines). Muốn kiểm luật nghiệp vụ xem [api.md](api.md) và [decisions.md](decisions.md).

Tài liệu này giải thích code hiện có. Không suy ra mọi cơ chế đã được thử trên mọi Android/ROM hoặc sau mọi hình thức hủy process. Nó không thêm Room, FCM, Service, Camera, mã hóa token bằng Keystore, tự chấm xác minh hoặc tự khắc phục lỗi tối ưu release.

[application]: ../mobile/app/src/main/java/com/lostfound/app/LostFoundApp.kt
[activity]: ../mobile/app/src/main/java/com/lostfound/app/MainActivity.kt
[auth-ui]: ../mobile/app/src/main/java/com/lostfound/app/ui/auth/AuthScreens.kt
[create-ui]: ../mobile/app/src/main/java/com/lostfound/app/ui/post/CreatePostScreen.kt
[create-vm]: ../mobile/app/src/main/java/com/lostfound/app/ui/post/CreatePostViewModel.kt
[http]: ../mobile/app/src/main/java/com/lostfound/app/core/network/Http.kt
[backend-api]: ../mobile/app/src/main/java/com/lostfound/app/core/api/BackendApi.kt
[supabase-rest]: ../mobile/app/src/main/java/com/lostfound/app/core/supabase/SupabaseRest.kt
[api-client]: ../mobile/app/src/main/java/com/lostfound/app/data/remote/ApiClient.kt
[verification-repo]: ../mobile/app/src/main/java/com/lostfound/app/data/remote/VerificationRepository.kt
[post-repo]: ../mobile/app/src/main/java/com/lostfound/app/data/repository/PostRepository.kt
[compressor]: ../mobile/app/src/main/java/com/lostfound/app/core/image/ImageCompressor.kt
[location]: ../mobile/app/src/main/java/com/lostfound/app/core/location/LocationHelper.kt
[feed]: ../mobile/app/src/main/java/com/lostfound/app/ui/feed/Feed.kt
[chat-screen]: ../mobile/app/src/main/java/com/lostfound/app/ChatScreen.kt
[realtime-ui]: ../mobile/app/src/main/java/com/lostfound/app/ui/components/RealtimeRefresh.kt
[verify-ui]: ../mobile/app/src/main/java/com/lostfound/app/VerifyScreen.kt
[report-ui]: ../mobile/app/src/main/java/com/lostfound/app/ui/report/ReportScreens.kt
[session]: ../mobile/app/src/main/java/com/lostfound/app/core/session/SessionStore.kt
[routes]: ../mobile/app/src/main/java/com/lostfound/app/ui/navigation/Routes.kt
[navigation]: ../mobile/app/src/main/java/com/lostfound/app/ui/navigation/AppNavHost.kt
[search]: ../mobile/app/src/main/java/com/lostfound/app/ui/search/SearchScreen.kt
[handover-repo]: ../mobile/app/src/main/java/com/lostfound/app/data/repository/HandoverRepository.kt
[handover-ui]: ../mobile/app/src/main/java/com/lostfound/app/HandoverScreen.kt

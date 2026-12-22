<div align="center">

![Red English — English Center Management System](docs/assets/readme/hero.svg)

**Quản lý đào tạo, học phí và kết quả học tập trong một hệ thống.**

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](pom.xml)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.0-6DB33F?style=flat-square&logo=springboot&logoColor=white)](pom.xml)
[![React](https://img.shields.io/badge/React-19.3.1-149ECA?style=flat-square&logo=react&logoColor=white)](frontend/package.json)
[![Vite](https://img.shields.io/badge/Vite-7.3.8-646CFF?style=flat-square&logo=vite&logoColor=white)](frontend/package.json)
[![MySQL](https://img.shields.io/badge/MySQL-8.x-4479A1?style=flat-square&logo=mysql&logoColor=white)](database/)
[![Docker](https://img.shields.io/badge/Docker-Multi--stage-2496ED?style=flat-square&logo=docker&logoColor=white)](Dockerfile)
[![Railway](https://img.shields.io/badge/Deploy-Railway-131415?style=flat-square&logo=railway&logoColor=white)](https://english-center-production.up.railway.app/)

### [🌐 Truy cập Red English](https://english-center-production.up.railway.app/)

[Giới thiệu](#giới-thiệu) · [Chức năng](#chức-năng-theo-vai-trò) · [Kiến trúc](#kiến-trúc-hệ-thống) · [Chạy local](#chạy-local) · [Tài liệu](#tài-liệu)

</div>

---

## Giới thiệu

**Red English** là đồ án Công nghệ phần mềm xây dựng hệ thống quản lý trung tâm tiếng Anh. Hệ thống kết nối hoạt động của **Học viên, Giảng viên, Nhân viên Đào tạo, Kế toán và Quản trị viên**, từ đăng ký khóa học đến thanh toán, xếp lớp và cấp giấy chứng nhận.

Giao diện React và API Spring Boot được đóng gói chung khi triển khai, phục vụ trên **một website, cùng tên miền**. MySQL lưu trữ dữ liệu nghiệp vụ; Docker và Railway đảm nhiệm việc đóng gói, vận hành ứng dụng.

<table>
<tr>
<td width="33%" valign="top">

### 🎓 Đào tạo
Khóa học, lớp học, lịch học, phòng, điểm danh, thi và kết quả cuối khóa.

</td>
<td width="33%" valign="top">

### 💳 Học phí
Đăng ký, hóa đơn, thu tiền, bàn giao tiền mặt, đối soát và hoàn tiền.

</td>
<td width="33%" valign="top">

### 🔐 Tài khoản
Phân quyền theo vai trò, quản lý phiên, kích hoạt và khôi phục tài khoản.

</td>
</tr>
</table>

## Chức năng theo vai trò

| Vai trò | Nghiệp vụ chính |
| :--- | :--- |
| **Học viên** | Tra cứu và đăng ký khóa học; chọn nguyện vọng ca, lịch học; theo dõi đăng ký, lịch học, học phí; gửi yêu cầu học vụ; đăng ký thi thử; xem kết quả và giấy chứng nhận. |
| **Giảng viên** | Xem lịch và lớp phụ trách; quản lý điểm danh; xem danh sách học viên; nhập điểm theo thang điểm của lớp; gửi bảng điểm cho Đào tạo. |
| **Nhân viên Đào tạo** | Quản lý khóa học, lớp, phòng và lịch; đăng ký hộ, xếp lớp; xử lý yêu cầu học vụ; tổ chức thi; chốt kết quả, hoàn thành lớp và xét cấp giấy chứng nhận. |
| **Kế toán** | Theo dõi hóa đơn, giao dịch và công nợ; thu tiền theo quyền; xác nhận bàn giao tiền mặt; đối soát, xử lý hoàn tiền và tra cứu chứng từ. |
| **Quản trị viên** | Quản lý tài khoản, vai trò và trạng thái; quản lý mã giảm giá; theo dõi nhật ký và các nghiệp vụ được cấp quyền. |

> Các thao tác ghi dữ liệu được kiểm tra tại backend. Khả năng xem hoặc thực hiện từng thao tác còn phụ thuộc quyền, trạng thái hồ sơ và điều kiện nghiệp vụ.

## Hành trình nghiệp vụ

```mermaid
flowchart LR
    A["Đăng ký khóa học"] --> B["Thanh toán học phí"]
    B --> C["Xếp vào lớp phù hợp"]
    C --> D["Học tập & điểm danh"]
    D --> E["Thi cuối khóa & lưu điểm"]
    E --> F["Gửi & chốt kết quả"]
    F --> G["Hoàn thành lớp"]
    G --> H{"Đạt & đủ điều kiện?"}
    H -->|"Có"| I["Cấp giấy chứng nhận"]
    H -->|"Chưa"| J["Hiển thị lý do cần xử lý"]
```

- **Đăng ký và xếp lớp là hai bước riêng:** đăng ký ghi nhận khóa học và nguyện vọng; xếp lớp kiểm tra học phí, sức chứa, lịch và các điều kiện liên quan.
- **Chốt điểm và hoàn thành lớp là các trạng thái riêng:** backend kiểm tra lại điều kiện tại thời điểm xử lý.
- **Thi thử phục vụ đánh giá trình độ:** không phải điều kiện bắt buộc để tính điểm cuối khóa theo quy chế cuối khóa hiện hành.
- **Giấy chứng nhận được xét theo từng học viên:** dựa trên kết quả, tình trạng hoàn thành và nghĩa vụ học phí; có kiểm tra cấp trùng.

## Thanh toán và tài khoản

<details>
<summary><strong>💳 Thanh toán: QR, tiền mặt và đối soát</strong></summary>

- Tích hợp **SePay** để tạo QR chuyển khoản và tiếp nhận thông báo giao dịch khi cấu hình, kết nối của nhà cung cấp hoạt động.
- Trạng thái báo đã chuyển khoản của học viên không đồng nghĩa với việc tiền đã được xác minh.
- Xác nhận thu học phí và xác nhận nhân viên bàn giao tiền mặt cho công ty là hai nghiệp vụ khác nhau.
- Khoản thu sử dụng mã tham chiếu và kiểm tra tính lặp; giao dịch cần đối soát được xử lý theo trạng thái và quyền.
- Các chế độ mô phỏng phục vụ kiểm thử phải được phân biệt với giao dịch thật. Khả năng nhận webhook và ghi nhận giao dịch thật cần được xác minh theo môi trường triển khai.

</details>

<details>
<summary><strong>🔐 Định danh tài khoản và khôi phục mật khẩu</strong></summary>

- Đăng nhập bằng **tên tài khoản duy nhất**.
- Email và số điện thoại là thông tin liên hệ; nhiều tài khoản có thể dùng chung.
- Số điện thoại liên hệ phải có **đúng 10 chữ số**.
- Luồng khôi phục gắn mã tạm với đúng tài khoản, tránh nhầm người dùng khi dùng chung email.
- Các thao tác nhạy cảm được phân quyền ở backend; thay đổi tài khoản có thể làm mất hiệu lực phiên cũ.

</details>

## Kiến trúc hệ thống

```mermaid
flowchart TB
    U["Trình duyệt · 5 vai trò"] --> WEB["React + Vite"]
    WEB -->|"HTTP API · cùng origin khi triển khai"| SECURITY["Spring Security · phiên đăng nhập"]
    SECURITY --> CTRL["REST Controllers"]
    CTRL --> SVC["Services · quy tắc nghiệp vụ"]
    SVC --> DATA["Spring Data JPA / JDBC"]
    DATA --> DB[("MySQL")]

    SVC --> PAY["SePay · QR / webhook"]
    SVC --> MAIL["Brevo · email tài khoản"]
    SVC --> PDF["PDF · biên lai / chứng nhận"]

    subgraph R["Railway · Docker"]
        WEB
        SECURITY
        CTRL
        SVC
        DATA
    end
```

### Công nghệ sử dụng

| Thành phần | Công nghệ |
| :--- | :--- |
| Giao diện | React **19.3.1**, Vite **7.3.8**, JavaScript, HTML, CSS |
| Máy chủ | Java **21**, Spring Boot **3.3.0**, Spring Web |
| Bảo mật và validation | Spring Security, Bean Validation |
| Truy cập dữ liệu | Spring Data JPA, JDBC, MySQL Connector/J |
| Cơ sở dữ liệu | MySQL **8.x** |
| Email và thanh toán | Brevo, SePay |
| Tài liệu PDF và QR | Apache PDFBox, ZXing |
| Kiểm thử | Spring Boot Test, JUnit, Mockito, Node.js Test Runner |
| Đóng gói | Maven Wrapper, Docker build nhiều giai đoạn |
| Quản lý mã và triển khai | Git, GitHub, Railway |

*Phiên bản thư viện được đối chiếu từ [pom.xml](pom.xml), [package.json](frontend/package.json) và [Dockerfile](Dockerfile). MySQL 8.x là dòng phiên bản sử dụng; phiên bản bản vá phụ thuộc môi trường.*

## Cấu trúc dự án

```text
english-center/
├── frontend/
│   ├── public/                    # Logo, ảnh và tài nguyên tĩnh
│   ├── src/                       # Trang, component, API client, giao diện
│   ├── test/                      # Kiểm thử frontend
│   └── package.json
├── src/
│   ├── main/
│   │   ├── java/vn/edu/center/
│   │   │   ├── config/            # Bảo mật và cấu hình
│   │   │   ├── controller/        # API và điều hướng
│   │   │   ├── dto/               # Dữ liệu yêu cầu / phản hồi
│   │   │   ├── entity/            # Mô hình ánh xạ dữ liệu
│   │   │   ├── repository/        # Truy cập dữ liệu
│   │   │   └── service/           # Xử lý nghiệp vụ
│   │   └── resources/             # Cấu hình và tài nguyên backend
│   └── test/java/                 # Kiểm thử backend
├── database/                      # SQL, migration và tài liệu CSDL
├── docs/                          # Hướng dẫn và ghi nhận triển khai
├── Dockerfile                     # Build frontend → JAR → image chạy
├── railway.toml                   # Cấu hình Railway hiện có
└── pom.xml
```

## Chạy local

### Chuẩn bị

- **JDK 21**, **Node.js 24** và npm.
- **MySQL 8.x** cùng database local có schema tương thích với phiên bản mã nguồn.
- Git; Maven Wrapper đã nằm trong repository.

### 1. Lấy mã nguồn và build

```powershell
git clone https://github.com/viet-zero/english-center.git
cd english-center

Push-Location frontend
npm.cmd ci
npm.cmd run build
Pop-Location

.\mvnw.cmd -Pproduction-web -DskipTests package
```

### 2. Cấu hình và chạy trên một cổng

Ví dụ trong **PowerShell**, với database local đã chuẩn bị:

```powershell
$env:DB_HOST = "127.0.0.1"
$env:DB_PORT = "3306"
$env:DB_NAME = "<ten_database_local>"
$env:DB_USER = "<tai_khoan_mysql>"
$dbCredential = Get-Credential -UserName $env:DB_USER -Message "MySQL local"
$env:DB_PASSWORD = $dbCredential.GetNetworkCredential().Password
$env:DB_SSL = "false"

$env:SPRING_PROFILES_ACTIVE = "production"
$env:PUBLIC_BASE_URL = "http://localhost:8080"
$env:PORT = "8080"
$env:SERVER_SERVLET_SESSION_COOKIE_SECURE = "false"

java -jar target/english-center-0.0.1-SNAPSHOT.jar
```

Mở **[http://localhost:8080](http://localhost:8080)**. Frontend đã build và API được phục vụ cùng cổng. Cookie secure được tắt trong ví dụ HTTP local; bản HTTPS Railway giữ cấu hình production.

Ứng dụng dùng `spring.jpa.hibernate.ddl-auto=validate`: database phải có schema phù hợp trước khi khởi động. Đối chiếu SQL và migration với trạng thái database đang dùng; không import đè bản cài mới lên dữ liệu có sẵn.

Email và thanh toán cần cấu hình riêng để thực hiện các luồng tích hợp. Tài khoản sử dụng được cấp qua quản trị hệ thống; repository không công bố mật khẩu hoặc thông tin đăng nhập.

## Kiểm thử

```powershell
# Backend — một số bài tích hợp cần MySQL cô lập, đúng schema
.\mvnw.cmd test

# Frontend
Push-Location frontend
npm.cmd ci
npm.cmd test
npm.cmd run build
Pop-Location
```

Các bài kiểm thử nằm tại [src/test/java](src/test/java/) và [frontend/test](frontend/test/). Kết quả kiểm thử cần đi kèm phiên bản mã nguồn, cấu hình và môi trường chạy; README không thay thế biên bản nghiệm thu.

## Triển khai

**Quy trình đóng gói:** Node build React → Maven đóng gói React vào JAR → Java 21 chạy ứng dụng.

- [Dockerfile](Dockerfile) sử dụng build nhiều giai đoạn; image chạy dùng người dùng không phải root.
- [railway.toml](railway.toml) lưu cấu hình Railway hiện có.
- Thông tin kết nối database, email và thanh toán được truyền bằng biến môi trường.
- Việc triển khai ứng dụng và việc cập nhật schema là các bước cần được kiểm soát riêng.

## Tài liệu

| Nội dung | Đường dẫn |
| :--- | :--- |
| Mã nguồn giao diện | [frontend/src](frontend/src/) |
| Mã nguồn backend | [src/main/java/vn/edu/center](src/main/java/vn/edu/center/) |
| SQL và migration | [database](database/) |
| Hướng dẫn triển khai Railway | [docs/RAILWAY_DEPLOY.md](docs/RAILWAY_DEPLOY.md) |
| Tên đăng nhập và thông tin liên hệ | [docs/username-shared-email.md](docs/username-shared-email.md) |
| Tài liệu kỹ thuật khác | [docs](docs/) |

*Một số tài liệu trong thư mục docs là ghi nhận theo đợt phát triển. Khi đối chiếu nghiệp vụ, dùng mã nguồn và schema tương ứng với phiên bản đang chạy.*

---

<div align="center">

**RED ENGLISH** · Đồ án Công nghệ phần mềm

[Website](https://english-center-production.up.railway.app/) · [Mã nguồn](https://github.com/viet-zero/english-center) · [Báo lỗi](https://github.com/viet-zero/english-center/issues)

</div>

# Tài liệu schema sau tái cấu trúc

Các tài liệu trong thư mục này được sinh từ `information_schema` và `COUNT(*)` của schema local đã chạy migration 57. Chúng chỉ được xem là tài liệu chính thức nếu file metadata ghi đúng schema clone QA và migration 57 hoàn tất.

Cập nhật M58: DDL cài mới và mục index của `nguoi_dung` trong từ điển đã đổi email thành index thường để nhiều hồ sơ dùng chung email liên hệ. Metadata và các thống kê còn lại vẫn là ảnh chụp sau M57; cơ sở dữ liệu đang chạy cần áp dụng `../../migrations/58-username-login-shared-email.sql`.

Cập nhật M59: DDL cài mới bổ sung bảng kỹ thuật `account_username_sequence` để cấp tên đăng nhập tự động cho tài khoản mới. Không đổi tên tài khoản cũ. Các thống kê/ERD M57 chưa bao gồm bảng kỹ thuật này; cơ sở dữ liệu đang chạy cần migration `../../migrations/59-generated-usernames.sql`.

- `data-dictionary.md`: chức năng, dòng dữ liệu, cột, kiểu, PK/FK, CHECK và dấu vết tham chiếu Java.
- `core-entities-22.md` và `erd-core22.*`: lát cắt 22 thực thể nghiệp vụ thực tế cho báo cáo; bảng phụ trợ vẫn có trong từ điển và ERD chuyên đề.
- `physical-table-classification.md`: phân biệt bảng hoạt động, lưu trữ, demo và kỹ thuật; số lượng là số BASE TABLE thực.
- `relationships.md`: toàn bộ FK thực tế.
- `schema-before-after.md`: các phép đổi tên, gộp và lưu trữ lịch sử.
- `erd-*.mmd`: sơ đồ Mermaid có thể sửa.
- `erd-*.svg` và `erd-*.png`: bản xuất để chèn báo cáo.
- `english-center-refactored.sql`: DDL từ schema đã chạy, không chứa bản ghi sản xuất; chỉ thêm 5 role và cấu hình bảo lưu mặc định, không chứa tài khoản/mật khẩu.

Không dùng dump cài mới để thay thế backup. M57 là migration nâng cấp; chạy trên bản sao backup và kiểm tra xong trước khi xem xét bất cứ triển khai production nào.

ERD tổng quan chính thức: `erd-overview.*` và `erd-core22.*` có cùng 22 thực thể, chỉ tên và quan hệ Crow’s Foot. Bản này dựng bằng Mermaid CLI 12.2.0, từ FK/UNIQUE/nullable của metadata sau diễn tập backup mới. SVG dùng để phóng to/in; PNG tối đa 4800 px. Các ERD nhóm vẫn giữ thuộc tính khóa để tra cứu. Khi sinh lại tài liệu schema bằng exporter cũ, phải dựng lại ERD tổng quan theo metadata vì exporter cũ còn dùng bố cục khóa/thuộc tính.

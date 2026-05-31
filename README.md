Hệ thống Đấu giá trực tuyến
1. Mô tả bài toán và phạm vi hệ thống
Dự án xây dựng một nền tảng đấu giá trực tuyến hoạt động theo kiến trúc Client-Server. Hệ thống cho phép nhiều người dùng cùng tham gia trả giá cho các sản phẩm đấu giá trong một khoảng thời gian xác định. Phạm vi hệ thống bao gồm: quản lý người dùng (quản trị viên, người bán, người mua), quản lý vòng đời sản phẩm, xử lý các giao dịch đặt giá theo thời gian thực (realtime), và tự động đóng phiên đấu giá.

Hệ thống được tích hợp các cơ chế an toàn dữ liệu để xử lý truy cập đồng thời và các thuật toán nâng cao như đấu giá tự động (Auto-bidding) và chống nhảy giá (Anti-sniping).

2. Công nghệ sử dụng, môi trường chạy và yêu cầu cài đặt
Ngôn ngữ lập trình: Java (JDK 17 trở lên)

Giao diện người dùng: JavaFX (thiết kế bằng FXML)

Kiến trúc mạng: Java Socket (giao tiếp qua luồng ObjectStream)

Cơ sở dữ liệu: MySQL Server

Công cụ quản lý dự án & Build: Maven

Môi trường chạy: Hỗ trợ đa nền tảng (Windows, macOS, Linux)

Yêu cầu cài đặt:

Máy tính cần cài đặt sẵn JDK 17+ và MySQL Server.

Cần khởi tạo cơ sở dữ liệu trước khi chạy bằng cách thực thi script cung cấp sẵn trong tệp src/main/resources/schema.sql.

Cấu hình lại thông số kết nối (HOST, PORT, USER, PASSWORD) trong tệp src/main/java/com/auction/server/database/DBConnection.java cho phù hợp với thiết lập MySQL trên máy tính cục bộ.

3. Cấu trúc thư mục chính
src/main/java/com/auction/client: Chứa mã nguồn phía máy khách bao gồm giao diện (UI), các Controllers và lớp quản lý kết nối Socket (Socket Client).

src/main/java/com/auction/server: Chứa mã nguồn phía máy chủ bao gồm logic nghiệp vụ, quản lý đa luồng (ClientHandler) và tầng tương tác cơ sở dữ liệu (DAO).

src/main/java/com/auction/common: Chứa các thực thể (Model) dùng chung cho cả Client và Server (User, Item, Auction, BidTransaction) và các ngoại lệ tùy chỉnh.

src/main/resources: Chứa các tệp thiết kế giao diện .fxml và tệp cơ sở dữ liệu schema.sql.

src/test/java: Chứa các kịch bản kiểm thử tự động (Unit Test) với framework JUnit 5.

4. Hướng dẫn chạy Server/Client và Câu lệnh dòng lệnh
Lưu ý quan trọng: Bắt buộc phải khởi động Server trước, sau đó mới khởi động (các) Client. Sử dụng công cụ Maven để biên dịch và chạy nhằm đảm bảo tính tương thích chéo trên mọi hệ điều hành (Windows, macOS, Linux).
Mở Terminal (hoặc Command Prompt/PowerShell) tại thư mục gốc của dự án và thực hiện tuần tự các bước sau:

Bước 1: Biên dịch dự án

Bash
mvn clean compile

Bước 2: Khởi động Server

Bash
mvn exec:java -Dexec.mainClass="com.auction.server.network.ServerMain"

Bước 3: Khởi động Client
Mở một cửa sổ Terminal mới (giữ nguyên cửa sổ Server đang chạy) và thực thi lệnh sau để mở giao diện người dùng:

Bash
mvn exec:java -Dexec.mainClass="com.auction.client.Launcher"

(Lưu ý: Lớp Launcher được cấu hình để tránh các lỗi module-path của JavaFX trên các hệ điều hành macOS và Linux. Để mô phỏng nhiều người dùng tham gia đấu giá cùng lúc, chỉ cần mở thêm nhiều cửa sổ Terminal mới và chạy lại lệnh ở Bước 3).

5. Danh sách chức năng đã hoàn thành
Các chức năng cốt lõi:

Quản lý người dùng: Hỗ trợ đăng ký, đăng nhập và phân quyền rõ ràng cho 3 vai trò: Admin (Quản trị viên), Seller (Người bán) và Bidder (Người mua).

Quản lý sản phẩm & Phiên đấu giá: Cho phép thêm, sửa, xóa sản phẩm và thiết lập các thông số cho phiên đấu giá (giá khởi điểm, thời gian bắt đầu, thời gian kết thúc).

Đấu giá trực tiếp: Cho phép người dùng đặt giá và kiểm tra tính hợp lệ của mức giá theo thời gian thực.

Kết thúc phiên: Tự động chốt phiên khi hết thời gian, công bố người thắng cuộc và chuyển đổi trạng thái phiên.

Các kỹ thuật và chức năng nâng cao:

Xử lý đồng thời (Concurrent Bidding): Sử dụng cơ chế khóa (synchronized) để ngăn chặn triệt để tình trạng Lost Update và Race Condition khi nhiều Bidder cùng đặt giá trong một tích tắc.

Cập nhật thời gian thực (Realtime Update): Ứng dụng Observer Pattern qua mạng (Socket broadcast) giúp mọi thay đổi về giá hoặc trạng thái phiên được đồng bộ ngay lập tức tới tất cả các Client kết nối.

Đấu giá tự động (Auto-Bidding): Tích hợp luồng chạy ngầm cho phép người dùng cấu hình giá trần (maxBid) và bước giá (increment). Hệ thống tự động so sánh và nâng giá thay người dùng khi có đối thủ cạnh tranh.

Chống nhảy giá (Anti-sniping): Thuật toán tự động cộng thêm 30 giây vào thời gian đóng phiên nếu hệ thống ghi nhận có lượt đặt giá hợp lệ ở 10 giây cuối cùng.

Quản trị hệ thống: Admin có quyền cưỡng chế khóa tài khoản người dùng vi phạm, hệ thống sẽ tự động vô hiệu hóa các phiên đấu giá và thiết lập Auto-bid liên quan đến tài khoản đó.

6. Liên kết báo cáo và Demo

Link Báo cáo PDF: https://drive.google.com/file/d/12VOBSoqq3RX62QH5GmxaTsAPkYOy18PK/view?usp=drive_link

Link Video Demo: https://drive.google.com/file/d/19LePm5OwakSZZ6XzG9k5kCEkuLsjlXC_/view?usp=drive_link

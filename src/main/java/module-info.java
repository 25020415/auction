module com.auction.auction {
    // --- Các thư viện cần thiết ---
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics; // Cần thiết để chạy Application
    requires java.sql;
    requires mysql.connector.j;
    requires javafx.graphics;
    requires mysql.connector.j; // Đảm bảo JDBC có thể kết nối MySQL

    // --- Mở quyền Reflection cho JavaFX (FXML và Property) ---
    // Mở cho FXML để các Controller hoạt động
    opens com.auction.client.ui to javafx.fxml;
    opens com.auction to javafx.fxml;
    opens com.auction.client to javafx.fxml;
    opens com.auction.test to javafx.fxml;

    // Mở Model cho javafx.base để hiển thị dữ liệu lên TableView
    opens com.auction.common.models to javafx.base;

    // --- Xuất các package để các module khác có thể sử dụng ---
    exports com.auction.client.ui;
    exports com.auction.client.network;
    exports com.auction.common.models;
    exports com.auction.client; // Thêm nếu class main nằm ở đây
}
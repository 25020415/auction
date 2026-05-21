package com.auction.client.ui;

import com.auction.client.network.SocketClient;
import com.auction.common.models.User;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import java.io.IOException;

public class NavigationManager {

    /**
     * Hàm chuyển sang màn hình chính và truyền thông tin User
     * @param stage: Cửa sổ hiện tại của ứng dụng
     * @param user: Đối tượng người dùng đã đăng nhập thành công
     */
    public static void goToAuctionScreen(Stage stage, User user) {
        try {
            // 1. Khởi tạo Loader
            FXMLLoader loader = new FXMLLoader(NavigationManager.class.getResource("/com/auction/main_dashboard.fxml"));

            // 2. Tải giao diện
            Parent root = loader.load();

            // 3. Lấy Controller của màn hình chính và truyền dữ liệu
            MainDashboardController controller = loader.getController();
            controller.initialize();

            // 4. Hiển thị màn hình mới
            Scene scene = new Scene(root);
            stage.setScene(scene);
            stage.setTitle("Hệ thống Đấu giá - " + user.getRole());
            stage.show();

        } catch (IOException e) {
            System.err.println("Lỗi chuyển màn hình: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public static void goToLogin(Stage stage) {
        try {
            // 1. Load file FXML đăng nhập
            FXMLLoader loader = new FXMLLoader(NavigationManager.class.getResource("/com/auction/Login.fxml"));
            Parent root = loader.load();

            // 2. Tạo Scene mới
            Scene scene = new Scene(root);

            // 3. Thiết lập lại Stage
            stage.setScene(scene);
            stage.setTitle("Đăng nhập hệ thống Đấu giá");
            stage.centerOnScreen();
            stage.show();
        } catch (Exception e) {
            System.err.println("Lỗi khi chuyển về màn hình Login: " + e.getMessage());
            e.printStackTrace();
        }
    }
}

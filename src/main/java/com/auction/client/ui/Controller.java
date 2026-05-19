package com.auction.client.ui;

import com.auction.client.network.AuctionEventListener;
import com.auction.client.network.SocketClient;
import com.auction.common.models.*;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.control.Alert.AlertType;
import javafx.stage.Stage;

import java.util.List;

public class Controller implements AuctionEventListener {
    @FXML private TextField txtUser;
    @FXML private PasswordField txtPass;
    @FXML private ComboBox<String> cbRole;
    @FXML private VBox boxRole;
    @FXML private Button btnAction;
    @FXML private Label lblStatus;
    @FXML private Button btnSelectLogin;
    @FXML private Button btnSelectRegister;

    private boolean isRegisterMode;

    @FXML
    public void initialize() {
        if (cbRole != null && cbRole.getItems().isEmpty()) {
            cbRole.getItems().addAll("BIDDER", "SELLER", "ADMIN");
            cbRole.setValue("BIDDER");
        }
        switchToLogin();
    }

    @FXML
    private void switchToLogin() {
        isRegisterMode = false;
        boxRole.setVisible(false);
        boxRole.setManaged(false);
        btnAction.setText("ĐĂNG NHẬP");
        lblStatus.setStyle("-fx-text-fill: black");
        lblStatus.setText("Vui lòng đăng nhập để tiếp tục");
        btnSelectLogin.setStyle("-fx-background-color: #9b9fa3;");
        btnSelectRegister.setStyle("");
        txtUser.setText("");
        txtPass.setText("");
        if (btnSelectLogin.getScene() != null) {
            Stage stage = (Stage) btnSelectLogin.getScene().getWindow();
            stage.sizeToScene();
        }
    }

    @FXML
    private void switchToRegister() {
        isRegisterMode = true;
        boxRole.setVisible(true);
        boxRole.setManaged(true);
        btnAction.setText("ĐĂNG KÝ");
        lblStatus.setText("");
        btnSelectRegister.setStyle("-fx-background-color: #9b9fa3;");
        btnSelectLogin.setStyle("");
        txtUser.setText("");
        txtPass.setText("");
        cbRole.setValue("BIDDER");
        if (btnSelectRegister.getScene() != null) {
            Stage stage = (Stage) btnSelectRegister.getScene().getWindow();
            stage.sizeToScene();
        }
    }

    @FXML
    private void handleSubmit() {
        String username = txtUser.getText();
        String password = txtPass.getText();

        if (username.isEmpty() || password.isEmpty()) {
            lblStatus.setStyle("-fx-text-fill: red");
            lblStatus.setText("Lỗi: Không được để trống thông tin!");
            return;
        }

        if (isRegisterMode) {
            String role = cbRole.getValue();
            handleRegister(username, password, role);
        } else {
            handleLogin(username, password);
        }
    }

    private void handleRegister(String user, String pass, String role) {
        lblStatus.setStyle("-fx-text-fill: black");
        lblStatus.setText("Đang đăng ký...");

        // LUỒNG CHẠY THỰC TẾ GỌI ĐẾN SERVER (CHỈ GỬI)
        new Thread(() -> {
            try {
                SocketClient client = SocketClient.getInstance();
                client.connect();

                // ĐÃ SỬA: Hàm void chỉ làm nhiệm vụ bắn lệnh, không lấy String status ở đây nữa
                client.sendRegisterRequest(user, pass, role);

                // KHÔNG chuyển màn hình ở đây, vì phải đợi Server duyệt qua Listener ngầm
            } catch (Exception e) {
                Platform.runLater(() -> {
                    lblStatus.setStyle("-fx-text-fill: red");
                    lblStatus.setText("Lỗi kết nối: " + e.getMessage());
                });
            }
        }).start();
    }

    private void handleLogin(String user, String pass) {
        lblStatus.setStyle("-fx-text-fill: black");
        lblStatus.setText("Đang kiểm tra thông tin...");

        // LUỒNG CHẠY THỰC TẾ GỌI ĐẾN SERVER (CHỈ GỬI)
        new Thread(() -> {
            try {
                SocketClient.getInstance().sendLoginRequest(user, pass);
            } catch (Exception e) {
                Platform.runLater(() -> {
                    lblStatus.setStyle("-fx-text-fill: red");
                    lblStatus.setText("Lỗi kết nối: " + e.getMessage());
                });
            }
        }).start();
    }

    /**
     * Hàm mở Trang chủ và ném thông tin User sang
     */
    private void openMainDashboard(User loggedInUser) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/main_dashboard.fxml"));
            Parent root = loader.load();

            MainDashboardController dashboardController = loader.getController();
            dashboardController.setupUserData(loggedInUser);

            Stage stage = new Stage();
            stage.setTitle("Trang chủ - Hệ thống Đấu giá");
            stage.setScene(new Scene(root));
            stage.show();

            btnAction.getScene().getWindow().hide();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    public void showAlert(String message) {
        Alert alert = new Alert(AlertType.INFORMATION);
        alert.setTitle("Thông báo");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    // ==========================================================
    // TẦNG TIẾP NHẬN PHẢN HỒI BẤT ĐỒNG BỘ TỪ LUỒNG MẠNG
    // ==========================================================

    @Override
    public void onLoginResponse(boolean success, Object data) {
        Platform.runLater(() -> {
            if (success) {
                User user = (User) data;
                showAlert("Chào mừng " + user.getRole() + " " + user.getUserName() + "!");
                Stage currentStage = (Stage) btnAction.getScene().getWindow();
                if (currentStage != null) {
                    // Gọi Navigation của em để chuyển qua màn hình chính
                    NavigationManager.goToAuctionScreen(currentStage, user);
                } else {
                    System.err.println("Lỗi: Không tìm thấy Stage!");
                }
            } else {
                lblStatus.setStyle("-fx-text-fill: red");
                lblStatus.setText("Lỗi đăng nhập: " + data.toString().replace("LOGIN_FAILED|", ""));
            }
        });
    }

    @Override
    public void onRegisterResponse(boolean success, String message) {
        Platform.runLater(() -> {
            if (success) {
                showAlert("Chúc mừng bạn đã đăng kí thành công! Hãy đăng nhập để tiếp tục!");
                switchToLogin(); // Quay lại giao diện đăng nhập một cách an toàn
            } else {
                lblStatus.setStyle("-fx-text-fill: red");
                lblStatus.setText("Lỗi đăng ký: " + message);
            }
        });
    }

    @Override
    public void onPriceUpdated(long auctionId, double newPrice) {
        System.out.println("Sản phẩm " + auctionId + " có giá mới: " + newPrice);
    }

    @Override
    public void onAuctionListReceived(List<Auction> auctions) {
        // Đổ dữ liệu vào TableView (Sẽ xử lý ở MainDashboardController)
    }

    @Override
    public void onBidResponse(boolean success, String message) {
        Platform.runLater(() -> {
            if (success) {
                showAlert("Đặt giá thành công!");
            } else {
                showAlert("Đặt giá thất bại: " + message);
            }
        });
    }
}
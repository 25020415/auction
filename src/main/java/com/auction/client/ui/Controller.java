package com.auction.client.ui;

import com.auction.client.network.SocketClient;
import com.auction.common.models.*;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;

public class Controller {
    @FXML
    private TextField txtUser; // hiện ô để điền -> setText() -> từ máy lên UI
    //                   getText() -> từ UI về máy
    @FXML
    private TextField txtID;
    @FXML
    private PasswordField txtPass; // giống TextField nhưng che ****
    @FXML
    private ComboBox<String> cbRole; // ComboBox là ô chọn có dấu mũi tên, không phải button
    @FXML
    private VBox boxRole;  // chứa phần chọn role và có thể ẩn hiện
    @FXML
    private Button btnAction; // trigger hành động
    @FXML
    private Label lblStatus; // hiển thị trạng thái, thông báo
    @FXML
    private Button btnSelectLogin;
    @FXML
    private Button btnSelectRegister;
    @FXML
    private VBox boxID;

    private boolean isRegisterMode = false;

    @FXML
    public void initialize() {
        // Nạp dữ liệu cho ComboBox
        cbRole.getItems().addAll("BIDDER", "SELLER", "ADMIN"); // lấy danh sách lựa chọn cả cbrole và đổ 3 cái kia vào
        cbRole.setValue("BIDDER");

        // Mặc định ban đầu ở chế độ Đăng nhập
        switchToLogin();
    }

    @FXML
    private void switchToLogin() {
        isRegisterMode = false;
        boxID.setVisible(false);
        boxID.setManaged(false);
        boxRole.setVisible(false);
        boxRole.setManaged(false); // Thu hồi diện tích chiếm dụng
        btnAction.setText("ĐĂNG NHẬP");
        lblStatus.setText("Vui lòng đăng nhập để tiếp tục");
        btnSelectLogin.setStyle("-fx-background-color: #9b9fa3;");
        btnSelectRegister.setStyle("");
        txtUser.setText("");
        txtPass.setText("");
    }

    @FXML
    private void switchToRegister() {
        isRegisterMode = true;
        boxID.setVisible(true);
        boxID.setManaged(true);
        boxRole.setVisible(true);
        boxRole.setManaged(true); // Hiển thị diện tích chiếm dụng
        btnAction.setText("ĐĂNG KÝ");
        lblStatus.setText("Tạo tài khoản mới");
        btnSelectRegister.setStyle("-fx-background-color: #9b9fa3;");
        btnSelectLogin.setStyle("");
        // xóa toàn bộ css inline vừa có
        txtID.setText("");
        txtUser.setText("");
        txtPass.setText("");
        cbRole.setValue("BIDDER");
    }

    @FXML
    private void handleSubmit() {
        String username = txtUser.getText();
        String password = txtPass.getText();
        String id = txtID.getText();

        if (username.isEmpty() || password.isEmpty()) {
            lblStatus.setText("Lỗi: Không được để trống thông tin!");
            return;
        }

        if (isRegisterMode) {
            if (!id.isEmpty()) {
                String role = cbRole.getValue();
                handleRegister(id, username, password, role);

            } else {
                lblStatus.setText("Lỗi: Không được để trống thông tin!");
                return;
            }
        } else {
            handleLogin(username, password);
        }
    }

    private void handleRegister(String id, String user, String pass, String role) {
        lblStatus.setText("Đang đăng ký...");
        new Thread(() -> {
            try {
                SocketClient client = SocketClient.getInstance();
                String u = client.sendRegisterRequest(id,user, pass,role);

                Platform.runLater(() -> {
                    lblStatus.setText("Đăng ký thành công: " + user);
                });

            } catch (Exception e) {
                Platform.runLater(() -> {
                    lblStatus.setText("Lỗi: " + e.getMessage());
                });
            }
        }).start();
    }


    private void handleLogin(String user, String pass) {
        // Đây là nơi em gọi SocketClient để gửi LOGIN
        lblStatus.setText("Đang kiểm tra thông tin...");
        new Thread(() -> {
            try {
                SocketClient client = SocketClient.getInstance();
                User u = client.sendLoginRequest(user, pass);

                Platform.runLater(() -> {
                    lblStatus.setText("Đăng nhập thành công: " + u.getUsername());
                });

            } catch (Exception e) {
                Platform.runLater(() -> {
                    lblStatus.setText("Lỗi: " + e.getMessage());
                });
            }
        }).start();
    }

        private void showAlert (Alert.AlertType type, String title, String content){
            Alert alert = new Alert(type);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(content);
            alert.showAndWait();
        }
    }


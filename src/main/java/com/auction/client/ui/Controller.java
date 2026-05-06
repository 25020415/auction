package com.auction.client.ui;

import com.auction.client.network.AuctionEventListener;
import com.auction.client.network.ClientListener;
import com.auction.client.network.SocketClient;
import com.auction.common.models.*;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;

import java.util.List;

public class Controller implements AuctionEventListener {
    @FXML
    private TextField txtUser;
    @FXML
    private PasswordField txtPass;
    @FXML
    private ComboBox<String> cbRole; // hộp lựa chọn
    @FXML
    private VBox boxRole;  // xếp dọc
    @FXML
    private Button btnAction; // summit
    @FXML
    private Label lblStatus;
    @FXML
    private Button btnSelectLogin;
    @FXML
    private Button btnSelectRegister;

    private boolean isRegisterMode;

    @FXML
    public void initialize() {
        // Nạp dữ liệu cho ComboBox
        cbRole.getItems().addAll("BIDDER", "SELLER", "ADMIN"); // lấy danh sách lựa chọn cả cbrole và đổ 3 cái kia vào
        cbRole.setValue("BIDDER");
        switchToLogin();
    }

    @FXML
    private void switchToLogin() {
        isRegisterMode = false;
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
        boxRole.setVisible(true);
        boxRole.setManaged(true);
        btnAction.setText("ĐĂNG KÝ");
        lblStatus.setText("Tạo tài khoản mới");
        btnSelectRegister.setStyle("-fx-background-color: #9b9fa3;");
        btnSelectLogin.setStyle("");
        txtUser.setText("");
        txtPass.setText("");
        cbRole.setValue("BIDDER");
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
        new Thread(() -> {
            try {
                SocketClient client = SocketClient.getInstance();
                client.connect();
                ClientListener listener = new ClientListener(client.getIn(), this);
                new Thread(listener).start();
                client.sendRegisterRequest(user, pass, role);

            } catch (Exception e) {
                Platform.runLater(() -> {
                    lblStatus.setStyle("-fx-text-fill: red");
                    lblStatus.setText("Lỗi: " + e.getMessage());
                });
            }
        }).start();
    }


    private void handleLogin(String user, String pass) {
        lblStatus.setStyle("-fx-text-fill:black");
        lblStatus.setText("Đang kiểm tra thông tin...");
        new Thread(() -> {
            try {
                SocketClient client = SocketClient.getInstance();
                client.connect();
                ClientListener listener = new ClientListener(client.getIn(), this);
                new Thread(listener).start();
                client.sendLoginRequest(user, pass);

            } catch (Exception e) {
                Platform.runLater(() -> {
                    lblStatus.setStyle("-fx-text-fill: red");
                    lblStatus.setText("Lỗi: " + e.getMessage());
                });
            }
        }).start();
    }

    public void showAlert(String message) {
        Alert alert = new Alert(AlertType.INFORMATION);
        alert.setTitle(null);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    @Override
    public void onLoginResponse(boolean success, Object data) {
        Platform.runLater(() -> {
            if (success) {
                User user = (User) data;
                showAlert("Chào mừng " + user.getRole() + " " + user.getUserName());
                // Chuyển màn hình tại đây...
            } else {

                lblStatus.setText("Lỗi: " + data.toString());
            }
        });
    }

    @Override
    public void onRegisterResponse(boolean success, String message) {
        Platform.runLater(() -> {
            if (success) {
                showAlert("Chúc mừng bạn đã đăng kí thành công! Hãy đăng nhập để tiếp tục!");
                switchToLogin();
            } else {
                lblStatus.setText("Lỗi đăng ký: " + message);
            }
        });
    }

    @Override
    public void onPriceUpdated(long auctionId, double newPrice) {
        // Hàm này cực quan trọng: Khi có ai đó đặt giá, giá trên màn hình của em
        // sẽ tự động nhảy số mà em không cần bấm nút Refresh!
        System.out.println("Sản phẩm " + auctionId + " có giá mới: " + newPrice);
    }

    @Override
    public void onAuctionListReceived(List<Auction> auctions) {
        // Đổ dữ liệu vào TableView của em
    }

}



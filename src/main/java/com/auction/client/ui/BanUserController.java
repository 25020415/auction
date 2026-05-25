package com.auction.client.ui;

import com.auction.client.network.AuctionEventListener;
import com.auction.client.network.SocketClient;
import com.auction.common.models.Auction;
import com.auction.common.models.BidTransaction;
import com.auction.common.models.User;
import com.auction.common.models.UserStatus;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

import java.util.List;

public class BanUserController implements AuctionEventListener {
    @FXML private TextField txtSearchName;
    @FXML private TableView<User> tableUsers;
    @FXML private TableColumn<User, Long> colUserId;
    @FXML private TableColumn<User, String> colUsername;
    @FXML private TableColumn<User, String> colRole;
    @FXML private TableColumn<User, String> colStatus;
    @FXML private Button btnToggleBan;

    private ObservableList<User> masterUserData = FXCollections.observableArrayList();
    private FilteredList<User> filteredUserData;

    @FXML
    public void initialize() {
        SocketClient.getInstance().setEventListener((AuctionEventListener) this);
        // 2. Cấu hình các cột
        colUserId.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleLongProperty(cellData.getValue().getId()).asObject()
        );
        colUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
        colRole.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getRole() != null ? cellData.getValue().getRole().name() : "")
        );
        colStatus.setCellValueFactory(cellData ->{
            User u = cellData.getValue();
            // Đọc trạng thái Enum ra chuỗi chữ hoa chữ thường chuẩn chỉ
            String statusStr = (u.getStatus() != null) ? u.getStatus().name() : "ACTIVE";
            return new javafx.beans.property.SimpleStringProperty(statusStr);
        });

        filteredUserData = new FilteredList<>(masterUserData, p -> true);
        tableUsers.setItems(filteredUserData);
        tableUsers.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
            if (newSelection != null) {
                if (newSelection.getStatus() != null && newSelection.getStatus() == UserStatus.BANNED) {
                    // Nếu tài khoản đang bị BANNED -> Đổi nút sang Mở khóa (Xanh lá)
                    btnToggleBan.setText("Mở khóa tài khoản (Unban)");
                    btnToggleBan.setStyle("-fx-background-color: #27ae60; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8 15;");
                } else {
                    // Nếu tài khoản ACTIVE -> Đổi nút về Khóa (Đỏ)
                    btnToggleBan.setText("Khóa tài khoản (Ban)");
                    btnToggleBan.setStyle("-fx-background-color: #c0392b; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 8 15;");
                }
            }
        });

        // 3. Gọi lệnh thực tế lên Server để xin danh sách
        try {
            SocketClient.getInstance().sendGetAllUsersRequest();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 🌟 ĐÂY LÀ HÀM HỨNG DỮ LIỆU TỪ SERVER ĐỔ VỀ REAL-TIME
    public void onUserListReceived(List<User> users) {
        javafx.application.Platform.runLater(() -> {
            if (users != null) {
                masterUserData.setAll(users); // Đổ dữ liệu thật vào bảng
                tableUsers.refresh();
            }
        });
    }

    /**
     * Tự động lọc real-time khi bấm phím trong ô tìm kiếm
     */
    @FXML
    private void handleSearch() {
        String searchText = txtSearchName.getText().toLowerCase().trim();

        filteredUserData.setPredicate(user -> {
            // Nếu ô tìm kiếm trống -> Hiện tất cả
            if (searchText == null || searchText.isEmpty()) {
                return true;
            }
            // So sánh tên tài khoản (chuyển về viết thường để tìm chính xác)
            return user.getUsername().toLowerCase().contains(searchText);
        });
    }

    /**
     * Thực hiện xóa/khóa tài khoản được chọn từ danh sách đã lọc
     */
    @FXML
    private void handleToggleBanStatus() {
        User selectedUser = tableUsers.getSelectionModel().getSelectedItem();
        if (selectedUser == null) {
            showAlert(Alert.AlertType.WARNING, "Thông báo", "Vui lòng chọn một người dùng từ danh sách!");
            return;
        }

        boolean isCurrentlyBanned = (selectedUser.getStatus() != null && selectedUser.getStatus() == UserStatus.BANNED);
        String actionName = isCurrentlyBanned ? "mở khóa" : "khóa";

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận");
        confirm.setHeaderText("Bạn có chắc chắn muốn " + actionName + " tài khoản này?");
        confirm.setContentText("Người dùng: " + selectedUser.getUsername() + " (ID: " + selectedUser.getId() + ")");

        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                try {
                    if (isCurrentlyBanned) {
                        SocketClient.getInstance().sendUnbanUserRequest(selectedUser.getId());
                    } else {
                        SocketClient.getInstance().sendBanUserRequest(selectedUser.getId());
                    }
                } catch (Exception e) {
                    showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể gửi lệnh: " + e.getMessage());
                }
            }
        });
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    @FXML private void handleClose() {
        // Khi đóng popup này, nhớ trả lại quyền lắng nghe sự kiện cho màn hình Dashboard chính
        SocketClient.getInstance().setEventListener(MainDashboardController.instance);
        ((Stage) txtSearchName.getScene().getWindow()).close();
    }

    @Override public void onPriceUpdated(long id, double p, String b, String t) {}
    @Override public void onAuctionListReceived(List<Auction> a) {}
    @Override public void onLoginResponse(boolean s, Object d) {}
    @Override public void onRegisterResponse(boolean s, String m) {}
    @Override public void onBidResponse(boolean s, String m) {}
    @Override public void onBidHistoryReceived(List<BidTransaction> h) {}
    @Override public void onRefreshRequested() {}
    @Override public void onTimeExtended(long auctionId, java.time.LocalDateTime newEndTime, int currentExt, int maxExt) {}
    @Override public void onForceLogout(long userId) {}
    @Override public void onRoomClosed(long auctionId) {}
}

package com.auction.client.ui;

import com.auction.common.models.*;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.stage.Modality;
import javafx.stage.Stage;

public class MainDashboardController {

    @FXML private Label lblWelcome;
    @FXML private TableView<?> tableItems;
    @FXML private Button btnAddItem;

    private User currentUser;

    @FXML
    public void initialize() {
        // Sự kiện click đúp chuột vào 1 dòng trong bảng để vào Phòng Đấu Giá
        tableItems.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                openAuctionRoom();
            }
        });
    }

    /**
     * HÀM PHÂN QUYỀN GIAO DIỆN: Được gọi ngay sau khi đăng nhập thành công
     * Hàm này nhận dữ liệu User từ màn hình Đăng Nhập truyền sang
     */
    public void setupUserData(User loggedInUser) {
        this.currentUser = loggedInUser;
        lblWelcome.setText("Xin chào, " + currentUser.getUsername() + "!");

        // LOGIC ẨN/HIỆN NÚT DỰA VÀO VAI TRÒ (CLASS) CỦA USER:
        if (currentUser instanceof Bidder) {
            // BIDDER: Không được đăng sản phẩm -> Giấu nút đi và thu hồi không gian
            btnAddItem.setVisible(false);
            btnAddItem.setManaged(false);
        }
        else if (currentUser instanceof Admin) {
            // ADMIN: Chỉ quản lý hệ thống, tạm giấu nút đăng sản phẩm
            btnAddItem.setVisible(false);
            btnAddItem.setManaged(false);
        }
        else if (currentUser instanceof Seller) {
            // SELLER: Có quyền đăng sản phẩm -> Hiển thị nút bình thường
            btnAddItem.setVisible(true);
            btnAddItem.setManaged(true);
        }
    }

    /**
     * Mở màn hình Phòng Đấu Giá khi click đúp vào bảng
     */
    private void openAuctionRoom() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/auction_room.fxml"));
            Stage stage = new Stage();
            stage.setTitle("Phòng Đấu Giá Trực Tiếp");
            stage.setScene(new Scene(loader.load()));
            // Mở dưới dạng cửa sổ con (phải đóng mới quay lại màn hình chính được)
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.showAndWait();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Mở màn hình Thêm Sản Phẩm (Chỉ Seller mới bấm được nút này)
     */
    @FXML
    private void handleOpenAddItem() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/item_view.fxml"));
            Stage stage = new Stage();
            stage.setTitle("Đăng Sản Phẩm Mới");
            stage.setScene(new Scene(loader.load()));
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.showAndWait();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Tải lại danh sách sản phẩm từ Server
     */
    @FXML
    private void handleRefresh() {
        // Khi có Server, bạn gọi logic SocketClient lấy danh sách Item ở đây
        System.out.println("Đang tải lại danh sách sản phẩm...");
    }

    /**
     * Đăng xuất và quay lại màn hình Đăng Nhập
     */
    @FXML
    private void handleLogout() {
        try {
            // Đóng cửa sổ Trang chủ hiện tại
            lblWelcome.getScene().getWindow().hide();

            // Mở lại màn hình Đăng Nhập
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/view.fxml"));
            Stage stage = new Stage();
            stage.setTitle("Hệ Thống Đấu Giá Trực Tuyến - Đăng Nhập");
            stage.setScene(new Scene(loader.load()));
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
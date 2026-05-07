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
    @FXML private TableView<Item> tableItems; // Đã sửa: Đổi <?> thành <Item> để lấy được đối tượng
    @FXML private Button btnAddItem;

    private User currentUser;

    @FXML
    public void initialize() {
        if (tableItems != null) {
            tableItems.setOnMouseClicked(event -> {
                // Đã sửa: Kiểm tra xem có đang click vào sản phẩm nào không
                if (event.getClickCount() == 2 && tableItems.getSelectionModel().getSelectedItem() != null) {
                    openAuctionRoom(tableItems.getSelectionModel().getSelectedItem());
                }
            });
        }
    }

    public void setupUserData(User loggedInUser) {
        this.currentUser = loggedInUser;
        lblWelcome.setText("Xin chào, " + currentUser.getUserName() + "!");

        if (currentUser instanceof Bidder) {
            btnAddItem.setVisible(false);
            btnAddItem.setManaged(false);
        }
        else if (currentUser instanceof Admin) {
            btnAddItem.setVisible(false);
            btnAddItem.setManaged(false);
        }
        else if (currentUser instanceof Seller) {
            btnAddItem.setVisible(true);
            btnAddItem.setManaged(true);
        }
    }

    // Đã sửa: Thêm tham số Item để nhận biết người dùng click vào món nào
    private void openAuctionRoom(Item selectedItem) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/auction_room.fxml"));
            Parent root = loader.load();

            // Lấy Controller của phòng đấu giá và gọi hàm truyền dữ liệu
            AuctionRoomController controller = loader.getController();
            controller.setItemData(selectedItem);

            Stage stage = new Stage();
            stage.setTitle("Phòng Đấu Giá Trực Tiếp - " + selectedItem.getTitle());
            stage.setScene(new Scene(root));
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.showAndWait();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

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

    @FXML
    private void handleRefresh() {
        System.out.println("Đang tải lại danh sách sản phẩm...");
    }

    @FXML
    private void handleLogout() {
        try {
            lblWelcome.getScene().getWindow().hide();

            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/Login.fxml"));
            Stage stage = new Stage();
            stage.setTitle("Hệ Thống Đấu Giá Trực Tuyến - Đăng Nhập");
            stage.setScene(new Scene(loader.load()));
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

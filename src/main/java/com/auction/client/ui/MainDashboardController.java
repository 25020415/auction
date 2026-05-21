package com.auction.client.ui;

import com.auction.common.models.*;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.LocalDateTime;

public class MainDashboardController {

    @FXML private Label lblWelcome;
    @FXML private TableView<Item> tableItems; // Đã sửa: Đổi <?> thành <Item> để lấy được đối tượng
    @FXML private Button btnAddItem;
    @FXML private TableColumn<Item, Long> colId;
    @FXML private TableColumn<Item, String> colTitle;
    @FXML private TableColumn<Item, String> colType;
    @FXML private TableColumn<Item, Double> colPrice;
    @FXML private TableColumn<Item, String> colDesc;
    @FXML private TableColumn<Auction, LocalDateTime> colEndTime;


    //Khởi tạo danh sách động để chứa dữ liệu, TableView sẽ tự động render khi list này thay đổi
    private javafx.collections.ObservableList<Item> itemList = javafx.collections.FXCollections.observableArrayList();

    private User currentUser;

    @FXML
    public void initialize() {
        if (colId != null) colId.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("id"));
        if (colType != null) {
            colType.setCellValueFactory(cellData -> {
                // 1. Lấy đối tượng đấu giá (Auction) của dòng hiện tại
                Item item= cellData.getValue();

                // 2. Kiểm tra an toàn xem đối tượng đấu giá và vật phẩm bên trong có tồn tại không
                if (item != null ) {

                    // 3. Lấy trực tiếp tên Class con gốc ("Art", "Electronics", "Vehicle")
                    String className = item.getClass().getSimpleName().toUpperCase();

                    // 4. Trả về tên gốc này cho bảng TableView hiển thị
                    return new javafx.beans.property.SimpleStringProperty(className);
                }

                // Trả về chuỗi rỗng nếu không có dữ liệu để tránh lỗi giao diện
                return new javafx.beans.property.SimpleStringProperty("");
            });
        }
        if (colTitle != null) colTitle.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("title"));
        if (colDesc!=null) colDesc.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("description"));
        if (colEndTime != null) colEndTime.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("endTime"));
        if (colPrice != null) colPrice.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("startPrice"));

        if (tableItems != null) {
            // CHÚ THÍCH SỬA: Đưa danh sách dữ liệu vào TableView
            tableItems.setItems(itemList);

            tableItems.setOnMouseClicked(event -> {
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
            Parent root = loader.load();
            ItemController itemController = loader.getController();
            itemController.setMainItemList(itemList);
            Stage stage = new Stage();
            stage.setTitle("Đăng Sản Phẩm Mới");
            stage.setScene(new Scene(root));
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
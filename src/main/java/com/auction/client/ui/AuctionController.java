package com.auction.client.ui;

import com.auction.client.network.SocketClient;
import com.auction.common.models.Auction;
import com.auction.common.models.Item;
import com.auction.common.models.Role;
import com.auction.common.models.User;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.List;

public class AuctionController {
    @FXML private Label lblWelcome;

    // Khai báo các nút cần phân quyền
    @FXML private Button btnViewAuctions, btnMyBids, btnCreateAuction, btnManageItems, btnEditAuction;

    @FXML private HBox contentArea; // Đổi từ StackPane sang HBox

    // Khai báo thêm các thành phần trong bảng và khung chi tiết
    @FXML private TableView<Auction> tableAuctions;
    @FXML private TableColumn<Auction, String> colItemName;
    @FXML private TableColumn<Auction, Double> colPrice;

    @FXML private Label lblItemName, lblDescription, lblCurrentPrice;
    @FXML private TextField txtBidAmount;
    @FXML private Button btnSubmitBid;
    private List<Item> allItems;

    public void initializeData(User currentUser) {
        this.allItems = new java.util.ArrayList<>(); // Khởi tạo để tránh lỗi null
        lblWelcome.setText("Xin chào: "+  currentUser.getRole() +" " + currentUser.getUserName() );
        setupPermissions(currentUser.getRole());

    }

    private void setupPermissions(Role role) {
        if (role == Role.BIDDER) {
            bidderStage();
        } else if (role == Role.SELLER) {
            showNodes(btnCreateAuction, btnManageItems, btnEditAuction);
        } else if (role == Role.ADMIN) {
            // Admin thấy tất cả
            showNodes(btnViewAuctions, btnMyBids, btnCreateAuction, btnManageItems, btnEditAuction);
        }
    }

    public void bidderStage(){
        // 1. Cấu hình bảng (TableView)
        // colItemName.setCellValueFactory(new PropertyValueFactory<>("itemName"));
        // colPrice.setCellValueFactory(new PropertyValueFactory<>("currentPrice"));

        // 2. Lắng nghe sự kiện click dòng trong bảng
        tableAuctions.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
            if (newSelection != null) {
                updateDetailView(newSelection);
            }
        });
    }

    private void updateDetailView(Auction selectedAuction) {
        lblItemName.setText("Tên hàng: " + findItemById(selectedAuction.getItemId()).getTitle());
        lblDescription.setText("Mô tả: " + findItemById(selectedAuction.getItemId()).getDescription());
        lblCurrentPrice.setText("Giá hiện tại: " + selectedAuction.getCurrentHighestPrice());

        // Xử lý nút đặt giá cho phiên cụ thể này
        btnSubmitBid.setOnAction(e -> {
            handlePlaceBid(selectedAuction);
        });
    }

    private void handlePlaceBid(Auction auction) {
        String amountText = txtBidAmount.getText();
        // Logic gửi socket: SocketManager.getInstance().sendBid(auction.getAuctionId(), amountText);
        System.out.println("Đang đặt giá cho phiên " + auction.getAuctionId() + " với số tiền: " + amountText);
    }

    private void showNodes(Control... nodes) {
        for (Control node : nodes) {
            node.setVisible(true);
            node.setManaged(true); // Giúp layout thu gọn lại phần không hiển thị
        }
    }

    @FXML
    private void handleLogout() {
        try {
            // 1. Gửi thông báo tới Server (Giả sử em dùng SocketManager singleton)
            SocketClient.getInstance().sendLogoutRequest();

            // 3. Điều hướng về màn hình đăng nhập
            NavigationManager.goToLogin((Stage) lblWelcome.getScene().getWindow());

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void loadView(String fxmlPath) {
        try {
            // 1. Tải file FXML con (ví dụ: danh sách đấu giá)
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            Parent view = loader.load();

            // 2. Xóa nội dung cũ trong vùng chứa
            contentArea.getChildren().clear();

            // 3. Nạp giao diện mới vào
            contentArea.getChildren().add(view);
        } catch (IOException e) {
            System.err.println("Không thể nạp giao diện: " + e.getMessage());
        }
    }

    private Item findItemById(long itemId) {
        return allItems.stream()
                .filter(item -> item.getItemId() == itemId)
                .findFirst()
                .orElse(null); // Trả về null nếu không thấy
    }

    private void handleCreateAuction() {
        // Nạp file FXML nhập liệu vào vùng contentArea
        loadView("/com.auction/item_view.fxml");
    }
}

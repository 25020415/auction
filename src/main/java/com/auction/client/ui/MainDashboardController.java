package com.auction.client.ui;

import com.auction.common.models.*;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.List;

public class MainDashboardController implements com.auction.client.network.AuctionEventListener {

    public static MainDashboardController instance;
    private AuctionRoomController activeRoomController;

    @FXML private Label lblWelcome;
    @FXML private TableView<Auction> tableItems;
    @FXML private Button btnAddItem;
    @FXML private TableColumn<Auction, Long> colId;
    @FXML private TableColumn<Auction, String> colTitle;
    @FXML private TableColumn<Auction, String> colType;
    @FXML private TableColumn<Auction, Double> colPrice;
    @FXML private TableColumn<Auction, String> colTime;
    @FXML private TableColumn<Auction, String> colStatus;
    @FXML private ComboBox<String> cbFilter;

    private User currentUser;

    @FXML
    public void initialize() {
        instance = this;

        tableItems.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        if (colId != null) colId.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("auctionId"));
        if (colTitle != null) colTitle.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("title"));
        if (colPrice != null) colPrice.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("currentHighestPrice"));

        if (colType != null) {
            colType.setCellValueFactory(cellData -> {
                Auction auction = cellData.getValue();
                if (auction != null && auction.getType() != null) {
                    return new javafx.beans.property.SimpleStringProperty(auction.getType().toUpperCase());
                }
                return new javafx.beans.property.SimpleStringProperty("KHÁC");
            });
        }

        if (colStatus != null) {
            colStatus.setCellValueFactory(cellData -> {
                Auction auction = cellData.getValue();
                return new javafx.beans.property.SimpleStringProperty(auction.getStatus() != null ? auction.getStatus().name() : "");
            });
        }

        // LOGIC HIỂN THỊ THỜI GIAN ĐỘNG
        if (colTime != null) {
            colTime.setCellValueFactory(cellData -> {
                Auction auction = cellData.getValue();
                if (auction == null) return new javafx.beans.property.SimpleStringProperty("");

                java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM");

                if (auction.getStatus() == AuctionStatus.OPEN) {
                    // Nếu đang chờ mở -> Hiện thời gian bắt đầu
                    return new javafx.beans.property.SimpleStringProperty("Mở lúc " +
                            (auction.getStartTime() != null ? auction.getStartTime().format(formatter) : ""));

                } else if (auction.getStatus() == AuctionStatus.RUNNING) {
                    // Nếu đang chạy -> Hiện thời gian đóng
                    return new javafx.beans.property.SimpleStringProperty("Đóng lúc " +
                            (auction.getEndTime() != null ? auction.getEndTime().format(formatter) : ""));

                } else {
                    // Tất cả các trạng thái còn lại (FINISHED, CANCELED, PAID) của cả 2 Role -> Đã kết thúc
                    return new javafx.beans.property.SimpleStringProperty("Đã kết thúc");
                }
            });
        }

        if (tableItems != null) {
            tableItems.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2) {
                    Auction selectedAuction = tableItems.getSelectionModel().getSelectedItem();
                    if (selectedAuction != null) {
                        // Nếu là Bidder và phiên đã FINISHED -> Mở Popup Thanh toán
                        if (selectedAuction.getStatus() == AuctionStatus.FINISHED
                                && "BIDDER".equalsIgnoreCase(String.valueOf(currentUser.getRole()))) {
                            showPaymentDialog(selectedAuction);
                        } else {
                            // Nếu đang OPEN/RUNNING -> Vào phòng đấu giá bình thường
                            openAuctionRoom(selectedAuction);
                        }
                    }
                }
            });
        }
    }

    public void setupUserData(User loggedInUser) {
        this.currentUser = loggedInUser;
        lblWelcome.setText("Xin chào, " + currentUser.getUserName() + "!");
        com.auction.client.network.SocketClient.getInstance().setEventListener(this);

        String role = String.valueOf(currentUser.getRole());

        if ("SELLER".equalsIgnoreCase(role)) {
            btnAddItem.setVisible(true);
            btnAddItem.setManaged(true);
            cbFilter.setVisible(false); // Seller thì không cần lọc, hiện tất cả đồ của họ
            cbFilter.setManaged(false);
        } else if ("BIDDER".equalsIgnoreCase(role)) {
            btnAddItem.setVisible(false);
            btnAddItem.setManaged(false);

            cbFilter.setVisible(true);
            cbFilter.setManaged(true);
            // Bidder có 2 lựa chọn xem
            cbFilter.getItems().addAll("Đang diễn ra", "Sản phẩm đã trúng thầu");
            cbFilter.setValue("Đang diễn ra");
            cbFilter.setOnAction(e -> handleRefresh()); // Đổi filter thì tự động load lại bảng
        }

        handleRefresh();
    }

    private void openAuctionRoom(Auction selectedAuction) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/auction_room.fxml"));
            Parent root = loader.load();
            AuctionRoomController controller = loader.getController();
            controller.setItemData(selectedAuction, String.valueOf(currentUser.getRole()));

            // Lưu lại tham chiếu của phòng đang mở
            this.activeRoomController = controller;

            Stage stage = new Stage();
            stage.setTitle("Phòng Đấu Giá Trực Tiếp - " + selectedAuction.getTitle());
            stage.setScene(new Scene(root));
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.showAndWait();

            // Xóa tham chiếu khi người dùng đóng phòng
            this.activeRoomController = null;
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    private void handleOpenAddItem() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/item_view.fxml"));
            Parent root = loader.load();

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
    public void handleRefresh() {
        System.out.println("Đang tải lại danh sách sản phẩm...");
        new Thread(() -> {
            try {
                String role = String.valueOf(currentUser.getRole());
                if ("SELLER".equalsIgnoreCase(role)) {
                    com.auction.client.network.SocketClient.getInstance().getSellerAuctions();
                } else {
                    if ("Sản phẩm đã trúng thầu".equals(cbFilter.getValue())) {
                        com.auction.client.network.SocketClient.getInstance().getWonAuctions();
                    } else {
                        com.auction.client.network.SocketClient.getInstance().getAllRunningAuctions();
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    public void updateTableData(List<Auction> auctionList) {
        javafx.application.Platform.runLater(() -> {
            if (tableItems != null && auctionList != null) {
                int selectedIndex = tableItems.getSelectionModel().getSelectedIndex();
                javafx.collections.ObservableList<Auction> observableList = javafx.collections.FXCollections.observableArrayList(auctionList);
                tableItems.setItems(observableList);
                if (selectedIndex >= 0 && selectedIndex < observableList.size()) {
                    tableItems.getSelectionModel().select(selectedIndex);
                }
                tableItems.refresh();
            }
        });
    }

    // ================= CÁC HÀM XỬ LÝ SỰ KIỆN REAL-TIME LẮNG NGHE TỪ SERVER =================

    @Override
    public void onPriceUpdated(long auctionId, double newPrice, String bidderName) {
        // 1. Cập nhật trực tiếp số tiền ngoài bảng danh sách trang chủ
        for (Auction a : tableItems.getItems()) {
            if (a.getAuctionId() == auctionId) {
                a.setCurrentHighestPrice(newPrice);
                tableItems.refresh();
                break;
            }
        }

        // 2. Nếu người dùng đang mở đúng phòng đấu giá đó, ra lệnh cho phòng cập nhật Biểu đồ & Label
        if (activeRoomController != null && activeRoomController.getCurrentAuctionId() == auctionId) {
            activeRoomController.triggerRealtimeUpdate(newPrice, bidderName);
        }
    }

    @Override
    public void onAuctionListReceived(List<Auction> auctions) {
        updateTableData(auctions);
    }

    @Override
    public void onLoginResponse(boolean success, Object data) {}

    @Override
    public void onRegisterResponse(boolean success, String message) {}

    @Override
    public void onBidResponse(boolean success, String message) {
        javafx.application.Platform.runLater(() -> {
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
                    success ? javafx.scene.control.Alert.AlertType.INFORMATION : javafx.scene.control.Alert.AlertType.ERROR
            );
            alert.setTitle(success ? "Thành công" : "Lỗi đặt giá");
            alert.setHeaderText(null);
            alert.setContentText(message);
            alert.showAndWait();
        });
    }

    @Override
    public void onBidHistoryReceived(List<BidTransaction> history) {
        if (activeRoomController != null) {
            activeRoomController.loadBidHistory(history);
        }
    }

    // Hàm hiển thị Popup Thanh toán (Mock Checkout)
    private void showPaymentDialog(Auction auction) {
        javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION);
        alert.setTitle("Thanh toán sản phẩm");
        alert.setHeaderText("Bạn đã trúng thầu: " + auction.getTitle());
        alert.setContentText("Giá trúng thầu: " + auction.getCurrentHighestPrice() + " VND\n\nBạn có muốn tiến hành thanh toán không?");

        javafx.scene.control.ButtonType btnPay = new javafx.scene.control.ButtonType("Thanh toán", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        javafx.scene.control.ButtonType btnCancel = new javafx.scene.control.ButtonType("Hủy đơn", javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(btnPay, btnCancel);

        alert.showAndWait().ifPresent(type -> {
            try {
                if (type == btnPay) {
                    com.auction.client.network.SocketClient.getInstance().updateAuctionStatus(auction.getAuctionId(), "PAID");
                } else if (type == btnCancel) {
                    com.auction.client.network.SocketClient.getInstance().updateAuctionStatus(auction.getAuctionId(), "CANCELED");
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    @FXML
    private void handleLogout() {
        try {
            if (lblWelcome != null && lblWelcome.getScene() != null) {
                lblWelcome.getScene().getWindow().hide();
            }
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/Login.fxml"));
            Parent root = loader.load();
            com.auction.client.ui.Controller newLoginController = loader.getController();
            com.auction.client.network.SocketClient.getInstance().setEventListener(newLoginController);

            Stage stage = new Stage();
            stage.setTitle("Hệ Thống Đấu Giá Trực Tuyến - Đăng Nhập");
            stage.setScene(new Scene(root));
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
package com.auction.client.ui;

import com.auction.client.network.SocketClient;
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
    @FXML private Button btnEditAuction;
    @FXML private Button btnDeleteAuction;
    @FXML private Button btnBanUser;
    @FXML private Button btnBanSeller;

    private User currentUser;

    @FXML
    public void initialize() {
        instance = this;

        if (colId != null) colId.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("auctionId"));
        colTitle.setCellValueFactory(cellData -> {
            Auction auction = cellData.getValue();
            if (auction != null && auction.getItem() != null && auction.getItem().getTitle() != null) {
                return new javafx.beans.property.SimpleStringProperty(auction.getItem().getTitle());
            }
            return new javafx.beans.property.SimpleStringProperty("");
        });
        if (colPrice != null) colPrice.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("currentHighestPrice"));

        if (colType != null) {
            colType.setCellValueFactory(cellData -> {
                Auction auction = cellData.getValue();
                if (auction != null && auction.getItem() != null && auction.getItem().getType() != null) {
                    return new javafx.beans.property.SimpleStringProperty(auction.getItem().getType().toUpperCase());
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

        if (tableItems != null) {
            tableItems.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
                if (newSelection != null && currentUser != null) {

                    if (currentUser.getRole() == Role.ADMIN) {
                        // Admin: Luôn bật nút Xóa và khóa chết nút Sửa
                        if (btnDeleteAuction != null) btnDeleteAuction.setDisable(false);
                        if (btnEditAuction != null) btnEditAuction.setDisable(true);

                    } else if (currentUser.getRole() == Role.SELLER) {
                        // Seller: Thao tác theo trạng thái phiên công bằng
                        boolean canDelete = (newSelection.getStatus() == AuctionStatus.OPEN || newSelection.getStatus() == AuctionStatus.CANCELED);
                        boolean canEdit = (newSelection.getStatus() == AuctionStatus.OPEN);

                        if (btnDeleteAuction != null) btnDeleteAuction.setDisable(!canDelete);
                        if (btnEditAuction != null) btnEditAuction.setDisable(!canEdit);
                    }
                }
            });
        }
    }

    public void setupUserData(User loggedInUser) {
        this.currentUser = loggedInUser;
        lblWelcome.setText("Xin chào, " + currentUser.getUsername() + "!");
        com.auction.client.network.SocketClient.getInstance().setEventListener(this);

        Role role = currentUser.getRole();

        if (Role.SELLER==role) {
            btnEditAuction.setVisible(true);   btnEditAuction.setManaged(true);
            btnDeleteAuction.setVisible(true); btnDeleteAuction.setManaged(true);

            // Khóa mờ nút đi, chỉ khi click vào 1 dòng trạng thái OPEN mới bật lên
            btnEditAuction.setDisable(true);
            btnDeleteAuction.setDisable(true);

            btnBanSeller.setVisible(false);    btnBanSeller.setManaged(false);
            btnBanUser.setVisible(false);      btnBanUser.setManaged(false);
            btnAddItem.setVisible(true);       btnAddItem.setManaged(true);
            cbFilter.setVisible(false);        cbFilter.setManaged(false);
        } else if (Role.BIDDER==role) {
            if (btnEditAuction != null) {
                btnEditAuction.setVisible(false);
                btnEditAuction.setManaged(false);
            }

            btnDeleteAuction.setVisible(false); btnDeleteAuction.setManaged(false); // Ẩn nút Xóa
            btnBanSeller.setVisible(false);       btnBanSeller.setManaged(false);
            btnBanUser.setVisible(false);
            btnBanUser.setManaged(false);
            btnAddItem.setVisible(false);
            btnAddItem.setManaged(false);
            cbFilter.setVisible(true);
            cbFilter.setManaged(true);
            cbFilter.getItems().clear(); // Tránh bị dồn danh sách khi đăng xuất/đăng nhập lại
            cbFilter.getItems().addAll("Đang diễn ra", "Sản phẩm đã trúng thầu");
            cbFilter.setValue("Đang diễn ra");
            cbFilter.setOnAction(e -> handleRefresh());
        } else if (Role.ADMIN==role) {
            if (btnEditAuction != null) {
                btnEditAuction.setVisible(false);
                btnEditAuction.setManaged(false);
            }

            btnDeleteAuction.setVisible(true); btnDeleteAuction.setManaged(true);
            btnBanSeller.setVisible(true);       btnBanSeller.setManaged(true);
            btnBanUser.setVisible(true);         btnBanUser.setManaged(true);
            btnAddItem.setVisible(false);        btnAddItem.setManaged(false);
            cbFilter.setVisible(true);           cbFilter.setManaged(true);
            cbFilter.getItems().clear();
            cbFilter.getItems().addAll("Tất cả phiên", "Đợi", "Đang chạy","Đã kết thúc", "Đã hủy","Thanh toán thành công");
            cbFilter.setValue("Tất cả phiên");
            cbFilter.setOnAction(e -> handleRefresh());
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
            stage.setTitle("Phòng Đấu Giá Trực Tiếp - " + selectedAuction.getItem().getTitle());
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
                if (currentUser.getRole() == Role.SELLER) {
                    SocketClient.getInstance().getSellerAuctions();
                } else if  (currentUser.getRole() == Role.BIDDER) {
                    if ("Sản phẩm đã trúng thầu".equals(cbFilter.getValue())) {
                        SocketClient.getInstance().getWonAuctions();
                    } else {
                        SocketClient.getInstance().getAllRunningAuctions();
                    }
                } else if (currentUser.getRole() == Role.ADMIN) {
                    switch (cbFilter.getValue()) {
                        case "Đợi":
                            SocketClient.getInstance().getAuctionsByStatus(AuctionStatus.OPEN);
                            break;
                        case "Đang chạy":
                            SocketClient.getInstance().getAuctionsByStatus(AuctionStatus.RUNNING);
                            break;
                        case "Đã kết thúc":
                            SocketClient.getInstance().getAuctionsByStatus(AuctionStatus.FINISHED);
                            break;
                        case "Đã hủy":
                            SocketClient.getInstance().getAuctionsByStatus(AuctionStatus.CANCELED);
                            break;
                        case "Thanh toán thành công":
                            SocketClient.getInstance().getAuctionsByStatus(AuctionStatus.PAID);
                            break;
                        default:
                            SocketClient.getInstance().getAllAuctions();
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

    @FXML
    private void handleEditAuction() {
        Auction selectedAuction = tableItems.getSelectionModel().getSelectedItem();
        if (selectedAuction == null) return;

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/item_view.fxml"));
            Parent root = loader.load();

            // Truyền dữ liệu cũ vào form
            ItemController controller = loader.getController();
            controller.setEditMode(selectedAuction);

            Stage stage = new Stage();
            stage.setTitle("Sửa Thông Tin Sản Phẩm");
            stage.setScene(new Scene(root));
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.showAndWait();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Lỗi", "Không thể mở form sửa sản phẩm!");
        }
    }

    @FXML
    private void handleDeleteAuction() {
        Auction selectedAuction = tableItems.getSelectionModel().getSelectedItem();
        if (selectedAuction == null) return;

        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
        confirmAlert.setTitle("Xác nhận xóa");
        confirmAlert.setHeaderText("Bạn có chắc chắn muốn XÓA VĨNH VIỄN phiên đấu giá này không?");
        confirmAlert.setContentText("Sản phẩm: " + selectedAuction.getItem().getTitle());

        confirmAlert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                try {
                    SocketClient.getInstance().deleteAuction(selectedAuction.getAuctionId());
                    showAlert(Alert.AlertType.INFORMATION, "Thành công", "Xóa phiên đấu giá thành công!");
                } catch (Exception e) {
                    showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", "Không thể gửi lệnh xóa: " + e.getMessage());
                }
            }
        });
    }

    @FXML
    private void handleBanSeller() {
        Auction selectedAuction = tableItems.getSelectionModel().getSelectedItem();

        if (selectedAuction == null) {
            showAlert(Alert.AlertType.WARNING, "Thông báo", "Vui lòng chọn một phiên đấu giá để xử lý tài khoản liên quan!");
            return;
        }

        // Lấy thông tin ID người bán từ đối tượng Item
        long sellerId = selectedAuction.getSellerId();

        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
        confirmAlert.setTitle("Xác nhận Ban Người Dùng");
        confirmAlert.setHeaderText("Khóa tài khoản Người bán (Seller ID: " + sellerId + ")?");
        confirmAlert.setContentText("Hành động này sẽ chặn người dùng truy cập hệ thống đấu giá!");

        confirmAlert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                try {
                    // Gửi lệnh BAN tài khoản thông qua SocketClient mạng ngầm
                    SocketClient.getInstance().sendBanUserRequest(sellerId);

                } catch (Exception e) {
                    showAlert(Alert.AlertType.ERROR, "Lỗi kết nối", "Không thể gửi lệnh ban: " + e.getMessage());
                }
            }
        });
    }

    @Override
    public void onBidHistoryReceived(List<BidTransaction> history) {
        if (activeRoomController != null) {
            activeRoomController.loadBidHistory(history);
        }
    }

    @Override
    public void onUserListReceived(List<User> list) {}

    @Override
    public void onRefreshRequested() {
        System.out.println("[Dashboard] Nhận được tín hiệu làm mới từ Server. Đang tự động tải lại...");
        handleRefresh();
    }

    @Override
    public void onTimeExtended(long auctionId, java.time.LocalDateTime newEndTime, int currentExt, int maxExt) {
        // Đẩy tín hiệu giật ngược thời gian vào thẳng phòng đấu giá nếu đang mở
        if (activeRoomController != null && activeRoomController.getCurrentAuctionId() == auctionId) {
            activeRoomController.triggerAntiSnipingUI(newEndTime, currentExt, maxExt);
        }
        // Làm mới lại bảng bên ngoài trang chủ
        handleRefresh();
    }

    // Hàm hiển thị Popup Thanh toán (Mock Checkout)
    private void showPaymentDialog(Auction auction) {
        javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION);
        alert.setTitle("Thanh toán sản phẩm");
        alert.setHeaderText("Bạn đã trúng thầu: " + auction.getItem().getTitle());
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
            LoginController newLoginController = loader.getController();
            com.auction.client.network.SocketClient.getInstance().setEventListener(newLoginController);

            Stage stage = new Stage();
            stage.setTitle("Hệ Thống Đấu Giá Trực Tuyến - Đăng Nhập");
            stage.setScene(new Scene(root));
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    private void handleBanUser() {
        try {
            // Mở file FXML quản lý tìm kiếm người dùng vừa tạo
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/ban_users.fxml"));
            Parent root = loader.load();

            Stage stage = new Stage();
            stage.setTitle("Trình Quản Lý Thành Viên - Admin");
            stage.setScene(new Scene(root));
            stage.initModality(Modality.APPLICATION_MODAL); // Khóa màn hình chính sau lưng cho đến khi đóng popup
            stage.showAndWait();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void showAlert(Alert.AlertType alertType, String title, String message) {
        Alert alert = new Alert(alertType);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
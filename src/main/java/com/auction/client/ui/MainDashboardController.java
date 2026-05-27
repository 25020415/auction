package com.auction.client.ui;

import com.auction.client.network.SocketClient;
import com.auction.common.models.*;
import javafx.application.Platform;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

public class MainDashboardController implements com.auction.client.network.AuctionEventListener {

    public static MainDashboardController instance;
    // Bản đồ lưu trữ danh sách các phòng đang mở (Key = AuctionId, Value = Controller của phòng đó)
    private java.util.Map<Long, AuctionRoomController> activeRooms = new java.util.concurrent.ConcurrentHashMap<>();
    // Biến tạm để hứng dữ liệu lịch sử ngay khi vừa mở 1 phòng mới
    private AuctionRoomController lastOpenedRoom;

    // 🌟 BỘ NHỚ LƯU TRỮ PHIÊN ĐÃ THAM GIA ĐỂ BÁO KẾT QUẢ KHI TẮT PHÒNG
    private java.util.Set<Long> participatedAuctions = java.util.concurrent.ConcurrentHashMap.newKeySet();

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
    public boolean isBannedPending = false;

    // Hàm đánh dấu người dùng đã tham gia vào 1 phiên đấu giá
    public void markAsParticipated(long auctionId) {
        participatedAuctions.add(auctionId);
    }

    @FXML
    public void initialize() {
        instance = this;
        tableItems.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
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
                javafx.application.Platform.runLater(() -> {
                    if (currentUser == null) return;
                    if (newSelection == null) {
                        if (btnEditAuction != null) {
                            btnEditAuction.setMouseTransparent(true);
                            btnEditAuction.setOpacity(0.4);
                            btnEditAuction.setTooltip(null);
                        }

                        if (btnDeleteAuction != null) {
                            btnDeleteAuction.setMouseTransparent(true);
                            btnDeleteAuction.setOpacity(0.4);
                            btnDeleteAuction.setTooltip(null);

                        }
                        return;
                    }

                    if (currentUser.getRole() == Role.ADMIN) {
                        // Admin: Luôn bật nút Xóa và khóa chết nút Sửa
                        if (btnDeleteAuction != null) {
                            btnDeleteAuction.setMouseTransparent(false);
                            btnDeleteAuction.setOpacity(1.0);
                        }
                        if (btnEditAuction != null) {
                            btnEditAuction.setMouseTransparent(true);
                            btnEditAuction.setOpacity(0.4);
                        }

                    } else if (currentUser.getRole() == Role.SELLER) {
                        checkTimeAndDisableButtons(newSelection);
                    }
                });
            });
        }
        // Bộ quét ngầm 1 giây/lần: Tự động chuyển đổi trạng thái giao diện ngay lập tức mà không thèm đợi Server
        javafx.animation.Timeline dashboardTimer = new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1), event -> {
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            boolean needsRefresh = false;

            if (tableItems != null && tableItems.getItems() != null) {
                for (Auction a : tableItems.getItems()) {
                    if (a.getStatus() == AuctionStatus.OPEN && a.getStartTime() != null && !now.isBefore(a.getStartTime())) {
                        a.setStatus(AuctionStatus.RUNNING);
                        needsRefresh = true;
                    } else if (a.getStatus() == AuctionStatus.RUNNING && a.getEndTime() != null && !now.isBefore(a.getEndTime())) {
                        a.setStatus(AuctionStatus.FINISHED);
                        needsRefresh = true;
                    }
                }

                // Nếu phát hiện có phiên vừa qua giờ, F5 lại giao diện tức thời
                if (needsRefresh) {
                    tableItems.refresh();

                    // Nếu là Seller đang chọn dòng đó, tự cập nhật luôn màu nút Sửa/Xóa cho khớp
                    if (currentUser != null && currentUser.getRole() == Role.SELLER) {
                        Auction selected = tableItems.getSelectionModel().getSelectedItem();
                        checkTimeAndDisableButtons(selected);
                    }
                }
            }
        }));
        dashboardTimer.setCycleCount(javafx.animation.Animation.INDEFINITE);
        dashboardTimer.play();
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
            btnEditAuction.setMouseTransparent(true);
            btnEditAuction.setOpacity(0.4);
            btnDeleteAuction.setMouseTransparent(true);
            btnDeleteAuction.setOpacity(0.4);

            btnBanSeller.setVisible(false);    btnBanSeller.setManaged(false);
            btnBanUser.setVisible(false);      btnBanUser.setManaged(false);
            btnAddItem.setVisible(true);       btnAddItem.setManaged(true);
            cbFilter.setVisible(false);        cbFilter.setManaged(false);
        } else if (Role.BIDDER==role) {
            btnEditAuction.setVisible(false);
            btnEditAuction.setManaged(false);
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
        long auctionId = selectedAuction.getAuctionId();

        try {
            if (activeRooms.containsKey(auctionId)) {
                AuctionRoomController openRoom = activeRooms.get(auctionId);
                if (openRoom != null && openRoom.getMyStage() != null) {
                    javafx.application.Platform.runLater(() -> {
                        openRoom.getMyStage().toFront();    // Đẩy cửa sổ lên trên cùng màn hình
                        openRoom.getMyStage().requestFocus(); // Tập trung chuột/bàn phím vào cửa sổ đó
                    });
                    return;
                }
            }
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/auction_room.fxml"));
            Parent root = loader.load();
            AuctionRoomController controller = loader.getController();
            controller.setItemData(selectedAuction, String.valueOf(currentUser.getRole()));

            // Lưu phòng này vào Bản đồ quản lý đa phòng
            activeRooms.put(auctionId, controller);
            lastOpenedRoom = controller;

            Stage stage = new Stage();
            stage.setTitle("Phòng Đấu Giá Trực Tiếp - " + selectedAuction.getItem().getTitle());
            stage.setScene(new Scene(root));

            controller.setMyStage(stage);

            // Khóa toàn bộ ứng dụng: Không cho click ra ngoài màn hình này
            stage.initModality(Modality.NONE);

            // Xóa phòng khỏi bộ nhớ khi người dùng ấn nút X đóng cửa sổ
            stage.setOnCloseRequest(event -> {
                activeRooms.remove(auctionId);
            });

            // 🌟 ĐÃ ĐỔI: Dùng show() thay vì showAndWait() để không khóa sảnh chính
            stage.show();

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
                Auction selected = tableItems.getSelectionModel().getSelectedItem();
                long savedAuctionId = (selected != null) ? selected.getAuctionId() : -1;
                ObservableList<Auction> observableList = javafx.collections.FXCollections.observableArrayList(auctionList);
                tableItems.setItems(observableList);
                boolean reSelected = false;
                if (savedAuctionId != -1) {
                    for (Auction a : tableItems.getItems()) {
                        if (a.getAuctionId() == savedAuctionId) {
                            tableItems.getSelectionModel().select(a);
                            // Ép cập nhật lại màu nút tương ứng với trạng thái mới nhất của phiên vừa chọn
                            if (currentUser != null && currentUser.getRole() == Role.SELLER) {
                                checkTimeAndDisableButtons(a);
                            }
                            reSelected = true;
                            break;
                        }
                    }
                }
                if (!reSelected) {
                    tableItems.getSelectionModel().clearSelection();
                }
                tableItems.refresh();
            }
        });
    }

    // ================= CÁC HÀM XỬ LÝ SỰ KIỆN REAL-TIME LẮNG NGHE TỪ SERVER =================

    @Override
    public void onPriceUpdated(long auctionId, double newPrice, String bidderName, String bidTime) {
        // TỰ ĐỘNG ĐÁNH DẤU NẾU TÊN MÌNH XUẤT HIỆN TRÊN BẢNG GIÁ (Hỗ trợ bot Auto-bid chạy ngầm)
        if (currentUser != null && bidderName != null && bidderName.contains(currentUser.getUsername())) {
            markAsParticipated(auctionId);
        }

        for (Auction a : tableItems.getItems()) {
            if (a.getAuctionId() == auctionId) {
                a.setCurrentHighestPrice(newPrice);
                tableItems.refresh();
                break;
            }
        }
        // Bắn dữ liệu giá mới vào đúng phòng có ID tương ứng
        AuctionRoomController room = activeRooms.get(auctionId);
        if (room != null) {
            room.triggerRealtimeUpdate(newPrice, bidderName, bidTime);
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
            // Dùng show() để tránh kẹt giao diện nếu Auto-bid hụt nhiều lần
            alert.show();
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
        if (lastOpenedRoom != null) {
            lastOpenedRoom.loadBidHistory(history);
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
        AuctionRoomController room = activeRooms.get(auctionId);
        if (room != null) {
            room.triggerAntiSnipingUI(newEndTime, currentExt, maxExt);
        }
        handleRefresh();
    }

    // Hàm xử lý phân luồng khi có 1 phiên vừa kết thúc
    public void handleAuctionWinner(long auctionId, long winnerId, String winnerName, String itemTitle) {
        Platform.runLater(() -> {
            if (currentUser == null) return;

            // Xử lý trường hợp Hết giờ mà không có ai thầu
            if (winnerId == -1) {
                boolean isRoomOpen = activeRooms != null && activeRooms.containsKey(auctionId);
                if (isRoomOpen) {
                    activeRooms.get(auctionId).showNoBidNotification(itemTitle);
                }
                return; // Dừng tại đây, không xử lý popup thắng/thua nữa
            }

            // 1. NẾU LÀ NGƯỜI THẮNG CUỘC
            if (currentUser.getId() == winnerId) {
                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                alert.setTitle("Chúc mừng!");
                alert.setHeaderText("Bạn đã thắng thầu: " + itemTitle);
                alert.setContentText("Bạn có muốn thanh toán ngay bây giờ không?");

                ButtonType btnPayNow = new ButtonType("Thanh toán luôn", ButtonBar.ButtonData.OK_DONE);
                ButtonType btnPayLater = new ButtonType("Thanh toán sau", ButtonBar.ButtonData.CANCEL_CLOSE);
                alert.getButtonTypes().setAll(btnPayNow, btnPayLater);

                Button btnNow = (Button) alert.getDialogPane().lookupButton(btnPayNow);
                Button btnLater = (Button) alert.getDialogPane().lookupButton(btnPayLater);
                if (btnNow != null) {
                    btnNow.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-font-weight: bold;");
                }
                if (btnLater != null) {
                    btnLater.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white; -fx-font-weight: bold;");
                }

                alert.showAndWait().ifPresent(type -> {
                    if (type == btnPayNow) {
                        try {
                            SocketClient.getInstance().updateAuctionStatus(auctionId, "PAID");
                            showAlert(Alert.AlertType.INFORMATION, "Thanh toán thành công", "Bạn đã thanh toán cho sản phẩm " + itemTitle + "!");
                            handleRefresh();
                        } catch (Exception e) {}
                    } else {
                        showAlert(Alert.AlertType.WARNING, "Chú ý thời gian", "Bạn còn 30 phút để thanh toán sản phẩm " + itemTitle + "!");
                    }
                });
            }
            // 2. NẾU LÀ NGƯỜI THUA CUỘC
            else {
                boolean isRoomOpen = activeRooms != null && activeRooms.containsKey(auctionId);
                boolean hasParticipated = participatedAuctions.contains(auctionId);

                // Ưu tiên 1: Đang mở phòng -> Nổ popup trong phòng
                if (isRoomOpen) {
                    activeRooms.get(auctionId).showLoserNotification(winnerName, itemTitle);
                }
                // Ưu tiên 2: Đã đóng phòng nhưng có tham gia đặt giá -> Nổ popup ngoài sảnh chính
                else if (hasParticipated) {
                    Alert alert = new Alert(Alert.AlertType.INFORMATION);
                    alert.setTitle("Kết thúc phiên đấu giá");
                    alert.setHeaderText("Phiên đấu giá đã kết thúc!");
                    alert.setContentText("Người dùng '" + winnerName + "' đã thắng sản phẩm " + itemTitle + ".");
                    alert.show(); // Dùng show() để không chặn luồng chính
                }
            }
        });
    }

    // Hàm hiển thị Popup Thanh toán (Mock Checkout)
    private void showPaymentDialog(Auction auction) {
        String itemTitle = auction.getItem().getTitle();
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Thanh toán đơn hàng");
        alert.setHeaderText("Thanh toán cho sản phẩm: " + itemTitle);
        alert.setContentText("Giá trúng thầu: " + String.format("%,.0f VND", auction.getCurrentHighestPrice()));

        ButtonType btnPay = new ButtonType("Thanh toán", ButtonBar.ButtonData.OK_DONE);
        ButtonType btnCancel = new ButtonType("Hủy", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().setAll(btnPay, btnCancel);

        Button btnP = (Button) alert.getDialogPane().lookupButton(btnPay);
        Button btnC = (Button) alert.getDialogPane().lookupButton(btnCancel);
        if (btnP != null) {
            btnP.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-font-weight: bold;");
        }
        if (btnC != null) {
            btnC.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-weight: bold;");
        }

        alert.showAndWait().ifPresent(type -> {
            try {
                if (type == btnPay) {
                    SocketClient.getInstance().updateAuctionStatus(auction.getAuctionId(), "PAID");
                    showAlert(Alert.AlertType.INFORMATION, "Thanh toán thành công", "Bạn đã thanh toán cho sản phẩm " + itemTitle + "!");
                    handleRefresh();
                } else if (type == btnCancel) {
                    SocketClient.getInstance().updateAuctionStatus(auction.getAuctionId(), "CANCELED");
                    showAlert(Alert.AlertType.INFORMATION, "Đã hủy", "Đã hủy thanh toán cho sản phẩm " + itemTitle + "!");
                    handleRefresh();
                }
            } catch (Exception e) {}
        });
    }

    @FXML
    private void handleLogout() {
        try {
            if (activeRooms != null && !activeRooms.isEmpty()) {
                // Tạo một bản sao danh sách để duyệt qua, tránh lỗi xung đột bộ nhớ khi các phòng tự xóa mình
                java.util.List<AuctionRoomController> openRooms = new java.util.ArrayList<>(activeRooms.values());
                for (AuctionRoomController room : openRooms) {
                    if (room != null && room.getMyStage() != null) {
                        javafx.application.Platform.runLater(() -> {
                            room.getMyStage().close();
                        });
                    }
                }
                activeRooms.clear(); // Xóa sạch danh sách phòng quản lý ở sảnh
            }
            // Báo cho Server biết để Server gạch tên khỏi danh sách Online
            new Thread(() -> {
                try {
                    com.auction.client.network.SocketClient.getInstance().sendLogoutRequest();
                } catch (Exception e) {}
            }).start();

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
            com.auction.client.network.SocketClient.getInstance().setEventListener(this);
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

    public void updateLocalAuctionStatus(long auctionId, AuctionStatus newStatus) {
        javafx.application.Platform.runLater(() -> {
            if (tableItems != null) {
                for (Auction a : tableItems.getItems()) {
                    if (a.getAuctionId() == auctionId) {
                        a.setStatus(newStatus); // Đổi trạng thái
                        tableItems.refresh();   // Render lại bảng ngay lập tức
                        break;
                    }
                }
            }
        });
    }

    public void removeActiveRoom(long auctionId) {
        if (activeRooms != null) {
            activeRooms.remove(auctionId);
        }
    }

    @Override
    public void onForceLogout(long userId) {
        if (currentUser != null && currentUser.getId() == userId) {
            new Thread(() -> {
                try { Thread.sleep(300); } catch (Exception e) {}

                Platform.runLater(() -> {
                    // Nếu Bidder bị ban mà đang mở các phòng đấu giá trực tiếp
                    if (activeRooms != null && !activeRooms.isEmpty()) {
                        isBannedPending = true; // Cắm cờ chờ xử lý đăng xuất sau

                        // Copy ra một danh sách tạm để duyệt qua tránh lỗi xung đột bộ nhớ
                        java.util.List<AuctionRoomController> rooms = new java.util.ArrayList<>(activeRooms.values());
                        for (AuctionRoomController room : rooms) {
                            room.forceCloseRoom(); // Gọi hàm bật popup dừng khẩn cấp trước
                        }
                    } else {
                        // Nếu đang ở sảnh ngoài và không mở phòng nào thì khóa và đá văng ngay
                        executeForceLogout();
                    }
                });
            }).start();
        }
    }

    public void executeForceLogout() {
        showAlert(Alert.AlertType.ERROR, "Tài khoản bị khóa", "Tài khoản của bạn vừa bị Admin khóa. Bạn sẽ bị đăng xuất ngay lập tức!");
        handleLogout();
    }

    @Override
    public void onRoomClosed(long auctionId) {
        AuctionRoomController room = activeRooms.get(auctionId);
        if (room != null) {
            room.forceCloseRoom();
        }
        handleRefresh();
    }

    private void checkTimeAndDisableButtons(Auction auction) {
        if (auction == null) return;

        // --- LOGIC CHO NÚT SỬA (EDIT) ---
        // Chỉ duy nhất trạng thái OPEN mới được bật nút Sửa
        if (auction.getStatus() == AuctionStatus.OPEN) {
            btnEditAuction.setMouseTransparent(false); // Cho phép nhận click
            btnEditAuction.setOpacity(1.0);
            btnEditAuction.setTooltip(null);
        } else {
            btnEditAuction.setMouseTransparent(true);  // KHÓA: Người dùng click vào sẽ bị xuyên thấu, không ăn lệnh
            btnEditAuction.setOpacity(0.4);
            btnEditAuction.setTooltip(new Tooltip("Phiên đấu giá đã kích hoạt hoặc kết thúc, không thể sửa!"));
        }

        // --- LOGIC CHO NÚT XÓA (DELETE) ---
        // Trạng thái OPEN hoặc CANCELED thì được phép bấm nút Xóa
        if (auction.getStatus() == AuctionStatus.OPEN || auction.getStatus() == AuctionStatus.CANCELED) {
            btnDeleteAuction.setMouseTransparent(false);
            btnDeleteAuction.setOpacity(1.0);
            btnDeleteAuction.setTooltip(null);
        } else {
            btnDeleteAuction.setMouseTransparent(true);  // KHÓA: Không cho click
            btnDeleteAuction.setOpacity(0.4);
            btnDeleteAuction.setTooltip(new Tooltip("Phiên đấu giá đang chạy hoặc đã kết thúc, không thể xóa!"));
        }
    }
}
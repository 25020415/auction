package com.auction.client.ui;

import com.auction.client.network.SocketClient;
import com.auction.common.models.Art;
import com.auction.common.models.Electronics;
import com.auction.common.models.Item;
import com.auction.common.models.Vehicle;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import java.text.SimpleDateFormat;
import java.util.Date;
import javafx.scene.control.Button;

public class AuctionRoomController {

    @FXML private Label lblTimeLeft, lblAntiSnipeAlert, lblItemTitle, lblItemDesc, lblCurrentPrice, lblHighestBidder, lblBidStatus, lblAutoBidStatus;
    @FXML private TextField txtManualBid, txtMaxBid, txtIncrement;
    @FXML private ListView<String> listBidHistory;
    @FXML private LineChart<String, Number> priceChart;
    @FXML private Button btnAutoBid;
    @FXML private javafx.scene.layout.VBox biddingSection;
    private XYChart.Series<String, Number> priceSeries;

    private long currentAuctionId;
    private com.auction.common.models.Auction currentAuction;
    private javafx.animation.Timeline countdownTimer;
    private double currentHighestPrice = 0;
    private SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss");
    private boolean isAutoBidEnabled = false;
    public boolean isClosedAlertShowing = false;
    private javafx.stage.Stage myStage;
    private javafx.animation.PauseTransition antiSnipeHideTimer;
    @FXML private Label lblItemType;
    @FXML private Label lblWarranty, lblArtist, lblBrand;
    @FXML private javafx.scene.layout.HBox boxElectronics, boxArt, boxVehicle;

    @FXML
    public void initialize() {
        // Cấu hình Biểu đồ LineChart
        priceSeries = new XYChart.Series<>();
        priceSeries.setName("Mức giá đặt");
        priceChart.getData().add(priceSeries);
    }

    // Hàm nhận dữ liệu sản phẩm từ màn hình chính truyền sang
    // Thêm tham số userRole
    public void setItemData(com.auction.common.models.Auction auction, String userRole) {
        this.currentAuction = auction;
        this.currentAuctionId = auction.getAuctionId();
        this.currentHighestPrice = auction.getCurrentHighestPrice();

        Item item = auction.getItem();
        lblItemTitle.setText(item.getTitle());
        if (lblItemDesc != null) {
            lblItemDesc.setText(auction.getItem().getDescription() != null ? auction.getItem().getDescription() : "Không có mô tả.");
        }

        String type = item.getType(); // Lấy loại sản phẩm (Art, Electronics, Vehicle)
        lblItemType.setText(type != null ? type.toUpperCase() : "CHƯA PHÂN LOẠI");

        // Ẩn toàn bộ các ô đặc thù trước khi kiểm tra
        if(boxElectronics != null) { boxElectronics.setVisible(false); boxElectronics.setManaged(false); }
        if(boxArt != null)         { boxArt.setVisible(false);         boxArt.setManaged(false); }
        if(boxVehicle != null)     { boxVehicle.setVisible(false);     boxVehicle.setManaged(false); }

        // Kiểm tra instance hoặc ép kiểu để lấy thông tin chi tiết từ Object
        if (type != null && "ELECTRONICS".equalsIgnoreCase(type)) {
            Electronics elec = (com.auction.common.models.Electronics) item;
            boxElectronics.setVisible(true);
            boxElectronics.setManaged(true);
            lblWarranty.setText(elec.getWarrantyMonths() + " tháng");

        } else if (type != null && "ART".equalsIgnoreCase(type)){
            Art art = (com.auction.common.models.Art) item;
            boxArt.setVisible(true);
            boxArt.setManaged(true);
            lblArtist.setText(art.getArtistName());

        } else if (type != null && "VEHICLE".equalsIgnoreCase(type))  {
            Vehicle veh = (com.auction.common.models.Vehicle) item;
            boxVehicle.setVisible(true);
            boxVehicle.setManaged(true);
            lblBrand.setText(veh.getBrand());
        }

        // 1. SỬA LỖI HIỂN THỊ CHỮ "SYSTEM" VÀ LỊCH SỬ BAN ĐẦU
        String leaderName = "Giá khởi điểm";
        if (auction.getWinningBid() != null) {
            leaderName = "Bidder ID: " + auction.getWinningBid().getBidderId();
        }

        // Tự set tay dữ liệu ban đầu cho giao diện:
        this.currentHighestPrice = auction.getCurrentHighestPrice();
        lblCurrentPrice.setText(String.format("%,.0f VND", currentHighestPrice));
        lblHighestBidder.setText("Bởi: " + leaderName);

        String currentTime = timeFormat.format(new Date());

        try {
            com.auction.client.network.SocketClient.getInstance().requestBidHistory(currentAuctionId);
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (auction.getWinningBid() == null) {
            listBidHistory.getItems().add("[" + currentTime + "] Giá khởi điểm: " + String.format("%,.0f VND", currentHighestPrice));
        } else {
            listBidHistory.getItems().add("[" + currentTime + "] Giá cao nhất đầu phiên: " + String.format("%,.0f VND", currentHighestPrice) + " (Bởi: " + leaderName + ")");
        }

        // 2. ẨN TÍNH NĂNG ĐẶT GIÁ NẾU LÀ SELLER HOẶC ADMIN
        if (("SELLER".equalsIgnoreCase(userRole) || "ADMIN".equalsIgnoreCase(userRole)) && biddingSection != null) {
            biddingSection.setVisible(false);
            biddingSection.setManaged(false);
        }

        // Kích hoạt đồng hồ đếm ngược
        startCountdownTimer();
    }

    private void startCountdownTimer() {
        if (countdownTimer != null) countdownTimer.stop();

        updateTimerUI();

        countdownTimer = new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.millis(100), event -> {
            updateTimerUI();
        }));
        countdownTimer.setCycleCount(javafx.animation.Animation.INDEFINITE);
        countdownTimer.play();
    }

    private void updateTimerUI() {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();

        if (currentAuction.getStatus() == com.auction.common.models.AuctionStatus.OPEN) {
            long millisLeft = java.time.Duration.between(now, currentAuction.getStartTime()).toMillis();
            if (millisLeft > 0) {
                lblTimeLeft.setText("Mở sau: " + formatMillis(millisLeft));
                lblTimeLeft.setStyle("-fx-text-fill: #e67e22; -fx-background-color: white; -fx-padding: 5 15; -fx-background-radius: 5; -fx-font-weight: bold; -fx-font-size: 16px;");
            } else {
                currentAuction.setStatus(com.auction.common.models.AuctionStatus.RUNNING);
                if (com.auction.client.ui.MainDashboardController.instance != null) {
                    com.auction.client.ui.MainDashboardController.instance.updateLocalAuctionStatus(currentAuctionId, com.auction.common.models.AuctionStatus.RUNNING);
                }
            }
        } else if (currentAuction.getStatus() == com.auction.common.models.AuctionStatus.RUNNING) {
            long millisLeft = java.time.Duration.between(now, currentAuction.getEndTime()).toMillis();
            if (millisLeft > 0) {
                lblTimeLeft.setText("Thời gian còn: " + formatMillis(millisLeft));
                lblTimeLeft.setStyle("-fx-text-fill: #e74c3c; -fx-background-color: white; -fx-padding: 5 15; -fx-background-radius: 5; -fx-font-weight: bold; -fx-font-size: 16px;");
            } else {
                lblTimeLeft.setText("Đã kết thúc");
                lblTimeLeft.setStyle("-fx-text-fill: #7f8c8d; -fx-background-color: white; -fx-padding: 5 15; -fx-background-radius: 5; -fx-font-weight: bold; -fx-font-size: 16px;");
                if (countdownTimer != null) countdownTimer.stop();
                if (biddingSection != null) biddingSection.setVisible(false);
            }
        } else {
            lblTimeLeft.setText("Đã kết thúc");
            lblTimeLeft.setStyle("-fx-text-fill: #7f8c8d; -fx-background-color: white; -fx-padding: 5 15; -fx-background-radius: 5; -fx-font-weight: bold; -fx-font-size: 16px;");
            if (countdownTimer != null) countdownTimer.stop();
            if (biddingSection != null) biddingSection.setVisible(false);
        }
    }

    private String formatMillis(long millis) {
        // Cộng thêm 999ms để làm tròn LÊN giây tiếp theo.
        // Khi thời gian còn 0.1 giây nó vẫn sẽ hiện 00:01, qua đúng khoảnh khắc 00:00 là hiển thị chữ Đã Kết Thúc
        long totalSeconds = (millis + 999) / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) {
            return String.format("%02d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format("%02d:%02d", minutes, seconds);
    }

    public void loadBidHistory(java.util.List<com.auction.common.models.BidTransaction> history) {
        Platform.runLater(() -> {
            listBidHistory.getItems().clear();
            priceSeries.getData().clear();

            // Lấy thông tin Giá khởi điểm và Thời gian bắt đầu
            double startPrice = currentAuction.getStartPrice();
            String startTimeStr = (currentAuction.getStartTime() != null)
                    ? timeFormat.format(java.sql.Timestamp.valueOf(currentAuction.getStartTime()))
                    : timeFormat.format(new java.util.Date());

            // 1. Vẽ điểm giá khởi điểm đầu tiên trên đồ thị
            priceSeries.getData().add(new XYChart.Data<>(startTimeStr, startPrice));
            if (history != null && !history.isEmpty()) {
                com.auction.common.models.BidTransaction topBid = history.get(0);
                String topName = (topBid.getBidderName() != null) ? topBid.getBidderName() : ("Bidder ID: " + topBid.getBidderId());
                lblHighestBidder.setText("Bởi: " + topName);
            } else {
                lblHighestBidder.setText("Bởi: Chưa có người đặt");
            }
            if (history == null || history.isEmpty()) {
                listBidHistory.getItems().add("[" + startTimeStr + "] Giá khởi điểm: " + String.format("%,.0f VND", startPrice));
            } else {
                // Đọc ngược List để vẽ đồ thị từ Cũ -> Mới (Nối tiếp sau điểm khởi điểm)
                for (int i = history.size() - 1; i >= 0; i--) {
                    com.auction.common.models.BidTransaction b = history.get(i);
                    String time = (b.getTimeStamp() != null) ? timeFormat.format(java.sql.Timestamp.valueOf(b.getTimeStamp())) : "---";
                    priceSeries.getData().add(new XYChart.Data<>(time, b.getBidAmount()));
                }

                // Đổ vào danh sách chữ (Sắp xếp Mới nhất trên cùng)
                for (com.auction.common.models.BidTransaction b : history) {
                    String time = (b.getTimeStamp() != null) ? timeFormat.format(java.sql.Timestamp.valueOf(b.getTimeStamp())) : "---";

                    String nameToDisplay = (b.getBidderName() != null) ? b.getBidderName() : ("Bidder ID: " + b.getBidderId());

                    listBidHistory.getItems().add("[" + time + "] " + nameToDisplay + " vừa đặt " + String.format("%,.0f VND", b.getBidAmount()));
                }

                // 2. Chèn dòng Giá khởi điểm xuống DƯỚI CÙNG của lịch sử
                listBidHistory.getItems().add("[" + startTimeStr + "] Giá khởi điểm: " + String.format("%,.0f VND", startPrice));
            }
        });
    }

    @FXML
    private void handleManualBid() {
        // 1. Kiểm tra trạng thái phiên
        if (currentAuction.getStatus() == com.auction.common.models.AuctionStatus.OPEN) {
            lblBidStatus.setText("Lỗi: Phiên đấu giá chưa mở cửa!");
            return;
        }
        if (currentAuction.getStatus() != com.auction.common.models.AuctionStatus.RUNNING) {
            lblBidStatus.setText("Lỗi: Phiên đấu giá đã kết thúc!");
            return;
        }

        try {
            double newBid = Double.parseDouble(txtManualBid.getText());
            if (newBid <= currentHighestPrice) {
                lblBidStatus.setText("Lỗi: Giá phải cao hơn giá hiện tại!");
                return;
            }

            // ĐÁNH DẤU ĐÃ THAM GIA PHIÊN ĐẤU GIÁ
            if (com.auction.client.ui.MainDashboardController.instance != null) {
                com.auction.client.ui.MainDashboardController.instance.markAsParticipated(currentAuctionId);
            }

            lblBidStatus.setText("Đang gửi lệnh đặt giá...");

            new Thread(() -> {
                try {
                    SocketClient.getInstance().sendBidRequest(currentAuctionId, newBid);
                    Platform.runLater(() -> {
                        lblBidStatus.setText("");
                        txtManualBid.clear();
                    });
                } catch (Exception e) {
                    Platform.runLater(() -> lblBidStatus.setText("Lỗi kết nối Server!"));
                }
            }).start();

        } catch (NumberFormatException e) {
            lblBidStatus.setText("Lỗi: Vui lòng nhập số!");
        }
    }

    @FXML
    private void handleToggleAutoBid() {
        if (!isAutoBidEnabled) {

            // ==========================================================
            // THÊM MỚI: 1. Kiểm tra trạng thái phiên (Chặn ngay nếu chưa mở)
            // ==========================================================
            if (currentAuction.getStatus() == com.auction.common.models.AuctionStatus.OPEN) {
                lblAutoBidStatus.setText("Lỗi: Phiên đấu giá chưa mở cửa!");
                lblAutoBidStatus.setStyle("-fx-text-fill: red;");
                return; // Chặn đứng luồng xử lý
            }
            if (currentAuction.getStatus() != com.auction.common.models.AuctionStatus.RUNNING) {
                lblAutoBidStatus.setText("Lỗi: Phiên đấu giá đã kết thúc!");
                lblAutoBidStatus.setStyle("-fx-text-fill: red;");
                return; // Chặn đứng luồng xử lý
            }

            // LOGIC BẬT AUTO-BID
            try {
                double maxBid = Double.parseDouble(txtMaxBid.getText());
                double increment = Double.parseDouble(txtIncrement.getText());

                // 2. Kiểm tra điều kiện chặn giá tối đa hợp lệ
                if (maxBid <= currentHighestPrice) {
                    lblAutoBidStatus.setText("Lỗi: Giá tối đa phải lớn hơn giá hiện tại!");
                    lblAutoBidStatus.setStyle("-fx-text-fill: red;");
                    return;
                }

                // 3. Kiểm tra bước giá lớn hơn 0
                if (increment <= 0) {
                    lblAutoBidStatus.setText("Lỗi: Bước giá phải lớn hơn 0!");
                    lblAutoBidStatus.setStyle("-fx-text-fill: red;");
                    return;
                }

                // Nếu vượt qua tất cả các chốt chặn trên mới tiến hành gửi cấu hình lên Server
                SocketClient.getInstance().sendAutoBidConfig(currentAuctionId, maxBid, increment);

                // ĐÁNH DẤU ĐÃ THAM GIA BẰNG AUTO-BID
                if (com.auction.client.ui.MainDashboardController.instance != null) {
                    com.auction.client.ui.MainDashboardController.instance.markAsParticipated(currentAuctionId);
                }

                isAutoBidEnabled = true;
                Platform.runLater(() -> {
                    btnAutoBid.setText("Tắt Auto-Bid");
                    btnAutoBid.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-font-weight: bold;");
                    lblAutoBidStatus.setText("Trạng thái: Đang bật");
                    lblAutoBidStatus.setStyle("-fx-text-fill: green;");
                    txtMaxBid.setDisable(true);
                    txtIncrement.setDisable(true);
                });
            } catch (NumberFormatException e) {
                lblAutoBidStatus.setText("Lỗi: Kiểm tra lại số tiền!");
                lblAutoBidStatus.setStyle("-fx-text-fill: red;");
            } catch (Exception e) {
                lblAutoBidStatus.setText("Lỗi: Không thể gửi cấu hình!");
                lblAutoBidStatus.setStyle("-fx-text-fill: red;");
            }
        } else {
            // LOGIC TẮT AUTO-BID
            try {
                SocketClient.getInstance().sendCancelAutoBid(currentAuctionId);

                isAutoBidEnabled = false;
                Platform.runLater(() -> {
                    btnAutoBid.setText("Bật Auto-Bid");
                    btnAutoBid.setStyle("-fx-background-color: #8e44ad; -fx-text-fill: white; -fx-font-weight: bold;");
                    lblAutoBidStatus.setText("Trạng thái: Đang tắt");
                    lblAutoBidStatus.setStyle("-fx-text-fill: #7f8c8d; -fx-font-style: italic;");
                    txtMaxBid.setDisable(false);
                    txtIncrement.setDisable(false);
                });
            } catch (Exception e) {
                lblAutoBidStatus.setText("Lỗi: Không thể tắt Auto-Bid!");
                lblAutoBidStatus.setStyle("-fx-text-fill: red;");
            }
        }
    }

    public void triggerRealtimeUpdate(double newPrice, String bidderName, String bidTime) {
        Platform.runLater(() -> {
            // Nếu phiên bị khóa (isClosedAlertShowing) hoặc đã chuyển sang FINISHED/CANCELED -> Bỏ qua lệnh vẽ giá mới!
            if (isClosedAlertShowing) return;
            if (currentAuction != null && currentAuction.getStatus() != com.auction.common.models.AuctionStatus.RUNNING) {
                return;
            }

            updatePriceOnUI(newPrice, bidderName, bidTime);
        });
    }

    public long getCurrentAuctionId() {
        return currentAuctionId;
    }

    private void updatePriceOnUI(double newPrice, String bidderName, String bidTime) {
        currentHighestPrice = newPrice;
        lblCurrentPrice.setText(String.format("%,.0f VND", newPrice));
        lblHighestBidder.setText("Bởi: " + bidderName);

        // 🌟 ĐÃ SỬA: Thay thế dòng String currentTime = timeFormat.format(new Date()); bằng bidTime của Server
        priceSeries.getData().add(new XYChart.Data<>(bidTime, newPrice));
        listBidHistory.getItems().add(0, "[" + bidTime + "] " + bidderName + " vừa đặt " + String.format("%,.0f VND", newPrice));
    }

    public void triggerAntiSnipingUI(java.time.LocalDateTime newEndTime, int currentExt, int maxExt) {
        Platform.runLater(() -> {
            currentAuction.setEndTime(newEndTime);

            if (currentAuction.getStatus() == com.auction.common.models.AuctionStatus.FINISHED) {
                currentAuction.setStatus(com.auction.common.models.AuctionStatus.RUNNING);
                if (com.auction.client.ui.MainDashboardController.instance != null) {
                    com.auction.client.ui.MainDashboardController.instance.updateLocalAuctionStatus(currentAuctionId, com.auction.common.models.AuctionStatus.RUNNING);
                }
                startCountdownTimer();
                if (biddingSection != null) {
                    biddingSection.setVisible(true);
                    biddingSection.setManaged(true);
                }
            }

            lblAntiSnipeAlert.setText("Đã gia hạn thêm thời gian! (" + currentExt + "/" + maxExt + ")");
            lblAntiSnipeAlert.setVisible(true);

            // ĐÃ SỬA TẠI ĐÂY: Dùng PauseTransition để các lệnh gia hạn liên tiếp không tự tắt nhầm của nhau
            if (antiSnipeHideTimer != null) antiSnipeHideTimer.stop();
            antiSnipeHideTimer = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(4));
            antiSnipeHideTimer.setOnFinished(e -> lblAntiSnipeAlert.setVisible(false));
            antiSnipeHideTimer.play();
        });
    }

    // Hiển thị thông báo người thắng cho những người chơi khác trong phòng
    public void showLoserNotification(String winnerName, String itemTitle) {
        Platform.runLater(() -> {
            System.out.println("[Client] Đã nhận lệnh báo thua cho sản phẩm: " + itemTitle);

            // 🌟 CHỐT CHẶN BẢO MẬT: Ép chết trạng thái trên bộ nhớ Client thành FINISHED
            if (currentAuction != null) currentAuction.setStatus(com.auction.common.models.AuctionStatus.FINISHED);
            isClosedAlertShowing = true; // Khóa chức năng update giá

            // Khóa giao diện phòng
            if (countdownTimer != null) countdownTimer.stop();
            lblTimeLeft.setText("Đã kết thúc");
            if (biddingSection != null) biddingSection.setVisible(false);

            // Bắn Popup
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
            alert.setTitle("Kết thúc phiên đấu giá");
            alert.setHeaderText("Phiên đấu giá đã kết thúc!");
            alert.setContentText("Người dùng '" + winnerName + "' đã thắng sản phẩm " + itemTitle + ".");

            // Ép popup Focus nổi lên trên cùng
            if (myStage != null) {
                myStage.toFront();
                myStage.requestFocus();
                alert.initOwner(myStage);
            }

            alert.show();
        });
    }

    // Báo kết thúc êm đẹp khi không ai đấu giá
    public void showNoBidNotification(String itemTitle) {
        Platform.runLater(() -> {
            // 🌟 CHỐT CHẶN BẢO MẬT: Ép chết trạng thái trên bộ nhớ Client thành CANCELED
            if (currentAuction != null) currentAuction.setStatus(com.auction.common.models.AuctionStatus.CANCELED);
            isClosedAlertShowing = true; // Khóa chức năng update giá

            if (countdownTimer != null) countdownTimer.stop();
            lblTimeLeft.setText("Đã kết thúc");
            if (biddingSection != null) biddingSection.setVisible(false);

            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
            alert.setTitle("Kết thúc phiên đấu giá");
            alert.setHeaderText("Phiên đấu giá đã khép lại!");
            alert.setContentText("Sản phẩm '" + itemTitle + "' đã hết thời gian nhưng không có ai tham gia đặt giá.");

            alert.getDialogPane().setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            alert.getDialogPane().setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);

            // Ép popup nổi lên trên cùng
            if (myStage != null) {
                myStage.toFront();
                myStage.requestFocus();
                alert.initOwner(myStage);
            }

            alert.show();
        });
    }

    public void forceCloseRoom() {
        Platform.runLater(() -> {
            // Đánh dấu cờ là thông báo hủy phòng ĐANG HIỆN
            isClosedAlertShowing = true;

            if (countdownTimer != null) countdownTimer.stop();
            lblTimeLeft.setText("BỊ HỦY BỞI ADMIN");
            lblTimeLeft.setStyle("-fx-text-fill: white; -fx-background-color: #c0392b; -fx-padding: 5 15; -fx-background-radius: 5; -fx-font-weight: bold; -fx-font-size: 16px;");

            if (biddingSection != null) {
                biddingSection.setVisible(false);
                biddingSection.setManaged(false);
            }

            // Hiện popup hủy phòng (Tiến trình sẽ bị chặn đứng tại dòng này cho đến khi user bấm OK)
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.WARNING);
            alert.setTitle("Thông báo khẩn");
            alert.setHeaderText("Phiên đấu giá đã bị dừng khẩn cấp!");
            alert.setContentText("Phiên đấu giá này vừa bị Admin gỡ bỏ, hoặc tài khoản của bạn/người bán đã bị khóa.");
            alert.getDialogPane().setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            alert.getDialogPane().setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            alert.showAndWait();

            // Sau khi user bấm OK, tắt cờ và đóng cửa sổ phòng
            isClosedAlertShowing = false;
            forceCloseStage();

            // KIỂM TRA LỆNH BAN TREO: Nếu user này đang bị Ban ngầm, giờ mới nổ thông báo đăng xuất
            if (MainDashboardController.instance != null && MainDashboardController.instance.isBannedPending) {
                MainDashboardController.instance.executeForceLogout();
            }
        });
    }

    public void forceCloseStage() {
        Platform.runLater(() -> {
            if (lblCurrentPrice != null && lblCurrentPrice.getScene() != null) {
                javafx.stage.Window window = lblCurrentPrice.getScene().getWindow();
                if (window != null) {
                    window.hide();
                }
            }
            // Tự động báo về sảnh chính để xóa mã phòng này khỏi bộ nhớ RAM Client
            if (MainDashboardController.instance != null) {
                MainDashboardController.instance.removeActiveRoom(currentAuctionId);
            }
        });
    }

    public void setMyStage(javafx.stage.Stage stage) {
        this.myStage = stage;
    }

    public javafx.stage.Stage getMyStage() {
        return this.myStage;
    }
}

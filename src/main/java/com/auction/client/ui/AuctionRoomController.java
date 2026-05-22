package com.auction.client.ui;

import com.auction.client.network.SocketClient;
import com.auction.common.models.Item;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import java.text.SimpleDateFormat;
import java.util.Date;

public class AuctionRoomController {

    @FXML private Label lblTimeLeft, lblAntiSnipeAlert, lblItemTitle, lblItemDesc, lblCurrentPrice, lblHighestBidder, lblBidStatus, lblAutoBidStatus;    @FXML private TextField txtManualBid, txtMaxBid, txtIncrement;
    @FXML private ListView<String> listBidHistory;
    @FXML private LineChart<String, Number> priceChart;
    private XYChart.Series<String, Number> priceSeries;

    private long currentAuctionId;
    private com.auction.common.models.Auction currentAuction;
    private javafx.animation.Timeline countdownTimer;
    private double currentHighestPrice = 0;
    private SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss");

    @FXML
    public void initialize() {
        // Cấu hình Biểu đồ LineChart
        priceSeries = new XYChart.Series<>();
        priceSeries.setName("Mức giá đặt");
        priceChart.getData().add(priceSeries);
    }

    // Hàm nhận dữ liệu sản phẩm từ màn hình chính truyền sang
    public void setItemData(com.auction.common.models.Auction auction) {
        this.currentAuction = auction;
        this.currentAuctionId = auction.getAuctionId();
        this.currentHighestPrice = auction.getCurrentHighestPrice();

        lblItemTitle.setText(auction.getTitle());
        // Hiển thị mô tả đã làm ở bước trước
        if (lblItemDesc != null) {
            lblItemDesc.setText(auction.getDescription() != null ? auction.getDescription() : "Không có mô tả.");
        }

        updatePriceOnUI(auction.getCurrentHighestPrice(), "System");

        // Kích hoạt đồng hồ đếm ngược
        startCountdownTimer();
    }

    private void startCountdownTimer() {
        if (countdownTimer != null) countdownTimer.stop();

        countdownTimer = new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1), event -> {
            java.time.LocalDateTime now = java.time.LocalDateTime.now();

            if (currentAuction.getStatus() == com.auction.common.models.AuctionStatus.OPEN) {
                if (now.isBefore(currentAuction.getStartTime())) {
                    java.time.Duration duration = java.time.Duration.between(now, currentAuction.getStartTime());
                    lblTimeLeft.setText("Mở sau: " + formatDuration(duration));
                    lblTimeLeft.setStyle("-fx-text-fill: #e67e22; -fx-background-color: white; -fx-padding: 5 15; -fx-background-radius: 5; -fx-font-weight: bold; -fx-font-size: 16px;");
                } else {
                    currentAuction.setStatus(com.auction.common.models.AuctionStatus.RUNNING); // Cập nhật tạm trên UI
                }
            }

            if (currentAuction.getStatus() == com.auction.common.models.AuctionStatus.RUNNING) {
                if (now.isBefore(currentAuction.getEndTime())) {
                    java.time.Duration duration = java.time.Duration.between(now, currentAuction.getEndTime());
                    lblTimeLeft.setText(formatDuration(duration));
                    lblTimeLeft.setStyle("-fx-text-fill: #e74c3c; -fx-background-color: white; -fx-padding: 5 15; -fx-background-radius: 5; -fx-font-weight: bold; -fx-font-size: 16px;");
                } else {
                    currentAuction.setStatus(com.auction.common.models.AuctionStatus.FINISHED);
                }
            }

            if (currentAuction.getStatus() != com.auction.common.models.AuctionStatus.OPEN && currentAuction.getStatus() != com.auction.common.models.AuctionStatus.RUNNING) {
                lblTimeLeft.setText("Đã kết thúc");
                lblTimeLeft.setStyle("-fx-text-fill: #7f8c8d; -fx-background-color: white; -fx-padding: 5 15; -fx-background-radius: 5; -fx-font-weight: bold; -fx-font-size: 16px;");
                countdownTimer.stop();
            }
        }));
        countdownTimer.setCycleCount(javafx.animation.Animation.INDEFINITE);
        countdownTimer.play();
    }

    private String formatDuration(java.time.Duration duration) {
        long hours = duration.toHours();
        long minutes = duration.toMinutesPart();
        long seconds = duration.toSecondsPart();
        if (hours > 0) {
            return String.format("%02d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format("%02d:%02d", minutes, seconds);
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
    private void handleEnableAutoBid() {
        try {
            double maxBid = Double.parseDouble(txtMaxBid.getText());
            double increment = Double.parseDouble(txtIncrement.getText());

            // ĐẢM BẢO GỬI ID ĐÚNG:
            SocketClient.getInstance().sendAutoBidConfig(currentAuctionId, maxBid, increment);

            lblAutoBidStatus.setText("Trạng thái: Đang bật");
            lblAutoBidStatus.setStyle("-fx-text-fill: green;");
        } catch (NumberFormatException e) {
            lblAutoBidStatus.setText("Lỗi: Kiểm tra lại số tiền!");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void triggerRealtimeUpdate(double newPrice, String bidderName) {
        Platform.runLater(() -> {
            updatePriceOnUI(newPrice, bidderName);
            triggerAntiSnipingUI();
        });
    }

    public long getCurrentAuctionId() {
        return currentAuctionId;
    }

    private void updatePriceOnUI(double newPrice, String bidderName) {
        currentHighestPrice = newPrice;
        lblCurrentPrice.setText(String.format("%,.0f VND", newPrice));
        lblHighestBidder.setText("Bởi: " + bidderName);

        String currentTime = timeFormat.format(new Date());

        priceSeries.getData().add(new XYChart.Data<>(currentTime, newPrice));
        listBidHistory.getItems().add(0, "[" + currentTime + "] " + bidderName + " vừa đặt " + String.format("%,.0f VND", newPrice));
    }

    private void triggerAntiSnipingUI() {
        lblAntiSnipeAlert.setVisible(true);

        new Thread(() -> {
            try { Thread.sleep(3000); } catch (Exception ignored) {}
            Platform.runLater(() -> lblAntiSnipeAlert.setVisible(false));
        }).start();
    }
}

package com.auction.client.ui;

import com.auction.client.network.SocketClient;
import com.auction.common.models.Item; // Đã thêm import
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import java.text.SimpleDateFormat;
import java.util.Date;

public class AuctionRoomController {

    @FXML private Label lblTimeLeft, lblAntiSnipeAlert, lblItemTitle, lblCurrentPrice, lblHighestBidder, lblBidStatus, lblAutoBidStatus;
    @FXML private TextField txtManualBid, txtMaxBid, txtIncrement;
    @FXML private ListView<String> listBidHistory;

    @FXML private LineChart<String, Number> priceChart;
    private XYChart.Series<String, Number> priceSeries;

    private int currentItemId; // Đã thêm biến lưu ID sản phẩm
    private double currentHighestPrice = 0;
    private SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss");

    @FXML
    public void initialize() {
        // Cấu hình Biểu đồ LineChart
        priceSeries = new XYChart.Series<>();
        priceSeries.setName("Mức giá đặt");
        priceChart.getData().add(priceSeries);
    }

    // Đã thêm: Hàm nhận dữ liệu sản phẩm từ màn hình chính truyền sang
    public void setItemData(Item item) {
        this.currentItemId = (int) item.getItemId();
        this.currentHighestPrice = item.getCurrentPrice();

        lblItemTitle.setText(item.getTitle());
        updatePriceOnUI(item.getCurrentPrice(), "System");
    }

    @FXML
    private void handleManualBid() {
        try {
            double newBid = Double.parseDouble(txtManualBid.getText());
            if (newBid <= currentHighestPrice) {
                lblBidStatus.setText("Lỗi: Giá phải cao hơn giá hiện tại!");
                return;
            }
            lblBidStatus.setText("Đang gửi lệnh đặt giá...");

            // Đã sửa: Truyền thêm currentItemId vào Socket
            new Thread(() -> {
                try {
                    SocketClient.getInstance().sendBidRequest(currentItemId, newBid);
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

            // Đã sửa: Truyền thêm currentItemId vào Socket
            new Thread(() -> {
                try {
                    SocketClient.getInstance().sendAutoBidConfig(currentItemId, maxBid, increment);
                    Platform.runLater(() -> {
                        lblAutoBidStatus.setText("Trạng thái: Đã BẬT (Max: " + String.format("%,.0f", maxBid) + ")");
                        lblAutoBidStatus.setStyle("-fx-text-fill: green; -fx-font-weight: bold;");
                    });
                } catch (Exception e) {
                    Platform.runLater(() -> lblAutoBidStatus.setText("Lỗi: Không thể gửi cấu hình!"));
                }
            }).start();
        } catch (Exception e) {
            lblAutoBidStatus.setText("Lỗi cấu hình số tiền!");
            lblAutoBidStatus.setStyle("-fx-text-fill: red;");
        }
    }

    public void triggerRealtimeUpdate(double newPrice, String bidderName) {
        Platform.runLater(() -> {
            updatePriceOnUI(newPrice, bidderName);
            triggerAntiSnipingUI();
        });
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
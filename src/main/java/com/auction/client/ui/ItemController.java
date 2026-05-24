package com.auction.client.ui;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import com.auction.common.models.Item;
import com.auction.common.models.ItemFactory;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ItemController {

    // Biến static lưu Stage hiện tại để ClientListener có thể tìm thấy và tắt đi khi thành công
    public static Stage currentStage;

    @FXML private ComboBox<String> cbType;
    @FXML private TextField txtTitle;
    @FXML private TextField txtDescription;
    @FXML private TextField txtStartPrice;
    @FXML private TextField txtSellerId;
    @FXML private TextField txtExtraInfo;
    @FXML private TextField txtStartTime;
    @FXML private TextField txtDuration;
    @FXML private Label lblStatus;
    // Khai báo các VBox vùng Extra độc lập
    @FXML private VBox paneElectronics;
    @FXML private VBox paneArt;
    @FXML private VBox paneVehicle;

    // Khai báo các ô nhập liệu Extra cụ thể
    @FXML private TextField txtWarrantyMonths;
    @FXML private TextField txtArtistName;
    @FXML private TextField txtEngineType;

    @FXML
    public void initialize() {
        cbType.getItems().addAll("ART", "ELECTRONICS", "VEHICLE");
    }

    @FXML
    public void handleTypeChange() {
        String type = cbType.getValue();

        // Ẩn tất cả trước
        paneElectronics.setVisible(false); paneElectronics.setManaged(false);
        paneArt.setVisible(false);         paneArt.setManaged(false);
        paneVehicle.setVisible(false);     paneVehicle.setManaged(false);

        // Bật vùng tương ứng
        if ("ELECTRONICS".equalsIgnoreCase(type)) {
            paneElectronics.setVisible(true); paneElectronics.setManaged(true);
        } else if ("ART".equalsIgnoreCase(type)) {
            paneArt.setVisible(true);         paneArt.setManaged(true);
        } else if ("VEHICLE".equalsIgnoreCase(type)) {
            paneVehicle.setVisible(true);     paneVehicle.setManaged(true);
        }
    }

    @FXML
    public void handleSendItem() {
        try {
            // Lưu lại Stage hiện tại trước khi gửi dữ liệu ngầm
            if (lblStatus != null && lblStatus.getScene() != null) {
                currentStage = (Stage) lblStatus.getScene().getWindow();
            }

            String type = cbType.getValue();
            if (type == null) {
                lblStatus.setText("Vui lòng chọn loại sản phẩm!");
                lblStatus.setTextFill(Color.RED);
                return;
            }
            String title = txtTitle.getText();
            String desc = txtDescription.getText();
            double price = Double.parseDouble(txtStartPrice.getText());
            long sellerId = Long.parseLong(txtSellerId.getText());

            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            LocalDateTime startTime = LocalDateTime.parse(txtStartTime.getText(), formatter);

            if (startTime.isBefore(LocalDateTime.now())) {
                lblStatus.setText("Lỗi: Thời gian bắt đầu phải sau thời gian hiện tại!");
                lblStatus.setTextFill(Color.RED);
                return;
            }

            long durationMinutes = Long.parseLong(txtDuration.getText());
            LocalDateTime endTime = startTime.plusMinutes(durationMinutes);
            String extraInfo="";
            if ("ELECTRONICS".equalsIgnoreCase(type)) {                int warranty = Integer.parseInt(txtWarrantyMonths.getText().trim());
                extraInfo  = "{\"warrantyMonths\":" + warranty + "}";
            } else if ("ART".equalsIgnoreCase(type)) {
                String artist = txtArtistName.getText().trim();
                extraInfo = "{\"artistName\":\"" + artist + "\"}";
            } else if ("VEHICLE".equalsIgnoreCase(type)) {
                String engine = txtEngineType.getText().trim();
                extraInfo = "{\"engineType\":\"" + engine + "\"}";
            }

            Item myItem = ItemFactory.createItem(type, title, desc, extraInfo );

            lblStatus.setText("Đang gửi...");
            lblStatus.setTextFill(Color.BLACK);

            new Thread(() -> {
                try {
                    com.auction.client.network.SocketClient.getInstance().sendCreateAuctionRequest(myItem, price, startTime, endTime);
                    javafx.application.Platform.runLater(() -> {
                        lblStatus.setText("Đã gửi! Đang chờ Server xử lý...");
                        lblStatus.setTextFill(Color.BLUE);
                    });
                } catch (Exception e) {
                    javafx.application.Platform.runLater(() -> {
                        lblStatus.setText("Lỗi mạng: " + e.getMessage());
                        lblStatus.setTextFill(Color.RED);
                    });
                }
            }).start();

        } catch (java.time.format.DateTimeParseException dtpe) {
            lblStatus.setText("Lỗi: Nhập sai định dạng thời gian (VD: 2026-05-20 08:00)");
            lblStatus.setTextFill(Color.RED);
        } catch (NumberFormatException e) {
            lblStatus.setText("Lỗi nhập liệu: Giá tiền, ID và Số phút phải là SỐ!");
            lblStatus.setTextFill(Color.RED);
        } catch (Exception e) {
            lblStatus.setText("Lỗi hệ thống: " + e.getMessage());
            lblStatus.setTextFill(Color.RED);
        }
    }
}
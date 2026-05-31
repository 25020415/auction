package com.auction.client.ui;

import com.auction.common.models.AuctionStatus;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import com.auction.common.models.Item;
import com.auction.common.models.ItemFactory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class ItemController {

    // Biến static lưu Stage hiện tại để ClientListener có thể tìm thấy và tắt đi khi thành công
    public static Stage currentStage;
    private boolean isEditMode = false;
    private long editAuctionId = -1;

    @FXML private ComboBox<String> cbType;
    @FXML private TextField txtTitle;
    @FXML private TextField txtDescription;
    @FXML private TextField txtStartPrice;
    @FXML
    private DatePicker dpStartDate;

    @FXML
    private Spinner<Integer> spStartHour;

    @FXML
    private Spinner<Integer> spStartMinute;
    @FXML private TextField txtDuration;
    @FXML private Label lblStatus;
    @FXML private Label lblHeader;
    @FXML private Button btnSubmit;

    // Khai báo các VBox vùng Extra độc lập
    @FXML private VBox paneElectronics;
    @FXML private VBox paneArt;
    @FXML private VBox paneVehicle;

    // Khai báo các ô nhập liệu Extra cụ thể
    @FXML private TextField txtWarrantyMonths;
    @FXML private TextField txtArtistName;
    @FXML private TextField txtBrand;

    @FXML
    public void initialize() {

        cbType.getItems().addAll("ART", "ELECTRONICS", "VEHICLE");
        dpStartDate.setValue(LocalDate.now());
        LocalTime now = LocalTime.now();
        int currentHour = now.getHour();
        int currentMinute = now.getMinute();

        SpinnerValueFactory<Integer> hourFactory =
                new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 23, currentHour);
        spStartHour.setValueFactory(hourFactory);

        // 4. Cấu hình Spinner Phút (từ 0 đến 59, mặc định là phút hiện tại)
        SpinnerValueFactory<Integer> minuteFactory =
                new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 59, currentMinute);
        spStartMinute.setValueFactory(minuteFactory);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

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

            LocalDate date = dpStartDate.getValue();
            int hour = spStartHour.getValue();
            int minute = spStartMinute.getValue();

            if (date == null) {
                lblStatus.setText("Vui lòng chọn ngày bắt đầu!");
                lblStatus.setTextFill(Color.RED);
                return;
            }

            // Gộp ngày, giờ, phút lại thành đối tượng LocalDateTime
            LocalDateTime startTime = LocalDateTime.of(date, LocalTime.of(hour, minute));
            long durationMinutes = Long.parseLong(txtDuration.getText());
            LocalDateTime endTime = startTime.plusMinutes(durationMinutes);

            LocalDateTime now = LocalDateTime.now();
            if (isEditMode) {
                // Nếu thời gian bắt đầu đã nằm ở quá khứ so với thời điểm bấm nút -> Đã kích hoạt/Chạy rồi!
                if (startTime.isBefore(now)) {
                    lblStatus.setText("Lỗi: Phiên đấu giá đã hoặc đang bắt đầu chạy, không thể sửa nữa!");
                    lblStatus.setTextFill(Color.RED);
                    return; // 🛑 CHẶN ĐỨNG LUỒNG: Thoát luôn tại đây, không tạo Thread, không gửi gói tin lên Server!
                }
            }else {
                // Thêm mới sản phẩm
                if (startTime.isBefore(now)) {
                    lblStatus.setText("Lỗi: Thời gian bắt đầu phải sau thời gian hiện tại!");
                    lblStatus.setTextFill(Color.RED);
                    return;
                }
            }

            String extraInfo="";
            if ("ELECTRONICS".equalsIgnoreCase(type)) {
                int warranty = Integer.parseInt(txtWarrantyMonths.getText().trim());
                extraInfo  = "{\"warrantyMonths\":" + warranty + "}";
            } else if ("ART".equalsIgnoreCase(type)) {
                String artist = txtArtistName.getText().trim();
                extraInfo = "{\"artistName\":\"" + artist + "\"}";
            } else if ("VEHICLE".equalsIgnoreCase(type)) {
                String brand = txtBrand.getText().trim();
                extraInfo = "{\"brand\":\"" + brand + "\"}";
            }

            Item myItem = ItemFactory.createItem(type, title, desc, extraInfo );

            lblStatus.setText("Đang gửi...");
            lblStatus.setTextFill(Color.BLACK);

            new Thread(() -> {
                try {
                    if (isEditMode) {
                        // Gọi lệnh Sửa
                        com.auction.client.network.SocketClient.getInstance().sendEditAuctionRequest(editAuctionId, myItem, price, startTime, endTime);
                    } else {
                        // Gọi lệnh Thêm mới
                        com.auction.client.network.SocketClient.getInstance().sendCreateAuctionRequest(myItem, price, startTime, endTime);
                    }
                    javafx.application.Platform.runLater(() -> {
                        lblStatus.setText(isEditMode ? "Đã gửi yêu cầu sửa!" : "Đã gửi! Đang chờ Server xử lý...");
                        lblStatus.setTextFill(Color.BLUE);
                    });
                } catch (Exception e) {
                    javafx.application.Platform.runLater(() -> {
                        lblStatus.setText("Lỗi mạng: " + e.getMessage());
                        lblStatus.setTextFill(Color.RED);
                    });
                }
            }).start();
        } catch (NumberFormatException e) {
            lblStatus.setText("Lỗi nhập liệu: Giá tiền, ID và Số phút phải là SỐ!");
            lblStatus.setTextFill(Color.RED);
        } catch (Exception e) {
            lblStatus.setText("Lỗi hệ thống: " + e.getMessage());
            lblStatus.setTextFill(Color.RED);
        }
    }
    public void setEditMode(com.auction.common.models.Auction auction) {
        lblHeader.setText("SỬA THÔNG TIN SẢN PHẨM"); // Thay txtHeaderTitle bằng tên ID Label tiêu đề của em
        btnSubmit.setText("Lưu thay đổi");
        this.editAuctionId = auction.getAuctionId();

        this.isEditMode = true;
        javafx.application.Platform.runLater(() -> {
                    lblHeader.setText("SỬA THÔNG TIN SẢN PHẨM");
                    btnSubmit.setText("Lưu thay đổi");
                    cbType.setDisable(true);
                });

        Item item = auction.getItem();
        if (item == null) return;
        // Đổ dữ liệu & Khóa danh mục
        cbType.setValue(item.getType() != null ? item.getType().toUpperCase() : "ART");
        txtTitle.setText(item.getTitle());
        txtDescription.setText(item.getDescription() != null ? item.getDescription() : "");
        txtStartPrice.setText(String.valueOf(auction.getStartPrice()));

        // Xử lý thời gian
        LocalDateTime startDateTime = auction.getStartTime();
        if (startDateTime != null) {
            dpStartDate.setValue(startDateTime.toLocalDate()); // Đổ Ngày
            spStartHour.getValueFactory().setValue(startDateTime.getHour()); // Đổ Giờ
            spStartMinute.getValueFactory().setValue(startDateTime.getMinute()); // Đổ Phút
        }
        long duration = java.time.Duration.between(auction.getStartTime(), auction.getEndTime()).toMinutes();
        txtDuration.setText(String.valueOf(duration));

        // Mở đúng vùng nhập liệu phụ
        handleTypeChange();

        // Đổ thông số phụ
        if (item instanceof com.auction.common.models.Electronics) {
            txtWarrantyMonths.setText(String.valueOf(((com.auction.common.models.Electronics) item).getWarrantyMonths()));
        } else if (item instanceof com.auction.common.models.Art) {
            txtArtistName.setText(((com.auction.common.models.Art) item).getArtistName());
        } else if (item instanceof com.auction.common.models.Vehicle) {
            // Giả định dùng getBrand() theo logic cũ của bạn
            txtBrand.setText(((com.auction.common.models.Vehicle) item).getBrand());
        }
    }
    public static void closeWindow() {
        javafx.application.Platform.runLater(() -> {
            if (currentStage != null) {
                currentStage.close(); // Tắt màn hình
                currentStage = null;  // Xóa cache stage để tránh rò rỉ bộ nhớ
            }
        });
    }
}
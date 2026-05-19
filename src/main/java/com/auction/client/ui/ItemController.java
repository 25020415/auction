package com.auction.client.ui;

import com.auction.common.models.Auction;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.paint.Color;
import com.auction.common.models.Item;
import com.auction.common.models.ItemFactory;
import javafx.stage.Stage;

import java.io.ObjectOutputStream;
import java.net.Socket;
import java.time.LocalDateTime;

public class ItemController {

    @FXML private ComboBox<String> cbType;
    @FXML private TextField txtTitle;
    @FXML private TextField txtDescription;
    @FXML private TextField txtStartPrice;
    @FXML private TextField txtSellerId;
    @FXML private TextField txtExtraInfo;
    @FXML private TextField txtDuration;
    @FXML private Label lblStatus;

    private ObservableList<Item> mainItemList;

    @FXML
    public void initialize() {
        cbType.getItems().addAll("ART", "ELECTRONICS", "VEHICLE");
    }

    public void setMainItemList(ObservableList<Item> list) {
        this.mainItemList = list;
    }

    @FXML
    public void handleSendItem() {
        try {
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
            String extra = txtExtraInfo.getText();
            long duration=Long.parseLong(txtDuration.getText());
            LocalDateTime endTime = LocalDateTime.now().plusMinutes(duration);
            Item myItem = ItemFactory.createItem(type, title, desc, price, sellerId, extra);
            try (Socket socket = new Socket("127.0.0.1", 9999);
                 ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {

                out.writeObject(myItem);
                out.flush();
                if (mainItemList != null) {
                    mainItemList.add(myItem);
                }

                // CHÚ THÍCH SỬA: Lấy Stage (cửa sổ hiện tại) dựa vào một nút bấm hoặc ô nhập liệu bất kỳ và đóng nó lại
                Stage currentStage = (Stage) txtTitle.getScene().getWindow();
                currentStage.close();

            } catch (Exception e) {
                lblStatus.setText("Lỗi mạng: Kiểm tra xem Server đã bật chưa!");
                lblStatus.setTextFill(Color.RED);
            }

        } catch (NumberFormatException e) {
            lblStatus.setText("Lỗi nhập liệu: Giá tiền và ID phải là SỐ!");
            lblStatus.setTextFill(Color.RED);
        } catch (Exception e) {
            lblStatus.setText("Lỗi hệ thống: " + e.getMessage());
            lblStatus.setTextFill(Color.RED);
        }
    }
}
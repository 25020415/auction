package com.auction.client.ui;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.paint.Color;
import com.auction.common.models.Item;
import com.auction.common.models.ItemFactory;

import java.io.ObjectOutputStream;
import java.net.Socket;

public class ItemController {

    @FXML private ComboBox<String> cbType;
    @FXML private TextField txtTitle;
    @FXML private TextField txtDescription;
    @FXML private TextField txtStartPrice;
    @FXML private TextField txtSellerId;
    @FXML private TextField txtExtraInfo;
    @FXML private Label lblStatus;

    @FXML
    public void initialize() {
        cbType.getItems().addAll("Art", "Electronics", "Vehicle");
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
            Item myItem = ItemFactory.createItem(type, title, desc, price, sellerId, extra);
            try (Socket socket = new Socket("127.0.0.1", 8080);
                 ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {

                out.writeObject(myItem);
                out.flush();
                lblStatus.setText("Thành công! Đã bán sản phẩm lên Server.");
                lblStatus.setTextFill(Color.GREEN);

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
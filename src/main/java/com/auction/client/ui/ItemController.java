package com.auction.client.ui;

import com.auction.common.models.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.paint.Color;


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
                lblStatus.setText("Vui long chon loai san pham!");
                lblStatus.setTextFill(Color.RED);
                return;
            }
            String title = txtTitle.getText();
            String desc = txtDescription.getText();
            double price = Double.parseDouble(txtStartPrice.getText());
            long sellerId = Long.parseLong(txtSellerId.getText());
            String extra = txtExtraInfo.getText();
            Item myItem = ItemFactory.createItem(type, title, desc, price, sellerId, extra);
            try (Socket socket = new Socket("127.0.0.1", 9999);
                 ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream())) {
                 
                out.writeObject(myItem);
                out.flush();
                lblStatus.setText("Thanh cong! Da ban san pham len Server.");
                lblStatus.setTextFill(Color.GREEN);
                
            } catch (NumberFormatException e) {
                lblStatus.setText("Lỗi: Giá khởi điểm phải là con số!");
                lblStatus.setStyle("-fx-text-fill: red;");
            }
            catch (Exception e) {
                lblStatus.setText("Loi mang: Kiem tra xem Server da bat chua!");
                lblStatus.setTextFill(Color.RED);
            }

        } catch (NumberFormatException e) {
            lblStatus.setText("Loi nhap lieu: Gia tien va ID phai la SỐ!");
            lblStatus.setTextFill(Color.RED);
        } catch (Exception e) {
            lblStatus.setText("Loi he thong: " + e.getMessage());
            lblStatus.setTextFill(Color.RED);
        }
    }
}
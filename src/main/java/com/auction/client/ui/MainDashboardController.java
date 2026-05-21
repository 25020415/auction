package com.auction.client.ui;

import com.auction.common.models.*;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.List;

public class MainDashboardController {

    public static MainDashboardController instance;

    @FXML private Label lblWelcome;
    @FXML private TableView<Auction> tableItems;
    @FXML private Button btnAddItem;
    @FXML private TableColumn<Auction, Long> colId;
    @FXML private TableColumn<Auction, String> colTitle;
    @FXML private TableColumn<Auction, String> colType;
    @FXML private TableColumn<Auction, Double> colPrice;
    @FXML private TableColumn<Auction, String> colTime;

    private User currentUser;

    @FXML
    public void initialize() {
        instance = this;

        if (colId != null) colId.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("auctionId"));
        if (colTitle != null) colTitle.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("title"));
        if (colPrice != null) colPrice.setCellValueFactory(new javafx.scene.control.cell.PropertyValueFactory<>("currentHighestPrice"));

        if (colType != null) {
            colType.setCellValueFactory(cellData -> {
                Auction auction = cellData.getValue();
                if (auction != null && auction.getType() != null) {
                    return new javafx.beans.property.SimpleStringProperty(auction.getType().toUpperCase());
                }
                return new javafx.beans.property.SimpleStringProperty("KHÁC");
            });
        }

        // LOGIC HIỂN THỊ THỜI GIAN ĐỘNG (DYNAMIC) CỦA BẠN: RẤT CHUẨN
        if (colTime != null) {
            colTime.setCellValueFactory(cellData -> {
                Auction auction = cellData.getValue();
                if (auction == null) return new javafx.beans.property.SimpleStringProperty("");

                java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM");

                if (auction.getStatus() == AuctionStatus.OPEN) {
                    return new javafx.beans.property.SimpleStringProperty("Mở: " +
                            (auction.getStartTime() != null ? auction.getStartTime().format(formatter) : ""));
                } else if (auction.getStatus() == AuctionStatus.RUNNING) {
                    return new javafx.beans.property.SimpleStringProperty("Đóng: " +
                            (auction.getEndTime() != null ? auction.getEndTime().format(formatter) : ""));
                } else {
                    return new javafx.beans.property.SimpleStringProperty("Đã kết thúc");
                }
            });
        }

        if (tableItems != null) {
            tableItems.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2) {
                    Auction selectedAuction = tableItems.getSelectionModel().getSelectedItem();
                    if (selectedAuction != null) {
                        openAuctionRoom(selectedAuction);
                    }
                }
            });
        }
    }

    public void setupUserData(User loggedInUser) {
        this.currentUser = loggedInUser;
        lblWelcome.setText("Xin chào, " + currentUser.getUserName() + "!");

        String role = String.valueOf(currentUser.getRole());
        if (role == null || "BIDDER".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role)) {
            btnAddItem.setVisible(false);
            btnAddItem.setManaged(false);
        } else if ("SELLER".equalsIgnoreCase(role)) {
            btnAddItem.setVisible(true);
            btnAddItem.setManaged(true);
        }

        // Tự động tải dữ liệu lần đầu tiên ngay khi đăng nhập vào Dashboard thành công
        handleRefresh();
    }

    private void openAuctionRoom(Auction selectedAuction) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/auction_room.fxml"));
            Parent root = loader.load();
            AuctionRoomController controller = loader.getController();
            controller.setItemData(selectedAuction);

            Stage stage = new Stage();
            stage.setTitle("Phòng Đấu Giá Trực Tiếp - " + selectedAuction.getTitle());
            stage.setScene(new Scene(root));
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.showAndWait();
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
                com.auction.client.network.SocketClient.getInstance().getAllRunningAuctions();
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

    @FXML
    private void handleLogout() {
        try {
            if (lblWelcome != null && lblWelcome.getScene() != null) {
                lblWelcome.getScene().getWindow().hide();
            }
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/auction/Login.fxml"));
            Parent root = loader.load();
            com.auction.client.ui.Controller newLoginController = loader.getController();
            com.auction.client.network.SocketClient.getInstance().setEventListener(newLoginController);

            Stage stage = new Stage();
            stage.setTitle("Hệ Thống Đấu Giá Trực Tuyến - Đăng Nhập");
            stage.setScene(new Scene(root));
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
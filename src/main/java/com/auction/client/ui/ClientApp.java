package com.auction.client.ui;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class ClientApp extends Application {
    @Override
    public void start(Stage primaryStage) throws Exception {
        // Nạp màn hình Đăng Nhập đầu tiên
        Parent root = FXMLLoader.load(getClass().getResource("/com/auction/Login.fxml"));
        
        primaryStage.setTitle("Hệ Thống Đấu Giá Trực Tuyến - Đăng Nhập");
        primaryStage.setScene(new Scene(root, 400, 500));
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

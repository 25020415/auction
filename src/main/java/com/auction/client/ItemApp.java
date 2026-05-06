package com.auction.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class ItemApp extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        // Gọi file thiết kế fxml lên
        Parent root = FXMLLoader.load(getClass().getResource("item_view.fxml"));
        
        primaryStage.setTitle("He Thong Dau Gia - Quan Ly San Pham");
        primaryStage.setScene(new Scene(root, 400, 450));
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
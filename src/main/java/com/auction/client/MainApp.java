package com.auction.client;

import com.auction.client.network.AuctionEventListener;
import com.auction.client.network.ClientListener;
import com.auction.client.network.SocketClient;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("/com/auction/Login.fxml")
        );
        Scene scene = new Scene(loader.load());

        AuctionEventListener controller = loader.getController();

        new Thread(() -> {
            try {
                SocketClient client = SocketClient.getInstance();
                client.startListener(controller); // dùng API mới
                System.out.println("Bắt đầu kết nối đến server và listener...");
            } catch (Exception e) {
                System.err.println("Kết nối thất bại: " + e.getMessage());
            }
        }).start();

        stage.setTitle("Hệ Thống Đấu Giá");
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() throws Exception {
        // Khi ứng dụng đóng, đảm bảo ngắt kết nối
        SocketClient.getInstance().disconnect();
        super.stop();
    }

    public static void main(String[] args) {
        launch();
    }
}